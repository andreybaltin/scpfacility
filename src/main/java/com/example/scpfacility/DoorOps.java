package com.example.scpfacility;

import net.minecraft.block.BlockState;
import net.minecraft.block.DoorBlock;
import net.minecraft.state.properties.DoubleBlockHalf;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.server.ServerWorld;

/** Common handling of ordinary two-block doors and the 3x3 gate. */
public class DoorOps {
    /** The position a door is stored under, or null if there is no door here. */
    public static BlockPos base(World world, BlockPos pos) {
        BlockState state = world.getBlockState(pos);
        if (state.getBlock() instanceof BlastDoorBlock) return BlastDoorBlock.controller(state, pos);
        if (state.getBlock() instanceof GarageDoorBlock) return GarageDoorBlock.controller(state, pos);
        if (!(state.getBlock() instanceof DoorBlock)) return null;
        return state.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER ? pos.below() : pos;
    }

    public static boolean isOpen(BlockState state) {
        if (state.getBlock() instanceof BlastDoorBlock) return state.getValue(BlastDoorBlock.OPEN);
        if (state.getBlock() instanceof GarageDoorBlock) return state.getValue(GarageDoorBlock.OPEN);
        return state.getBlock() instanceof DoorBlock && state.getValue(DoorBlock.OPEN);
    }

    public static void setOpen(ServerWorld world, BlockPos base, boolean open) {
        BlockState state = world.getBlockState(base);
        if (state.getBlock() instanceof GarageDoorBlock) {
            GarageDoorBlock.setOpen(world, base, open);
        } else if (state.getBlock() instanceof BlastDoorBlock) {
            BlastDoorBlock.setOpen(world, base, open);
        } else if (state.getBlock() instanceof DoorBlock && state.getValue(DoorBlock.OPEN) != open) {
            world.setBlock(base, state.setValue(DoorBlock.OPEN, open), 10);
            world.levelEvent(null, open ? 1005 : 1011, base, 0);
        }
    }
}
