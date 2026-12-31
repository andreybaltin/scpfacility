package com.example.scpfacility;

import com.mojang.blaze3d.matrix.MatrixStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.util.IReorderingProcessor;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TranslationTextComponent;
import java.util.ArrayList;
import java.util.List;

/** Client-only: the facility system in the colours of the website, with its four themes. */
public class SiteScreen extends Screen {
    /** background, panel, text, muted, accent */
    private static final int[][] THEMES = {
            {0xF805090F, 0xFF0A121C, 0xD6E7F2, 0x7890A4, 0x49D6FF},
            {0xF8E8EEF4, 0xFFF6F9FC, 0x12202E, 0x566A7D, 0x0877B8},
            {0xF8010701, 0xFF031103, 0xA9FFB4, 0x4FA35C, 0x38FF66},
            {0xF80D0203, 0xFF170507, 0xFFD9DC, 0xB06A70, 0xFF4D5E}};
    private static int theme;
    private static final int SIDE = 96, TOP = 30;

    private SitePage page;
    private TextFieldWidget input;
    private int scroll, contentHeight, ticks;
    /** Clickable areas of the last frame. */
    private final List<int[]> areas = new ArrayList<>();
    private final List<String> actions = new ArrayList<>();

    private SiteScreen(SitePage page) {
        super(new TranslationTextComponent("site.scpfacility.title"));
        this.page = page;
    }

