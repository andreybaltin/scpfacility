package com.example.scpfacility;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.client.registry.RenderingRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid = ScpFacility.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class ClientSetup {
    @SubscribeEvent
    public static void onColors(net.minecraftforge.client.event.ColorHandlerEvent.Item event) {
        for (net.minecraft.item.Item item : net.minecraftforge.registries.ForgeRegistries.ITEMS) {
            if (!(item instanceof SpawnerItem)) continue;
            SpawnerItem egg = (SpawnerItem) item;
            event.getItemColors().register((stack, layer) -> layer == 0 ? egg.primary : egg.secondary, egg);
        }
    }

    @SubscribeEvent
    public static void onSetup(FMLClientSetupEvent event) {
        ClientRegistry.registerKeyBinding(GunClient.RELOAD);
        ClientRegistry.bindTileEntityRenderer(Registry.BLAST_DOOR_TILE.get(), BlastDoorRenderer::new);
        ClientRegistry.bindTileEntityRenderer(Registry.SIREN_TILE.get(), SirenRenderer::new);
        ClientRegistry.bindTileEntityRenderer(Registry.VEHICLE_TILE.get(), VehicleRenderer::new);
        ClientRegistry.bindTileEntityRenderer(Registry.CAMERA_TILE.get(), CameraRenderer::new);
        ClientRegistry.bindTileEntityRenderer(Registry.GARAGE_DOOR_TILE.get(), GarageDoorRenderer::new);
        Creatures.ANOMALIES.values().forEach(type -> RenderingRegistry.registerEntityRenderingHandler(type.get(), Renderers.Anomaly::new));
        RenderingRegistry.registerEntityRenderingHandler(Creatures.ROCKET.get(), Renderers.Rocket::new);
        Creatures.VEHICLES.values().forEach(type -> RenderingRegistry.registerEntityRenderingHandler(type.get(), Renderers.Vehicle::new));
        Creatures.STAFF.values().forEach(type -> RenderingRegistry.registerEntityRenderingHandler(type.get(), Renderers.Staff::new));
        net.minecraft.client.renderer.RenderTypeLookup.setRenderLayer(
                net.minecraftforge.registries.ForgeRegistries.BLOCKS.getValue(new net.minecraft.util.ResourceLocation(ScpFacility.ID, "window_glass")),
                net.minecraft.client.renderer.RenderType.translucent());
        net.minecraft.client.renderer.RenderTypeLookup.setRenderLayer(
                net.minecraftforge.registries.ForgeRegistries.BLOCKS.getValue(new net.minecraft.util.ResourceLocation(ScpFacility.ID, "cell_glass")),
                net.minecraft.client.renderer.RenderType.translucent());
    }
}
