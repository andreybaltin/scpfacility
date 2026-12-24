package com.example.scpfacility;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.item.BlockItemUseContext;
import net.minecraft.state.StateContainer;
import net.minecraft.state.properties.BlockStateProperties;
import net.minecraft.util.Direction;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.shapes.ISelectionContext;
import net.minecraft.util.math.shapes.VoxelShape;
import net.minecraft.world.IBlockReader;
import net.minecraft.world.server.ServerWorld;

/** A lamp on any surface. Emergency lamps light up with the alarm, the others with the facility lights. */
public class FixtureBlock extends SyncedBlock {
    private final boolean emergency;
    /** Distance the model stands out from its surface, in pixels, and its half width. */
    private final int depth;
    private final int half;

    public FixtureBlock(Properties properties, boolean emergency, int half, int depth) {
        super(properties, false);
        this.emergency = emergency;
        this.half = half;
        this.depth = depth;
        registerDefaultState(defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP));
    }

    @Override
    protected boolean active(ServerWorld world, BlockPos pos) {
        FacilityData data = FacilityData.get(world);
        return emergency ? data.alarm() : data.lights();
    }

    @Override
    protected void createBlockStateDefinition(StateContainer.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(BlockStateProperties.FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockItemUseContext context) {
        return defaultBlockState().setValue(BlockStateProperties.FACING, context.getClickedFace());
    }

    @Override
    public VoxelShape getShape(BlockState state, IBlockReader world, BlockPos pos, ISelectionContext context) {
        int a = 8 - half, b = 8 + half;
        switch (state.getValue(BlockStateProperties.FACING)) {
            case DOWN: return Block.box(a, 16 - depth, a, b, 16, b);
            case NORTH: return Block.box(a, a, 16 - depth, b, b, 16);
            case SOUTH: return Block.box(a, a, 0, b, b, depth);
            case WEST: return Block.box(16 - depth, a, a, 16, b, b);
            case EAST: return Block.box(0, a, a, depth, b, b);
            default: return Block.box(a, 0, a, b, depth, b);
        }
    }
}
