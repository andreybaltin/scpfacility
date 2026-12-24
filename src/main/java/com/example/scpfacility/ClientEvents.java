package com.example.scpfacility;

import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Hides the hand and HUD and applies zoom while a camera is being watched. */
@Mod.EventBusSubscriber(modid = ScpFacility.ID, value = Dist.CLIENT)
public class ClientEvents {
    @SubscribeEvent
    public static void onHand(RenderHandEvent event) {
        if (Minecraft.getInstance().screen instanceof CameraScreen) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onOverlay(RenderGameOverlayEvent.Pre event) {
        if (Minecraft.getInstance().screen instanceof CameraScreen
                && event.getType() == RenderGameOverlayEvent.ElementType.ALL) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onFov(EntityViewRenderEvent.FOVModifier event) {
        if (Minecraft.getInstance().screen instanceof CameraScreen) {
            event.setFOV(event.getFOV() / ((CameraScreen) Minecraft.getInstance().screen).zoom());
        }
    }
}
