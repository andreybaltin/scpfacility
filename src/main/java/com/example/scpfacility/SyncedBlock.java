package com.example.scpfacility;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.state.StateContainer;
import net.minecraft.state.properties.BlockStateProperties;
import net.minecraft.util.SoundCategory;
import net.minecraft.particles.RedstoneParticleData;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.shapes.ISelectionContext;
import net.minecraft.util.math.shapes.VoxelShape;
import net.minecraft.util.math.shapes.VoxelShapes;
import net.minecraft.world.IBlockReader;
import net.minecraft.world.World;
import net.minecraft.world.server.ServerWorld;

import java.util.Random;

/** A lamp or siren that follows the facility state once a second (also after chunk reload). */
public class SyncedBlock extends Block {
    private static final VoxelShape SIREN_SHAPE = VoxelShapes.or(
            Block.box(2, 0, 2, 14, 4, 14), Block.box(4, 4, 4, 12, 13, 12));

    private final boolean siren;

    public SyncedBlock(Properties properties, boolean siren) {
        super(properties);
        this.siren = siren;
        registerDefaultState(stateDefinition.any().setValue(BlockStateProperties.LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateContainer.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.LIT);
    }

    @Override
    public void onPlace(BlockState state, World world, BlockPos pos, BlockState old, boolean moving) {
        if (!world.isClientSide) world.getBlockTicks().scheduleTick(pos, this, 1);
    }

    @Override
    public void tick(BlockState state, ServerWorld world, BlockPos pos, Random random) {
        FacilityData data = FacilityData.get(world);
        boolean on = siren ? data.alarm() || world.hasNeighborSignal(pos) : data.lights();
        if (state.getValue(BlockStateProperties.LIT) != on) {
            world.setBlock(pos, state.setValue(BlockStateProperties.LIT, on), 2);
        }
        // the wail lasts just under 3 s, so start it every third second
        if (siren && on && world.getGameTime() / 20 % 3 == 0) {
            world.playSound(null, pos, Registry.SIREN_SOUND.get(), SoundCategory.BLOCKS, 4.0F, 1.0F);
        }
        world.getBlockTicks().scheduleTick(pos, this, 20);
    }

    @Override
    public VoxelShape getShape(BlockState state, IBlockReader world, BlockPos pos, ISelectionContext context) {
        return siren ? SIREN_SHAPE : VoxelShapes.block();
    }

    @Override
    public void animateTick(BlockState state, World world, BlockPos pos, Random random) {
        if (!siren || !state.getValue(BlockStateProperties.LIT)) return;
        for (int i = 0; i < 4; i++) {
            world.addParticle(new RedstoneParticleData(1.0F, 0.05F, 0.05F, 1.0F),
                    pos.getX() + random.nextDouble(), pos.getY() + 0.5 + random.nextDouble() * 0.6,
                    pos.getZ() + random.nextDouble(), 0, 0, 0);
        }
    }
}
