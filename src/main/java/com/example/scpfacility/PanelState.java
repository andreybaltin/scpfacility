package com.example.scpfacility;

import net.minecraft.network.PacketBuffer;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.List;

/** Server to client: what the control panel shows. */
public class PanelState {
    public static class Door {
        public final BlockPos pos;
        public final String name;
        public final boolean open;
        public final boolean loaded;

        public Door(BlockPos pos, String name, boolean open, boolean loaded) {
            this.pos = pos;
            this.name = name;
            this.open = open;
            this.loaded = loaded;
        }
    }

    public static class Camera {
        public final BlockPos pos;
        public final String name;

        public Camera(BlockPos pos, String name) {
            this.pos = pos;
            this.name = name;
        }
    }

    public final List<Camera> cameras = new ArrayList<>();
    public BlockPos console;
    public boolean openScreen;
    public boolean lights;
    public boolean alarm;
    public boolean lockdown;
    public final List<Door> doors = new ArrayList<>();

    static final String[] STATS = {"guard", "mtf", "scientist", "medic", "engineer", "mechanic", "class_d", "working", "away",
            "contained", "loose", "damage", "alarms", "lockdowns", "breaches", "deaths", "missions_done", "missions_failed"};
    public final int[] stats = new int[STATS.length];
    /** Per mission type: 0 ready, -1 gathering, otherwise seconds until the team is back. */
    public final int[] missions = new int[Missions.Type.values().length];
    public int hour;

    public void write(PacketBuffer buf) {
        for (int value : stats) buf.writeVarInt(value);
        for (int value : missions) buf.writeVarInt(value);
        buf.writeVarInt(hour);
        buf.writeBlockPos(console);
        buf.writeBoolean(openScreen);
        buf.writeBoolean(lights);
        buf.writeBoolean(alarm);
        buf.writeBoolean(lockdown);
        buf.writeVarInt(doors.size());
        for (Door door : doors) {
            buf.writeBlockPos(door.pos);
            buf.writeUtf(door.name, 64);
            buf.writeBoolean(door.open);
            buf.writeBoolean(door.loaded);
        }
        buf.writeVarInt(cameras.size());
        for (Camera camera : cameras) {
            buf.writeBlockPos(camera.pos);
            buf.writeUtf(camera.name, 64);
        }
    }

    public static PanelState read(PacketBuffer buf) {
        PanelState state = new PanelState();
        for (int i = 0; i < state.stats.length; i++) state.stats[i] = buf.readVarInt();
        for (int i = 0; i < state.missions.length; i++) state.missions[i] = buf.readVarInt();
        state.hour = buf.readVarInt();
        state.console = buf.readBlockPos();
        state.openScreen = buf.readBoolean();
        state.lights = buf.readBoolean();
        state.alarm = buf.readBoolean();
        state.lockdown = buf.readBoolean();
        int count = Math.min(buf.readVarInt(), FacilityData.MAX_DOORS);
        for (int i = 0; i < count; i++) {
            state.doors.add(new Door(buf.readBlockPos(), buf.readUtf(64), buf.readBoolean(), buf.readBoolean()));
        }
        int seen = Math.min(buf.readVarInt(), FacilityData.MAX_DOORS);
        for (int i = 0; i < seen; i++) state.cameras.add(new Camera(buf.readBlockPos(), buf.readUtf(64)));
        return state;
    }
}
