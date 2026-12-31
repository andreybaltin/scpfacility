package com.example.scpfacility;

import com.mojang.blaze3d.matrix.MatrixStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.model.BipedModel;
import net.minecraft.client.renderer.entity.model.PlayerModel;
import net.minecraft.client.renderer.model.ItemCameraTransforms;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.item.Item;
import net.minecraft.util.HandSide;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.registries.ForgeRegistries;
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
        GunItem.Gun gun = ((GunItem) event.getItemStack().getItem()).gun();
        MatrixStack stack = event.getMatrixStack();
        long now = System.currentTimeMillis();
        if (now < GunAnim.reloadEnd) {
            float t = (now - GunAnim.reloadStart) / (float) Math.max(1, GunAnim.reloadEnd - GunAnim.reloadStart);
            switch (gun) {
                case PISTOL: pistol(event, t); break;
                case SHOTGUN: shotgun(event, t); break;
                case SNIPER: sniper(event, t); break;
                case TASER: taser(event, t); break;
                default: longGun(event, t); break;
            }
            return;
        }
        long since = now - GunAnim.shot;
        if (since < 180) {
            float left = 1 - since / 180F;
            float strength = MathHelper.clamp(0.5F + gun.kick * 0.15F, 0.5F, 1.5F) * left * left;
            stack.translate(0, 0.03 * strength, 0.16 * strength);
            stack.mulPose(Vector3f.XP.rotationDegrees(9 * strength));
        } else if ((gun == GunItem.Gun.SHOTGUN || gun == GunItem.Gun.SNIPER) && since < 750) {
            // working the pump or the bolt before the next shot
            float t = (since - 180) / 570F;
            float cycle = MathHelper.sin(t * (float) Math.PI);
            float pull = bell(t, 0.2F, 0.8F);
            stack.translate(-0.03 * cycle, -0.04 * cycle, 0.09 * pull);
            stack.mulPose(Vector3f.ZP.rotationDegrees((gun == GunItem.Gun.SNIPER ? 22 : 9) * cycle));
            if (gun == GunItem.Gun.SHOTGUN) part(event, "part_hand", -0.1, -0.16, -0.22 + 0.2 * pull, 0.32F, 0);
            else part(event, "part_hand", 0.14, -0.06, 0.02 + 0.16 * pull, 0.3F, -20);
        }
    }

    /** 0 to 1 smoothly while t runs from a to b. */
    private static float ramp(float t, float a, float b) {
        float x = MathHelper.clamp((t - a) / (b - a), 0, 1);
        return x * x * (3 - 2 * x);
    }

    /** Up and down again between a and b. */
    private static float bell(float t, float a, float b) {
        return t <= a || t >= b ? 0 : MathHelper.sin((t - a) / (b - a) * (float) Math.PI);
    }

    /** Draws a hand, magazine or shell next to the gun, measured from where the gun is held. */
    private static void part(RenderHandEvent event, String id, double x, double y, double z, float scale, float roll) {
        Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(ScpFacility.ID, id));
        MatrixStack stack = event.getMatrixStack();
        Minecraft mc = Minecraft.getInstance();
        float side = mc.player.getMainArm() == HandSide.RIGHT ? 1 : -1;
        stack.pushPose();
        stack.translate(side * (0.56 + x), -0.52 + y, -0.72 + z);
        stack.mulPose(Vector3f.ZP.rotationDegrees(side * roll));
        stack.scale(scale, scale, scale);
        mc.getItemRenderer().renderStatic(new ItemStack(item), ItemCameraTransforms.TransformType.NONE, event.getLight(),
                OverlayTexture.NO_OVERLAY, stack, event.getBuffers());
        stack.popPose();
    }

    /** Tilts the gun towards the player; the parts are drawn first so they do not tilt with it. */
    private static void pose(MatrixStack stack, float amount, double x, double y, float roll, float pitch) {
        stack.translate(x * amount, y * amount, 0);
        stack.mulPose(Vector3f.ZP.rotationDegrees(roll * amount));
        stack.mulPose(Vector3f.XP.rotationDegrees(pitch * amount));
    }

    /** The magazine leaves downwards, the hand brings a new one, slaps it home. */
    private static void magazine(RenderHandEvent event, float t, double x, double y, double z, float scale) {
        if (t > 0.12F && t < 0.34F) {
            float fall = ramp(t, 0.12F, 0.34F);
            part(event, "part_magazine", x - 0.05 * fall, y - 0.7 * fall * fall, z, scale, 40 * fall);
        }
        if (t > 0.34F && t < 0.66F) {
            float in = ramp(t, 0.36F, 0.62F);
            double px = x - 0.35 * (1 - in), py = y - 0.6 * (1 - in);
            part(event, "part_magazine", px, py, z, scale, -30 * (1 - in));
            part(event, "part_hand", px - 0.03, py - 0.14, z + 0.06, 0.3F, -35 * (1 - in));
        }
    }

    private static void pistol(RenderHandEvent event, float t) {
        float up = ramp(t, 0, 0.12F) * (1 - ramp(t, 0.86F, 1));
        magazine(event, t, -0.2, -0.02, 0.06, 0.28F);
        float slap = bell(t, 0.6F, 0.68F), slide = bell(t, 0.72F, 0.86F);
        if (t > 0.68F && t < 0.9F) part(event, "part_hand", -0.2, 0.08, 0.02 + 0.14 * slide, 0.26F, -10);
        pose(event.getMatrixStack(), up, -0.18, 0.06, 24, 14);
        event.getMatrixStack().translate(0, 0.05 * slap, 0.08 * slide);
    }

    private static void longGun(RenderHandEvent event, float t) {
        float up = ramp(t, 0, 0.12F) * (1 - ramp(t, 0.86F, 1));
        magazine(event, t, -0.14, -0.1, -0.02, 0.36F);
        float charge = bell(t, 0.7F, 0.86F);
        if (t > 0.66F && t < 0.9F) part(event, "part_hand", -0.08, 0.06, -0.05 + 0.2 * charge, 0.28F, -15);
        pose(event.getMatrixStack(), up, -0.14, 0.02, 32, 8);
        event.getMatrixStack().translate(0, 0.05 * bell(t, 0.6F, 0.68F), 0.05 * charge);
    }

    /** Shells go in one by one, then the pump. */
    private static void shotgun(RenderHandEvent event, float t) {
        float up = ramp(t, 0, 0.1F) * (1 - ramp(t, 0.9F, 1));
        MatrixStack stack = event.getMatrixStack();
        float push = 0;
        if (t > 0.1F && t < 0.74F) {
            float one = (t - 0.1F) / 0.64F * 4;
            float s = one - (int) one;
            float in = ramp(s, 0, 0.75F);
            push = bell(s, 0.6F, 1);
            double x = -0.16 - 0.3 * (1 - in), y = -0.08 - 0.45 * (1 - in);
            if (s < 0.8F) part(event, "part_shell", x, y, -0.02, 0.4F, -40 * (1 - in));
            part(event, "part_hand", x - 0.02, y - 0.13, 0.08, 0.28F, -30);
        }
        float pump = bell(t, 0.76F, 0.9F);
        if (t >= 0.74F && t < 0.92F) part(event, "part_hand", -0.1, -0.16, -0.22 + 0.2 * pump, 0.32F, 0);
        pose(stack, up, -0.12, 0.05, -26, 10);
        stack.translate(0, 0.03 * push, 0.1 * pump);
    }

    /** Bolt back, new magazine, bolt forward. */
    private static void sniper(RenderHandEvent event, float t) {
        float up = ramp(t, 0, 0.1F) * (1 - ramp(t, 0.9F, 1));
        float open = ramp(t, 0.08F, 0.18F) * (1 - ramp(t, 0.78F, 0.9F));
        if (t > 0.06F && t < 0.24F || t > 0.7F && t < 0.92F) part(event, "part_hand", 0.14, -0.04, 0.02 + 0.18 * open, 0.3F, -20);
        magazine(event, (t - 0.18F) / 0.6F, -0.14, -0.12, 0, 0.3F);
        pose(event.getMatrixStack(), up, -0.14, 0.03, 20, 7);
        event.getMatrixStack().translate(0, 0, 0.08 * open);
    }

    /** The taser just recharges in the raised hand. */
    private static void taser(RenderHandEvent event, float t) {
        float up = ramp(t, 0, 0.2F) * (1 - ramp(t, 0.8F, 1));
        float buzz = t > 0.3F && t < 0.7F ? MathHelper.sin(t * 220) * 0.006F : 0;
        pose(event.getMatrixStack(), up, -0.2, 0.1, 40, 20);
        event.getMatrixStack().translate(buzz, 0, 0);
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
