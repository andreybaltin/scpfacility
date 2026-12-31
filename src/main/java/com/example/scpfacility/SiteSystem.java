package com.example.scpfacility;

import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.nbt.ListNBT;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.registries.ForgeRegistries;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * The facility system: the sections of the project's website "SCP Facility Control System", filled with the
 * real state of the base. Pages are built here and every action is checked here.
 */
public class SiteSystem {
    /** Section ids in the order of the menu, with the card level each needs. */
    private static final String[] SECTIONS = {"dashboard", "map", "cctv", "database", "labs", "damage", "security", "doors",
            "reactor", "medical", "mtf", "armory", "missions", "stats", "log", "terminal", "o5"};
    private static final int[] LEVELS = {1, 3, 2, 2, 2, 2, 2, 2, 4, 2, 3, 3, 3, 3, 2, 2, 5};
    private static final int OK = 0x3EE89A, WARN = 0xFFD23F, BAD = 0xFF3B52, MUTED = 0x7890A4, ACCENT = 0x49D6FF;

    private static int needs(String section) {
        for (int i = 0; i < SECTIONS.length; i++) if (SECTIONS[i].equals(section)) return LEVELS[i];
        return 6;
    }

    private static ITextComponent tr(String key, Object... args) {
        return new TranslationTextComponent("site.scpfacility." + key, args);
    }

    private static ITextComponent raw(Object value) {
        return new StringTextComponent(String.valueOf(value));
    }

    private static List<NpcEntity> people(ServerWorld world, BlockPos centre) {
        return world.getEntitiesOfClass(NpcEntity.class, new AxisAlignedBB(centre).inflate(250), NpcEntity::isAlive);
    }

    private static List<AnomalyEntity> anomalies(ServerWorld world, BlockPos centre) {
        return world.getEntitiesOfClass(AnomalyEntity.class, new AxisAlignedBB(centre).inflate(250), AnomalyEntity::isAlive);
    }

    public static SitePage page(ServerWorld world, BlockPos centre, int level, String section) {
        FacilityData data = FacilityData.get(world);
        SitePage page = new SitePage();
        page.at = new SitePage.BlockRef(0);
        page.level = level;
        page.alert = data.alert.ordinal();
        for (int i = 0; i < SECTIONS.length; i++) if (level >= LEVELS[i]) page.menu.add(SECTIONS[i]);
        String[] part = section.split(":", 2);
        String id = part[0];
        String detail = part.length > 1 ? part[1] : "";
        if (level < needs(id)) {
            page.section = "denied";
            page.row(tr("denied")).color(BAD);
            page.row(tr("denied_help", needs(id) > 5 ? 1 : needs(id))).color(MUTED);
            return page;
        }
        page.section = section;
        switch (id) {
            case "dashboard": dashboard(page, world, data, centre); break;
            case "map": map(page, world, data, centre, detail); break;
            case "cctv": cctv(page, data); break;
            case "database": database(page, world, data, centre, detail); break;
            case "labs": labs(page, world, data, centre, detail); break;
            case "damage": damage(page, data); break;
            case "security": security(page, data); break;
            case "doors": doors(page, world, data); break;
            case "reactor": reactor(page, data); break;
            case "medical": medical(page, world, centre); break;
            case "mtf": mtf(page, world, data, centre); break;
            case "armory": armory(page, level); break;
            case "missions": missions(page, world, data); break;
            case "stats": stats(page, world, data, centre); break;
            case "log": journal(page, data, 60); break;
            case "terminal":
                page.row(tr("terminal_help")).color(ACCENT);
                journal(page, data, 8);
                break;
            case "o5":
                page.row(tr("o5_note")).color(BAD);
                page.row(tr("o5_recontain")).button(tr("run"), "recontain");
                page.row(tr("o5_reset")).button(tr("run"), "resetstats");
                break;
            default: break;
        }
        return page;
    }

    private static ITextComponent alertName(Alert alert) {
        return tr("alert." + alert.id());
    }

    private static int alertColor(Alert alert) {
        return alert == Alert.GREEN ? OK : alert == Alert.YELLOW ? WARN : alert == Alert.ORANGE ? 0xFF8C2B : BAD;
    }

