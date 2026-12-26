package com.example.scpfacility;

import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.AxisAlignedBB;

/** Lets the camera head be drawn and animated. */
public class CameraTile extends TileEntity {
    public CameraTile() {
        super(Registry.CAMERA_TILE.get());
    }

    @Override
    public AxisAlignedBB getRenderBoundingBox() {
        return new AxisAlignedBB(worldPosition).inflate(1);
    }
}
