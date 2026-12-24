package com.example.scpfacility;

import com.mojang.blaze3d.matrix.MatrixStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TranslationTextComponent;

/** Number pad shown when a door is clicked during a lockdown. */
public class KeypadScreen extends Screen {
    private final BlockPos door;
    private String code = "";

    public KeypadScreen(BlockPos door) {
        super(new TranslationTextComponent("screen.scpfacility.keypad"));
        this.door = door;
    }

    public static void open(BlockPos door) {
        Minecraft.getInstance().setScreen(new KeypadScreen(door));
    }

    @Override
    protected void init() {
        String[] keys = {"1", "2", "3", "4", "5", "6", "7", "8", "9", "C", "0", "OK"};
        for (int i = 0; i < keys.length; i++) {
            String key = keys[i];
            addButton(new Button(width / 2 - 50 + i % 3 * 34, height / 2 - 44 + i / 3 * 24, 32, 22,
                    ITextComponent.nullToEmpty(key), b -> press(key)));
        }
    }

    private void press(String key) {
        if (key.equals("C")) {
            code = "";
        } else if (key.equals("OK")) {
            Network.CHANNEL.sendToServer(new Network.Press(door, Network.Action.ENTER_CODE, door, code));
            onClose();
        } else if (code.length() < 8) {
            code += key;
        }
    }

    @Override
    public boolean charTyped(char typed, int modifiers) {
        if (typed >= '0' && typed <= '9') press(String.valueOf(typed));
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (key == 257 || key == 335) {
            press("OK");
            return true;
        }
        if (key == 259) {
            if (!code.isEmpty()) code = code.substring(0, code.length() - 1);
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public void render(MatrixStack stack, int mouseX, int mouseY, float partialTicks) {
        renderBackground(stack);
        fill(stack, width / 2 - 62, height / 2 - 92, width / 2 + 62, height / 2 + 58, 0xF0161A20);
        fill(stack, width / 2 - 62, height / 2 - 92, width / 2 + 62, height / 2 - 90, 0xFFE0352B);
        drawCenteredString(stack, font, title, width / 2, height / 2 - 82, 0xFF5548);
        fill(stack, width / 2 - 50, height / 2 - 68, width / 2 + 50, height / 2 - 52, 0xFF05100C);
        drawCenteredString(stack, font, new String(new char[code.length()]).replace('\0', '*'), width / 2, height / 2 - 63, 0x3CDC8C);
        super.render(stack, mouseX, mouseY, partialTicks);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