    private static void dashboard(SitePage page, ServerWorld world, FacilityData data, BlockPos centre) {
        List<NpcEntity> people = people(world, centre);
        List<AnomalyEntity> anomalies = anomalies(world, centre);
        long loose = anomalies.stream().filter(a -> a.home() == null).count();
        page.row(tr("status")).value(alertName(data.alert)).color(alertColor(data.alert));
        page.row(tr("time")).value(String.format("%02d:00", Schedule.hour(world)));
        page.row(tr("staff")).value(Long.toString(people.stream().filter(n -> n.role() != NpcEntity.Role.CLASS_D).count()));
        page.row(tr("class_d")).value(Long.toString(people.stream().filter(n -> n.role() == NpcEntity.Role.CLASS_D).count()));
        page.row(tr("objects")).value(Integer.toString(anomalies.size()));
        page.row(tr("breaches_now")).value(Long.toString(loose)).color(loose > 0 ? BAD : OK);
        page.row(tr("doors_open")).value(data.doors().keySet().stream()
                .filter(p -> world.hasChunkAt(p) && DoorOps.isOpen(world.getBlockState(p))).count() + " / " + data.doorCount());
        page.row(tr("reactor_temp")).value(data.reactorTemp + " \u00b0C").meter(data.reactorTemp / 10)
                .color(data.reactorTemp > 750 ? BAD : OK);
        page.row(tr("damaged")).value(Integer.toString(data.damage().size())).color(data.damage().isEmpty() ? OK : WARN);
        page.row(tr("feed")).color(ACCENT);
        journal(page, data, 6);
    }

    private static void journal(SitePage page, FacilityData data, int limit) {
        int shown = 0;
        for (CompoundNBT entry : data.journal) {
            if (shown++ >= limit) break;
            ListNBT list = entry.getList("args", 8);
            Object[] args = new Object[list.size()];
            for (int i = 0; i < args.length; i++) args[i] = ITextComponent.Serializer.fromJson(list.getString(i));
            String key = entry.getString("key");
            // a long report gets a line of its own for the text
            page.row(tr("event." + key, args)).value(String.format("%02d:00", entry.getInt("hour")))
                    .color(key.equals("breach") || key.equals("overheat") || key.equals("alarm") ? BAD
                            : key.startsWith("test") ? ACCENT : 0xD6E7F2);
        }
        if (shown == 0) page.row(tr("empty")).color(MUTED);
    }

    private static void map(SitePage page, ServerWorld world, FacilityData data, BlockPos centre, String detail) {
        int floor = detail.equals("2") ? 2 : detail.equals("-1") ? -1 : 1;
        page.row(tr("floor", floor)).button(raw("-1"), "open map:-1").button(raw("1"), "open map:1").button(raw("2"), "open map:2");
        int ground = 0;
        for (String room : data.rooms) {
            String[] p = room.split(" ", 6);
            if (Integer.parseInt(p[0]) != floor) continue;
            page.rooms.add(new int[]{Integer.parseInt(p[1]), Integer.parseInt(p[2]), Integer.parseInt(p[3]), Integer.parseInt(p[4])});
            page.names.add(p[5]);
        }
        // the height of the ground floor, told by the canteen seats
        ground = data.points("job_eat").stream().mapToInt(BlockPos::getY).filter(y -> y > 0).findFirst().orElse(centre.getY());
        int low = floor == 2 ? ground + 6 : floor == -1 ? ground - 8 : ground - 1;
        int high = floor == 2 ? ground + 13 : floor == -1 ? ground - 2 : ground + 5;
        for (NpcEntity n : people(world, centre)) {
            if (n.getY() < low || n.getY() > high) continue;
            int color = n.role() == NpcEntity.Role.CLASS_D ? 0xFF8C2B : n.role() == NpcEntity.Role.GUARD || n.role() == NpcEntity.Role.MTF
                    ? 0x49D6FF : n.role() == NpcEntity.Role.SCIENTIST ? 0xFFFFFF : 0x3EE89A;
            page.dots.add(new int[]{n.blockPosition().getX(), n.blockPosition().getZ(), color});
        }
        for (AnomalyEntity a : anomalies(world, centre)) {
            if (a.getY() >= low && a.getY() <= high) page.dots.add(new int[]{a.blockPosition().getX(), a.blockPosition().getZ(), BAD});
        }
        if (page.rooms.isEmpty()) page.row(tr("no_map")).color(WARN);
    }

    private static void cctv(SitePage page, FacilityData data) {
        data.cameras().forEach((pos, name) -> page.row(raw(name)).button(tr("view"), "camera " + pos.asLong()));
        if (data.cameras().isEmpty()) page.row(tr("empty")).color(MUTED);
    }

    private static ITextComponent kindName(AnomalyEntity.Kind kind) {
        return new TranslationTextComponent("entity.scpfacility." + kind.id());
    }

