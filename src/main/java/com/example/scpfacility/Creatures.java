package com.example.scpfacility;

import net.minecraft.entity.EntityClassification;
import net.minecraft.entity.EntityType;
import net.minecraft.item.Item;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.RegistryObject;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import java.util.EnumMap;
import java.util.Map;

/** Entity types and their spawn eggs. */
@Mod.EventBusSubscriber(modid = ScpFacility.ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public class Creatures {
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITIES, ScpFacility.ID);
    public static final Map<AnomalyEntity.Kind, RegistryObject<EntityType<AnomalyEntity>>> ANOMALIES = new EnumMap<>(AnomalyEntity.Kind.class);
    public static final Map<NpcEntity.Role, RegistryObject<EntityType<NpcEntity>>> STAFF = new EnumMap<>(NpcEntity.Role.class);

    static void init() {
        int[][] anomalyColors = {{0x4B5563, 0x9D6BFF}, {0x6B4F1D, 0x7DFCD8}, {0x3F4753, 0xC2410C}, {0x1E1B4B, 0xA5F3FC},
                {0x3F9142, 0xFFF7AE}, {0x6D6152, 0x4D7C32}, {0xBFE3FF, 0x1D4ED8}, {0xB0764F, 0xFF8A3D}, {0xA7F3F0, 0xFDE68A}};
        for (AnomalyEntity.Kind kind : AnomalyEntity.Kind.values()) {
            RegistryObject<EntityType<AnomalyEntity>> type = ENTITIES.register(kind.id(), () -> EntityType.Builder
                    .<AnomalyEntity>of(AnomalyEntity::new, EntityClassification.MISC)
                    .sized(kind.width, kind.height).clientTrackingRange(10).build(kind.id()));
            ANOMALIES.put(kind, type);
            egg(kind.id(), type, anomalyColors[kind.ordinal()]);
        }
        int[][] staffColors = {{0xE2781E, 0x303034}, {0x343842, 0x969EAA}, {0xE8EAEE, 0x5A78BE}, {0x24281E, 0x5C6848},
                {0xE2E8EA, 0xC82828}, {0x465268, 0xEEBE1E}, {0x5A6068, 0x2C3446}};
        for (NpcEntity.Role role : NpcEntity.Role.values()) {
            String id = "npc_" + role.id();
            RegistryObject<EntityType<NpcEntity>> type = ENTITIES.register(id, () -> EntityType.Builder
                    .<NpcEntity>of(NpcEntity::new, EntityClassification.MISC)
                    .sized(0.6F, 1.95F).clientTrackingRange(10).build(id));
            STAFF.put(role, type);
            egg(id, type, staffColors[role.ordinal()]);
        }
    }

    private static <T extends net.minecraft.entity.Entity> void egg(String id, RegistryObject<EntityType<T>> type, int[] colors) {
        Registry.ITEMS.register(id + "_spawn_egg", () -> new SpawnerItem(type::get, colors[0], colors[1],
                new Item.Properties().tab(Registry.TAB)));
    }

    @SubscribeEvent
    public static void onAttributes(EntityAttributeCreationEvent event) {
        ANOMALIES.forEach((kind, type) -> event.put(type.get(), AnomalyEntity.attributes(kind).build()));
        STAFF.forEach((role, type) -> event.put(type.get(), NpcEntity.attributes(role).build()));
    }
}
