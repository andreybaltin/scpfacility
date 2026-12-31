package com.example.scpfacility;

import net.minecraft.nbt.CompoundNBT;
import net.minecraft.nbt.ListNBT;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.server.ServerWorld;
import net.minecraft.world.storage.WorldSavedData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/** Server-side state of one facility (one per dimension), saved with the world. */
public class FacilityData extends WorldSavedData {
    private static final String NAME = ScpFacility.ID + "_facility";
    public static final int MAX_DOORS = 500;

    /** Lower half of each linked door and its name, in linking order. */
    private final Map<BlockPos, String> doors = new LinkedHashMap<>();
    private final Map<BlockPos, String> cameras = new LinkedHashMap<>();
    /** Doors opened with the code during a lockdown, with the game time when they shut again. */
    private final Map<BlockPos, Long> granted = new HashMap<>();
    /** Card level a door needs; doors not listed need level 1. */
    private final Map<BlockPos, Integer> levels = new HashMap<>();
    /** Waypoints and vehicles, by kind. */
    private final Map<String, java.util.Set<BlockPos>> points = new HashMap<>();
    /** Blocks destroyed by explosions or monsters, waiting for an engineer. */
    private final Map<BlockPos, net.minecraft.block.BlockState> damage = new LinkedHashMap<>();
    /** Counters shown on the control panel. */
    private final Map<String, Integer> stats = new HashMap<>();
    final java.util.List<Missions.Mission> missions = new ArrayList<>();
    int nextMission = 1;
    Alert alert = Alert.GREEN;
    boolean reactorOn = true, cooling = true;
    int reactorPower = 80, reactorTemp = 600, source;
    int research;
    final Map<String, Integer> studied = new HashMap<>();
    Experiments.Running experiment;
    /** The newest entries first: {"hour", "key", "args"} with the arguments as JSON text. */
    final java.util.ArrayDeque<CompoundNBT> journal = new java.util.ArrayDeque<>();
    final int[][] history = new int[3][24];
    /** Rooms of the built base: floor, x1, z1, x2, z2 and the name, for the map. */
    final java.util.List<String> rooms = new ArrayList<>();
    private long hourOffsetTime;

    void log(String key, net.minecraft.util.text.ITextComponent... args) {
        CompoundNBT entry = new CompoundNBT();
        entry.putInt("hour", (int) ((hourOffsetTime / 1000 + 6) % 24));
        entry.putString("key", key);
        ListNBT list = new ListNBT();
        for (net.minecraft.util.text.ITextComponent arg : args) {
            list.add(net.minecraft.nbt.StringNBT.valueOf(net.minecraft.util.text.ITextComponent.Serializer.toJson(arg)));
        }
        entry.put("args", list);
        journal.addFirst(entry);
        while (journal.size() > 60) journal.removeLast();
        setDirty();
    }

    void clock(long dayTime) {
        hourOffsetTime = dayTime;
    }

    void sample(int series, int value) {
        System.arraycopy(history[series], 1, history[series], 0, history[series].length - 1);
        history[series][history[series].length - 1] = value;
        setDirty();
    }
    private String code = "0000";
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

    public int level(BlockPos pos) { return levels.getOrDefault(pos, 1); }

    public void setLevel(BlockPos pos, int level) {
        levels.put(pos.immutable(), level);
        setDirty();
    }

    public Map<BlockPos, String> cameras() { return cameras; }
    public boolean codeMatches(String entered) { return code.equals(entered); }

    public boolean setCode(String value) {
        if (!value.matches("[0-9]{4,8}")) return false;
        code = value;
        setDirty();
        return true;
    }

    public java.util.Set<BlockPos> points(String kind) {
        return points.getOrDefault(kind, java.util.Collections.emptySet());
    }

    public void addPoint(String kind, BlockPos pos) {
        points.computeIfAbsent(kind, k -> new java.util.LinkedHashSet<>()).add(pos.immutable());
        setDirty();
    }

    public void removePoint(String kind, BlockPos pos) {
        java.util.Set<BlockPos> set = points.get(kind);
        if (set != null && set.remove(pos)) setDirty();
    }

    public Map<BlockPos, net.minecraft.block.BlockState> damage() { return damage; }

    public void addDamage(BlockPos pos, net.minecraft.block.BlockState state) {
        if (damage.size() < 4000) {
            damage.put(pos.immutable(), state);
            setDirty();
        }
    }

    public void repaired(BlockPos pos) {
        if (damage.remove(pos) != null) setDirty();
    }

