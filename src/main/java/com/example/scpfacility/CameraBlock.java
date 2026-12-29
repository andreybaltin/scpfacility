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

    @Override
    public boolean hasTileEntity(BlockState state) {
        return true;
    }

    @Override
    public net.minecraft.tileentity.TileEntity createTileEntity(BlockState state, IBlockReader world) {
        return new CameraTile();
    }

    @Override
    public void onPlace(BlockState state, World world, BlockPos pos, BlockState old, boolean moving) {
        if (!world.isClientSide) world.getBlockTicks().scheduleTick(pos, this, 20);
    }

    /** Motion detector: a hostile anomaly in sight raises the alarm. */
    @Override
    public void tick(BlockState state, ServerWorld world, BlockPos pos, java.util.Random random) {
        world.getBlockTicks().scheduleTick(pos, this, 20);
        FacilityData data = FacilityData.get(world);
        if (data.alarm()) return;
        net.minecraft.util.math.vector.Vector3d lens = net.minecraft.util.math.vector.Vector3d.atCenterOf(pos);
        for (AnomalyEntity scp : world.getEntitiesOfClass(AnomalyEntity.class, new net.minecraft.util.math.AxisAlignedBB(pos).inflate(12),
                e -> e.isAlive() && e.home() == null && e.kind().hostile)) {
            net.minecraft.util.math.vector.Vector3d target = scp.getEyePosition(1);
            net.minecraft.util.math.vector.Vector3d from = lens.add(target.subtract(lens).normalize().scale(0.9));
            if (world.clip(new net.minecraft.util.math.RayTraceContext(from, target,
                    net.minecraft.util.math.RayTraceContext.BlockMode.VISUAL,
                    net.minecraft.util.math.RayTraceContext.FluidMode.NONE, scp)).getType()
                    != net.minecraft.util.math.RayTraceResult.Type.MISS) continue;
            data.setAlarm(true);
            data.report(scp.blockPosition());
            String name = data.cameras().getOrDefault(pos, "");
            net.minecraft.util.text.ITextComponent text = new net.minecraft.util.text.TranslationTextComponent(
                    "message.scpfacility.motion", scp.getDisplayName(), name.isEmpty() ? pos.getX() + " " + pos.getY() + " " + pos.getZ() : name);
            world.players().forEach(p -> p.displayClientMessage(text, false));
            return;
        }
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
