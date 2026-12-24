package com.example.scpfacility;

import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.potion.EffectInstance;
import net.minecraft.potion.Effects;
import net.minecraft.state.properties.BlockStateProperties;
import net.minecraft.util.Direction;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.world.GameType;
import net.minecraft.block.BlockState;

/**
 * Watching a camera: the server moves the player, as a spectator, into the camera and brings
 * them back on Shift. This works at any distance, because the chunks load around the camera.
 */
public class CameraView {
    private static final String TAG = "scpfacility_view";

    public static boolean watching(ServerPlayerEntity player) {
        return player.getPersistentData().contains(TAG);
    }

    public static void start(ServerPlayerEntity player, BlockPos camera) {
        BlockState state = player.getLevel().getBlockState(camera);
        if (watching(player) || !(state.getBlock() instanceof CameraBlock)) {
            player.displayClientMessage(new TranslationTextComponent("message.scpfacility.no_signal"), false);
            return;
        }
        Direction facing = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        CompoundNBT back = new CompoundNBT();
        back.putDouble("x", player.getX());
        back.putDouble("y", player.getY());
        back.putDouble("z", player.getZ());
        back.putFloat("yaw", player.yRot);
        back.putFloat("pitch", player.xRot);
        back.putInt("mode", player.gameMode.getGameModeForPlayer().getId());
        back.putString("dimension", player.getLevel().dimension().location().toString());
        back.putDouble("cx", camera.getX() + 0.5 + facing.getStepX() * 0.48);
        back.putDouble("cy", camera.getY() + 0.5 - player.getEyeHeight(net.minecraft.entity.Pose.STANDING));
        back.putDouble("cz", camera.getZ() + 0.5 + facing.getStepZ() * 0.48);
        back.putLong("camera", camera.asLong());
        back.putLong("since", player.getLevel().getGameTime());
        player.getPersistentData().put(TAG, back);

        player.stopRiding();
        player.setGameMode(GameType.SPECTATOR);
        player.addEffect(new EffectInstance(Effects.NIGHT_VISION, 100000, 0, false, false));
        player.connection.teleport(back.getDouble("cx"), back.getDouble("cy"), back.getDouble("cz"), facing.toYRot(), 20);
        Network.sendViewing(player, true);
    }

    public static void stop(ServerPlayerEntity player) {
        if (!watching(player)) return;
        CompoundNBT back = player.getPersistentData().getCompound(TAG);
        player.getPersistentData().remove(TAG);
        player.removeEffect(Effects.NIGHT_VISION);
        if (player.getLevel().dimension().location().toString().equals(back.getString("dimension"))) {
            player.connection.teleport(back.getDouble("x"), back.getDouble("y"), back.getDouble("z"),
                    back.getFloat("yaw"), back.getFloat("pitch"));
        }
        player.setGameMode(GameType.byId(back.getInt("mode")));
        Network.sendViewing(player, false);
    }

    /** Called every server tick for every player. */
    public static void tick(ServerPlayerEntity player) {
        if (!watching(player)) return;
        CompoundNBT data = player.getPersistentData().getCompound(TAG);
        long age = player.getLevel().getGameTime() - data.getLong("since");
        BlockPos camera = BlockPos.of(data.getLong("camera"));
        boolean gone = player.getLevel().hasChunkAt(camera)
                && !(player.getLevel().getBlockState(camera).getBlock() instanceof CameraBlock);
        if (gone || age > 10 && player.isShiftKeyDown()) {
            stop(player);
        } else if (player.distanceToSqr(data.getDouble("cx"), data.getDouble("cy"), data.getDouble("cz")) > 0.01) {
            player.connection.teleport(data.getDouble("cx"), data.getDouble("cy"), data.getDouble("cz"), player.yRot, player.xRot);
        }
    }
}
