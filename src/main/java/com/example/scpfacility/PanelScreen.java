package com.example.scpfacility;

import com.mojang.blaze3d.matrix.MatrixStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TranslationTextComponent;

/** Client-only control panel: facility switches, code, doors and cameras. */
public class PanelScreen extends Screen {
    private static final int WIDTH = 304;
    private static final int HEIGHT = 236;
    private static final int PER_PAGE = 5;

    private PanelState state;
    private String signature;
    private String code = "";
    private TextFieldWidget codeBox;
    private static final int DOORS = 0, CAMERAS = 1, STATISTICS = 2, MISSIONS = 3;
    private int tab;
    private int page;
    private int ticks;

    public PanelScreen(PanelState state) {
        super(new TranslationTextComponent("screen.scpfacility.panel"));
        this.state = state;
        this.signature = signature(state);
    }

    private static String signature(PanelState s) {
        StringBuilder out = new StringBuilder().append(s.lights).append(s.alarm).append(s.lockdown);
        for (PanelState.Door d : s.doors) out.append(d.pos.asLong()).append(d.name).append(d.open).append(d.loaded);
        for (PanelState.Camera c : s.cameras) out.append(c.pos.asLong()).append(c.name);
        for (int m : s.missions) out.append(Integer.signum(m));
        return out.toString();
    }

