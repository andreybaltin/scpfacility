package com.example.scpfacility;

import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.vertex.IVertexBuilder;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.ResourceLocation;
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
        float pivotY, pivotZ;
    }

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
                list.add(box);
            }
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
        return list;
    }

    /** swing in degrees moves legs and arms, headYaw/headPitch turn the head. */
    public static void draw(String name, MatrixStack stack, IRenderTypeBuffer buffers, int light, int overlay,
                            float swing, float headYaw, float headPitch) {
        IVertexBuilder out = buffers.getBuffer(RenderType.entityCutoutNoCull(TINT));
        for (Box box : CACHE.computeIfAbsent(name, Boxes::load)) {
            stack.pushPose();
            if (box.part != 0) {
                stack.translate(0, box.pivotY, box.pivotZ);
                float angle = box.part == 1 || box.part == 4 ? swing : box.part == 2 || box.part == 3 ? -swing : 0;
                if (angle != 0) stack.mulPose(Vector3f.XP.rotationDegrees(angle));
                if (box.part == 5) {
                    stack.mulPose(Vector3f.YP.rotationDegrees(headYaw));
                    stack.mulPose(Vector3f.XP.rotationDegrees(headPitch));
                }
                stack.translate(0, -box.pivotY, -box.pivotZ);
            }
            box(stack, out, box, light, overlay);
            stack.popPose();
        }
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
        for (int i = 0; i < 4; i++) {
            out.vertex(pose, p[i * 3], p[i * 3 + 1], p[i * 3 + 2]).color(box.r, box.g, box.bl, 255)
                    .uv(i == 1 || i == 2 ? 1 : 0, i > 1 ? 1 : 0).overlayCoords(overlay).uv2(light)
                    .normal(normal, nx, ny, nz).endVertex();
        }
    }
}
