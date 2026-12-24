package com.example.scpfacility;

import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.util.ActionResultType;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.server.ServerWorld;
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

    /** During a lockdown clicking any door asks for the code instead. */
    @SubscribeEvent
    public static void onClick(PlayerInteractEvent.RightClickBlock event) {
        World world = event.getWorld();
        if (!(world instanceof ServerWorld) || !FacilityData.get((ServerWorld) world).lockdown()) return;
        BlockPos base = DoorOps.base(world, event.getPos());
        if (base == null) return;
        event.setCanceled(true);
        event.setCancellationResult(ActionResultType.SUCCESS);
        world.sendBlockUpdated(base, world.getBlockState(base), world.getBlockState(base), 3);
        world.sendBlockUpdated(base.above(), world.getBlockState(base.above()), world.getBlockState(base.above()), 3);
        if (event.getHand() == Hand.MAIN_HAND) Network.sendKeypad((ServerPlayerEntity) event.getPlayer(), base);
    }
}
