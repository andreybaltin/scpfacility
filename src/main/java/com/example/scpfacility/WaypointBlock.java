package com.example.scpfacility;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.shapes.ISelectionContext;
import net.minecraft.util.math.shapes.VoxelShape;
import net.minecraft.util.math.shapes.VoxelShapes;
import net.minecraft.world.IBlockReader;
import net.minecraft.world.World;
import net.minecraft.world.server.ServerWorld;

/** A flat floor plate that tells the staff where to go. */
public class WaypointBlock extends Block {
    private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 1, 15);
    private final String kind;

    public WaypointBlock(String kind, Properties properties) {
        super(properties);
        this.kind = kind;
    }

    @Override
    public void onPlace(BlockState state, World world, BlockPos pos, BlockState old, boolean moving) {
        if (world instanceof ServerWorld) FacilityData.get((ServerWorld) world).addPoint(kind, pos);
    }

    @Override
    public void onRemove(BlockState state, World world, BlockPos pos, BlockState next, boolean moving) {
        if (!state.is(next.getBlock()) && world instanceof ServerWorld) FacilityData.get((ServerWorld) world).removePoint(kind, pos);
        super.onRemove(state, world, pos, next, moving);
    }

    @Override
    public VoxelShape getShape(BlockState state, IBlockReader world, BlockPos pos, ISelectionContext context) {
        return SHAPE;
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, IBlockReader world, BlockPos pos, ISelectionContext context) {
        return VoxelShapes.empty();
    }
}
