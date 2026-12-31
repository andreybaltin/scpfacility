package com.example.scpfacility;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.state.StateContainer;
import net.minecraft.state.properties.BlockStateProperties;
import net.minecraft.util.SoundCategory;
import net.minecraft.particles.RedstoneParticleData;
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

    protected boolean active(ServerWorld world, BlockPos pos) {
        FacilityData data = FacilityData.get(world);
        return siren ? data.alarm() || world.hasNeighborSignal(pos) : data.lights();
    }

    @Override
    public void tick(BlockState state, ServerWorld world, BlockPos pos, Random random) {
        boolean on = active(world, pos);
        if (state.getValue(BlockStateProperties.LIT) != on) {
            world.setBlock(pos, state.setValue(BlockStateProperties.LIT, on), 2);
        }
        // the wail lasts just under 3 s, so start it every third second
        FacilityData data = FacilityData.get(world);
        // first the voice says what has happened, only then the sirens wail
        if (siren && on && world.getGameTime() / 20 % 4 == 0 && !(data.alarm() && data.voiceSpeaking(world.getGameTime()))) {
            world.playSound(null, pos, Registry.SIREN_SOUND.get(), SoundCategory.BLOCKS, 4.0F, 1.0F);
        }
        world.getBlockTicks().scheduleTick(pos, this, 20);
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
