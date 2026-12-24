package com.example.scpfacility;

import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.vertex.IVertexBuilder;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.tileentity.TileEntityRenderer;
import net.minecraft.client.renderer.tileentity.TileEntityRendererDispatcher;
import net.minecraft.state.properties.BlockStateProperties;
import net.minecraft.util.Direction;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.vector.Matrix3f;
import net.minecraft.util.math.vector.Matrix4f;
import net.minecraft.util.math.vector.Vector3f;

/** Draws two leaves that retract into the sides of the frame. */
public class BlastDoorRenderer extends TileEntityRenderer<BlastDoorTile> {
    private static final ResourceLocation TEXTURE = new ResourceLocation(ScpFacility.ID, "textures/entity/blast_door.png");
    private static final ResourceLocation FRAME = new ResourceLocation(ScpFacility.ID, "textures/entity/blast_frame.png");

    public BlastDoorRenderer(TileEntityRendererDispatcher dispatcher) {
        super(dispatcher);
    }

    @Override
    public void render(BlastDoorTile door, float partial, MatrixStack stack, IRenderTypeBuffer buffers, int light, int overlay) {
        if (!door.getBlockState().hasProperty(BlastDoorBlock.OPEN)) return;
        stack.pushPose();
        if (door.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING).getAxis() == Direction.Axis.X) {
            stack.translate(0.5, 0, 0.5);
            stack.mulPose(Vector3f.YP.rotationDegrees(90));
            stack.translate(-0.5, 0, -0.5);
        }
        float width = 1.5F - 1.35F * door.progress(partial);
        IVertexBuilder leaves = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        box(stack, leaves, -1, 0, width - 1, 3, 0.36F, 0.64F, 0.5F - width / 3, 0.5F, light, overlay);
        box(stack, leaves, 2 - width, 0, 2, 3, 0.36F, 0.64F, 0.5F, 0.5F + width / 3, light, overlay);
        IVertexBuilder frame = buffers.getBuffer(RenderType.entityCutoutNoCull(FRAME));
        box(stack, frame, -1, 0, -0.86F, 3, 0.3F, 0.7F, 0, 1, light, overlay);
        box(stack, frame, 1.86F, 0, 2, 3, 0.3F, 0.7F, 0, 1, light, overlay);
        box(stack, frame, -1, 2.86F, 2, 3, 0.29F, 0.71F, 0, 1, light, overlay);
        stack.popPose();
    }

    private static void box(MatrixStack stack, IVertexBuilder out, float x1, float y1, float x2, float y2,
                            float z1, float z2, float u1, float u2, int light, int overlay) {
        quad(stack, out, new float[][]{{x1, y2, z1}, {x2, y2, z1}, {x2, y1, z1}, {x1, y1, z1}}, u1, u2, 0, 0, -1, light, overlay);
        quad(stack, out, new float[][]{{x1, y2, z2}, {x2, y2, z2}, {x2, y1, z2}, {x1, y1, z2}}, u1, u2, 0, 0, 1, light, overlay);
        quad(stack, out, new float[][]{{x1, y2, z1}, {x1, y2, z2}, {x1, y1, z2}, {x1, y1, z1}}, u1, u1 + 0.04F, -1, 0, 0, light, overlay);
        quad(stack, out, new float[][]{{x2, y2, z1}, {x2, y2, z2}, {x2, y1, z2}, {x2, y1, z1}}, u2 - 0.04F, u2, 1, 0, 0, light, overlay);
        quad(stack, out, new float[][]{{x1, y2, z1}, {x2, y2, z1}, {x2, y2, z2}, {x1, y2, z2}}, u1, u2, 0, 1, 0, light, overlay);
        quad(stack, out, new float[][]{{x1, y1, z1}, {x2, y1, z1}, {x2, y1, z2}, {x1, y1, z2}}, u1, u2, 0, -1, 0, light, overlay);
    }

    private static void quad(MatrixStack stack, IVertexBuilder out, float[][] p, float u1, float u2,
                             float nx, float ny, float nz, int light, int overlay) {
        Matrix4f pose = stack.last().pose();
        Matrix3f normal = stack.last().normal();
        float[][] uv = {{u1, 0}, {u2, 0}, {u2, 1}, {u1, 1}};
        for (int i = 0; i < 4; i++) {
            out.vertex(pose, p[i][0], p[i][1], p[i][2]).color(255, 255, 255, 255).uv(uv[i][0], uv[i][1])
                    .overlayCoords(overlay).uv2(light).normal(normal, nx, ny, nz).endVertex();
        }
    }
}
