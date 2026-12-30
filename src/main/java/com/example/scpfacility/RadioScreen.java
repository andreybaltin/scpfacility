package com.example.scpfacility;

import com.mojang.blaze3d.matrix.MatrixStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.util.text.TranslationTextComponent;

/** Client-only: the buttons of the hand radio. */
public class RadioScreen extends Screen {
    private TextFieldWidget message;

    public RadioScreen() {
        super(new TranslationTextComponent("screen.scpfacility.radio"));
    }

    static void open() {
        Minecraft.getInstance().setScreen(new RadioScreen());
    }

    private void send(Radio.Call call, String text) {
        Network.CHANNEL.sendToServer(new Network.RadioCall(call, text));
    }

    @Override
    protected void init() {
        int x = width / 2 - 122;
        int y = height / 2 - 70;
        Radio.Call[] calls = {Radio.Call.GUARDS, Radio.Call.MTF, Radio.Call.MEDIC, Radio.Call.ENGINEER, Radio.Call.REPORT, Radio.Call.CANCEL};
        for (int i = 0; i < calls.length; i++) {
            Radio.Call call = calls[i];
            addButton(new Button(x + (i % 2) * 124, y + 24 + (i / 2) * 22, 120, 20,
                    new TranslationTextComponent("button.scpfacility.radio_" + call.name().toLowerCase(java.util.Locale.ROOT)),
                    b -> send(call, "")));
        }
        message = new TextFieldWidget(font, x + 2, y + 100, 180, 18, new TranslationTextComponent("screen.scpfacility.radio"));
        message.setMaxLength(100);
        addButton(message);
        addButton(new Button(x + 188, y + 99, 56, 20, new TranslationTextComponent("button.scpfacility.radio_message"), b -> say()));
    }

    private void say() {
        send(Radio.Call.MESSAGE, message.getValue());
        message.setValue("");
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if ((key == 257 || key == 335) && message.isFocused()) {
            say();
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public void tick() {
        message.tick();
    }

    @Override
    public void render(MatrixStack stack, int mouseX, int mouseY, float partialTicks) {
        renderBackground(stack);
        int x = width / 2 - 128;
        int y = height / 2 - 70;
        fill(stack, x, y, x + 256, y + 126, 0xF0161A20);
        fill(stack, x, y, x + 256, y + 2, 0xFF3CDC8C);
        drawCenteredString(stack, font, title, width / 2, y + 9, 0x3CDC8C);
        super.render(stack, mouseX, mouseY, partialTicks);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
