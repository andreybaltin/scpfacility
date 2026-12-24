package com.example.scpfacility;

import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.AxisAlignedBB;

public class VehicleTile extends TileEntity {
    public VehicleTile() {
        super(Registry.VEHICLE_TILE.get());
    }

    @Override
    public AxisAlignedBB getRenderBoundingBox() {
        return new AxisAlignedBB(worldPosition).inflate(11, 8, 11);
    }

    @Override
    public double getViewDistance() {
        return 192;
    }
}
