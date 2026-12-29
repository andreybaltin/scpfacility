package com.example.scpfacility;

import net.minecraft.block.Block;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.item.BlockItemUseContext;
import net.minecraft.state.StateContainer;
import net.minecraft.state.properties.BlockStateProperties;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.Direction;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.shapes.ISelectionContext;
import net.minecraft.util.math.shapes.VoxelShape;
import net.minecraft.world.IBlockReader;

/** A static aircraft: one block holds it, the model around it is only for looks. */
public class VehicleBlock extends Block {
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 16, 16);
    private final String model;

    public VehicleBlock(String model, Properties properties) {
        super(properties);
        this.model = model;
        registerDefaultState(stateDefinition.any().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
    }

    public String model() { return model; }

    @Override
    protected void createBlockStateDefinition(StateContainer.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.HORIZONTAL_FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockItemUseContext context) {
        return defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, context.getHorizontalDirection());
    }

    @Override
    public void onPlace(BlockState state, net.minecraft.world.World world, BlockPos pos, BlockState old, boolean moving) {
        if (world instanceof net.minecraft.world.server.ServerWorld) {
            FacilityData.get((net.minecraft.world.server.ServerWorld) world).addPoint("vehicle", pos);
        }
    }

    @Override
    public void onRemove(BlockState state, net.minecraft.world.World world, BlockPos pos, BlockState next, boolean moving) {
        if (!state.is(next.getBlock()) && world instanceof net.minecraft.world.server.ServerWorld) {
            FacilityData.get((net.minecraft.world.server.ServerWorld) world).removePoint("vehicle", pos);
        }
        super.onRemove(state, world, pos, next, moving);
    }

    /** Getting in turns the parked block into a vehicle that drives. */
    @Override
    public net.minecraft.util.ActionResultType use(BlockState state, net.minecraft.world.World world, BlockPos pos,
            net.minecraft.entity.player.PlayerEntity player, net.minecraft.util.Hand hand, net.minecraft.util.math.BlockRayTraceResult hit) {
        if (player.isSecondaryUseActive()) return net.minecraft.util.ActionResultType.PASS;
        if (!world.isClientSide) {
            VehicleEntity vehicle = Creatures.VEHICLES.get(VehicleEntity.Model.valueOf(model.toUpperCase(java.util.Locale.ROOT))).get().create(world);
            float yaw = state.getValue(BlockStateProperties.HORIZONTAL_FACING).toYRot();
            world.removeBlock(pos, false);
            vehicle.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0);
            world.addFreshEntity(vehicle);
            player.startRiding(vehicle);
        }
        return net.minecraft.util.ActionResultType.sidedSuccess(world.isClientSide);
    }

    @Override
    public BlockRenderType getRenderShape(BlockState state) {
        return BlockRenderType.INVISIBLE;
    }

    @Override
    public VoxelShape getShape(BlockState state, IBlockReader world, BlockPos pos, ISelectionContext context) {
        return SHAPE;
    }

    @Override
    public boolean hasTileEntity(BlockState state) {
        return true;
    }

    @Override
    public TileEntity createTileEntity(BlockState state, IBlockReader world) {
        return new VehicleTile();
    }
}
