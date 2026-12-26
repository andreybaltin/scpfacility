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

/** The curtain rolls up into the box above the opening. */
public class GarageDoorRenderer extends TileEntityRenderer<GarageDoorTile> {
    private static final ResourceLocation CURTAIN = new ResourceLocation(ScpFacility.ID, "textures/entity/garage_door.png");
    private static final ResourceLocation FRAME = new ResourceLocation(ScpFacility.ID, "textures/entity/garage_frame.png");

    public GarageDoorRenderer(TileEntityRendererDispatcher dispatcher) {
        super(dispatcher);
    }

    @Override
    public boolean shouldRenderOffScreen(GarageDoorTile tile) {
        return true;
    }

    @Override
    public void render(GarageDoorTile door, float partial, MatrixStack stack, IRenderTypeBuffer buffers, int light, int overlay) {
        if (!door.getBlockState().hasProperty(GarageDoorBlock.OPEN)) return;
        Direction right = door.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING).getClockWise();
        stack.pushPose();
        stack.translate(0.5, 0, 0.5);
        // local x grows towards the door's right side: parts run from -4.5 to 5.5
        stack.mulPose(Vector3f.YP.rotationDegrees(-right.toYRot() - 90));
        float lift = 4.6F * door.progress(partial);
        IVertexBuilder curtain = buffers.getBuffer(RenderType.entityCutoutNoCull(CURTAIN));
        box(stack, curtain, -4.5F, lift, 5.5F, 5, -0.08F, 0.08F, 0, lift / 5, 1, 1, light, overlay);
        IVertexBuilder frame = buffers.getBuffer(RenderType.entityCutoutNoCull(FRAME));
        box(stack, frame, -4.5F, 0, -4.34F, 5, -0.22F, 0.22F, 0, 0, 1, 1, light, overlay);
        box(stack, frame, 5.34F, 0, 5.5F, 5, -0.22F, 0.22F, 0, 0, 1, 1, light, overlay);
        box(stack, frame, -4.5F, 4.6F, 5.5F, 5.05F, -0.3F, 0.3F, 0, 0, 1, 1, light, overlay);
        stack.popPose();
    }

    private static void box(MatrixStack stack, IVertexBuilder out, float x1, float y1, float x2, float y2, float z1, float z2,
                            float u1, float v1, float u2, float v2, int light, int overlay) {
        quad(stack, out, new float[][]{{x1, y2, z1}, {x2, y2, z1}, {x2, y1, z1}, {x1, y1, z1}}, u1, v1, u2, v2, 0, 0, -1, light, overlay);
        quad(stack, out, new float[][]{{x1, y2, z2}, {x2, y2, z2}, {x2, y1, z2}, {x1, y1, z2}}, u1, v1, u2, v2, 0, 0, 1, light, overlay);
        quad(stack, out, new float[][]{{x1, y2, z1}, {x1, y2, z2}, {x1, y1, z2}, {x1, y1, z1}}, u1, v1, u1 + 0.02F, v2, -1, 0, 0, light, overlay);
        quad(stack, out, new float[][]{{x2, y2, z1}, {x2, y2, z2}, {x2, y1, z2}, {x2, y1, z1}}, u2 - 0.02F, v1, u2, v2, 1, 0, 0, light, overlay);
        quad(stack, out, new float[][]{{x1, y2, z1}, {x2, y2, z1}, {x2, y2, z2}, {x1, y2, z2}}, u1, v1, u2, v1 + 0.05F, 0, 1, 0, light, overlay);
        quad(stack, out, new float[][]{{x1, y1, z1}, {x2, y1, z1}, {x2, y1, z2}, {x1, y1, z2}}, u1, v2 - 0.05F, u2, v2, 0, -1, 0, light, overlay);
    }

    private static void quad(MatrixStack stack, IVertexBuilder out, float[][] p, float u1, float v1, float u2, float v2,
                             float nx, float ny, float nz, int light, int overlay) {
        Matrix4f pose = stack.last().pose();
        Matrix3f normal = stack.last().normal();
        float[][] uv = {{u1, v1}, {u2, v1}, {u2, v2}, {u1, v2}};
        for (int i = 0; i < 4; i++) {
            out.vertex(pose, p[i][0], p[i][1], p[i][2]).color(255, 255, 255, 255).uv(uv[i][0], uv[i][1])
                    .overlayCoords(overlay).uv2(light).normal(normal, nx, ny, nz).endVertex();
        }
    }
}
