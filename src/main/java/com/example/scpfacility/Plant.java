package com.example.scpfacility;

import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.server.ServerWorld;

/** The reactor and the power supply, and the samples the graphs are drawn from. */
public class Plant {
    public static final String[] SOURCES = {"main", "reserve", "diesel"};

    public static void tick(ServerWorld world) {
        FacilityData data = FacilityData.get(world);
        // the core warms towards what its power asks for; without cooling it overheats
        int target = data.reactorOn ? 200 + data.reactorPower * 5 + (data.cooling ? 0 : 500) : 20;
        if (data.reactorTemp != target) {
            data.reactorTemp += Integer.signum(target - data.reactorTemp) * Math.min(12, Math.abs(target - data.reactorTemp));
            data.setDirty();
        }
        if (data.reactorOn && data.reactorTemp > 900) {
            data.log("overheat");
            setReactor(data, false);
            data.alert = Alert.ORANGE;
            data.setAlarm(true);
        }
        if (world.getGameTime() % 600 == 0 && !data.points("job_eat").isEmpty()) {
            BlockPos centre = data.points("job_eat").iterator().next();
            if (!world.hasChunkAt(centre)) return;
            AxisAlignedBB around = new AxisAlignedBB(centre).inflate(250);
            data.sample(0, (int) world.getEntitiesOfClass(NpcEntity.class, around, NpcEntity::isWorking).size());
            data.sample(1, world.getEntitiesOfClass(AnomalyEntity.class, around, a -> a.home() == null).size());
            data.sample(2, data.reactorOn ? data.reactorTemp : 0);
        }
    }

    /** Without the reactor the main line is dead: the lights go out until another source is chosen. */
    static void setReactor(FacilityData data, boolean on) {
        data.reactorOn = on;
        data.log(on ? "reactor_on" : "reactor_off");
        if (data.source == 0) data.setLights(on);
        data.setDirty();
    }

    static void setSource(FacilityData data, int source) {
        data.source = source;
        data.setLights(source != 0 || data.reactorOn);
        data.log("power", new net.minecraft.util.text.TranslationTextComponent("power.scpfacility." + SOURCES[source]));
        data.setDirty();
    }
}
