package com.example.scpfacility;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BlockItemUseContext;
import net.minecraft.item.ItemStack;
import net.minecraft.state.BooleanProperty;
import net.minecraft.state.StateContainer;
import net.minecraft.state.properties.BlockStateProperties;
import net.minecraft.util.Direction;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.shapes.ISelectionContext;
import net.minecraft.util.math.shapes.VoxelShape;
import net.minecraft.world.IBlockReader;
import net.minecraft.world.IWorld;
import net.minecraft.world.World;
import net.minecraft.world.server.ServerWorld;
import javax.annotation.Nullable;

/** A bed two blocks long. FACING points from the foot to the head. */
public class LongBlock extends Block {
    public static final BooleanProperty HEAD = BooleanProperty.create("head");
    private final VoxelShape shape;

    public LongBlock(Properties properties, int height) {
        super(properties);
        shape = Block.box(1, 0, 0, 15, height, 16);
        registerDefaultState(stateDefinition.any().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH)
                .setValue(HEAD, false));
    }

    @Override
    protected void createBlockStateDefinition(StateContainer.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.HORIZONTAL_FACING, HEAD);
    }

    @Override
    public boolean isPathfindable(BlockState state, IBlockReader world, BlockPos pos, net.minecraft.pathfinding.PathType type) {
        return false;
    }

    @Override
    public VoxelShape getShape(BlockState state, IBlockReader world, BlockPos pos, ISelectionContext context) {
        return shape;
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockItemUseContext context) {
        Direction facing = context.getHorizontalDirection();
        if (!context.getLevel().getBlockState(context.getClickedPos().relative(facing)).canBeReplaced(context)) return null;
        return defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, facing);
    }

    @Override
    public void setPlacedBy(World world, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        world.setBlock(pos.relative(state.getValue(BlockStateProperties.HORIZONTAL_FACING)), state.setValue(HEAD, true), 3);
        if (world instanceof ServerWorld) FacilityData.get((ServerWorld) world).addPoint(kind(), pos);
    }

    private String kind() {
        return getRegistryName().getPath().equals("bunk_bed") ? "bed" : "medbed";
    }

    private static BlockPos other(BlockState state, BlockPos pos) {
        Direction facing = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        return pos.relative(state.getValue(HEAD) ? facing.getOpposite() : facing);
    }

    @Override
    public BlockState updateShape(BlockState state, Direction side, BlockState neighbour, IWorld world, BlockPos pos,
            BlockPos neighbourPos) {
        if (neighbourPos.equals(other(state, pos)) && !neighbour.is(this)) return net.minecraft.block.Blocks.AIR.defaultBlockState();
        return state;
    }

    @Override
    public void onRemove(BlockState state, World world, BlockPos pos, BlockState next, boolean moving) {
        if (!next.is(this) && world instanceof ServerWorld) {
            FacilityData.get((ServerWorld) world).removePoint(kind(), state.getValue(HEAD) ? other(state, pos) : pos);
        }
        super.onRemove(state, world, pos, next, moving);
    }

    @Override
    public void playerWillDestroy(World world, BlockPos pos, BlockState state, PlayerEntity player) {
        // in creative the other half must not drop an item
        if (!world.isClientSide && player.isCreative() && state.getValue(HEAD)) {
            BlockPos foot = other(state, pos);
            if (world.getBlockState(foot).is(this)) world.setBlock(foot, net.minecraft.block.Blocks.AIR.defaultBlockState(), 35);
        }
        super.playerWillDestroy(world, pos, state, player);
    }
}
