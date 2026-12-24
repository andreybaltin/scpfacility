package com.example.scpfacility;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.LivingEntity;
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
import net.minecraft.world.World;
import net.minecraft.world.server.ServerWorld;

/** A wall or ceiling camera, watched from the control panel. */
public class CameraBlock extends Block {
    public static final BooleanProperty HANGING = BlockStateProperties.HANGING;
    private static final VoxelShape SHAPE = Block.box(3, 3, 3, 13, 16, 13);

    public CameraBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(HANGING, false)
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateContainer.Builder<Block, BlockState> builder) {
        builder.add(HANGING, BlockStateProperties.HORIZONTAL_FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockItemUseContext context) {
        Direction face = context.getClickedFace();
        boolean wall = face.getAxis().isHorizontal();
        return defaultBlockState().setValue(HANGING, !wall).setValue(BlockStateProperties.HORIZONTAL_FACING,
                wall ? face : context.getHorizontalDirection().getOpposite());
    }

    @Override
    public void setPlacedBy(World world, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        if (world.isClientSide) return;
        String name = stack.hasCustomHoverName() ? stack.getHoverName().getString() : "";
        FacilityData.get((ServerWorld) world).addCamera(pos, name.length() > 40 ? name.substring(0, 40) : name);
    }

    @Override
    public void onRemove(BlockState state, World world, BlockPos pos, BlockState next, boolean moving) {
        if (state.is(next.getBlock())) return;
        if (world instanceof ServerWorld) FacilityData.get((ServerWorld) world).removeCamera(pos);
        super.onRemove(state, world, pos, next, moving);
    }

    /** A card of level 3 or higher opens the view right at the camera. */
    @Override
    public net.minecraft.util.ActionResultType use(BlockState state, World world, BlockPos pos,
            net.minecraft.entity.player.PlayerEntity player, net.minecraft.util.Hand hand, net.minecraft.util.math.BlockRayTraceResult hit) {
        if (hand != net.minecraft.util.Hand.MAIN_HAND || Cards.level(player) < 3) return net.minecraft.util.ActionResultType.PASS;
        if (!world.isClientSide) CameraView.start((net.minecraft.entity.player.ServerPlayerEntity) player, pos);
        return net.minecraft.util.ActionResultType.sidedSuccess(world.isClientSide);
    }

    @Override
    public VoxelShape getShape(BlockState state, IBlockReader world, BlockPos pos, ISelectionContext context) {
        return SHAPE;
    }
}
