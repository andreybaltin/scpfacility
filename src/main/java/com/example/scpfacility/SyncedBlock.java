package com.example.scpfacility;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.state.StateContainer;
import net.minecraft.state.properties.BlockStateProperties;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.server.ServerWorld;

import java.util.Random;

/** A lamp or siren that follows the facility state once a second (also after chunk reload). */
public class SyncedBlock extends Block {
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
        boolean on = siren ? data.alarm() : data.lights();
        if (state.getValue(BlockStateProperties.LIT) != on) {
            world.setBlock(pos, state.setValue(BlockStateProperties.LIT, on), 2);
        }
        if (siren && on) {
            world.playSound(null, pos, SoundEvents.NOTE_BLOCK_BELL, SoundCategory.BLOCKS, 2.0F, 0.6F);
        }
        world.getBlockTicks().scheduleTick(pos, this, 20);
    }
}
