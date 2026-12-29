package com.example.scpfacility;

import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.vertex.IVertexBuilder;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.vector.Matrix3f;
import net.minecraft.util.math.vector.Matrix4f;
import net.minecraft.util.math.vector.Vector3f;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Coloured box models read from assets/scpfacility/boxes. */
@OnlyIn(Dist.CLIENT)
public class Boxes {
    public static final ResourceLocation TINT = new ResourceLocation(ScpFacility.ID, "textures/entity/tint.png");

    private static class Box {
        float[] b = new float[6];
        int r, g, bl, part;
        String material = "metal";
        float pivotY, pivotZ;
    }

    private static final Map<String, ResourceLocation> MATERIALS = new HashMap<>();
    private static final Map<String, List<Box>> CACHE = new HashMap<>();

    private static List<Box> load(String name) {
        List<Box> list = new ArrayList<>();
        InputStream in = Boxes.class.getResourceAsStream("/assets/scpfacility/boxes/" + name + ".txt");
        if (in == null) return list;
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String[] p = line.trim().split(" ");
                if (p.length < 10) continue;
                Box box = new Box();
                for (int i = 0; i < 6; i++) box.b[i] = Float.parseFloat(p[i]);
                int color = Integer.parseInt(p[6], 16);
                box.r = color >> 16 & 255;
                box.g = color >> 8 & 255;
                box.bl = color & 255;
                box.part = Integer.parseInt(p[7]);
                box.pivotY = Float.parseFloat(p[8]);
                box.pivotZ = Float.parseFloat(p[9]);
                if (p.length > 10) box.material = p[10];
                list.add(box);
            }
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
        return list;
    }

    /** How a model is posed; angles in degrees. */
    public static class Pose {
        float swing, headYaw, headPitch, age, attack;
        boolean alive, angry;
    }

    /** swing in degrees moves legs and arms, headYaw/headPitch turn the head. */
    public static void draw(String name, MatrixStack stack, IRenderTypeBuffer buffers, int light, int overlay,
                            float swing, float headYaw, float headPitch) {
        Pose pose = new Pose();
        pose.swing = swing;
        pose.headYaw = headYaw;
        pose.headPitch = headPitch;
        draw(name, stack, buffers, light, overlay, pose);
    }

    /** Parts: 1/2 legs, 3/4 arms, 5 head, 7 jaw, 8 tail; 0 does not move. */
    public static void draw(String name, MatrixStack stack, IRenderTypeBuffer buffers, int light, int overlay, Pose pose) {
        for (Box box : CACHE.computeIfAbsent(name, Boxes::load)) {
            IVertexBuilder out = buffers.getBuffer(RenderType.entityCutoutNoCull(
                    MATERIALS.computeIfAbsent(box.material, m -> new ResourceLocation(ScpFacility.ID, "textures/entity/mat_" + m + ".png"))));
            stack.pushPose();
            if (box.part != 0) animate(stack, box, pose);
            box(stack, out, box, light, overlay);
            stack.popPose();
        }
    }

    private static void animate(MatrixStack stack, Box box, Pose pose) {
        float idle = pose.alive ? MathHelper.sin(pose.age * 0.07F) * 5 : 0;
        float strike = MathHelper.sin(pose.attack * (float) Math.PI);
        float x = 0;
        float y = 0;
        switch (box.part) {
            case 1:
                x = pose.swing;
                break;
            case 2:
                x = -pose.swing;
                break;
            case 3:
            case 4:
                float side = box.part == 3 ? 1 : -1;
                // angry ones reach forward, otherwise the arms swing with the walk
                x = pose.angry ? 75 + MathHelper.sin(pose.age * 0.6F + side) * 12 : -side * pose.swing + side * idle;
                x += strike * 55;
                break;
            case 5:
                y = pose.headYaw;
                x = pose.headPitch;
                if (pose.alive) y += pose.angry ? MathHelper.sin(pose.age * 1.5F) * 7 : MathHelper.sin(pose.age * 0.03F) * 12;
                break;
            case 7:
                if (pose.alive) x = -(5 + MathHelper.sin(pose.age * 0.12F) * 5) - strike * 30 - (pose.angry ? 14 : 0);
                break;
            case 8:
                if (pose.alive) y = MathHelper.sin(pose.age * (pose.angry ? 0.35F : 0.09F)) * 18;
                break;
            default:
                return;
        }
        stack.translate(0, box.pivotY, box.pivotZ);
        if (y != 0) stack.mulPose(Vector3f.YP.rotationDegrees(y));
        if (x != 0) stack.mulPose(Vector3f.XP.rotationDegrees(x));
        stack.translate(0, -box.pivotY, -box.pivotZ);
    }

    private static void box(MatrixStack stack, IVertexBuilder out, Box box, int light, int overlay) {
        float x1 = box.b[0], y1 = box.b[1], z1 = box.b[2], x2 = box.b[3], y2 = box.b[4], z2 = box.b[5];
        quad(stack, out, box, 0, 1, 0, light, overlay, x1, y2, z1, x2, y2, z1, x2, y2, z2, x1, y2, z2);
        quad(stack, out, box, 0, -1, 0, light, overlay, x1, y1, z1, x2, y1, z1, x2, y1, z2, x1, y1, z2);
        quad(stack, out, box, 0, 0, -1, light, overlay, x1, y2, z1, x2, y2, z1, x2, y1, z1, x1, y1, z1);
        quad(stack, out, box, 0, 0, 1, light, overlay, x1, y2, z2, x2, y2, z2, x2, y1, z2, x1, y1, z2);
        quad(stack, out, box, -1, 0, 0, light, overlay, x1, y2, z1, x1, y2, z2, x1, y1, z2, x1, y1, z1);
        quad(stack, out, box, 1, 0, 0, light, overlay, x2, y2, z1, x2, y2, z2, x2, y1, z2, x2, y1, z1);
    }

    private static void quad(MatrixStack stack, IVertexBuilder out, Box box, float nx, float ny, float nz,
                             int light, int overlay, float... p) {
        Matrix4f pose = stack.last().pose();
        Matrix3f normal = stack.last().normal();
        // lengths of the two edges of the face, in blocks: one texture tile per block
        float wide = Math.abs(p[3] - p[0]) + Math.abs(p[4] - p[1]) + Math.abs(p[5] - p[2]);
        float high = Math.abs(p[9] - p[0]) + Math.abs(p[10] - p[1]) + Math.abs(p[11] - p[2]);
        for (int i = 0; i < 4; i++) {
            out.vertex(pose, p[i * 3], p[i * 3 + 1], p[i * 3 + 2]).color(box.r, box.g, box.bl, 255)
                    .uv(i == 1 || i == 2 ? wide : 0, i > 1 ? high : 0).overlayCoords(overlay).uv2(light)
                    .normal(normal, nx, ny, nz).endVertex();
        }
    }
}
