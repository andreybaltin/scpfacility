package com.example.scpfacility;

import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.network.NetworkRegistry;
import net.minecraftforge.fml.network.PacketDistributor;
import net.minecraftforge.fml.network.simple.SimpleChannel;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

public class Network {
    public enum Action { REFRESH, LOCKDOWN, ALARM, LIGHTS, OPEN_ALL, CLOSE_ALL, TOGGLE_DOOR, SET_CODE, ENTER_CODE, VIEW_CAMERA, MISSION }

    /** Client to server: a button press on the panel. */
    public static class Press {
        final BlockPos console;
        final Action action;
        final BlockPos door;
        final String code;

        public Press(BlockPos console, Action action, BlockPos door, String code) {
            this.console = console;
            this.action = action;
            this.door = door;
            this.code = code;
        }

        void write(PacketBuffer buf) {
            buf.writeBlockPos(console);
            buf.writeEnum(action);
            buf.writeBlockPos(door);
            buf.writeUtf(code, 8);
        }

        static Press read(PacketBuffer buf) {
            return new Press(buf.readBlockPos(), buf.readEnum(Action.class), buf.readBlockPos(), buf.readUtf(8));
        }
    }

    /** Server to client: show the keypad for a door. */
    public static class Keypad {
        final BlockPos door;

        Keypad(BlockPos door) {
            this.door = door;
        }
    }

    /** Game time until which a player may not try another code. */
    private static final Map<UUID, Long> COOLDOWN = new HashMap<>();

