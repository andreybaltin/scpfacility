package com.example.scpfacility;

import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.PointOfView;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Keys of the driver, and a view from behind while driving (the cab would block the first person view). */
@OnlyIn(Dist.CLIENT)
@Mod.EventBusSubscriber(modid = ScpFacility.ID, value = Dist.CLIENT)
public class VehicleInput {
    private static PointOfView before;

    public static boolean up() {
        return Minecraft.getInstance().options.keyJump.isDown();
    }

    public static boolean down() {
        return Minecraft.getInstance().options.keySprint.isDown();
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || mc.player == null) return;
        boolean driving = mc.player.getVehicle() instanceof VehicleEntity;
        if (driving && before == null) {
            before = mc.options.getCameraType();
            mc.options.setCameraType(PointOfView.THIRD_PERSON_BACK);
        } else if (!driving && before != null) {
            mc.options.setCameraType(before);
            before = null;
        }
    }
}
