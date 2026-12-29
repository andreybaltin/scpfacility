package com.example.scpfacility;

import com.mojang.blaze3d.matrix.MatrixStack;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.client.renderer.entity.BipedRenderer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererManager;
import net.minecraft.client.renderer.entity.layers.BipedArmorLayer;
import net.minecraft.client.renderer.entity.model.BipedModel;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.vector.Vector3f;

/** Entity renderers: box models for anomalies, a clothed biped for the staff. */
public class Renderers {
    public static class Anomaly extends EntityRenderer<AnomalyEntity> {
        public Anomaly(EntityRendererManager manager) {
            super(manager);
        }

        @Override
        public void render(AnomalyEntity entity, float yaw, float partial, MatrixStack stack, IRenderTypeBuffer buffers, int light) {
            float body = MathHelper.rotLerp(partial, entity.yBodyRotO, entity.yBodyRot);
            float head = MathHelper.rotLerp(partial, entity.yHeadRotO, entity.yHeadRot);
            float walk = entity.animationPosition - entity.animationSpeed * (1 - partial);
            float amount = MathHelper.lerp(partial, entity.animationSpeedOld, entity.animationSpeed);
            stack.pushPose();
            stack.mulPose(Vector3f.YP.rotationDegrees(180 - body));
            if (entity.kind() == AnomalyEntity.Kind.LANTERN_WISP || entity.kind() == AnomalyEntity.Kind.FROST_SHADE) {
                stack.translate(0, 0.15 + MathHelper.sin((entity.tickCount + partial) * 0.1F) * 0.12, 0);
            }
            int overlay = entity.hurtTime > 0 ? OverlayTexture.pack(OverlayTexture.u(0), OverlayTexture.v(true)) : OverlayTexture.NO_OVERLAY;
            Boxes.draw(entity.kind().id(), stack, buffers, light, overlay,
                    MathHelper.cos(walk * 0.6662F) * Math.min(amount, 1) * 45,
                    MathHelper.clamp(body - head, -45, 45),
                    -MathHelper.lerp(partial, entity.xRotO, entity.xRot));
            stack.popPose();
            super.render(entity, yaw, partial, stack, buffers, light);
        }

        @Override
        public ResourceLocation getTextureLocation(AnomalyEntity entity) {
            return Boxes.TINT;
        }
    }

    public static class Staff extends BipedRenderer<NpcEntity, BipedModel<NpcEntity>> {
        public Staff(EntityRendererManager manager) {
            super(manager, new BipedModel<NpcEntity>(0.0F) {
                @Override
                public void setupAnim(NpcEntity npc, float a, float b, float c, float d, float e) {
                    riding = npc.sitting();
                    super.setupAnim(npc, a, b, c, d, e);
                }
            }, 0.5F);
            addLayer(new BipedArmorLayer<>(this, new BipedModel<>(0.5F), new BipedModel<>(1.0F)));
        }

        @Override
        public void render(NpcEntity npc, float yaw, float partial, MatrixStack stack, IRenderTypeBuffer buffers, int light) {
            stack.pushPose();
            if (npc.sitting()) stack.translate(0, -0.22, 0);
            super.render(npc, yaw, partial, stack, buffers, light);
            stack.popPose();
        }

        @Override
        public ResourceLocation getTextureLocation(NpcEntity entity) {
            return new ResourceLocation(ScpFacility.ID, "textures/entity/npc_" + entity.role().id() + ".png");
        }
    }
}
