package com.example.scpfacility;

import net.minecraft.client.renderer.entity.model.BipedModel;
import net.minecraft.util.math.MathHelper;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** Arm and head movements for what a member of staff is doing. */
@OnlyIn(Dist.CLIENT)
class StaffPoses {
    static void apply(BipedModel<NpcEntity> m, NpcEntity npc, float t) {
        if (npc.getMainHandItem().getItem() instanceof GunItem && npc.attackAnim > 0) {
            // firing: the gun is raised with both hands
            m.rightArm.xRot = -1.55F + m.head.xRot - MathHelper.sin(npc.attackAnim * (float) Math.PI) * 0.3F;
            m.rightArm.yRot = -0.1F + m.head.yRot;
            m.leftArm.xRot = -1.45F + m.head.xRot;
            m.leftArm.yRot = 0.55F + m.head.yRot;
            return;
        }
        float wave = MathHelper.sin(t * 0.8F);
        float slow = MathHelper.sin(t * 0.25F);
        switch (npc.activity()) {
            case "console":
            case "server":
                // typing
                m.rightArm.xRot = -1.1F + wave * 0.12F;
                m.leftArm.xRot = -1.1F - wave * 0.12F;
                m.head.xRot += 0.15F;
                break;
            case "experiment":
            case "sample":
                m.rightArm.xRot = -1.2F + slow * 0.3F;
                m.rightArm.yRot = MathHelper.sin(t * 0.17F) * 0.35F;
                m.leftArm.xRot = -0.7F;
                m.head.xRot += 0.3F;
                break;
            case "eat":
                m.rightArm.xRot = -1.7F + MathHelper.sin(t * 0.45F) * 0.35F;
                m.rightArm.yRot = -0.5F;
                m.head.xRot += 0.15F;
                break;
            case "chat":
                m.rightArm.xRot = -0.6F + MathHelper.sin(t * 0.35F) * 0.5F;
                m.leftArm.xRot = -0.25F + MathHelper.sin(t * 0.23F) * 0.3F;
                m.head.xRot += MathHelper.sin(t * 0.4F) * 0.12F;
                break;
            case "evacuate":
                // running with the head down
                m.head.xRot += 0.35F;
                m.body.xRot = 0.15F;
                break;
            case "respond":
                // weapon raised
                m.rightArm.xRot = -1.5F + m.head.xRot;
                m.rightArm.yRot = -0.1F;
                m.leftArm.xRot = -1.4F + m.head.xRot;
                m.leftArm.yRot = 0.6F;
                break;
            case "observe":
                // taking notes
                m.leftArm.xRot = -1.1F;
                m.leftArm.yRot = 0.3F;
                m.rightArm.xRot = -1.2F + MathHelper.sin(t * 0.9F) * 0.08F;
                m.rightArm.yRot = -0.4F;
                break;
            case "generator":
            case "reactor":
            case "stock":
            case "gear":
            case "medbay":
                m.rightArm.xRot = -1.0F + slow * 0.6F;
                m.leftArm.xRot = -1.0F - slow * 0.6F;
                break;
            case "heal":
            case "repair":
            case "vehicle":
                m.leftArm.xRot = -0.9F;
                m.head.xRot += 0.3F;
                break;
            case "rest":
                m.rightArm.xRot = -0.5F;
                m.leftArm.xRot = -0.5F;
                m.head.yRot += MathHelper.sin(t * 0.03F) * 0.5F;
                break;
            case "briefing":
                m.head.xRot += MathHelper.sin(t * 0.12F) * 0.07F;
                m.rightArm.xRot = -0.7F;
                break;
            case "test":
                m.head.yRot += MathHelper.sin(t * 0.3F) * 0.6F;
                m.rightArm.zRot = 0.2F;
                m.leftArm.zRot = -0.2F;
                break;
            case "patrol":
                m.head.yRot += MathHelper.sin(t * 0.08F) * 0.7F;
                break;
            case "post":
                m.head.yRot += MathHelper.sin(t * 0.04F) * 0.8F;
                break;
            default:
                break;
        }
        m.hat.copyFrom(m.head);
    }
}
