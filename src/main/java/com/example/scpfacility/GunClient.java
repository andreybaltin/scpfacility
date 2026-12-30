package com.example.scpfacility;

import com.mojang.blaze3d.matrix.MatrixStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.model.BipedModel;
import net.minecraft.client.renderer.entity.model.PlayerModel;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.vector.Vector3f;
import net.minecraft.util.text.ITextComponent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Gun animations and the ammunition counter. */
@Mod.EventBusSubscriber(modid = ScpFacility.ID, value = Dist.CLIENT)
public class GunClient {
    static final KeyBinding RELOAD = new KeyBinding("key.scpfacility.reload", 82, "key.categories.scpfacility");

    private static GunItem held(PlayerEntity player) {
        if (player == null) return null;
        ItemStack stack = player.getMainHandItem();
        return stack.getItem() instanceof GunItem ? (GunItem) stack.getItem() : null;
    }

    static void reloading(int ticks) {
        GunAnim.reloadStart = System.currentTimeMillis();
        GunAnim.reloadEnd = GunAnim.reloadStart + ticks * 50L;
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        while (RELOAD.consumeClick()) {
            if (held(Minecraft.getInstance().player) != null) Network.CHANNEL.sendToServer(new Network.Reload());
        }
    }

    @SubscribeEvent
    public static void onHand(RenderHandEvent event) {
        if (event.getHand() != Hand.MAIN_HAND || !(event.getItemStack().getItem() instanceof GunItem)) return;
        MatrixStack stack = event.getMatrixStack();
        long now = System.currentTimeMillis();
        if (now < GunAnim.reloadEnd) {
            // lower and tilt the gun, then bring it back with a jolt as the magazine goes in
            float done = (now - GunAnim.reloadStart) / (float) Math.max(1, GunAnim.reloadEnd - GunAnim.reloadStart);
            float dip = Math.min(1, Math.min(done, 1 - done) * 5);
            float jolt = done > 0.55F && done < 0.7F ? MathHelper.sin((done - 0.55F) / 0.15F * (float) Math.PI) : 0;
            stack.translate(-0.1 * dip, -0.22 * dip + 0.06 * jolt, 0.05 * dip);
            stack.mulPose(Vector3f.ZP.rotationDegrees(28 * dip));
            stack.mulPose(Vector3f.XP.rotationDegrees(-18 * dip + 10 * jolt));
        } else if (now - GunAnim.shot < 180) {
            float left = 1 - (now - GunAnim.shot) / 180F;
            float power = ((GunItem) event.getItemStack().getItem()).gun().kick;
            float strength = MathHelper.clamp(0.5F + power * 0.15F, 0.5F, 1.5F) * left * left;
            stack.translate(0, 0.03 * strength, 0.16 * strength);
            stack.mulPose(Vector3f.XP.rotationDegrees(9 * strength));
        }
    }

    /** Aiming: sneaking with a gun looks closer, the sniper rifle much closer. */
    @SubscribeEvent
    public static void onFov(EntityViewRenderEvent.FOVModifier event) {
        PlayerEntity player = Minecraft.getInstance().player;
        GunItem gun = held(player);
        if (gun == null || !player.isShiftKeyDown()) return;
        float zoom = gun.gun() == GunItem.Gun.SNIPER ? 4 : gun.gun() == GunItem.Gun.RIFLE ? 1.6F : 1.25F;
        event.setFOV(event.getFOV() / zoom);
    }

    /** Other people see a gun held in both hands. */
    @SubscribeEvent
    public static void onLiving(RenderLivingEvent.Pre<?, ?> event) {
        if (!(event.getEntity() instanceof PlayerEntity) || !(event.getRenderer().getModel() instanceof PlayerModel)) return;
        PlayerModel<?> model = (PlayerModel<?>) event.getRenderer().getModel();
        if (event.getEntity().getMainHandItem().getItem() instanceof GunItem) model.rightArmPose = BipedModel.ArmPose.CROSSBOW_HOLD;
    }

    @SubscribeEvent
    public static void onOverlay(RenderGameOverlayEvent.Post event) {
        if (event.getType() != RenderGameOverlayEvent.ElementType.ALL) return;
        Minecraft mc = Minecraft.getInstance();
        GunItem gun = held(mc.player);
        if (gun == null) return;
        ItemStack stack = mc.player.getMainHandItem();
        String text = System.currentTimeMillis() < GunAnim.reloadEnd ? "... / " + gun.gun().magazine
                : GunItem.loaded(stack) + " / " + gun.gun().magazine;
        int x = event.getWindow().getGuiScaledWidth() - 8;
        int y = event.getWindow().getGuiScaledHeight() - 26;
        mc.font.drawShadow(event.getMatrixStack(), text, x - mc.font.width(text), y, 0xFFFFFF);
        ITextComponent name = stack.getHoverName();
        mc.font.drawShadow(event.getMatrixStack(), name, x - mc.font.width(name), y + 12, 0x9AA4B2);
    }
}
