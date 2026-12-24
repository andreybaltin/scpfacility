package com.example.scpfacility;

import net.minecraft.tileentity.ITickableTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.AxisAlignedBB;

/** Keeps the smooth position of the gate leaves (0 closed, 1 open). */
public class BlastDoorTile extends TileEntity implements ITickableTileEntity {
    private float progress = -1;
    private float previous;

    public BlastDoorTile() {
        super(Registry.BLAST_DOOR_TILE.get());
    }

    @Override
    public void tick() {
        if (!getBlockState().hasProperty(BlastDoorBlock.OPEN)) return;
        float target = getBlockState().getValue(BlastDoorBlock.OPEN) ? 1 : 0;
        if (progress < 0) progress = target;
        previous = progress;
        progress = target > progress ? Math.min(target, progress + 0.04F) : Math.max(target, progress - 0.04F);
    }

    public float progress(float partial) {
        if (progress < 0) return getBlockState().getValue(BlastDoorBlock.OPEN) ? 1 : 0;
        float value = previous + (progress - previous) * partial;
        return value * value * (3 - 2 * value);
    }

    @Override
    public AxisAlignedBB getRenderBoundingBox() {
        return new AxisAlignedBB(worldPosition).inflate(2, 3, 2);
    }
}