    public static void receive(PanelState state) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen instanceof PanelScreen) {
            PanelScreen screen = (PanelScreen) minecraft.screen;
            String next = signature(state);
            screen.state = state;
            // rebuild only on real changes, so that typing is not interrupted
            if (!next.equals(screen.signature)) {
                screen.signature = next;
                screen.rebuild();
            }
        } else if (state.openScreen) {
            minecraft.setScreen(new PanelScreen(state));
        }
    }

    private static ITextComponent text(String key, Object... args) {
        return new TranslationTextComponent(key, args);
    }

    private int left() { return (width - WIDTH) / 2; }
    private int top() { return (height - HEIGHT) / 2; }
    private int count() { return tab == CAMERAS ? state.cameras.size() : tab == DOORS ? state.doors.size() : 0; }
    private int pages() { return Math.max(1, (count() + PER_PAGE - 1) / PER_PAGE); }

    private void rebuild() {
        boolean typing = codeBox != null && codeBox.isFocused();
        init(minecraft, width, height);
        if (typing) {
            codeBox.setFocus(true);
            setFocused(codeBox);
        }
    }

    private void press(Network.Action action, BlockPos door) {
        Network.CHANNEL.sendToServer(new Network.Press(state.console, action, door, code));
    }

    private void button(int x, int y, int w, String key, Network.Action action) {
        addButton(new Button(x, y, w, 20, text(key), b -> press(action, BlockPos.ZERO)));
    }

    @Override
    protected void init() {
        int x = left();
        int y = top();
        page = Math.min(page, pages() - 1);
        button(x + 4, y + 30, 96, state.lockdown ? "button.scpfacility.lockdown_off" : "button.scpfacility.lockdown_on", Network.Action.LOCKDOWN);
        button(x + 104, y + 30, 96, state.alarm ? "button.scpfacility.alarm_off" : "button.scpfacility.alarm_on", Network.Action.ALARM);
        button(x + 204, y + 30, 96, state.lights ? "button.scpfacility.lights_off" : "button.scpfacility.lights_on", Network.Action.LIGHTS);
        button(x + 4, y + 52, 146, "button.scpfacility.doors_open", Network.Action.OPEN_ALL);
        button(x + 154, y + 52, 146, "button.scpfacility.doors_close", Network.Action.CLOSE_ALL);

        codeBox = new TextFieldWidget(font, x + 80, y + 77, 90, 16, text("screen.scpfacility.code"));
        codeBox.setMaxLength(8);
        codeBox.setFilter(value -> value.matches("[0-9]*"));
        codeBox.setValue(code);
        codeBox.setResponder(value -> code = value);
        addButton(codeBox);
        Button save = addButton(new Button(x + 176, y + 75, 124, 20, text("button.scpfacility.set_code"),
                b -> press(Network.Action.SET_CODE, BlockPos.ZERO)));
        save.active = !state.lockdown;

        String[] tabs = {"screen.scpfacility.doors", "screen.scpfacility.cameras", "screen.scpfacility.stats", "screen.scpfacility.missions"};
        for (int i = 0; i < tabs.length; i++) {
            int which = i;
            ITextComponent label = i == DOORS ? text(tabs[i], state.doors.size()) : i == CAMERAS ? text(tabs[i], state.cameras.size()) : text(tabs[i]);
            addButton(new Button(x + 4 + i * 74, y + 99, 72, 20, label, b -> show(which))).active = tab != i;
        }
        if (tab == MISSIONS) {
            for (Missions.Type type : Missions.Type.values()) {
                Button go = addButton(new Button(x + 220, y + 122 + type.ordinal() * 18, 80, 17, text("button.scpfacility.send"),
                        b -> press(Network.Action.MISSION, new BlockPos(type.ordinal(), 0, 0))));
                go.active = state.missions[type.ordinal()] == 0 && !state.alarm && !state.lockdown;
            }
        }

        for (int row = 0; row < PER_PAGE && page * PER_PAGE + row < count(); row++) {
            int index = page * PER_PAGE + row;
            int rowY = y + 122 + row * 18;
            if (tab == CAMERAS) {
                PanelState.Camera camera = state.cameras.get(index);
                addButton(new Button(x + 220, rowY, 80, 17, text("button.scpfacility.view"),
                        b -> press(Network.Action.VIEW_CAMERA, camera.pos)));
            } else {
                PanelState.Door door = state.doors.get(index);
                Button toggle = addButton(new Button(x + 220, rowY, 80, 17,
                        text(door.open ? "button.scpfacility.close" : "button.scpfacility.open"),
                        b -> press(Network.Action.TOGGLE_DOOR, door.pos)));
                toggle.active = door.loaded;
            }
        }
        Button previous = addButton(new Button(x + 4, y + 213, 30, 20, ITextComponent.nullToEmpty("<"), b -> turn(-1)));
        Button next = addButton(new Button(x + 270, y + 213, 30, 20, ITextComponent.nullToEmpty(">"), b -> turn(1)));
        previous.visible = next.visible = tab < STATISTICS;
        previous.active = page > 0;
        next.active = page < pages() - 1;
    }

    private static String name(String custom, String key, int index) {
        return custom.isEmpty() ? text(key, index + 1).getString() : custom;
    }

    private void show(int which) {
        tab = which;
        page = 0;
        rebuild();
    }

    private void turn(int step) {
        page += step;
        rebuild();
    }

    @Override
    public void tick() {
        codeBox.tick();
        if (++ticks % 20 == 0) press(Network.Action.REFRESH, BlockPos.ZERO);
    }

    @Override
    public void render(MatrixStack stack, int mouseX, int mouseY, float partialTicks) {
        renderBackground(stack);
        int x = left();
        int y = top();
        fill(stack, x, y, x + WIDTH, y + HEIGHT, 0xF0161A20);
        fill(stack, x, y, x + WIDTH, y + 2, state.lockdown ? 0xFFE0352B : 0xFF3CDC8C);
        drawCenteredString(stack, font, title, width / 2, y + 7, 0xFFFFFF);
        drawCenteredString(stack, font, text(state.lockdown ? "screen.scpfacility.lockdown"
                        : state.alarm ? "screen.scpfacility.alarm" : "screen.scpfacility.normal"),
                width / 2, y + 19, state.lockdown || state.alarm ? 0xFF5548 : 0x3CDC8C);
        drawString(stack, font, text("screen.scpfacility.code"), x + 6, y + 81, 0x9AA4B2);
        for (int row = 0; row < PER_PAGE && page * PER_PAGE + row < count(); row++) {
            int index = page * PER_PAGE + row;
            int rowY = y + 122 + row * 18;
            BlockPos at;
            String label;
            int mark;
            if (tab == CAMERAS) {
                PanelState.Camera camera = state.cameras.get(index);
                at = camera.pos;
                label = name(camera.name, "screen.scpfacility.camera", index);
                mark = 0xFF3C8CE6;
            } else {
                PanelState.Door door = state.doors.get(index);
                at = door.pos;
                label = name(door.name, "screen.scpfacility.door", index);
                mark = !door.loaded ? 0xFF777777 : door.open ? 0xFF3CDC8C : 0xFFE0352B;
            }
            fill(stack, x + 4, rowY, x + 216, rowY + 17, 0xFF232933);
            fill(stack, x + 4, rowY, x + 7, rowY + 17, mark);
            drawString(stack, font, font.plainSubstrByWidth(label, 110), x + 12, rowY + 5, 0xFFFFFF);
            drawString(stack, font, at.getX() + " " + at.getY() + " " + at.getZ(), x + 126, rowY + 5, 0x6F7A89);
        }
        if (tab < STATISTICS) {
            drawCenteredString(stack, font, (page + 1) + " / " + pages(), width / 2, y + 219, 0x9AA4B2);
        } else if (tab == STATISTICS) {
            for (int i = 0; i < PanelState.STATS.length; i++) {
                int column = x + 4 + (i / 9) * 150;
                int rowY = y + 123 + (i % 9) * 10;
                fill(stack, column, rowY - 1, column + 146, rowY + 9, i % 2 == 0 ? 0xFF232933 : 0xFF1C212A);
                drawString(stack, font, text("stat.scpfacility." + PanelState.STATS[i]), column + 3, rowY, 0x9AA4B2);
                String value = Integer.toString(state.stats[i]);
                drawString(stack, font, value, column + 143 - font.width(value), rowY, 0xFFFFFF);
            }
            drawCenteredString(stack, font, text("screen.scpfacility.time", String.format("%02d:00", state.hour)), width / 2, y + 219, 0x9AA4B2);
        } else {
            for (Missions.Type type : Missions.Type.values()) {
                int rowY = y + 122 + type.ordinal() * 18;
                int status = state.missions[type.ordinal()];
                fill(stack, x + 4, rowY, x + 216, rowY + 17, 0xFF232933);
                fill(stack, x + 4, rowY, x + 7, rowY + 17, status == 0 ? 0xFF3CDC8C : 0xFFFFAB1F);
                drawString(stack, font, text("mission.scpfacility." + type.id()), x + 12, rowY + 5, 0xFFFFFF);
                ITextComponent info = status == 0 ? text("screen.scpfacility.mission_team", type.team.length, (int) (type.chance * 100))
                        : status < 0 ? text("screen.scpfacility.mission_gathering")
                        : text("screen.scpfacility.mission_away", String.format("%d:%02d", status / 60, status % 60));
                drawString(stack, font, info, x + 213 - font.width(info), rowY + 5, status == 0 ? 0x6F7A89 : 0xFFAB1F);
            }
            drawCenteredString(stack, font, text("screen.scpfacility.mission_help"), width / 2, y + 219, 0x6F7A89);
        }
        super.render(stack, mouseX, mouseY, partialTicks);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
