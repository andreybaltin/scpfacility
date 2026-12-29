package com.example.scpfacility;

import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.vertex.IVertexBuilder;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.tileentity.TileEntityRenderer;
import net.minecraft.client.renderer.tileentity.TileEntityRendererDispatcher;
import net.minecraft.state.properties.BlockStateProperties;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.vector.Matrix3f;
import net.minecraft.util.math.vector.Matrix4f;
import net.minecraft.util.math.vector.Vector3f;

/** Draws a vehicle from its boxes, repeating the texture tile every two blocks. */
public class VehicleRenderer extends TileEntityRenderer<VehicleTile> {
    private static final ResourceLocation TEXTURE = new ResourceLocation(ScpFacility.ID, "textures/entity/vehicles.png");

    public VehicleRenderer(TileEntityRendererDispatcher dispatcher) {
        super(dispatcher);
    }

    @Override
    public boolean shouldRenderOffScreen(VehicleTile tile) {
        return true;
    }

    @Override
    public void render(VehicleTile tile, float partial, MatrixStack stack, IRenderTypeBuffer buffers, int light, int overlay) {
        if (!(tile.getBlockState().getBlock() instanceof VehicleBlock)) return;
        String model = ((VehicleBlock) tile.getBlockState().getBlock()).model();
        stack.pushPose();
        stack.translate(0.5, 0, 0.5);
        stack.mulPose(Vector3f.YP.rotationDegrees(180 - tile.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING).toYRot()));
        // a redstone signal spins the rotor
        float rotor = tile.getLevel().hasNeighborSignal(tile.getBlockPos()) ? (tile.getLevel().getGameTime() % 20 + partial) * 18 : 0;
        drawModel(model, stack, buffers, light, overlay, rotor);
        stack.popPose();
    }

    /** The model around the origin, nose towards -z; used by the parked block and the driving entity. */
    static void drawModel(String model, MatrixStack stack, IRenderTypeBuffer buffers, int light, int overlay, float rotor) {
        if (!model.equals("helicopter") && !model.equals("fighter_jet") && !model.equals("transport_plane")) {
            Boxes.draw(model, stack, buffers, light, overlay, 0, 0, 0);
            return;
        }
        IVertexBuilder out = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        float[][] boxes = model.equals("helicopter") ? VehicleModels.HELICOPTER
                : model.equals("fighter_jet") ? VehicleModels.FIGHTER_JET : VehicleModels.TRANSPORT_PLANE;
        for (float[] box : boxes) draw(stack, out, box, light, overlay);
        if (model.equals("helicopter")) {
            stack.pushPose();
            stack.translate(0, 0, -0.15);
            stack.mulPose(Vector3f.YP.rotationDegrees(rotor));
            stack.translate(0, 0, 0.15);
            for (float[] box : VehicleModels.ROTORS) draw(stack, out, box, light, overlay);
            stack.popPose();
        }
    }

    private static void draw(MatrixStack stack, IVertexBuilder out, float[] b, int light, int overlay) {
        int tile = (int) b[6];
        float u = (tile % 4) / 4F, v = (tile / 4) / 4F;
        int nx = pieces(b[3] - b[0]), nz = pieces(b[5] - b[2]), ny = pieces(b[4] - b[1]);
        for (int i = 0; i < nx; i++) {
            for (int k = 0; k < nz; k++) {
                float x1 = mix(b[0], b[3], i, nx), x2 = mix(b[0], b[3], i + 1, nx);
                float z1 = mix(b[2], b[5], k, nz), z2 = mix(b[2], b[5], k + 1, nz);
                quad(stack, out, u, v, 0, 1, 0, light, overlay, x1, b[4], z1, x2, b[4], z1, x2, b[4], z2, x1, b[4], z2);
                quad(stack, out, u, v, 0, -1, 0, light, overlay, x1, b[1], z1, x2, b[1], z1, x2, b[1], z2, x1, b[1], z2);
            }
        }
        for (int j = 0; j < ny; j++) {
            float y1 = mix(b[1], b[4], j, ny), y2 = mix(b[1], b[4], j + 1, ny);
            for (int k = 0; k < nz; k++) {
                float z1 = mix(b[2], b[5], k, nz), z2 = mix(b[2], b[5], k + 1, nz);
                quad(stack, out, u, v, -1, 0, 0, light, overlay, b[0], y2, z1, b[0], y2, z2, b[0], y1, z2, b[0], y1, z1);
                quad(stack, out, u, v, 1, 0, 0, light, overlay, b[3], y2, z1, b[3], y2, z2, b[3], y1, z2, b[3], y1, z1);
            }
            for (int i = 0; i < nx; i++) {
                float x1 = mix(b[0], b[3], i, nx), x2 = mix(b[0], b[3], i + 1, nx);
                quad(stack, out, u, v, 0, 0, -1, light, overlay, x1, y2, b[2], x2, y2, b[2], x2, y1, b[2], x1, y1, b[2]);
                quad(stack, out, u, v, 0, 0, 1, light, overlay, x1, y2, b[5], x2, y2, b[5], x2, y1, b[5], x1, y1, b[5]);
            }
        }
    }

    private static int pieces(float length) {
        return Math.max(1, (int) Math.ceil(length / 2));
    }

    private static float mix(float from, float to, int step, int steps) {
        return from + (to - from) * step / steps;
    }

    private static void quad(MatrixStack stack, IVertexBuilder out, float u, float v, float nx, float ny, float nz,
                             int light, int overlay, float... p) {
        Matrix4f pose = stack.last().pose();
        Matrix3f normal = stack.last().normal();
        float[] du = {0, 0.249F, 0.249F, 0};
        float[] dv = {0, 0, 0.249F, 0.249F};
        for (int i = 0; i < 4; i++) {
            out.vertex(pose, p[i * 3], p[i * 3 + 1], p[i * 3 + 2]).color(255, 255, 255, 255).uv(u + du[i], v + dv[i])
                    .overlayCoords(overlay).uv2(light).normal(normal, nx, ny, nz).endVertex();
        }
    }
}
