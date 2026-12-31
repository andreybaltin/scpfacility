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
        float swing, walk, amount, headYaw, headPitch, age, attack, rotor, wheel;
        boolean alive, angry;
        /** Vehicles: landing gear folded 0-1, front wheel angle, excavator arm and forks 0-1. */
        float gear, steer, arm, fork;
        boolean lights;
        int rockets = 6;
    }

    /** A still model. */
    public static void draw(String name, MatrixStack stack, IRenderTypeBuffer buffers, int light, int overlay) {
        draw(name, stack, buffers, light, overlay, new Pose());
    }

    /**
     * Parts: 1/2 thighs, 11/12 shins, 3/4 upper arms, 13/14 forearms, 5 head, 7 jaw, 8 tail, 15 tail tip,
     * 6 main rotor, 9 tail rotor, 10 wheels, 17 propellers (the pivotZ field holds their x); 0 does not move.
     */
    public static void draw(String name, MatrixStack stack, IRenderTypeBuffer buffers, int light, int overlay, Pose pose) {
        List<Box> boxes = CACHE.computeIfAbsent(name, Boxes::load);
        for (Box box : boxes) {
            // a fired rocket is gone from its pylon until the next one is hung
            if (box.part >= 30 && box.part - 30 >= pose.rockets) continue;
            IVertexBuilder out = buffers.getBuffer(RenderType.entityCutoutNoCull(
                    MATERIALS.computeIfAbsent(box.material, m -> new ResourceLocation(ScpFacility.ID, "textures/entity/mat_" + m + ".png"))));
            stack.pushPose();
            if (box.part != 0) {
                // a shin or forearm first follows the limb it hangs from
                int parent = box.part >= 11 && box.part <= 15 ? box.part - 10 : box.part == 20 ? 19 : 0;
                if (parent != 0) {
                    for (Box other : boxes) {
                        if (other.part == parent) {
                            animate(name, stack, other, pose);
                            break;
                        }
                    }
                }
                animate(name, stack, box, pose);
            }
            float glow = 1;
            int lit = light;
            if (box.part == 22 && pose.lights) {
                // the two halves of the light bar flash in turn
                boolean on = ((int) (pose.age / 4) & 1) == (box.b[0] + box.b[3] < 0 ? 0 : 1);
                glow = on ? 1.6F : 0.35F;
                lit = on ? 0xF000F0 : light;
            }
            box(stack, out, box, glow, lit, overlay);
            stack.popPose();
        }
    }

    private static void animate(String name, MatrixStack stack, Box box, Pose pose) {
        float x = 0;
        float y = 0;
        float z = 0;
        float age = pose.age;
        int part = box.part;
        float side = part == 3 || part == 13 || part == 1 || part == 11 ? 1 : -1;
        float breath = pose.alive ? MathHelper.sin(age * 0.07F) : 0;
        float strike = MathHelper.sin(pose.attack * (float) Math.PI);
        switch (part) {
            case 1:
            case 2:
                x = side * pose.swing;
                break;
            case 11:
            case 12:
                // the knee bends while the leg comes forward
                x = -Math.max(0, -side * MathHelper.sin(pose.walk * 0.6662F)) * pose.amount * 60;
                break;
            case 3:
            case 4:
                x = -side * pose.swing + side * breath * 4 + strike * 55;
                if (!pose.alive) break;
                if (name.equals("scp_096")) {
                    // calm: hides its face and sobs; angry: flails
                    x = pose.angry ? -20 + MathHelper.sin(age * 0.9F + side * 1.6F) * 75 : 25 + MathHelper.sin(age * 0.8F) * 2;
                    z = pose.angry ? side * 20 : -side * 8;
                } else if (name.equals("scp_049")) {
                    // now and then raises a hand, as if examining somebody
                    float raise = part == 3 ? Math.max(0, MathHelper.sin(age * 0.025F)) : 0;
                    x = pose.angry ? 85 + strike * 30 : 18 - side * pose.swing * 0.3F + raise * 52;
                } else if (name.equals("scp_106")) {
                    x = (pose.angry ? 65 : 15) + MathHelper.sin(age * 0.05F + side) * 10 + strike * 40;
                } else if (pose.angry) {
                    x = 75 + MathHelper.sin(age * 0.6F + side) * 12 + strike * 55;
                }
                break;
            case 13:
            case 14:
                if (!pose.alive) break;
                if (name.equals("scp_096")) {
                    x = pose.angry ? 30 + MathHelper.sin(age * 1.1F + side) * 25 : 145;
                } else if (name.equals("scp_049")) {
                    x = pose.angry ? 10 : 50;
                } else {
                    x = 12 + breath * 6 + Math.abs(pose.swing) * 0.4F + strike * 25;
                }
                break;
            case 5:
                y = pose.headYaw;
                x = pose.headPitch + breath * 2;
                if (!pose.alive) break;
                if (name.equals("scp_096")) {
                    x = pose.angry ? 22 + MathHelper.sin(age * 0.7F) * 8 : -22 + MathHelper.sin(age * 0.8F) * 3;
                    y = pose.angry ? MathHelper.sin(age * 1.9F) * 14 : y * 0.3F;
                } else if (name.equals("scp_939")) {
                    // hunts by sound: sweeps its head from side to side
                    y += MathHelper.sin(age * 0.2F) * 15;
                    x += MathHelper.sin(age * 0.11F) * 6;
                } else if (name.equals("scp_106")) {
                    z = MathHelper.sin(age * 0.04F) * 14;
                } else {
                    y += pose.angry ? MathHelper.sin(age * 1.5F) * 7 : MathHelper.sin(age * 0.03F) * 12;
                }
                break;
            case 7:
                if (pose.alive) x = -(5 + MathHelper.sin(age * 0.12F) * 5) - strike * 30 - (pose.angry ? 14 : 0);
                break;
            case 8:
            case 15:
                if (pose.alive) y = MathHelper.sin(age * (pose.angry ? 0.35F : 0.09F) - (part == 15 ? 1.2F : 0)) * 18;
                break;
            case 6:
                y = pose.rotor;
                break;
            case 9:
                x = pose.rotor;
                break;
            case 10:
                x = pose.wheel;
                // front wheels turn with the steering; folded gear goes up into the body
                if (box.pivotZ < 0) y = pose.steer;
                if (pose.gear > 0) stack.translate(0, pose.gear * 0.9F, 0);
                break;
            case 18:
                stack.translate(0, pose.gear * 0.9F, 0);
                return;
            case 19:
                x = pose.arm * 35;
                break;
            case 20:
                x = -pose.arm * 50;
                break;
            case 21:
                stack.translate(0, pose.fork * 1.6F, 0);
                return;
            case 17:
                z = pose.rotor;
                break;
            default:
                return;
        }
        // a wheel is steered about its own middle
        float px = part == 17 ? box.pivotZ : part == 10 ? (box.b[0] + box.b[3] < 0 ? -1 : 1) * Math.abs(box.b[0] + box.b[3]) / 2 : 0;
        float pz = part == 17 ? 0 : box.pivotZ;
        stack.translate(px, box.pivotY, pz);
        if (z != 0) stack.mulPose(Vector3f.ZP.rotationDegrees(z));
        if (y != 0) stack.mulPose(Vector3f.YP.rotationDegrees(y));
        if (x != 0) stack.mulPose(Vector3f.XP.rotationDegrees(x));
        stack.translate(-px, -box.pivotY, -pz);
    }

    private static void box(MatrixStack stack, IVertexBuilder out, Box box, float glow, int light, int overlay) {
        float x1 = box.b[0], y1 = box.b[1], z1 = box.b[2], x2 = box.b[3], y2 = box.b[4], z2 = box.b[5];
        quad(stack, out, box, glow, 0, 1, 0, light, overlay, x1, y2, z1, x2, y2, z1, x2, y2, z2, x1, y2, z2);
        quad(stack, out, box, glow, 0, -1, 0, light, overlay, x1, y1, z1, x2, y1, z1, x2, y1, z2, x1, y1, z2);
        quad(stack, out, box, glow, 0, 0, -1, light, overlay, x1, y2, z1, x2, y2, z1, x2, y1, z1, x1, y1, z1);
        quad(stack, out, box, glow, 0, 0, 1, light, overlay, x1, y2, z2, x2, y2, z2, x2, y1, z2, x1, y1, z2);
        quad(stack, out, box, glow, -1, 0, 0, light, overlay, x1, y2, z1, x1, y2, z2, x1, y1, z2, x1, y1, z1);
        quad(stack, out, box, glow, 1, 0, 0, light, overlay, x2, y2, z1, x2, y2, z2, x2, y1, z2, x2, y1, z1);
    }

    private static void quad(MatrixStack stack, IVertexBuilder out, Box box, float glow, float nx, float ny, float nz,
                             int light, int overlay, float... p) {
        Matrix4f pose = stack.last().pose();
        Matrix3f normal = stack.last().normal();
        // lengths of the two edges of the face, in blocks: one texture tile per block
        float wide = Math.abs(p[3] - p[0]) + Math.abs(p[4] - p[1]) + Math.abs(p[5] - p[2]);
        float high = Math.abs(p[9] - p[0]) + Math.abs(p[10] - p[1]) + Math.abs(p[11] - p[2]);
        for (int i = 0; i < 4; i++) {
            float shade = glow * (ny > 0 ? 1.08F : ny < 0 ? 0.68F : i < 2 ? 1.0F : 0.78F);
            out.vertex(pose, p[i * 3], p[i * 3 + 1], p[i * 3 + 2])
                    .color(Math.min(255, (int) (box.r * shade)), (int) Math.min(255, box.g * shade), (int) Math.min(255, box.bl * shade), 255)
                    .uv(i == 1 || i == 2 ? wide : 0, i > 1 ? high : 0).overlayCoords(overlay).uv2(light)
                    .normal(normal, nx, ny, nz).endVertex();
        }
    }
}
