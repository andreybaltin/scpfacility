package com.example.scpfacility;

import net.minecraft.block.Block;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.material.PushReaction;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BlockItemUseContext;
import net.minecraft.item.ItemStack;
import net.minecraft.state.BooleanProperty;
import net.minecraft.state.IntegerProperty;
import net.minecraft.state.StateContainer;
import net.minecraft.state.properties.BlockStateProperties;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ActionResultType;
import net.minecraft.util.Direction;
import net.minecraft.util.Hand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.BlockRayTraceResult;
import net.minecraft.util.math.shapes.ISelectionContext;
import net.minecraft.util.math.shapes.VoxelShape;
import net.minecraft.util.math.shapes.VoxelShapes;
import net.minecraft.world.IBlockReader;
import net.minecraft.world.World;
import net.minecraft.world.server.ServerWorld;

/** A 3x3 sliding gate. The bottom middle part (X=1, Y=0) holds the animation. */
public class BlastDoorBlock extends Block {
    public static final IntegerProperty X = IntegerProperty.create("x", 0, 2);
    public static final IntegerProperty Y = IntegerProperty.create("y", 0, 2);
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    private static final VoxelShape ALONG_X = Block.box(0, 0, 5, 16, 16, 11);
    private static final VoxelShape ALONG_Z = Block.box(5, 0, 0, 11, 16, 16);

    public BlastDoorBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(X, 1).setValue(Y, 0).setValue(OPEN, false)
                .setValue(POWERED, false).setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateContainer.Builder<Block, BlockState> builder) {
        builder.add(X, Y, OPEN, POWERED, BlockStateProperties.HORIZONTAL_FACING);
    }

    public static BlockPos controller(BlockState state, BlockPos pos) {
        Direction right = state.getValue(BlockStateProperties.HORIZONTAL_FACING).getClockWise();
        return pos.relative(right, 1 - state.getValue(X)).below(state.getValue(Y));
    }

    private static BlockPos part(BlockState state, BlockPos controller, int x, int y) {
        return controller.relative(state.getValue(BlockStateProperties.HORIZONTAL_FACING).getClockWise(), x - 1).above(y);
    }

    @Override
    public BlockState getStateForPlacement(BlockItemUseContext context) {
        BlockState state = defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,
                context.getHorizontalDirection().getOpposite());
        for (int x = 0; x < 3; x++) {
            for (int y = 0; y < 3; y++) {
                BlockPos at = part(state, context.getClickedPos(), x, y);
                if (at.getY() > 255 || !context.getLevel().getBlockState(at).canBeReplaced(context)) return null;
            }
        }
        return state;
    }

    @Override
    public void setPlacedBy(World world, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        if (world.isClientSide) return;
        for (int x = 0; x < 3; x++) {
            for (int y = 0; y < 3; y++) {
                if (x != 1 || y != 0) world.setBlock(part(state, pos, x, y), state.setValue(X, x).setValue(Y, y), 3);
            }
        }
        String name = stack.hasCustomHoverName() ? stack.getHoverName().getString() : "";
        FacilityData.get((ServerWorld) world).link(pos, name.length() > 40 ? name.substring(0, 40) : name);
    }

    @Override
    public void onRemove(BlockState state, World world, BlockPos pos, BlockState next, boolean moving) {
        if (state.is(next.getBlock())) return;
        BlockPos base = controller(state, pos);
        for (int x = 0; x < 3; x++) {
            for (int y = 0; y < 3; y++) {
                BlockPos at = part(state, base, x, y);
                BlockState other = world.getBlockState(at);
                if (other.is(this) && controller(other, at).equals(base)) world.setBlock(at, net.minecraft.block.Blocks.AIR.defaultBlockState(), 35);
            }
        }
        if (world instanceof ServerWorld && pos.equals(base)) FacilityData.get((ServerWorld) world).unlink(base);
        super.onRemove(state, world, pos, next, moving);
    }

    @Override
    public void playerWillDestroy(World world, BlockPos pos, BlockState state, PlayerEntity player) {
        BlockPos base = controller(state, pos);
        if (!world.isClientSide && !base.equals(pos)) world.destroyBlock(base, !player.isCreative());
        super.playerWillDestroy(world, pos, state, player);
    }

    public static void setOpen(ServerWorld world, BlockPos base, boolean open) {
        BlockState state = world.getBlockState(base);
        if (!(state.getBlock() instanceof BlastDoorBlock) || state.getValue(OPEN) == open) return;
        for (int x = 0; x < 3; x++) {
            for (int y = 0; y < 3; y++) {
                BlockPos at = part(state, base, x, y);
                BlockState other = world.getBlockState(at);
                if (other.getBlock() == state.getBlock()) world.setBlock(at, other.setValue(OPEN, open), 18);
            }
        }
        world.playSound(null, base.above(), Registry.DOOR_SOUND.get(), SoundCategory.BLOCKS, 2.0F, open ? 1.0F : 0.85F);
    }

    @Override
    public void neighborChanged(BlockState state, World world, BlockPos pos, Block block, BlockPos from, boolean moving) {
        if (!(world instanceof ServerWorld) || FacilityData.get((ServerWorld) world).lockdown()) return;
        BlockPos base = controller(state, pos);
        BlockState root = world.getBlockState(base);
        if (!root.is(this)) return;
        boolean powered = false;
        for (int x = 0; x < 3; x++) {
            for (int y = 0; y < 3; y++) powered |= world.hasNeighborSignal(part(root, base, x, y));
        }
        if (powered != root.getValue(POWERED)) {
            world.setBlock(base, root.setValue(POWERED, powered), 18);
            setOpen((ServerWorld) world, base, powered);
        }
    }

    @Override
    public ActionResultType use(BlockState state, World world, BlockPos pos, PlayerEntity player,
                                Hand hand, BlockRayTraceResult hit) {
        if (!world.isClientSide) {
            if (Network.hasKeycard(player)) {
                setOpen((ServerWorld) world, controller(state, pos), !state.getValue(OPEN));
            } else {
                player.displayClientMessage(new net.minecraft.util.text.TranslationTextComponent("message.scpfacility.denied"), true);
            }
        }
        return ActionResultType.sidedSuccess(world.isClientSide);
    }

    private static VoxelShape slab(BlockState state) {
        return state.getValue(BlockStateProperties.HORIZONTAL_FACING).getAxis() == Direction.Axis.Z ? ALONG_X : ALONG_Z;
    }

    @Override
    public VoxelShape getShape(BlockState state, IBlockReader world, BlockPos pos, ISelectionContext context) {
        return slab(state);
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, IBlockReader world, BlockPos pos, ISelectionContext context) {
        return state.getValue(OPEN) ? VoxelShapes.empty() : slab(state);
    }

    @Override
    public BlockRenderType getRenderShape(BlockState state) {
        return BlockRenderType.INVISIBLE;
    }

    @Override
    public PushReaction getPistonPushReaction(BlockState state) {
        return PushReaction.BLOCK;
    }

    @Override
    public boolean hasTileEntity(BlockState state) {
        return state.getValue(X) == 1 && state.getValue(Y) == 0;
    }

    @Override
    public TileEntity createTileEntity(BlockState state, IBlockReader world) {
        return new BlastDoorTile();
    }
}
