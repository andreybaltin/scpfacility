package com.example.scpfacility;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.AbstractGui;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** What the viewer sees while watching a camera: no hand or HUD, zoom on the wheel. */
@Mod.EventBusSubscriber(modid = ScpFacility.ID, value = Dist.CLIENT)
public class ClientEvents {
    private static boolean watching;
    private static float zoom = 1;

    private static String cameraName = "";

    public static void setWatching(boolean value, String name) {
        if (watching != value) zoom = 1;
        watching = value;
        cameraName = name;
        Minecraft mc = Minecraft.getInstance();
        if (value) mc.setScreen(null);
        if (mc.player != null) mc.player.abilities.setFlyingSpeed(value ? 0 : 0.05F);
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            watching = false;
        } else if (watching) {
            mc.player.abilities.setFlyingSpeed(0);
            mc.player.setDeltaMovement(0, 0, 0);
        }
    }

    @SubscribeEvent
    public static void onScroll(InputEvent.MouseScrollEvent event) {
        if (!watching) return;
        zoom = MathHelper.clamp(zoom + (float) event.getScrollDelta() * 0.5F, 1, 5);
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onKey(InputEvent.KeyInputEvent event) {
        if (!watching || event.getAction() != 1 || Minecraft.getInstance().screen != null) return;
        if (event.getKey() == 263) Network.CHANNEL.sendToServer(new Network.Step(-1));
        if (event.getKey() == 262) Network.CHANNEL.sendToServer(new Network.Step(1));
    }

    @SubscribeEvent
    public static void onHand(RenderHandEvent event) {
        if (watching) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onOverlay(RenderGameOverlayEvent.Pre event) {
        if (!watching || event.getType() != RenderGameOverlayEvent.ElementType.ALL) return;
        event.setCanceled(true);
        Minecraft mc = Minecraft.getInstance();
        int width = event.getWindow().getGuiScaledWidth();
        int height = event.getWindow().getGuiScaledHeight();
        for (int line = 0; line < height; line += 4) AbstractGui.fill(event.getMatrixStack(), 0, line, width, line + 1, 0x18000000);
        mc.font.drawShadow(event.getMatrixStack(), "REC  x" + zoom + "  " + cameraName, 8, 8, 0xFF5548);
        mc.font.drawShadow(event.getMatrixStack(), "+", width / 2 - 3, height / 2 - 4, 0x80FFFFFF);
        mc.font.drawShadow(event.getMatrixStack(), new TranslationTextComponent("screen.scpfacility.camera_help"), 8, height - 14, 0xC0C8D0);
    }

    @SubscribeEvent
    public static void onFov(EntityViewRenderEvent.FOVModifier event) {
        if (watching) event.setFOV(event.getFOV() / zoom);
    }
}
