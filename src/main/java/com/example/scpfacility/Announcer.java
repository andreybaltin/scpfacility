package com.example.scpfacility;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.server.ServerWorld;
import java.util.ArrayList;

/** Speaks through every loaded loudspeaker; without any, straight to the players on the site. */
public class Announcer {
    private static final java.util.Map<ServerWorld, Boolean> ALARMED = new java.util.WeakHashMap<>();

    /** Every second: announces a new alarm at once, repeats it, and says when it is over. */
    public static void alarm(ServerWorld world) {
        FacilityData data = FacilityData.get(world);
        boolean on = data.alarm();
        Boolean was = ALARMED.put(world, on);
        if (on) {
            long now = world.getGameTime();
            if (data.alarmSince < 0 || Math.floorMod(now - data.alarmSince, (long) FacilityData.REPEAT) < 20) {
                if (data.alarmSince < 0) data.alarmSince = now;
                play(world, data.lockdown() ? Registry.ANNOUNCE_LOCKDOWN.get()
                        : data.alert == Alert.EVAC ? Registry.voice("voice_evac")
                        : data.alert == Alert.RED ? Registry.voice("voice_red") : Registry.ANNOUNCE_ALARM.get());
            }
        } else if (Boolean.TRUE.equals(was)) {
            play(world, Registry.ANNOUNCE_CLEAR.get());
        }
    }

    public static void play(ServerWorld world, SoundEvent sound) {
        FacilityData data = FacilityData.get(world);
        boolean spoken = false;
        for (BlockPos pos : new ArrayList<>(data.points("speaker"))) {
            if (!world.hasChunkAt(pos)) continue;
            if (!(world.getBlockState(pos).getBlock() instanceof LoudspeakerBlock)) {
                data.removePoint("speaker", pos);
                continue;
            }
            world.playSound(null, pos, sound, SoundCategory.BLOCKS, 2.5F, 1.0F);
            spoken = true;
        }
        if (spoken) return;
        for (PlayerEntity player : world.players()) {
            if (data.points("job_eat").stream().anyMatch(p -> p.distSqr(player.blockPosition()) < 200 * 200)) {
                world.playSound(null, player.blockPosition(), sound, SoundCategory.BLOCKS, 1.0F, 1.0F);
            }
        }
    }
}
