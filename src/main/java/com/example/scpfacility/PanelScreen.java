package com.example.scpfacility;

import com.mojang.blaze3d.matrix.MatrixStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TranslationTextComponent;

/** Client-only control panel with a paged door list. */
public class PanelScreen extends Screen {
    private static final int WIDTH = 304;
    private static final int HEIGHT = 222;
    private static final int PER_PAGE = 5;

    private PanelState state;
    private int page;
    private int ticks;

    public PanelScreen(PanelState state) {
        super(new TranslationTextComponent("screen.scpfacility.panel"));
        this.state = state;
    }

    public static void receive(PanelState state) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen instanceof PanelScreen) {
            PanelScreen screen = (PanelScreen) minecraft.screen;
            screen.state = state;
            screen.init(minecraft, screen.width, screen.height);
        } else if (state.openScreen) {
            minecraft.setScreen(new PanelScreen(state));
        }
    }

    private static ITextComponent text(String key, Object... args) {
        return new TranslationTextComponent(key, args);
    }

    private int left() { return (width - WIDTH) / 2; }
    private int top() { return (height - HEIGHT) / 2; }
    private int pages() { return Math.max(1, (state.doors.size() + PER_PAGE - 1) / PER_PAGE); }

    private void press(Network.Action action, BlockPos door) {
        Network.CHANNEL.sendToServer(new Network.Press(state.console, action, door));
    }

    private Button button(int x, int y, int w, ITextComponent label, Network.Action action) {
        return addButton(new Button(x, y, w, 20, label, b -> press(action, BlockPos.ZERO)));
    }

    @Override
    protected void init() {
        int x = left();
        int y = top();
        page = Math.min(page, pages() - 1);
        button(x + 4, y + 34, 96, text(state.lockdown ? "button.scpfacility.lockdown_off" : "button.scpfacility.lockdown_on"), Network.Action.LOCKDOWN);
        button(x + 104, y + 34, 96, text(state.alarm ? "button.scpfacility.alarm_off" : "button.scpfacility.alarm_on"), Network.Action.ALARM);
        button(x + 204, y + 34, 96, text(state.lights ? "button.scpfacility.lights_off" : "button.scpfacility.lights_on"), Network.Action.LIGHTS);
        button(x + 4, y + 58, 146, text("button.scpfacility.doors_open"), Network.Action.OPEN_ALL);
        button(x + 154, y + 58, 146, text("button.scpfacility.doors_close"), Network.Action.CLOSE_ALL);

        for (int row = 0; row < PER_PAGE && page * PER_PAGE + row < state.doors.size(); row++) {
            PanelState.Door door = state.doors.get(page * PER_PAGE + row);
            Button toggle = addButton(new Button(x + 220, y + 94 + row * 20, 80, 18,
                    text(door.open ? "button.scpfacility.close" : "button.scpfacility.open"),
                    b -> press(Network.Action.TOGGLE_DOOR, door.pos)));
            toggle.active = door.loaded;
        }
        Button previous = addButton(new Button(x + 4, y + 198, 30, 20, ITextComponent.nullToEmpty("<"), b -> turn(-1)));
        Button next = addButton(new Button(x + 270, y + 198, 30, 20, ITextComponent.nullToEmpty(">"), b -> turn(1)));
        previous.active = page > 0;
        next.active = page < pages() - 1;
    }

    private void turn(int step) {
        page += step;
        init(minecraft, width, height);
    }

    @Override
    public void tick() {
        if (++ticks % 20 == 0) press(Network.Action.REFRESH, BlockPos.ZERO);
    }

    @Override
    public void render(MatrixStack stack, int mouseX, int mouseY, float partialTicks) {
        renderBackground(stack);
        int x = left();
        int y = top();
        fill(stack, x, y, x + WIDTH, y + HEIGHT, 0xF0161A20);
        fill(stack, x, y, x + WIDTH, y + 2, state.lockdown ? 0xFFE0352B : 0xFF3CDC8C);
        drawCenteredString(stack, font, title, width / 2, y + 8, 0xFFFFFF);
        drawCenteredString(stack, font, text(state.lockdown ? "screen.scpfacility.lockdown"
                        : state.alarm ? "screen.scpfacility.alarm" : "screen.scpfacility.normal"),
                width / 2, y + 21, state.lockdown || state.alarm ? 0xFF5548 : 0x3CDC8C);
        drawString(stack, font, text("screen.scpfacility.doors", state.doors.size()), x + 6, y + 83, 0x9AA4B2);
        if (state.doors.isEmpty()) {
            drawCenteredString(stack, font, text("screen.scpfacility.no_doors"), width / 2, y + 130, 0x9AA4B2);
        }
        for (int row = 0; row < PER_PAGE && page * PER_PAGE + row < state.doors.size(); row++) {
            int index = page * PER_PAGE + row;
            PanelState.Door door = state.doors.get(index);
            int rowY = y + 94 + row * 20;
            fill(stack, x + 4, rowY, x + 216, rowY + 18, 0xFF232933);
            fill(stack, x + 4, rowY, x + 7, rowY + 18, !door.loaded ? 0xFF777777 : door.open ? 0xFF3CDC8C : 0xFFE0352B);
            String name = door.name.isEmpty() ? text("screen.scpfacility.door", index + 1).getString() : door.name;
            drawString(stack, font, font.plainSubstrByWidth(name, 110), x + 12, rowY + 5, 0xFFFFFF);
            drawString(stack, font, door.pos.getX() + " " + door.pos.getY() + " " + door.pos.getZ(),
                    x + 126, rowY + 5, 0x6F7A89);
        }
        drawCenteredString(stack, font, (page + 1) + " / " + pages(), width / 2, y + 204, 0x9AA4B2);
        super.render(stack, mouseX, mouseY, partialTicks);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
