package com.example.scpfacility;

import net.minecraft.tileentity.ITickableTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.AxisAlignedBB;

public class GarageDoorTile extends TileEntity implements ITickableTileEntity {
    private float progress = -1;
    private float previous;

    public GarageDoorTile() {
        super(Registry.GARAGE_DOOR_TILE.get());
    }

    @Override
    public void tick() {
        if (!getBlockState().hasProperty(GarageDoorBlock.OPEN)) return;
        float target = getBlockState().getValue(GarageDoorBlock.OPEN) ? 1 : 0;
        if (progress < 0) progress = target;
        previous = progress;
        progress = target > progress ? Math.min(target, progress + 1F / 60) : Math.max(target, progress - 1F / 60);
    }

    public float progress(float partial) {
        if (progress < 0) return getBlockState().getValue(GarageDoorBlock.OPEN) ? 1 : 0;
        return previous + (progress - previous) * partial;
    }

    @Override
    public AxisAlignedBB getRenderBoundingBox() {
        return new AxisAlignedBB(worldPosition).inflate(7, 6, 7);
    }

    @Override
    public double getViewDistance() {
        return 128;
    }
}
