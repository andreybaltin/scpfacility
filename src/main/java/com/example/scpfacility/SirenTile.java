package com.example.scpfacility;

import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.AxisAlignedBB;

/** Exists only so that the rotating beams of a siren can be drawn. */
public class SirenTile extends TileEntity {
    public SirenTile() {
        super(Registry.SIREN_TILE.get());
    }

    @Override
    public AxisAlignedBB getRenderBoundingBox() {
        return new AxisAlignedBB(worldPosition).inflate(6);
    }
}