    private static String danger(AnomalyEntity.Kind kind) {
        return !kind.hostile && kind != AnomalyEntity.Kind.SCP_096 ? "safe" : kind.health >= 100 || kind.damage >= 10 ? "keter" : "euclid";
    }

    private static void database(SitePage page, ServerWorld world, FacilityData data, BlockPos centre, String detail) {
        List<AnomalyEntity> all = anomalies(world, centre);
        for (AnomalyEntity.Kind kind : AnomalyEntity.Kind.values()) {
            if (!detail.isEmpty() && !kind.id().equals(detail)) continue;
            long present = all.stream().filter(a -> a.kind() == kind).count();
            long loose = all.stream().filter(a -> a.kind() == kind && a.home() == null).count();
            String danger = danger(kind);
            SitePage.Row row = page.row(kindName(kind)).value(tr(present == 0 ? "absent" : loose > 0 ? "loose" : "contained"))
                    .color(loose > 0 ? BAD : present == 0 ? MUTED : OK);
            if (detail.isEmpty()) {
                row.button(tr("dossier"), "open database:" + kind.id());
                continue;
            }
            page.row(tr("class")).value(tr("class." + danger)).color(danger.equals("safe") ? OK : danger.equals("euclid") ? WARN : BAD);
            page.row(tr("health")).value(Integer.toString((int) kind.health));
            page.row(tr("damage_value")).value(Integer.toString((int) kind.damage));
            int studied = data.studied.getOrDefault(kind.id(), 0);
            page.row(tr("studied")).value(Integer.toString(studied)).meter(studied * 20);
            // what the dossier says is learned by testing
            page.row(studied > 0 ? new TranslationTextComponent("report.scpfacility." + kind.id()) : tr("unknown")).color(studied > 0 ? 0xD6E7F2 : MUTED);
            page.row(tr("procedure." + danger)).color(MUTED);
            page.row(StringTextComponent.EMPTY).button(tr("back"), "open database").button(tr("to_labs"), "open labs:" + kind.id());
        }
    }

    private static void labs(SitePage page, ServerWorld world, FacilityData data, BlockPos centre, String detail) {
        page.row(tr("points")).value(Integer.toString(data.research)).color(ACCENT)
                .button(tr("buy_medkit"), "buy medkit").button(tr("buy_egg"), "buy egg");
        if (data.experiment != null) {
            Experiments.Running r = data.experiment;
            page.row(tr("running", kindName(r.kind), new TranslationTextComponent("test.scpfacility." + r.test.id())))
                    .value(r.inside ? raw(Math.max(0, (r.deadline - world.getGameTime()) / 20) + " s") : tr("gathering")).color(WARN);
        }
        page.row(tr("test_help")).color(MUTED);
        List<AnomalyEntity> all = anomalies(world, centre);
        for (AnomalyEntity.Kind kind : AnomalyEntity.Kind.values()) {
            if (!detail.isEmpty() && !kind.id().equals(detail)) continue;
            if (all.stream().noneMatch(a -> a.kind() == kind && a.home() != null)) continue;
            SitePage.Row row = page.row(kindName(kind)).color(danger(kind).equals("safe") ? OK : danger(kind).equals("euclid") ? WARN : BAD);
            for (Experiments.Test test : Experiments.Test.values()) {
                row.button(new TranslationTextComponent("test.scpfacility." + test.id()), "test " + kind.id() + " " + test.id());
            }
        }
        if (!detail.isEmpty()) page.row(StringTextComponent.EMPTY).button(tr("back"), "open labs");
    }

    private static void damage(SitePage page, FacilityData data) {
        page.row(tr("damaged")).value(Integer.toString(data.damage().size())).color(data.damage().isEmpty() ? OK : WARN);
        page.row(tr("damage_help")).color(MUTED);
        page.row(tr("send_engineers")).button(tr("run"), "engineers");
    }

    private static void security(SitePage page, FacilityData data) {
        page.row(tr("status")).value(alertName(data.alert)).color(alertColor(data.alert));
        for (Alert alert : Alert.values()) {
            page.row(alertName(alert)).color(alertColor(alert)).button(tr(alert == data.alert ? "active" : "set"), "alert " + alert.id());
        }
        page.row(tr("siren_note")).color(MUTED);
    }

