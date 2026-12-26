package com.example.scpfacility;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(ScpFacility.ID)
public class ScpFacility {
    public static final String ID = "scpfacility";

    public ScpFacility() {
        Registry.BLOCKS.register(FMLJavaModLoadingContext.get().getModEventBus());
        Registry.ITEMS.register(FMLJavaModLoadingContext.get().getModEventBus());
        Registry.SOUNDS.register(FMLJavaModLoadingContext.get().getModEventBus());
        Uniform.register();
        Creatures.init();
        Creatures.ENTITIES.register(FMLJavaModLoadingContext.get().getModEventBus());
        Network.register();
        Registry.TILES.register(FMLJavaModLoadingContext.get().getModEventBus());
        MinecraftForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> FacilityCommand.register(e.getDispatcher()));
    }
}
