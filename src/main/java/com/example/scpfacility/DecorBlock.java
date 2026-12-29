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

/** Furniture and equipment that faces the player who placed it. The model front is north. */
public class DecorBlock extends Block {
    private final VoxelShape[] shapes = new VoxelShape[4];

    /** Bounds in pixels for the north facing model. */
    public DecorBlock(Properties properties, int x1, int y1, int z1, int x2, int y2, int z2) {
        super(properties);
        shapes[Direction.NORTH.get2DDataValue()] = Block.box(x1, y1, z1, x2, y2, z2);
        shapes[Direction.SOUTH.get2DDataValue()] = Block.box(16 - x2, y1, 16 - z2, 16 - x1, y2, 16 - z1);
        shapes[Direction.EAST.get2DDataValue()] = Block.box(16 - z2, y1, x1, 16 - z1, y2, x2);
        shapes[Direction.WEST.get2DDataValue()] = Block.box(z1, y1, 16 - x2, z2, y2, 16 - x1);
        registerDefaultState(stateDefinition.any().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateContainer.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.HORIZONTAL_FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockItemUseContext context) {
        return defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,
                context.getHorizontalDirection().getOpposite());
    }

    @Override
    public boolean isPathfindable(BlockState state, IBlockReader world, BlockPos pos, net.minecraft.pathfinding.PathType type) {
        return false;
    }

    @Override
    public VoxelShape getShape(BlockState state, IBlockReader world, BlockPos pos, ISelectionContext context) {
        return shapes[state.getValue(BlockStateProperties.HORIZONTAL_FACING).get2DDataValue()];
    }
}