    private static void doors(SitePage page, ServerWorld world, FacilityData data) {
        page.row(tr("all_doors")).button(tr("open"), "doors open").button(tr("close"), "doors close");
        data.doors().forEach((pos, name) -> {
            boolean loaded = world.hasChunkAt(pos);
            boolean open = loaded && DoorOps.isOpen(world.getBlockState(pos));
            page.row(raw(name)).value(tr(!loaded ? "no_signal" : open ? "opened" : "closed")).color(open ? OK : 0xD6E7F2)
                    .button(tr(open ? "close" : "open"), "door " + pos.asLong());
        });
    }

    private static void reactor(SitePage page, FacilityData data) {
        page.row(tr("reactor")).value(tr(data.reactorOn ? "running_state" : "stopped")).color(data.reactorOn ? OK : BAD)
                .button(tr(data.reactorOn ? "stop" : "start"), "reactor " + (data.reactorOn ? "off" : "on"));
        page.row(tr("reactor_temp")).value(data.reactorTemp + " \u00b0C").meter(data.reactorTemp / 10).color(data.reactorTemp > 750 ? BAD : OK);
        page.row(tr("power_level")).value(data.reactorPower + "%").meter(data.reactorPower)
                .button(raw("-10"), "reactor less").button(raw("+10"), "reactor more");
        page.row(tr("output")).value((data.reactorOn ? data.reactorPower * 12 : 0) + " MW");
        page.row(tr("cooling")).value(tr(data.cooling ? "on" : "off")).color(data.cooling ? OK : BAD)
                .button(tr(data.cooling ? "off" : "on"), "reactor cooling");
        page.row(tr("source")).value(new TranslationTextComponent("power.scpfacility." + Plant.SOURCES[data.source]));
        SitePage.Row row = page.row(tr("switch_source"));
        for (String source : Plant.SOURCES) row.button(new TranslationTextComponent("power.scpfacility." + source), "source " + source);
        page.row(tr("lights")).value(tr(data.lights() ? "on" : "off")).button(tr(data.lights() ? "off" : "on"), "lights " + (data.lights() ? "off" : "on"));
    }

    private static void medical(SitePage page, ServerWorld world, BlockPos centre) {
        List<NpcEntity> people = people(world, centre);
        page.row(tr("medics")).value(Long.toString(people.stream().filter(n -> n.role() == NpcEntity.Role.MEDIC).count()))
                .button(tr("call_here"), "call medic");
        int patients = 0;
        for (NpcEntity n : people) {
            if (n.getHealth() >= n.getMaxHealth()) continue;
            patients++;
            page.row(n.getType().getDescription()).value((int) n.getHealth() + " / " + (int) n.getMaxHealth())
                    .meter((int) (100 * n.getHealth() / n.getMaxHealth())).color(n.getHealth() <= 6 ? BAD : WARN);
        }
        if (patients == 0) page.row(tr("no_patients")).color(OK);
    }

    private static void mtf(SitePage page, ServerWorld world, FacilityData data, BlockPos centre) {
        List<NpcEntity> people = people(world, centre);
        for (NpcEntity.Role role : new NpcEntity.Role[]{NpcEntity.Role.MTF, NpcEntity.Role.GUARD}) {
            page.row(new TranslationTextComponent("entity.scpfacility.npc_" + role.id()))
                    .value(Long.toString(people.stream().filter(n -> n.role() == role).count()))
                    .button(tr("call_here"), "call " + role.id());
        }
        page.row(tr("stand_down")).button(tr("run"), "call cancel");
        page.row(tr("breach_place")).value(data.breach() == null ? tr("none")
                : raw(data.breach().getX() + " " + data.breach().getY() + " " + data.breach().getZ()));
    }

    private static final String[][] ARMS = {{"pistol", "2"}, {"taser", "2"}, {"ammo_9mm", "2"}, {"medkit", "2"}, {"radio", "2"},
            {"smg", "3"}, {"shotgun", "3"}, {"ammo_shell", "3"}, {"ammo_rifle", "3"}, {"rifle", "3"}, {"sniper", "4"},
            {"guard_chest", "2"}, {"mtf_chest", "3"}, {"mtf_helmet", "3"}};

    private static void armory(SitePage page, int level) {
        for (String[] item : ARMS) {
            int needed = Integer.parseInt(item[1]);
            SitePage.Row row = page.row(new TranslationTextComponent("item.scpfacility." + item[0])).value(tr("level_need", needed));
            if (level >= needed) row.button(tr("issue"), "give " + item[0]);
            else row.color(MUTED);
        }
    }

