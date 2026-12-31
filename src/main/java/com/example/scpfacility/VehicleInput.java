package com.example.scpfacility;

import com.mojang.blaze3d.matrix.MatrixStack;
import java.lang.reflect.Method;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.AbstractGui;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;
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

    private static VehicleEntity aircraft() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !(mc.player.getVehicle() instanceof VehicleEntity)) return null;
        VehicleEntity vehicle = (VehicleEntity) mc.player.getVehicle();
        return vehicle.model().type != 0 && vehicle.getControllingPassenger() == mc.player ? vehicle : null;
    }

    /** The left mouse button fires the jet's rockets. */
    @SubscribeEvent
    public static void onClick(InputEvent.ClickInputEvent event) {
        VehicleEntity vehicle = aircraft();
        if (!event.isAttack() || vehicle == null || vehicle.model() != VehicleEntity.Model.FIGHTER_JET) return;
        Network.CHANNEL.sendToServer(new Network.VehicleAction(0));
        event.setSwingHand(false);
        event.setCanceled(true);
    }

    /** The crosshair the aircraft follows; the game hides its own in the view from behind. */
    @SubscribeEvent
    public static void onOverlay(RenderGameOverlayEvent.Post event) {
        VehicleEntity vehicle = aircraft();
        if (event.getType() != RenderGameOverlayEvent.ElementType.ALL || vehicle == null) return;
        Minecraft mc = Minecraft.getInstance();
        MatrixStack stack = event.getMatrixStack();
        int x = event.getWindow().getGuiScaledWidth() / 2;
        int y = event.getWindow().getGuiScaledHeight() / 2;
        AbstractGui.fill(stack, x - 6, y, x - 2, y + 1, 0xFF49D6FF);
        AbstractGui.fill(stack, x + 3, y, x + 7, y + 1, 0xFF49D6FF);
        AbstractGui.fill(stack, x, y - 6, x + 1, y - 2, 0xFF49D6FF);
        AbstractGui.fill(stack, x, y + 3, x + 1, y + 7, 0xFF49D6FF);
        if (vehicle.model() == VehicleEntity.Model.FIGHTER_JET) {
            mc.font.drawShadow(stack, new TranslationTextComponent("screen.scpfacility.rockets", vehicle.rockets()), x + 12, y + 8, 0xFFD23F);
        }
    }

    /** Aircraft are big: the camera stands further back, but not inside a wall. */
    @SubscribeEvent
    public static void onCamera(EntityViewRenderEvent.CameraSetup event) {
        VehicleEntity vehicle = aircraft();
        if (vehicle == null || Minecraft.getInstance().options.getCameraType().isFirstPerson()) return;
        double extra = vehicle.model() == VehicleEntity.Model.TRANSPORT_PLANE ? 14 : 7;
        try {
            // movePosition and calcCameraDistance of the game's camera are not public
            if (move == null) {
                move = ObfuscationReflectionHelper.findMethod(ActiveRenderInfo.class, "func_216782_a", double.class, double.class, double.class);
                distance = ObfuscationReflectionHelper.findMethod(ActiveRenderInfo.class, "func_216779_a", double.class);
            }
            move.invoke(event.getInfo(), -(double) distance.invoke(event.getInfo(), extra), 0.0, 0.0);
        } catch (ReflectiveOperationException | RuntimeException e) {
            // the normal camera distance stays
        }
    }

    private static Method move, distance;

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
