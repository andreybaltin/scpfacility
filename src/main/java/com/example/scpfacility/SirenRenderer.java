package com.example.scpfacility;

import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.vertex.IVertexBuilder;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.tileentity.TileEntityRenderer;
import net.minecraft.client.renderer.tileentity.TileEntityRendererDispatcher;
import net.minecraft.state.properties.BlockStateProperties;
import net.minecraft.util.math.vector.Matrix4f;
import net.minecraft.util.math.vector.Vector3f;

/** Two glowing red beams turning around an active siren. */
public class SirenRenderer extends TileEntityRenderer<SirenTile> {
    public SirenRenderer(TileEntityRendererDispatcher dispatcher) {
        super(dispatcher);
    }

    @Override
    public void render(SirenTile siren, float partial, MatrixStack stack, IRenderTypeBuffer buffers, int light, int overlay) {
        if (!siren.getBlockState().hasProperty(BlockStateProperties.LIT)
                || !siren.getBlockState().getValue(BlockStateProperties.LIT)) return;
        stack.pushPose();
        stack.translate(0.5, 0.5, 0.5);
        // turn the Y axis of the beams to where the dome points
        stack.mulPose(siren.getBlockState().getValue(BlockStateProperties.FACING).getRotation());
        stack.mulPose(Vector3f.YP.rotationDegrees((siren.getLevel().getGameTime() % 30 + partial) * 12));
        IVertexBuilder out = buffers.getBuffer(RenderType.lightning());
        Matrix4f pose = stack.last().pose();
        for (int side = -1; side <= 1; side += 2) {
            float far = 5.0F * side;
            beam(out, pose, new float[]{0, 0.05F, 0}, new float[]{far, 1.1F, -0.9F}, new float[]{far, 1.1F, 0.9F});
            beam(out, pose, new float[]{0, 0.05F, 0}, new float[]{far, -0.5F, 0}, new float[]{far, 1.6F, 0});
        }
        stack.popPose();
    }

    private static void beam(IVertexBuilder out, Matrix4f pose, float[] tip, float[] a, float[] b) {
        float[][] front = {tip, a, b, tip};
        float[][] back = {tip, b, a, tip};
        for (float[][] face : new float[][][]{front, back}) {
            for (float[] p : face) {
                out.vertex(pose, p[0], p[1], p[2]).color(255, 20, 10, p == tip ? 130 : 0).endVertex();
            }
        }
    }
}
