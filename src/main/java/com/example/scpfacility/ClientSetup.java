package com.example.scpfacility;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid = ScpFacility.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class ClientSetup {
    @SubscribeEvent
    public static void onSetup(FMLClientSetupEvent event) {
        ClientRegistry.bindTileEntityRenderer(Registry.BLAST_DOOR_TILE.get(), BlastDoorRenderer::new);
        ClientRegistry.bindTileEntityRenderer(Registry.SIREN_TILE.get(), SirenRenderer::new);
        ClientRegistry.bindTileEntityRenderer(Registry.VEHICLE_TILE.get(), VehicleRenderer::new);
    }
}