    private static void missions(SitePage page, ServerWorld world, FacilityData data) {
        for (Missions.Type type : Missions.Type.values()) {
            Missions.Mission m = Missions.find(data, type);
            SitePage.Row row = page.row(new TranslationTextComponent("mission.scpfacility." + type.id()));
            if (m == null) {
                row.value(new TranslationTextComponent("screen.scpfacility.mission_team", type.team.length, (int) (type.chance * 100)))
                        .button(tr("send"), "mission " + type.id());
            } else {
                row.value(m.away ? raw(Math.max(0, (m.deadline - world.getGameTime()) / 20) + " s") : tr("gathering")).color(WARN);
            }
        }
    }

    private static void stats(SitePage page, ServerWorld world, FacilityData data, BlockPos centre) {
        List<NpcEntity> people = people(world, centre);
        for (NpcEntity.Role role : NpcEntity.Role.values()) {
            long count = people.stream().filter(n -> n.role() == role).count();
            page.row(new TranslationTextComponent("entity.scpfacility.npc_" + role.id())).value(Long.toString(count))
                    .meter(people.isEmpty() ? 0 : (int) (count * 100 / people.size()));
        }
        for (String key : new String[]{"alarms", "lockdowns", "breaches", "deaths", "terminated", "experiments", "missions_done", "missions_failed"}) {
            page.row(tr("stat." + key)).value(Integer.toString(data.stat(key)));
        }
        String[] graphs = {"graph_working", "graph_loose", "graph_reactor"};
        for (int i = 0; i < graphs.length; i++) page.row(tr(graphs[i])).color(ACCENT).chart = data.history[i].clone();
    }

    // ---- actions

    /** The card level an action needs. */
    private static int actionLevel(String verb) {
        switch (verb) {
            case "camera": case "door": case "doors": case "alert": case "lights": return needs("security");
            case "test": case "buy": return needs("labs");
            case "mission": return needs("missions");
            case "reactor": case "source": return needs("reactor");
            case "give": return 2;
            case "call": case "engineers": return 2;
            case "recontain": case "resetstats": return 5;
            default: return 1;
        }
    }

    /** Runs one button or typed command. Null on success, otherwise what went wrong. */
    public static ITextComponent act(ServerWorld world, BlockPos centre, ServerPlayerEntity player, int level, String command) {
        String[] p = command.trim().toLowerCase(java.util.Locale.ROOT).split("\\s+");
        if (p.length == 0 || p[0].isEmpty()) return null;
        String arg = p.length > 1 ? p[1] : "";
        if (level < actionLevel(p[0])) return tr("denied");
        FacilityData data = FacilityData.get(world);
        UUID owner = player == null ? null : player.getUUID();
        try {
            switch (p[0]) {
                case "camera":
                    BlockPos camera = BlockPos.of(Long.parseLong(arg));
                    if (player != null && data.cameras().containsKey(camera)) CameraView.start(player, camera);
                    return null;
                case "door": {
                    BlockPos door = BlockPos.of(Long.parseLong(arg));
                    if (!data.doors().containsKey(door) || !world.hasChunkAt(door)) return tr("no_signal");
                    boolean open = DoorOps.isOpen(world.getBlockState(door));
                    if (data.lockdown() && !open) {
                        if (level < 4) return tr("denied");
                        data.grant(world, door);
                    } else {
                        data.setDoor(world, door, !open);
                    }
                    return null;
                }
                case "doors":
                    if (data.lockdown() && arg.equals("open")) return tr("locked");
                    data.setDoors(world, arg.equals("open"));
                    data.log(arg.equals("open") ? "doors_open" : "doors_close");
                    return null;
                case "lights":
                    data.setLights(arg.equals("on"));
                    return null;
                case "alert":
                    return alert(world, data, level, Alert.valueOf(arg.toUpperCase(java.util.Locale.ROOT)));
                case "mission":
                    return Missions.start(world, centre, owner, Missions.Type.valueOf(arg.toUpperCase(java.util.Locale.ROOT)));
                case "test":
                    return Experiments.start(world, centre, owner, AnomalyEntity.Kind.valueOf(arg.toUpperCase(java.util.Locale.ROOT)),
                            Experiments.Test.valueOf(p[2].toUpperCase(java.util.Locale.ROOT)));
                case "reactor":
                    if (arg.equals("on") || arg.equals("off")) Plant.setReactor(data, arg.equals("on"));
                    else if (arg.equals("cooling")) data.cooling = !data.cooling;
                    else data.reactorPower = Math.max(10, Math.min(100, data.reactorPower + (arg.equals("more") ? 10 : -10)));
                    data.setDirty();
                    return null;
                case "source":
                    for (int i = 0; i < Plant.SOURCES.length; i++) if (Plant.SOURCES[i].equals(arg)) Plant.setSource(data, i);
                    return null;
                case "give":
                    for (String[] item : ARMS) {
                        if (!item[0].equals(arg)) continue;
                        if (level < Integer.parseInt(item[1])) return tr("denied");
                        give(player, arg, arg.startsWith("ammo") ? 32 : 1);
                        data.log("issued", new TranslationTextComponent("item.scpfacility." + arg));
                    }
                    return null;
                case "buy": {
                    int price = arg.equals("egg") ? 60 : 20;
                    if (data.research < price) return tr("no_points", price);
                    String[] eggs = {"quartz_crab", "lantern_wisp", "magnet_knot", "ink_slug", "spring_hopper", "moss_giant", "frost_shade", "glass_deer", "warm_stone"};
                    if (player == null) return null;
                    data.research -= price;
                    give(player, arg.equals("egg") ? eggs[world.random.nextInt(eggs.length)] + "_spawn_egg" : "medkit", 1);
                    data.setDirty();
                    return null;
                }
                case "call":
                    return call(world, data, centre, arg);
                case "engineers": {
                    BlockPos broken = data.damage().keySet().stream().findFirst().orElse(null);
                    if (broken == null) return tr("nothing_broken");
                    order(world, centre, NpcEntity.Role.ENGINEER, broken, 3);
                    return null;
                }
                case "recontain":
                    anomalies(world, centre).forEach(AnomalyEntity::recontain);
                    data.log("recontain");
                    return null;
                case "resetstats":
                    data.resetStats();
                    return null;
                default:
                    return tr("unknown_command", command);
            }
        } catch (IllegalArgumentException | ArrayIndexOutOfBoundsException e) {
            return tr("unknown_command", command);
        }
    }

