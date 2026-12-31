package com.example.scpfacility;

import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.util.ActionResultType;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.server.ServerWorld;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.fml.event.server.FMLServerStoppedEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = ScpFacility.ID)
public class FacilityEvents {
    @SubscribeEvent
    public static void onTick(TickEvent.WorldTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.world instanceof ServerWorld && event.world.getGameTime() % 5 == 0) {
            FacilityData.get((ServerWorld) event.world).enforce((ServerWorld) event.world);
        }
    }

    @SubscribeEvent
    public static void onBuild(TickEvent.WorldTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.world instanceof ServerWorld) BaseBuilder.tick((ServerWorld) event.world);
    }

    /** Remember what explosions destroy, so that engineers can put it back. */
    @SubscribeEvent
    public static void onExplosion(net.minecraftforge.event.world.ExplosionEvent.Detonate event) {
        if (!(event.getWorld() instanceof ServerWorld)) return;
        ServerWorld world = (ServerWorld) event.getWorld();
        FacilityData data = FacilityData.get(world);
        for (BlockPos pos : event.getAffectedBlocks()) {
            net.minecraft.block.BlockState state = world.getBlockState(pos);
            if (!state.isAir() && !state.hasTileEntity() && !(state.getBlock() instanceof net.minecraft.block.DoorBlock)
                    && !(state.getBlock() instanceof net.minecraft.block.TNTBlock)) data.addDamage(pos, state);
        }
    }

    @SubscribeEvent
    public static void onDeath(net.minecraftforge.event.entity.living.LivingDeathEvent event) {
        if (!(event.getEntity().level instanceof ServerWorld)) return;
        FacilityData data = FacilityData.get((ServerWorld) event.getEntity().level);
        if (event.getEntity() instanceof NpcEntity) data.count("deaths");
        else if (event.getEntity() instanceof AnomalyEntity) data.count("terminated");
    }

    @SubscribeEvent
    public static void onMissions(TickEvent.WorldTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.world instanceof ServerWorld && event.world.getGameTime() % 20 == 0) {
            FacilityData.get((ServerWorld) event.world).clock(event.world.getDayTime());
            Missions.tick((ServerWorld) event.world);
            Announcer.alarm((ServerWorld) event.world);
            Experiments.tick((ServerWorld) event.world);
            Plant.tick((ServerWorld) event.world);
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.player instanceof ServerPlayerEntity) {
            CameraView.tick((ServerPlayerEntity) event.player);
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getPlayer() instanceof ServerPlayerEntity) CameraView.stop((ServerPlayerEntity) event.getPlayer());
    }

    @SubscribeEvent
    public static void onStopped(FMLServerStoppedEvent event) {
        BaseBuilder.clear();
    }

    /** Linked doors need a card of their level; during a lockdown they ask for the code instead. */
    @SubscribeEvent
    public static void onClick(PlayerInteractEvent.RightClickBlock event) {
        World world = event.getWorld();
        if (!(world instanceof ServerWorld)) return;
        FacilityData data = FacilityData.get((ServerWorld) world);
        BlockPos base = DoorOps.base(world, event.getPos());
        if (base == null) return;
        ServerPlayerEntity player = (ServerPlayerEntity) event.getPlayer();
        boolean linked = data.doors().containsKey(base);
        if (!data.lockdown()) {
            boolean ours = world.getBlockState(base).getBlock() instanceof HermeticDoorBlock;
            if (event.getItemStack().getItem() == Registry.LINKER.get() || player.isShiftKeyDown() || !linked && !ours) return;
        }
        event.setCanceled(true);
        event.setCancellationResult(ActionResultType.SUCCESS);
        if (event.getHand() == Hand.MAIN_HAND) {
            if (data.lockdown()) {
                Network.sendKeypad(player, base);
            } else if (Cards.level(player) >= data.level(base)) {
                DoorOps.setOpen((ServerWorld) world, base, !DoorOps.isOpen(world.getBlockState(base)));
            } else {
                player.displayClientMessage(new TranslationTextComponent("message.scpfacility.need_level", data.level(base)), true);
            }
        }
        world.sendBlockUpdated(base, world.getBlockState(base), world.getBlockState(base), 3);
        world.sendBlockUpdated(base.above(), world.getBlockState(base.above()), world.getBlockState(base.above()), 3);
    }
}
