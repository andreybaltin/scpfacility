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
    public enum Action { REFRESH, LOCKDOWN, ALARM, LIGHTS, OPEN_ALL, CLOSE_ALL, TOGGLE_DOOR, SET_CODE, ENTER_CODE, VIEW_CAMERA }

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

    private static final String VERSION = "3";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(ScpFacility.ID, "main"), () -> VERSION, VERSION::equals, VERSION::equals);

    public static void register() {
        registerKeypad();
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
            default: break;
        }
        sendState(player, at, false);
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
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), state);
    }
}
