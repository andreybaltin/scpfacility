package com.example.scpfacility;

import com.mojang.blaze3d.matrix.MatrixStack;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.client.renderer.tileentity.TileEntityRenderer;
import net.minecraft.client.renderer.tileentity.TileEntityRendererDispatcher;
import net.minecraft.state.properties.BlockStateProperties;
import net.minecraft.util.math.vector.Vector3f;

/** Draws a parked vehicle from its box model. */
public class VehicleRenderer extends TileEntityRenderer<VehicleTile> {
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
        drawModel(model, stack, buffers, light, overlay, rotor, 0);
        stack.popPose();
    }

    /** The model around the origin, nose towards -z; used by the parked block and the driving entity. */
    static void drawModel(String model, MatrixStack stack, IRenderTypeBuffer buffers, int light, int overlay,
                          float rotor, float wheel) {
        Boxes.Pose pose = new Boxes.Pose();
        pose.rotor = rotor;
        pose.wheel = wheel;
        Boxes.draw(model, stack, buffers, light, overlay, pose);
    }
}