    public static void sendKeypad(ServerPlayerEntity player, BlockPos door) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Keypad(door));
    }

    private static boolean checkCode(ServerPlayerEntity player, FacilityData data, String entered) {
        long now = player.getLevel().getGameTime();
        Long until = COOLDOWN.get(player.getUUID());
        boolean ok = (until == null || now >= until || until - now > 40) && data.codeMatches(entered);
        if (!ok) {
            COOLDOWN.put(player.getUUID(), now + 40);
            player.displayClientMessage(new TranslationTextComponent("message.scpfacility.wrong_code"), true);
        }
        return ok;
    }

    private static boolean near(ServerPlayerEntity player, BlockPos at) {
        return player.distanceToSqr(at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5) <= 64 && player.getLevel().hasChunkAt(at);
    }

    private static final String VERSION = "5";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(ScpFacility.ID, "main"), () -> VERSION, VERSION::equals, VERSION::equals);

    public static void register() {
        registerKeypad();
        registerGear();
        registerSite();
        registerVehicle();
        CHANNEL.registerMessage(0, Press.class, Press::write, Press::read, (message, context) -> {
            context.get().enqueueWork(() -> handle(message, context.get().getSender()));
            context.get().setPacketHandled(true);
        });
        CHANNEL.registerMessage(1, PanelState.class, PanelState::write, PanelState::read, (message, context) -> {
            context.get().enqueueWork(() ->
                    DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> PanelScreen.receive(message)));
            context.get().setPacketHandled(true);
        });
    }

    /** Server to client: a camera view started or ended. */
    public static class Viewing {
        final boolean on;
        final String name;

        Viewing(boolean on, String name) {
            this.on = on;
            this.name = name;
        }
    }

    public static void sendViewing(ServerPlayerEntity player, boolean on, String name) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Viewing(on, name));
    }

    /** Client to server: previous or next camera. */
    public static class Step {
        final int direction;

        Step(int direction) {
            this.direction = direction;
        }
    }

    /** Client to server: the reload key. */
    public static class Reload { }

    /** Server to client: a reload of so many ticks has begun. */
    public static class Reloading {
        final int ticks;

        Reloading(int ticks) {
            this.ticks = ticks;
        }
    }

    /** Server to client: show the radio. */
    public static class OpenRadio { }

    /** Client to server: a radio button or message. */
    public static class RadioCall {
        final Radio.Call call;
        final String text;

        RadioCall(Radio.Call call, String text) {
            this.call = call;
            this.text = text;
        }
    }

    public static void sendReloading(ServerPlayerEntity player, int ticks) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Reloading(ticks));
    }

    public static void openRadio(ServerPlayerEntity player) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new OpenRadio());
    }

    private static void registerGear() {
        CHANNEL.registerMessage(5, Reload.class, (message, buf) -> { }, buf -> new Reload(), (message, context) -> {
            context.get().enqueueWork(() -> {
                ServerPlayerEntity sender = context.get().getSender();
                if (sender != null && sender.getMainHandItem().getItem() instanceof GunItem) {
                    ((GunItem) sender.getMainHandItem().getItem()).reloadHeld(sender, sender.getMainHandItem());
                }
            });
            context.get().setPacketHandled(true);
        });
        CHANNEL.registerMessage(6, Reloading.class, (message, buf) -> buf.writeVarInt(message.ticks),
                buf -> new Reloading(buf.readVarInt()), (message, context) -> {
                    context.get().enqueueWork(() ->
                            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> GunClient.reloading(message.ticks)));
                    context.get().setPacketHandled(true);
                });
        CHANNEL.registerMessage(7, OpenRadio.class, (message, buf) -> { }, buf -> new OpenRadio(), (message, context) -> {
            context.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> RadioScreen.open()));
            context.get().setPacketHandled(true);
        });
        CHANNEL.registerMessage(8, RadioCall.class, (message, buf) -> {
                    buf.writeEnum(message.call);
                    buf.writeUtf(message.text, 100);
                }, buf -> new RadioCall(buf.readEnum(Radio.Call.class), buf.readUtf(100)), (message, context) -> {
                    context.get().enqueueWork(() -> {
                        ServerPlayerEntity sender = context.get().getSender();
                        if (sender != null) Radio.handle(sender, message.call, message.text);
                    });
                    context.get().setPacketHandled(true);
                });
    }

    /** Client to server: show a section, or run a command and show it again. */
    public static class SiteRequest {
        final long terminal;
        final String section, command;

        SiteRequest(long terminal, String section, String command) {
            this.terminal = terminal;
            this.section = section;
            this.command = command;
        }
    }

    /** Server to client: a page of the facility system. */
    public static class SiteReply {
        final SitePage page;
        final boolean open;

        SiteReply(SitePage page, boolean open) {
            this.page = page;
            this.open = open;
        }
    }

    /** Checks that the player really is at the terminal or holds the tablet, then answers. */
    static void sendPage(ServerPlayerEntity player, long terminal, String section, String command, boolean open) {
        ServerWorld world = player.getLevel();
        BlockPos at = terminal == 0 ? player.blockPosition() : BlockPos.of(terminal);
        boolean allowed = terminal == 0
                ? player.getMainHandItem().getItem() instanceof TabletItem || player.getOffhandItem().getItem() instanceof TabletItem
                : near(player, at) && world.getBlockState(at).getBlock() instanceof TerminalBlock;
        if (!allowed) return;
        int level = Cards.level(player);
        if (!command.isEmpty()) {
            net.minecraft.util.text.ITextComponent problem = SiteSystem.act(world, at, player, level, command);
            if (problem != null) player.displayClientMessage(problem, false);
            // the camera view takes over the screen
            if (command.startsWith("camera ")) return;
        }
        SitePage page = SiteSystem.page(world, at, level, section);
        page.at = new SitePage.BlockRef(terminal);
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new SiteReply(page, open));
    }

    /** Client to server from the driver: 0 fire a rocket, 1 raise, 2 lower. */
    public static class VehicleAction {
        final int action;

        VehicleAction(int action) {
            this.action = action;
        }
    }

    private static void registerVehicle() {
        CHANNEL.registerMessage(11, VehicleAction.class, (message, buf) -> buf.writeByte(message.action),
                buf -> new VehicleAction(buf.readByte()), (message, context) -> {
                    context.get().enqueueWork(() -> {
                        ServerPlayerEntity sender = context.get().getSender();
                        if (sender == null || !(sender.getVehicle() instanceof VehicleEntity)) return;
                        VehicleEntity vehicle = (VehicleEntity) sender.getVehicle();
                        if (vehicle.getControllingPassenger() != sender) return;
                        if (message.action == 0) vehicle.fire(sender);
                        else vehicle.raise(message.action == 1);
                    });
                    context.get().setPacketHandled(true);
                });
    }

    private static void registerSite() {
        CHANNEL.registerMessage(9, SiteRequest.class, (message, buf) -> {
                    buf.writeLong(message.terminal);
                    buf.writeUtf(message.section, 64);
                    buf.writeUtf(message.command, 128);
                }, buf -> new SiteRequest(buf.readLong(), buf.readUtf(64), buf.readUtf(128)), (message, context) -> {
                    context.get().enqueueWork(() -> {
                        ServerPlayerEntity sender = context.get().getSender();
                        if (sender != null) sendPage(sender, message.terminal, message.section, message.command, false);
                    });
                    context.get().setPacketHandled(true);
                });
        CHANNEL.registerMessage(10, SiteReply.class, (message, buf) -> {
                    buf.writeBoolean(message.open);
                    message.page.write(buf);
                }, buf -> {
                    boolean open = buf.readBoolean();
                    return new SiteReply(SitePage.read(buf), open);
                }, (message, context) -> {
                    context.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                            () -> () -> SiteScreen.receive(message.page, message.open)));
                    context.get().setPacketHandled(true);
                });
    }

    private static void registerKeypad() {
        CHANNEL.registerMessage(3, Viewing.class, (message, buf) -> {
                    buf.writeBoolean(message.on);
                    buf.writeUtf(message.name, 64);
                }, buf -> new Viewing(buf.readBoolean(), buf.readUtf(64)), (message, context) -> {
                    context.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                            () -> () -> ClientEvents.setWatching(message.on, message.name)));
                    context.get().setPacketHandled(true);
                });
        CHANNEL.registerMessage(4, Step.class, (message, buf) -> buf.writeByte(message.direction),
                buf -> new Step(buf.readByte()), (message, context) -> {
                    context.get().enqueueWork(() -> {
                        ServerPlayerEntity sender = context.get().getSender();
                        if (sender != null) CameraView.step(sender, message.direction < 0 ? -1 : 1);
                    });
                    context.get().setPacketHandled(true);
                });
        CHANNEL.registerMessage(2, Keypad.class, (message, buf) -> buf.writeBlockPos(message.door),
                buf -> new Keypad(buf.readBlockPos()), (message, context) -> {
                    context.get().enqueueWork(() ->
                            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> KeypadScreen.open(message.door)));
                    context.get().setPacketHandled(true);
                });
    }

    /** The server trusts nothing from the client: distance, keycard and code are checked here. */
    private static void handle(Press press, ServerPlayerEntity player) {
        if (player == null) return;
        ServerWorld world = player.getLevel();
        FacilityData data = FacilityData.get(world);
        if (press.action == Action.ENTER_CODE) {
            // the keypad works without a keycard, but only next to the door
            if (near(player, press.door) && press.door.equals(DoorOps.base(world, press.door))
                    && checkCode(player, data, press.code)) {
                data.grant(world, press.door);
            }
            return;
        }
        BlockPos at = press.console;
        if (Cards.level(player) < 4 || !near(player, at) || !(world.getBlockState(at).getBlock() instanceof ConsoleBlock)) return;
        boolean locked = data.lockdown();
        switch (press.action) {
            case LOCKDOWN:
                if (!locked || checkCode(player, data, press.code)) data.setLockdown(world, !locked);
                break;
            case ALARM: data.setAlarm(!data.alarm()); break;
            case LIGHTS: data.setLights(!data.lights()); break;
            case OPEN_ALL:
                if (!locked) data.setDoors(world, true);
                else if (checkCode(player, data, press.code)) data.doors().keySet().stream()
                        .filter(world::hasChunkAt).collect(Collectors.toList()).forEach(door -> data.grant(world, door));
                break;
            case CLOSE_ALL: data.setDoors(world, false); break;
            case TOGGLE_DOOR:
                if (data.doors().containsKey(press.door) && world.hasChunkAt(press.door)) {
                    boolean open = DoorOps.isOpen(world.getBlockState(press.door));
                    if (!locked || open) data.setDoor(world, press.door, !open);
                    else if (checkCode(player, data, press.code)) data.grant(world, press.door);
                }
                break;
            case SET_CODE:
                if (!locked && data.setCode(press.code)) {
                    player.displayClientMessage(new TranslationTextComponent("message.scpfacility.code_set"), true);
                } else {
                    player.displayClientMessage(new TranslationTextComponent("message.scpfacility.code_bad"), true);
                }
                break;
            case VIEW_CAMERA:
                if (data.cameras().containsKey(press.door)) {
                    CameraView.start(player, press.door);
                    return;
                }
                break;
            case MISSION: {
                // the mission number travels in the x of the position
                int index = press.door.getX();
                if (index < 0 || index >= Missions.Type.values().length) break;
                net.minecraft.util.text.ITextComponent problem = Missions.start(world, at, player.getUUID(), Missions.Type.values()[index]);
                if (problem != null) player.displayClientMessage(problem, false);
                break;
            }
            default: break;
        }
        sendState(player, at, false);
    }

    /** The numbers of the statistics and mission pages; the order matches PanelState.STATS. */
    private static void statistics(ServerWorld world, FacilityData data, BlockPos console, PanelState state) {
        net.minecraft.util.math.AxisAlignedBB around = new net.minecraft.util.math.AxisAlignedBB(console).inflate(250);
        java.util.List<NpcEntity> people = world.getEntitiesOfClass(NpcEntity.class, around, NpcEntity::isAlive);
        java.util.List<AnomalyEntity> anomalies = world.getEntitiesOfClass(AnomalyEntity.class, around, AnomalyEntity::isAlive);
        java.util.function.Function<NpcEntity.Role, Integer> role = r -> (int) people.stream().filter(n -> n.role() == r).count();
        int away = data.missions.stream().mapToInt(m -> m.stored.size()).sum();
        int[] values = {role.apply(NpcEntity.Role.GUARD), role.apply(NpcEntity.Role.MTF), role.apply(NpcEntity.Role.SCIENTIST),
                role.apply(NpcEntity.Role.MEDIC), role.apply(NpcEntity.Role.ENGINEER), role.apply(NpcEntity.Role.MECHANIC),
                role.apply(NpcEntity.Role.CLASS_D), (int) people.stream().filter(NpcEntity::isWorking).count(), away,
                (int) anomalies.stream().filter(a -> a.home() != null).count(), (int) anomalies.stream().filter(a -> a.home() == null).count(),
                data.damage().size(), data.stat("alarms"), data.stat("lockdowns"), data.stat("breaches"), data.stat("deaths"),
                data.stat("missions_done"), data.stat("missions_failed")};
        System.arraycopy(values, 0, state.stats, 0, values.length);
        state.hour = Schedule.hour(world);
        for (Missions.Type type : Missions.Type.values()) {
            Missions.Mission m = Missions.find(data, type);
            state.missions[type.ordinal()] = m == null ? 0
                    : !m.away ? -1 : (int) Math.max(1, (m.deadline - world.getGameTime()) / 20);
        }
    }

    public static void sendState(ServerPlayerEntity player, BlockPos console, boolean openScreen) {
        ServerWorld world = player.getLevel();
        FacilityData data = FacilityData.get(world);
        PanelState state = new PanelState();
        state.console = console;
        state.openScreen = openScreen;
        state.lights = data.lights();
        state.alarm = data.alarm();
        state.lockdown = data.lockdown();
        data.doors().forEach((pos, name) -> {
            boolean loaded = world.hasChunkAt(pos);
            boolean open = loaded && DoorOps.isOpen(world.getBlockState(pos));
            state.doors.add(new PanelState.Door(pos, name, open, loaded));
        });
        data.cameras().forEach((pos, name) -> state.cameras.add(new PanelState.Camera(pos, name)));
        statistics(world, data, console, state);
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), state);
    }
}
