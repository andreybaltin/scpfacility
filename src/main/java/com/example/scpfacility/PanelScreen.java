package com.example.scpfacility;

import com.mojang.blaze3d.matrix.MatrixStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.util.text.TranslationTextComponent;

/** Client-only control panel. Buttons send /facility commands, so the server checks permissions. */
public class PanelScreen extends Screen {
    private static final String[][] ROWS = {
            {"lockdown on", "lockdown off"},
            {"alarm on", "alarm off"},
            {"lights on", "lights off"},
            {"doors open", "doors close"}
    };

    public PanelScreen() {
        super(new TranslationTextComponent("screen.scpfacility.panel"));
    }

    public static void open() {
        Minecraft.getInstance().setScreen(new PanelScreen());
    }

    @Override
    protected void init() {
        int y = height / 2 - 60;
        for (String[] row : ROWS) {
            addCommand(width / 2 - 154, y, row[0]);
            addCommand(width / 2 + 4, y, row[1]);
            y += 24;
        }
        addCommand(width / 2 - 75, y + 8, "status");
    }

    private void addCommand(int x, int y, String command) {
        String key = "button.scpfacility." + command.replace(' ', '_');
        addButton(new Button(x, y, 150, 20, new TranslationTextComponent(key),
                b -> minecraft.player.chat("/facility " + command)));
    }

    @Override
    public void render(MatrixStack stack, int mouseX, int mouseY, float partialTicks) {
        renderBackground(stack);
        drawCenteredString(stack, font, title, width / 2, height / 2 - 84, 0xFFFFFF);
        super.render(stack, mouseX, mouseY, partialTicks);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
