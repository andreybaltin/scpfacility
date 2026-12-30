package com.example.scpfacility;

import net.minecraft.block.BlockState;
import net.minecraft.state.properties.BlockStateProperties;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.server.ServerWorld;
import java.util.Random;

/** Announces alarm, lockdown and all-clear; repeats the warning every 30 seconds. */
public class LoudspeakerBlock extends FixtureBlock {
    public LoudspeakerBlock(Properties properties) {
        super(properties, true, 5, 13);
    }

    @Override
    public void tick(BlockState state, ServerWorld world, BlockPos pos, Random random) {
        FacilityData data = FacilityData.get(world);
        if (!data.points("speaker").contains(pos)) data.addPoint("speaker", pos);
        boolean on = data.alarm() || world.hasNeighborSignal(pos);
        boolean was = state.getValue(BlockStateProperties.LIT);
        if (on != was) world.setBlock(pos, state.setValue(BlockStateProperties.LIT, on), 2);
        if (on && (!was || world.getGameTime() / 20 % 30 == 0)) {
            world.playSound(null, pos, data.lockdown() ? Registry.ANNOUNCE_LOCKDOWN.get() : Registry.ANNOUNCE_ALARM.get(),
                    SoundCategory.BLOCKS, 2.5F, 1.0F);
        } else if (!on && was) {
            world.playSound(null, pos, Registry.ANNOUNCE_CLEAR.get(), SoundCategory.BLOCKS, 2.5F, 1.0F);
        }
        world.getBlockTicks().scheduleTick(pos, this, 20);
    }
}
