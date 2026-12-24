package com.example.scpfacility;

import net.minecraft.block.BlockState;
import net.minecraft.block.DoorBlock;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.server.ServerWorld;
import net.minecraft.world.storage.WorldSavedData;

import java.util.HashSet;
import java.util.Set;

/** Server-side state of one facility (one per dimension), saved with the world. */
public class FacilityData extends WorldSavedData {
    private static final String NAME = ScpFacility.ID + "_facility";

    private final Set<BlockPos> doors = new HashSet<>();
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

    public void setLights(boolean value) { lights = value; setDirty(); }
    public void setAlarm(boolean value) { alarm = value; setDirty(); }

    /** Adds or removes a door (lower half). Returns true if it is now linked. */
    public boolean toggleDoor(BlockPos pos) {
        boolean linked = !doors.remove(pos);
        if (linked) doors.add(pos.immutable());
        setDirty();
        return linked;
    }

    /** Opens or closes linked doors in loaded chunks; returns how many were reached. */
    public int setDoors(ServerWorld world, boolean open) {
        int reached = 0;
        for (BlockPos pos : new HashSet<>(doors)) {
            if (!world.hasChunkAt(pos)) continue;
            BlockState state = world.getBlockState(pos);
            if (!(state.getBlock() instanceof DoorBlock)) {
                doors.remove(pos);
                setDirty();
                continue;
            }
            world.setBlock(pos, state.setValue(DoorBlock.OPEN, open), 10);
            reached++;
        }
        return reached;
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
        for (long value : tag.getLongArray("doors")) doors.add(BlockPos.of(value));
        lights = tag.getBoolean("lights");
        alarm = tag.getBoolean("alarm");
        lockdown = tag.getBoolean("lockdown");
    }

    @Override
    public CompoundNBT save(CompoundNBT tag) {
        tag.putLongArray("doors", doors.stream().mapToLong(BlockPos::asLong).toArray());
        tag.putBoolean("lights", lights);
        tag.putBoolean("alarm", alarm);
        tag.putBoolean("lockdown", lockdown);
        return tag;
    }
}