    public void addCamera(BlockPos pos, String name) {
        if (cameras.size() >= MAX_DOORS) return;
        cameras.put(pos.immutable(), name);
        setDirty();
    }

    public void removeCamera(BlockPos pos) {
        if (cameras.remove(pos) != null) setDirty();
    }

    public void grant(ServerWorld world, BlockPos pos) {
        granted.put(pos.immutable(), world.getGameTime() + 100);
        DoorOps.setOpen(world, pos, true);
    }

    /** Shuts every linked door that was opened during a lockdown without the code. */
    public void enforce(ServerWorld world) {
        if (!lockdown) return;
        granted.values().removeIf(until -> until <= world.getGameTime());
        for (BlockPos pos : doors.keySet()) {
            if (!granted.containsKey(pos) && world.hasChunkAt(pos) && DoorOps.isOpen(world.getBlockState(pos))) {
                DoorOps.setOpen(world, pos, false);
            }
        }
    }

    public void setLights(boolean value) { lights = value; setDirty(); }
    /** Where an anomaly was last seen loose: the security goes there. */
    private BlockPos breach;

    public BlockPos breach() { return breach; }

    public void report(BlockPos pos) { breach = pos.immutable(); }

    void resetStats() {
        stats.clear();
        journal.clear();
        setDirty();
    }

    public int stat(String key) {
        return stats.getOrDefault(key, 0);
    }

    public void count(String key) {
        stats.merge(key, 1, Integer::sum);
        setDirty();
    }

    /** Game time the running alarm began, -1 until the announcement has started. */
    long alarmSince = -1;
    /** Ticks a voice takes: the sirens wait, and pause again whenever it is repeated. */
    static final int VOICE = 210, REPEAT = 600;

    boolean voiceSpeaking(long now) {
        return alarmSince < 0 || Math.floorMod(now - alarmSince, (long) REPEAT) < VOICE;
    }

    public void setAlarm(boolean value) {
        if (value && !alarm) count("alarms");
        if (value != alarm) {
            alarmSince = -1;
            log(value ? "alarm" : "clear");
        }
        if (!value) alert = Alert.GREEN;
        else if (alert.ordinal() < Alert.ORANGE.ordinal()) alert = Alert.ORANGE;
        alarm = value;
        if (!value) breach = null;
        setDirty();
    }

    public boolean unlink(BlockPos pos) {
        levels.remove(pos);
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
        if (DoorOps.base(world, pos) == null) {
            unlink(pos);
            return false;
        }
        DoorOps.setOpen(world, pos, open);
        return true;
    }

    public void setDoors(ServerWorld world, boolean open) {
        // "open all" never opens the anomaly chambers: those are opened one by one
        for (BlockPos pos : new ArrayList<>(doors.keySet())) {
            if (!open || !CellZones.isAnomalyDoor(world, pos)) setDoor(world, pos, open);
        }
    }

    public void setLockdown(ServerWorld world, boolean value) {
        if (value && !lockdown) count("lockdowns");
        if (value != lockdown) alarmSince = -1;
        lockdown = value;
        granted.clear();
        alarm = value;
        alert = value ? Alert.LOCKDOWN : Alert.GREEN;
        log(value ? "lockdown" : "clear");
        if (value) setDoors(world, false);
        setDirty();
    }

