package com.example.scpfacility;

import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemTier;
import net.minecraft.item.SwordItem;
import net.minecraft.item.TallBlockItem;
import net.minecraft.state.properties.BlockStateProperties;
import net.minecraft.tileentity.TileEntityType;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;
import net.minecraftforge.fml.RegistryObject;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

public class Registry {
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, ScpFacility.ID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ScpFacility.ID);

    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, ScpFacility.ID);
    public static final RegistryObject<SoundEvent> SIREN_SOUND = SOUNDS.register("siren",
            () -> new SoundEvent(new ResourceLocation(ScpFacility.ID, "siren")));

    public static final ItemGroup TAB = new ItemGroup(ScpFacility.ID) {
        @Override
        public ItemStack makeIcon() {
            return new ItemStack(Registry.KEYCARD.get());
        }
    };

    public static final RegistryObject<Block> CONSOLE = block("console", new ConsoleBlock(metal()));
    public static final RegistryObject<Block> LAMP = block("lamp", new SyncedBlock(
            metal().lightLevel(s -> s.getValue(BlockStateProperties.LIT) ? 15 : 0), false));
    public static final RegistryObject<Block> SIREN = block("siren", new SirenBlock(
            metal().lightLevel(s -> s.getValue(BlockStateProperties.LIT) ? 15 : 0).noOcclusion()));
    public static final RegistryObject<Block> HERMETIC_DOOR = BLOCKS.register("hermetic_door",
            () -> new HermeticDoorBlock(AbstractBlock.Properties.of(Material.METAL).strength(6.0F, 30.0F).noOcclusion()));
    public static final RegistryObject<Item> HERMETIC_DOOR_ITEM = ITEMS.register("hermetic_door",
            () -> new TallBlockItem(HERMETIC_DOOR.get(), new Item.Properties().tab(TAB)));

    static {
        block("reactor_core", new Block(metal().lightLevel(s -> 15)));
        block("reactor_casing", new Block(metal()));
        // too hard for anomalies to break
        block("containment_wall", new Block(AbstractBlock.Properties.of(Material.STONE).strength(50.0F, 1200.0F)));
    }

    public static final RegistryObject<Block> CAMERA = block("camera", new CameraBlock(metal().noOcclusion()));
    public static final RegistryObject<Block> BLAST_DOOR = block("blast_door", new BlastDoorBlock(
            AbstractBlock.Properties.of(Material.METAL).strength(8.0F, 1200.0F).noOcclusion()));
    public static final DeferredRegister<TileEntityType<?>> TILES = DeferredRegister.create(ForgeRegistries.TILE_ENTITIES, ScpFacility.ID);
    public static final RegistryObject<TileEntityType<BlastDoorTile>> BLAST_DOOR_TILE = TILES.register("blast_door",
            () -> TileEntityType.Builder.of(BlastDoorTile::new, BLAST_DOOR.get()).build(null));
    public static final RegistryObject<SoundEvent> DOOR_SOUND = SOUNDS.register("door",
            () -> new SoundEvent(new ResourceLocation(ScpFacility.ID, "door")));

    public static final RegistryObject<Item> CARD_1 = card("keycard_1", 1);
    public static final RegistryObject<Item> CARD_2 = card("keycard_2", 2);
    public static final RegistryObject<Item> CARD_3 = card("keycard_3", 3);
    public static final RegistryObject<Item> CARD_4 = card("keycard_4", 4);
    /** The card of older versions is now the top level. */
    public static final RegistryObject<Item> KEYCARD = card("keycard", 5);
    public static final RegistryObject<Block> BUILDER = block("base_builder", new BuilderBlock(metal()));
    public static final RegistryObject<Block> CITY_BUILDER = block("city_builder", new BuilderBlock(metal(), true));
    public static final RegistryObject<Block> TRANSPORT_PLANE = block("transport_plane", new VehicleBlock("transport_plane", metal().noOcclusion()));
    public static final RegistryObject<Block> FIGHTER_JET = block("fighter_jet", new VehicleBlock("fighter_jet", metal().noOcclusion()));
    public static final RegistryObject<Block> HELICOPTER = block("helicopter", new VehicleBlock("helicopter", metal().noOcclusion()));
    private static final String[] GROUND_VEHICLES = {"car", "jeep", "truck", "apc", "bus", "ambulance", "fire_truck", "excavator", "forklift"};
    private static final java.util.List<RegistryObject<Block>> VEHICLES = new java.util.ArrayList<>();
    static {
        for (String name : GROUND_VEHICLES) VEHICLES.add(block(name, new VehicleBlock(name, metal().noOcclusion())));
    }
    public static final RegistryObject<TileEntityType<VehicleTile>> VEHICLE_TILE = TILES.register("vehicle", () -> {
        java.util.List<Block> blocks = new java.util.ArrayList<>(java.util.Arrays.asList(TRANSPORT_PLANE.get(), FIGHTER_JET.get(), HELICOPTER.get()));
        VEHICLES.forEach(v -> blocks.add(v.get()));
        return TileEntityType.Builder.of(VehicleTile::new, blocks.toArray(new Block[0])).build(null);
    });
    static {
        block("office_table", new DecorBlock(metal().noOcclusion(), 0, 0, 0, 16, 16, 16));
        block("office_chair", new DecorBlock(metal().noOcclusion(), 3, 0, 3, 13, 16, 13));
        block("computer", new DecorBlock(metal().noOcclusion(), 1, 0, 2, 15, 13, 14));
        block("server_rack", new DecorBlock(metal().noOcclusion(), 1, 0, 1, 15, 16, 15));
        block("locker", new DecorBlock(metal().noOcclusion(), 0, 0, 3, 16, 16, 16));
        block("crate", new DecorBlock(metal().noOcclusion(), 1, 0, 1, 15, 14, 15));
        block("filing_cabinet", new DecorBlock(metal().noOcclusion(), 2, 0, 2, 14, 16, 14));
        block("medical_bed", new LongBlock(net.minecraft.block.AbstractBlock.Properties.of(net.minecraft.block.material.Material.METAL).strength(2.0F, 6.0F).noOcclusion(), 11));
        block("warning_sign", new DecorBlock(metal().noOcclusion(), 2, 2, 15, 14, 14, 16));
        block("extinguisher", new DecorBlock(metal().noOcclusion(), 5, 1, 10, 11, 15, 16));
        block("ceiling_panel", new FixtureBlock(metal().lightLevel(s -> s.getValue(BlockStateProperties.LIT) ? 15 : 0).noOcclusion(), false, 7, 2));
        block("wall_lamp", new FixtureBlock(metal().lightLevel(s -> s.getValue(BlockStateProperties.LIT) ? 15 : 0).noOcclusion(), false, 4, 5));
        block("emergency_lamp", new FixtureBlock(metal().lightLevel(s -> s.getValue(BlockStateProperties.LIT) ? 10 : 0).noOcclusion(), true, 4, 7));
        block("floodlight", new FixtureBlock(metal().lightLevel(s -> s.getValue(BlockStateProperties.LIT) ? 15 : 0).noOcclusion(), false, 6, 8));
    }
    public static final RegistryObject<TileEntityType<SirenTile>> SIREN_TILE = TILES.register("siren",
            () -> TileEntityType.Builder.of(SirenTile::new, SIREN.get()).build(null));
    public static final RegistryObject<Item> LINKER = ITEMS.register("linker",
            () -> new LinkerItem(new Item.Properties().tab(TAB).stacksTo(1)));

    public static final RegistryObject<SoundEvent> PISTOL_SOUND = sound("pistol");
    public static final RegistryObject<SoundEvent> RIFLE_SOUND = sound("rifle");
    public static final RegistryObject<SoundEvent> SHOTGUN_SOUND = sound("shotgun");
    public static final RegistryObject<SoundEvent> SNIPER_SOUND = sound("sniper");
    public static final RegistryObject<SoundEvent> TASER_SOUND = sound("taser");
    public static final RegistryObject<SoundEvent> RELOAD_SOUND = sound("reload");
    public static final RegistryObject<SoundEvent> GARAGE_SOUND = sound("garage");
    public static final RegistryObject<SoundEvent> ANNOUNCE_ALARM = sound("announce_alarm");
    public static final RegistryObject<SoundEvent> ANNOUNCE_LOCKDOWN = sound("announce_lockdown");
    public static final RegistryObject<SoundEvent> ANNOUNCE_CLEAR = sound("announce_clear");

    private static final java.util.Map<String, RegistryObject<SoundEvent>> VOICES = new java.util.HashMap<>();
    static {
        for (String name : new String[]{"voice_hour6", "voice_hour7", "voice_hour8", "voice_hour12", "voice_hour13", "voice_hour18",
                "voice_hour19", "voice_hour22", "mission_start", "mission_done", "mission_failed", "empty", "radio_send", "radio_receive",
                "voice_red", "voice_evac", "voice_yellow", "test_start", "test_end"}) {
            VOICES.put(name, sound(name));
        }
    }

    static SoundEvent voice(String name) {
        return VOICES.get(name).get();
    }

    public static final RegistryObject<Item> AMMO_9MM = item("ammo_9mm");
    public static final RegistryObject<Item> AMMO_RIFLE = item("ammo_rifle");
    public static final RegistryObject<Item> AMMO_SHELL = item("ammo_shell");
    static {
        gun("pistol", GunItem.Gun.PISTOL, AMMO_9MM);
        gun("smg", GunItem.Gun.SMG, AMMO_9MM);
        gun("rifle", GunItem.Gun.RIFLE, AMMO_RIFLE);
        gun("sniper", GunItem.Gun.SNIPER, AMMO_RIFLE);
        gun("shotgun", GunItem.Gun.SHOTGUN, AMMO_SHELL);
        gun("taser", GunItem.Gun.TASER, null);
        ITEMS.register("medkit", () -> new MedkitItem(new Item.Properties().tab(TAB).durability(12)));
        ITEMS.register("baton", () -> new SwordItem(ItemTier.IRON, 2, -2.0F, new Item.Properties().tab(TAB)));
        ITEMS.register("wrench", () -> new SwordItem(ItemTier.STONE, 2, -2.6F, new Item.Properties().tab(TAB)));

        for (String part : new String[]{"part_magazine", "part_shell", "part_hand"}) {
            ITEMS.register(part, () -> new Item(new Item.Properties()));
        }
        ITEMS.register("tablet", () -> new TabletItem(new Item.Properties().tab(TAB).stacksTo(1)));
        block("site_terminal", new TerminalBlock(metal().noOcclusion().lightLevel(s -> 7)));
        block("stairs_n", new net.minecraft.block.StairsBlock(net.minecraft.block.Blocks.STONE::defaultBlockState, metal()));
        ITEMS.register("radio", () -> new RadioItem(new Item.Properties().tab(TAB).stacksTo(1)));

        Terrain.init();
        Decor.init();
        for (String kind : new String[]{"patrol", "exit", "cell", "work"}) {
            block("waypoint_" + kind, new WaypointBlock(kind, metal().noOcclusion()));
        }
    }
    public static final RegistryObject<Block> LOUDSPEAKER = block("loudspeaker", new LoudspeakerBlock(metal().noOcclusion()));
    public static final RegistryObject<TileEntityType<CameraTile>> CAMERA_TILE = TILES.register("camera",
            () -> TileEntityType.Builder.of(CameraTile::new, CAMERA.get()).build(null));
    public static final RegistryObject<Block> GARAGE_DOOR = block("garage_door", new GarageDoorBlock(
            AbstractBlock.Properties.of(Material.METAL).strength(8.0F, 1200.0F).noOcclusion()));
    public static final RegistryObject<TileEntityType<GarageDoorTile>> GARAGE_DOOR_TILE = TILES.register("garage_door",
            () -> TileEntityType.Builder.of(GarageDoorTile::new, GARAGE_DOOR.get()).build(null));

    private static RegistryObject<SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> new SoundEvent(new ResourceLocation(ScpFacility.ID, name)));
    }

    private static RegistryObject<Item> item(String name) {
        return ITEMS.register(name, () -> new Item(new Item.Properties().tab(TAB)));
    }

    private static void gun(String name, GunItem.Gun gun, RegistryObject<Item> ammo) {
        ITEMS.register(name, () -> new GunItem(gun, ammo == null ? null : ammo::get, new Item.Properties().tab(TAB).stacksTo(1)));
    }

    private static RegistryObject<Item> card(String name, int level) {
        return ITEMS.register(name, () -> new Cards(level, new Item.Properties().tab(TAB).stacksTo(1)));
    }

    private static AbstractBlock.Properties metal() {
        return AbstractBlock.Properties.of(Material.METAL).strength(3.0F, 8.0F);
    }

    static RegistryObject<Block> block(String name, Block instance) {
        RegistryObject<Block> result = BLOCKS.register(name, () -> instance);
        ITEMS.register(name, () -> new BlockItem(result.get(), new Item.Properties().tab(TAB)));
        return result;
    }
}