    static void receive(SitePage page, boolean open) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof SiteScreen) {
            SiteScreen screen = (SiteScreen) mc.screen;
            if (!screen.page.section.equals(page.section)) screen.scroll = 0;
            screen.page = page;
        } else if (open) {
            mc.setScreen(new SiteScreen(page));
        }
    }

    private int w() { return Math.min(width - 8, 440); }
    private int h() { return height - 8; }
    private int left() { return (width - w()) / 2; }
    private int top() { return 4; }

    private void request(String section, String command) {
        Network.CHANNEL.sendToServer(new Network.SiteRequest(page.at.pos, section, command));
    }

    private void click(String action) {
        if (action.startsWith("open ")) request(action.substring(5), "");
        else if (action.equals("theme")) theme = (theme + 1) % THEMES.length;
        else request(page.section, action);
    }

    @Override
    protected void init() {
        input = new TextFieldWidget(font, left() + SIDE + 8, top() + h() - 20, w() - SIDE - 14, 16,
                new TranslationTextComponent("site.scpfacility.terminal_input"));
        input.setMaxLength(100);
        addWidget(input);
    }

    @Override
    public void tick() {
        input.tick();
        if (++ticks % 20 == 0) request(page.section, "");
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if ((key == 257 || key == 335) && page.section.equals("terminal") && !input.getValue().isEmpty()) {
            request(page.section, input.getValue());
            input.setValue("");
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double delta) {
        scroll = Math.max(0, Math.min(Math.max(0, contentHeight - (h() - TOP - 26)), scroll - (int) (delta * 18)));
        return true;
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        for (int i = 0; i < areas.size(); i++) {
            int[] a = areas.get(i);
            if (x >= a[0] && x < a[2] && y >= a[1] && y < a[3]) {
                click(actions.get(i));
                return true;
            }
        }
        return super.mouseClicked(x, y, button);
    }

    private void area(int x1, int y1, int x2, int y2, String action) {
        areas.add(new int[]{x1, y1, x2, y2});
        actions.add(action);
    }

    @Override
    public void render(MatrixStack stack, int mouseX, int mouseY, float partial) {
        renderBackground(stack);
        areas.clear();
        actions.clear();
        int[] c = THEMES[theme];
        int x = left(), y = top(), w = w(), h = h();
        fill(stack, x, y, x + w, y + h, c[0]);
        fill(stack, x, y, x + w, y + 2, 0xFF000000 | c[4]);
        font.draw(stack, "SCP \u00b7 SITE-19K", x + 6, y + 6, c[4]);
        font.draw(stack, new TranslationTextComponent("site.scpfacility.title"), x + 6, y + 17, c[3]);
        ITextComponent alert = new TranslationTextComponent("site.scpfacility.alert." + Alert.values()[page.alert].id());
        int color = page.alert == 0 ? 0x3EE89A : page.alert == 1 ? 0xFFD23F : 0xFF3B52;
        font.draw(stack, alert, x + w - 6 - font.width(alert), y + 6, color);
        ITextComponent level = new TranslationTextComponent("site.scpfacility.level", page.level);
        font.draw(stack, level, x + w - 6 - font.width(level), y + 17, c[3]);

        // the menu on the left
        int row = Math.max(9, Math.min(14, (h - TOP - 18) / Math.max(1, page.menu.size())));
        int my = y + TOP;
        for (String id : page.menu) {
            boolean here = page.section.equals(id) || page.section.startsWith(id + ":");
            boolean over = mouseX >= x && mouseX < x + SIDE && mouseY >= my && mouseY < my + row;
            if (here || over) fill(stack, x + 2, my, x + SIDE, my + row, here ? 0x40000000 | c[4] : 0x20000000 | c[4]);
            font.draw(stack, new TranslationTextComponent("site.scpfacility.menu." + id), x + 6, my + (row - 8) / 2, here ? c[4] : c[2]);
            area(x + 2, my, x + SIDE, my + row, "open " + id);
            my += row;
        }
        fill(stack, x + 2, y + h - 14, x + SIDE, y + h - 2, 0x30000000 | c[4]);
        font.draw(stack, new TranslationTextComponent("site.scpfacility.theme"), x + 6, y + h - 12, c[3]);
        area(x + 2, y + h - 14, x + SIDE, y + h - 2, "theme");

        // the content, scrolled
        int cx = x + SIDE + 6, cw = w - SIDE - 12, bottom = y + h - (page.section.equals("terminal") ? 24 : 4);
        int cy = y + TOP - scroll, start = cy;
        for (SitePage.Row line : page.rows) {
            int buttons = 0;
            for (SitePage.Button b : line.buttons) buttons += font.width(b.label) + 12;
            int textWidth = Math.max(60, cw - buttons - font.width(line.value) - 14);
            List<IReorderingProcessor> text = font.split(line.text, textWidth);
            int tall = Math.max(16, text.size() * 10 + 6) + (line.meter >= 0 ? 4 : 0) + (line.chart.length > 0 ? 36 : 0);
            if (cy >= y + TOP - 1 && cy + tall <= bottom + 1) {
                fill(stack, cx, cy, cx + cw, cy + tall - 2, c[1]);
                int ty = cy + 3;
                for (IReorderingProcessor part : text) {
                    font.draw(stack, part, cx + 4, ty, theme == 1 && line.color == 0xD6E7F2 ? c[2] : line.color);
                    ty += 10;
                }
                int bx = cx + cw - 3;
                for (int i = line.buttons.size() - 1; i >= 0; i--) {
                    SitePage.Button b = line.buttons.get(i);
                    int bw = font.width(b.label) + 8;
                    bx -= bw;
                    boolean over = mouseX >= bx && mouseX < bx + bw && mouseY >= cy + 1 && mouseY < cy + 13;
                    fill(stack, bx, cy + 1, bx + bw, cy + 13, (over ? 0x70000000 : 0x38000000) | c[4]);
                    font.draw(stack, b.label, bx + 4, cy + 3, c[2]);
                    area(bx, cy + 1, bx + bw, cy + 13, b.command);
                    bx -= 3;
                }
                font.draw(stack, line.value, bx - 2 - font.width(line.value), cy + 3, c[2]);
                if (line.meter >= 0) {
                    fill(stack, cx + 4, cy + tall - 7, cx + cw - 4, cy + tall - 4, 0x30000000 | c[3]);
                    fill(stack, cx + 4, cy + tall - 7, cx + 4 + (cw - 8) * line.meter / 100, cy + tall - 4, 0xFF000000 | line.color);
                }
                if (line.chart.length > 0) {
                    int max = 1;
                    for (int v : line.chart) max = Math.max(max, v);
                    int step = (cw - 8) / line.chart.length;
                    for (int i = 0; i < line.chart.length; i++) {
                        int bar = line.chart[i] * 32 / max;
                        fill(stack, cx + 4 + i * step, cy + tall - 5 - bar, cx + 2 + (i + 1) * step, cy + tall - 4, 0xFF000000 | c[4]);
                    }
                    font.draw(stack, Integer.toString(max), cx + cw - 4 - font.width(Integer.toString(max)), cy + 16, c[3]);
                }
            }
            cy += tall;
        }
        if (!page.rooms.isEmpty()) cy += map(stack, c, cx, cy, cw, bottom - cy, mouseX, mouseY);
        contentHeight = cy - start;
        if (page.section.equals("terminal")) input.render(stack, mouseX, mouseY, partial);
        super.render(stack, mouseX, mouseY, partial);
    }

    /** The floor plan seen from above, north up; returns its height. */
    private int map(MatrixStack stack, int[] c, int x, int y, int w, int h, int mouseX, int mouseY) {
        int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (int[] r : page.rooms) {
            minX = Math.min(minX, r[0]);
            minZ = Math.min(minZ, r[1]);
            maxX = Math.max(maxX, r[2]);
            maxZ = Math.max(maxZ, r[3]);
        }
        if (h < 40) return 0;
        float scale = Math.min((w - 4F) / (maxX - minX + 1), (h - 4F) / (maxZ - minZ + 1));
        fill(stack, x, y, x + w, y + h, c[1]);
        String hover = null;
        for (int i = 0; i < page.rooms.size(); i++) {
            int[] r = page.rooms.get(i);
            int x1 = x + 2 + (int) ((r[0] - minX) * scale), z1 = y + 2 + (int) ((r[1] - minZ) * scale);
            int x2 = x + 2 + (int) ((r[2] - minX) * scale), z2 = y + 2 + (int) ((r[3] - minZ) * scale);
            boolean over = mouseX >= x1 && mouseX < x2 && mouseY >= z1 && mouseY < z2;
            fill(stack, x1, z1, x2, z2, 0x60000000 | c[4]);
            fill(stack, x1 + 1, z1 + 1, x2 - 1, z2 - 1, over ? 0xFF000000 | c[3] : c[1]);
            if (over) hover = page.names.get(i);
        }
        for (int[] d : page.dots) {
            int px = x + 2 + (int) ((d[0] - minX) * scale), pz = y + 2 + (int) ((d[1] - minZ) * scale);
            if (px > x && px < x + w - 2 && pz > y && pz < y + h - 2) fill(stack, px - 1, pz - 1, px + 2, pz + 2, 0xFF000000 | d[2]);
        }
        if (hover != null) renderTooltip(stack, ITextComponent.nullToEmpty(hover), mouseX, mouseY);
        return h;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