    @Override
    public void load(CompoundNBT tag) {
        doors.clear();
        levels.clear();
        // worlds saved by 0.3.0 and older
        for (long value : tag.getLongArray("doors")) doors.put(BlockPos.of(value), "");
        ListNBT list = tag.getList("doorList", 10);
        for (int i = 0; i < list.size(); i++) {
            CompoundNBT door = list.getCompound(i);
            doors.put(BlockPos.of(door.getLong("pos")), door.getString("name"));
            if (door.contains("level")) levels.put(BlockPos.of(door.getLong("pos")), door.getInt("level"));
        }
        cameras.clear();
        ListNBT seen = tag.getList("cameras", 10);
        for (int i = 0; i < seen.size(); i++) {
            CompoundNBT camera = seen.getCompound(i);
            cameras.put(BlockPos.of(camera.getLong("pos")), camera.getString("name"));
        }
        points.clear();
        CompoundNBT kinds = tag.getCompound("points");
        for (String kind : kinds.getAllKeys()) {
            for (long value : kinds.getLongArray(kind)) addPoint(kind, BlockPos.of(value));
        }
        damage.clear();
        ListNBT broken = tag.getList("damage", 10);
        for (int i = 0; i < broken.size(); i++) {
            CompoundNBT entry = broken.getCompound(i);
            damage.put(BlockPos.of(entry.getLong("pos")), net.minecraft.nbt.NBTUtil.readBlockState(entry.getCompound("state")));
        }
        alert = Alert.values()[Math.floorMod(tag.getInt("alert"), Alert.values().length)];
        if (tag.contains("reactorOn")) {
            reactorOn = tag.getBoolean("reactorOn");
            cooling = tag.getBoolean("cooling");
            reactorPower = tag.getInt("reactorPower");
            reactorTemp = tag.getInt("reactorTemp");
            source = Math.floorMod(tag.getInt("source"), 3);
        }
        research = tag.getInt("points");
        studied.clear();
        for (String key : tag.getCompound("studied").getAllKeys()) studied.put(key, tag.getCompound("studied").getInt(key));
        experiment = tag.contains("experiment") ? Experiments.Running.load(tag.getCompound("experiment")) : null;
        journal.clear();
        ListNBT entries = tag.getList("journal", 10);
        for (int i = 0; i < entries.size(); i++) journal.add(entries.getCompound(i));
        for (int i = 0; i < history.length; i++) {
            int[] saved = tag.getIntArray("history" + i);
            if (saved.length == history[i].length) System.arraycopy(saved, 0, history[i], 0, saved.length);
        }
        rooms.clear();
        ListNBT plan = tag.getList("rooms", 8);
        for (int i = 0; i < plan.size(); i++) rooms.add(plan.getString(i));
        stats.clear();
        CompoundNBT counters = tag.getCompound("stats");
        for (String key : counters.getAllKeys()) stats.put(key, counters.getInt(key));
        missions.clear();
        ListNBT going = tag.getList("missions", 10);
        for (int i = 0; i < going.size(); i++) missions.add(Missions.Mission.load(going.getCompound(i)));
        nextMission = Math.max(1, tag.getInt("nextMission"));
        if (tag.contains("code")) code = tag.getString("code");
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
            door.putInt("level", level(pos));
            list.add(door);
        });
        tag.put("doorList", list);
        ListNBT seen = new ListNBT();
        cameras.forEach((pos, name) -> {
            CompoundNBT camera = new CompoundNBT();
            camera.putLong("pos", pos.asLong());
            camera.putString("name", name);
            seen.add(camera);
        });
        tag.put("cameras", seen);
        CompoundNBT kinds = new CompoundNBT();
        points.forEach((kind, set) -> kinds.putLongArray(kind, set.stream().mapToLong(BlockPos::asLong).toArray()));
        tag.put("points", kinds);
        ListNBT broken = new ListNBT();
        damage.forEach((pos, state) -> {
            CompoundNBT entry = new CompoundNBT();
            entry.putLong("pos", pos.asLong());
            entry.put("state", net.minecraft.nbt.NBTUtil.writeBlockState(state));
            broken.add(entry);
        });
        tag.put("damage", broken);
        CompoundNBT counters = new CompoundNBT();
        stats.forEach(counters::putInt);
        tag.put("stats", counters);
        tag.putInt("alert", alert.ordinal());
        tag.putBoolean("reactorOn", reactorOn);
        tag.putBoolean("cooling", cooling);
        tag.putInt("reactorPower", reactorPower);
        tag.putInt("reactorTemp", reactorTemp);
        tag.putInt("source", source);
        tag.putInt("points", research);
        CompoundNBT done = new CompoundNBT();
        studied.forEach(done::putInt);
        tag.put("studied", done);
        if (experiment != null) tag.put("experiment", experiment.save());
        ListNBT entries = new ListNBT();
        entries.addAll(journal);
        tag.put("journal", entries);
        for (int i = 0; i < history.length; i++) tag.putIntArray("history" + i, history[i]);
        ListNBT plan = new ListNBT();
        for (String room : rooms) plan.add(net.minecraft.nbt.StringNBT.valueOf(room));
        tag.put("rooms", plan);
        ListNBT going = new ListNBT();
        for (Missions.Mission mission : missions) going.add(mission.save());
        tag.put("missions", going);
        tag.putInt("nextMission", nextMission);
        tag.putString("code", code);
        tag.putBoolean("lights", lights);
        tag.putBoolean("alarm", alarm);
        tag.putBoolean("lockdown", lockdown);
        return tag;
    }
}