    private static void give(ServerPlayerEntity player, String id, int count) {
        if (player == null) return;
        ItemStack stack = new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation(ScpFacility.ID, id)), count);
        if (!player.inventory.add(stack)) player.drop(stack, false);
    }

    private static ITextComponent alert(ServerWorld world, FacilityData data, int level, Alert wanted) {
        // lifting a lockdown needs the director's level
        if (data.lockdown() && wanted != Alert.LOCKDOWN && level < 4) return tr("denied");
        if (wanted == Alert.LOCKDOWN) {
            data.setLockdown(world, true);
            return null;
        }
        if (data.lockdown()) data.setLockdown(world, false);
        if (wanted == Alert.GREEN || wanted == Alert.YELLOW) {
            data.setAlarm(false);
            data.alert = wanted;
            if (wanted == Alert.YELLOW) {
                data.log("yellow");
                Announcer.play(world, Registry.voice("voice_yellow"));
            }
        } else {
            data.alert = wanted;
            data.alarmSince = -1;
            data.setAlarm(true);
            data.alert = wanted;
            data.log("alert", alertName(wanted));
            // evacuation throws the doors open, but never a chamber or a cell
            if (wanted == Alert.EVAC) {
                for (BlockPos door : new ArrayList<>(data.doors().keySet())) {
                    if (world.hasChunkAt(door) && !CellZones.isCellDoor(world, door)) data.setDoor(world, door, true);
                }
            }
        }
        data.setDirty();
        return null;
    }

    private static int order(ServerWorld world, BlockPos centre, NpcEntity.Role role, BlockPos to, int wanted) {
        int sent = 0;
        for (NpcEntity n : people(world, centre)) {
            if (sent >= wanted || n.role() != role || n.mission != 0 || n.escorting != null || n.experiment) continue;
            n.stand();
            n.chat = 0;
            n.orderPos = to;
            n.orderUntil = world.getGameTime() + 20 * 60;
            sent++;
        }
        return sent;
    }

    private static ITextComponent call(ServerWorld world, FacilityData data, BlockPos centre, String who) {
        if (who.equals("cancel")) {
            people(world, centre).forEach(n -> { if (!n.experiment) n.orderUntil = 0; });
            return null;
        }
        NpcEntity.Role role = NpcEntity.Role.valueOf(who.toUpperCase(java.util.Locale.ROOT));
        if (role == NpcEntity.Role.CLASS_D) return tr("denied");
        return order(world, centre, role, centre, role == NpcEntity.Role.MEDIC ? 1 : 4) > 0 ? null : tr("nobody");
    }
}
