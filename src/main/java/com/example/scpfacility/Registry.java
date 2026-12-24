package com.example.scpfacility;

import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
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
    public static final RegistryObject<TileEntityType<SirenTile>> SIREN_TILE = TILES.register("siren",
            () -> TileEntityType.Builder.of(SirenTile::new, SIREN.get()).build(null));
    public static final RegistryObject<Item> LINKER = ITEMS.register("linker",
            () -> new LinkerItem(new Item.Properties().tab(TAB).stacksTo(1)));

    private static RegistryObject<Item> card(String name, int level) {
        return ITEMS.register(name, () -> new Cards(level, new Item.Properties().tab(TAB).stacksTo(1)));
    }

    private static AbstractBlock.Properties metal() {
        return AbstractBlock.Properties.of(Material.METAL).strength(3.0F, 8.0F);
    }

    private static RegistryObject<Block> block(String name, Block instance) {
        RegistryObject<Block> result = BLOCKS.register(name, () -> instance);
        ITEMS.register(name, () -> new BlockItem(result.get(), new Item.Properties().tab(TAB)));
        return result;
    }
}
