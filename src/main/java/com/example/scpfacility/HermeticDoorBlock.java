package com.example.scpfacility;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.DoorBlock;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.server.ServerWorld;

/** Heavy metal door: no opening by hand, and redstone is ignored during a lockdown. */
public class HermeticDoorBlock extends DoorBlock {
    public HermeticDoorBlock(Properties properties) {
        super(properties);
    }

    @Override
    public void neighborChanged(BlockState state, World world, BlockPos pos, Block block, BlockPos from, boolean moving) {
        if (world instanceof ServerWorld && FacilityData.get((ServerWorld) world).lockdown()) return;
        super.neighborChanged(state, world, pos, block, from, moving);
    }
}
