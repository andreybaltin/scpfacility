package com.example.scpfacility;

import net.minecraft.block.BlockState;
import net.minecraft.block.DoorBlock;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.Hand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.network.NetworkRegistry;
import net.minecraftforge.fml.network.PacketDistributor;
import net.minecraftforge.fml.network.simple.SimpleChannel;

public class Network {
    public enum Action { REFRESH, LOCKDOWN, ALARM, LIGHTS, OPEN_ALL, CLOSE_ALL, TOGGLE_DOOR }

    /** Client to server: a button press on the panel. */
    public static class Press {
        final BlockPos console;
        final Action action;
        final BlockPos door;

        public Press(BlockPos console, Action action, BlockPos door) {
            this.console = console;
            this.action = action;
            this.door = door;
        }

        void write(PacketBuffer buf) {
            buf.writeBlockPos(console);
            buf.writeEnum(action);
            buf.writeBlockPos(door);
        }

        static Press read(PacketBuffer buf) {
            return new Press(buf.readBlockPos(), buf.readEnum(Action.class), buf.readBlockPos());
        }
    }

    private static final String VERSION = "1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(ScpFacility.ID, "main"), () -> VERSION, VERSION::equals, VERSION::equals);

    public static void register() {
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

    public static boolean hasKeycard(PlayerEntity player) {
        for (Hand hand : Hand.values()) {
            if (player.getItemInHand(hand).getItem() == Registry.KEYCARD.get()) return true;
        }
        return false;
    }

    /** The server trusts nothing from the client: keycard, distance and console are checked here. */
    private static void handle(Press press, ServerPlayerEntity player) {
        if (player == null || !hasKeycard(player)) return;
        ServerWorld world = player.getLevel();
        BlockPos at = press.console;
        if (player.distanceToSqr(at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5) > 64
                || !world.hasChunkAt(at) || !(world.getBlockState(at).getBlock() instanceof ConsoleBlock)) return;
        FacilityData data = FacilityData.get(world);
        switch (press.action) {
            case LOCKDOWN: data.setLockdown(world, !data.lockdown()); break;
            case ALARM: data.setAlarm(!data.alarm()); break;
            case LIGHTS: data.setLights(!data.lights()); break;
            case OPEN_ALL: data.setDoors(world, true); break;
            case CLOSE_ALL: data.setDoors(world, false); break;
            case TOGGLE_DOOR:
                if (data.doors().containsKey(press.door) && world.hasChunkAt(press.door)) {
                    BlockState state = world.getBlockState(press.door);
                    boolean open = state.getBlock() instanceof DoorBlock && state.getValue(DoorBlock.OPEN);
                    data.setDoor(world, press.door, !open);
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
            boolean open = false;
            if (loaded) {
                BlockState block = world.getBlockState(pos);
                open = block.getBlock() instanceof DoorBlock && block.getValue(DoorBlock.OPEN);
            }
            state.doors.add(new PanelState.Door(pos, name, open, loaded));
        });
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), state);
    }
}
