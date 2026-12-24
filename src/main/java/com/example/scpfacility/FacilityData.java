package com.example.scpfacility;

import net.minecraft.block.BlockState;
import net.minecraft.block.DoorBlock;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.nbt.ListNBT;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.server.ServerWorld;
import net.minecraft.world.storage.WorldSavedData;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;

/** Server-side state of one facility (one per dimension), saved with the world. */
public class FacilityData extends WorldSavedData {
    private static final String NAME = ScpFacility.ID + "_facility";
    public static final int MAX_DOORS = 200;

    /** Lower half of each linked door and its name, in linking order. */
    private final Map<BlockPos, String> doors = new LinkedHashMap<>();
    private boolean lights = true;
    private boolean alarm = false;
    private boolean lockdown = false;

    public FacilityData() {
        super(NAME);
    }

    public static FacilityData get(ServerWorld world) {
        return world.getDataStorage().computeIfAbsent(FacilityData::new, NAME);
    }

    public boolean lights() { return lights; }
    public boolean alarm() { return alarm; }
    public boolean lockdown() { return lockdown; }
    public int doorCount() { return doors.size(); }
    public Map<BlockPos, String> doors() { return doors; }

    public void setLights(boolean value) { lights = value; setDirty(); }
    public void setAlarm(boolean value) { alarm = value; setDirty(); }

    public boolean unlink(BlockPos pos) {
        boolean removed = doors.remove(pos) != null;
        if (removed) setDirty();
        return removed;
    }

    public boolean link(BlockPos pos, String name) {
        if (doors.size() >= MAX_DOORS) return false;
        doors.put(pos.immutable(), name);
        setDirty();
        return true;
    }

    /** Opens or closes one linked door if its chunk is loaded. */
    public boolean setDoor(ServerWorld world, BlockPos pos, boolean open) {
        if (!doors.containsKey(pos) || !world.hasChunkAt(pos)) return false;
        BlockState state = world.getBlockState(pos);
        if (!(state.getBlock() instanceof DoorBlock)) {
            unlink(pos);
            return false;
        }
        if (state.getValue(DoorBlock.OPEN) != open) {
            world.setBlock(pos, state.setValue(DoorBlock.OPEN, open), 10);
            world.levelEvent(null, open ? 1005 : 1011, pos, 0);
        }
        return true;
    }

    public void setDoors(ServerWorld world, boolean open) {
        for (BlockPos pos : new ArrayList<>(doors.keySet())) setDoor(world, pos, open);
    }

    public void setLockdown(ServerWorld world, boolean value) {
        lockdown = value;
        alarm = value;
        if (value) setDoors(world, false);
        setDirty();
    }

    @Override
    public void load(CompoundNBT tag) {
        doors.clear();
        // worlds saved by 0.3.0 and older
        for (long value : tag.getLongArray("doors")) doors.put(BlockPos.of(value), "");
        ListNBT list = tag.getList("doorList", 10);
        for (int i = 0; i < list.size(); i++) {
            CompoundNBT door = list.getCompound(i);
            doors.put(BlockPos.of(door.getLong("pos")), door.getString("name"));
        }
        lights = tag.getBoolean("lights");
        alarm = tag.getBoolean("alarm");
        lockdown = tag.getBoolean("lockdown");
    }

    @Override
    public CompoundNBT save(CompoundNBT tag) {
        ListNBT list = new ListNBT();
        doors.forEach((pos, name) -> {
            CompoundNBT door = new CompoundNBT();
            door.putLong("pos", pos.asLong());
            door.putString("name", name);
            list.add(door);
        });
        tag.put("doorList", list);
        tag.putBoolean("lights", lights);
        tag.putBoolean("alarm", alarm);
        tag.putBoolean("lockdown", lockdown);
        return tag;
    }
}
