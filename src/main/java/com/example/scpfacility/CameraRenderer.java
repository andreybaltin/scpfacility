package com.example.scpfacility;

import com.mojang.blaze3d.matrix.MatrixStack;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.client.renderer.tileentity.TileEntityRenderer;
import net.minecraft.client.renderer.tileentity.TileEntityRendererDispatcher;
import net.minecraft.state.properties.BlockStateProperties;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.vector.Vector3f;

/** A head that sweeps from side to side with a blinking red light. */
public class CameraRenderer extends TileEntityRenderer<CameraTile> {
    public CameraRenderer(TileEntityRendererDispatcher dispatcher) {
        super(dispatcher);
    }

    @Override
    public void render(CameraTile camera, float partial, MatrixStack stack, IRenderTypeBuffer buffers, int light, int overlay) {
        if (!camera.getBlockState().hasProperty(BlockStateProperties.HORIZONTAL_FACING)) return;
        long time = camera.getLevel().getGameTime();
        stack.pushPose();
        stack.translate(0.5, 0.5, 0.5);
        stack.mulPose(Vector3f.YP.rotationDegrees(180 - camera.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING).toYRot()));
        stack.mulPose(Vector3f.YP.rotationDegrees(MathHelper.sin((time + partial) * 0.035F) * 40));
        stack.mulPose(Vector3f.XP.rotationDegrees(-18));
        Boxes.draw("camera_head", stack, buffers, light, overlay, 0, 0, 0);
        if (time % 24 < 12) Boxes.draw("camera_led", stack, buffers, 0xF000F0, overlay, 0, 0, 0);
        stack.popPose();
    }
}
