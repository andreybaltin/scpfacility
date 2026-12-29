package com.example.scpfacility;

import net.minecraft.util.SoundCategory;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * The working day of the site, driven by the time of day of the world. Two shifts of twelve hours; the night
 * shift is smaller. An hour of the day lasts 50 seconds.
 */
@Mod.EventBusSubscriber(modid = ScpFacility.ID)
public class Schedule {
    public enum Activity { WORK, EAT, BRIEFING, REST, SLEEP }

    public static int hour(ServerWorld world) {
        return (int) ((world.getDayTime() / 1000 + 6) % 24);
    }

    /** One in three works at night. */
    public static boolean nightShift(NpcEntity npc) {
        return Math.floorMod(npc.getUUID().hashCode(), 3) == 0;
    }

    public static Activity staff(ServerWorld world, NpcEntity npc) {
        int hour = (hour(world) + (nightShift(npc) ? 12 : 0)) % 24;
        if (hour == 6 || hour == 12 || hour == 18) return Activity.EAT;
        if (hour == 7) return Activity.BRIEFING;
        if (hour >= 8 && hour < 18) return Activity.WORK;
        if (hour >= 19 && hour < 22 || hour == 5) return Activity.REST;
        return Activity.SLEEP;
    }

    /** Class-D: meals in the cell, a walk during the day, sleep at night. */
    public static Activity prisoner(ServerWorld world) {
        int hour = hour(world);
        if (hour == 7 || hour == 13 || hour == 18) return Activity.EAT;
        if (hour >= 22 || hour < 6) return Activity.SLEEP;
        return Activity.REST;
    }

    public static boolean testingHours(ServerWorld world) {
        int hour = hour(world);
        return hour >= 8 && hour < 17 && hour != 12;
    }

    private static final Map<ServerWorld, Integer> ANNOUNCED = new WeakHashMap<>();
    private static final int[] HOURS = {6, 7, 8, 12, 13, 18, 19, 22};

    /** The loudspeakers call out the parts of the day. */
    @SubscribeEvent
    public static void onTick(TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.world instanceof ServerWorld) || event.world.getGameTime() % 40 != 0) return;
        ServerWorld world = (ServerWorld) event.world;
        int hour = hour(world);
        Integer last = ANNOUNCED.put(world, hour);
        if (last == null || last == hour) return;
        FacilityData data = FacilityData.get(world);
        if (data.alarm() || data.points("job_eat").isEmpty()) return;
        for (int announced : HOURS) {
            if (announced != hour) continue;
            world.players().forEach(player -> {
                if (data.points("job_eat").stream().noneMatch(p -> p.distSqr(player.blockPosition()) < 200 * 200)) return;
                player.displayClientMessage(new TranslationTextComponent("message.scpfacility.hour" + hour), false);
                world.playSound(null, player.blockPosition(), net.minecraft.util.SoundEvents.NOTE_BLOCK_CHIME,
                        SoundCategory.BLOCKS, 1.0F, 1.0F);
            });
        }
    }
}
