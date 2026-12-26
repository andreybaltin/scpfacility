package com.example.scpfacility;

import net.minecraft.block.AbstractBlock;
import net.minecraft.block.material.Material;

/** Furniture added in 0.8; generated together with the models. */
public class Decor {
    static void init() {
        Registry.block("lab_bench", new DecorBlock(AbstractBlock.Properties.of(Material.METAL).strength(2.0F, 6.0F).noOcclusion(), 0, 0, 0, 16, 16, 16));
        Registry.block("bunk_bed", new DecorBlock(AbstractBlock.Properties.of(Material.METAL).strength(2.0F, 6.0F).noOcclusion(), 0, 0, 0, 16, 16, 16));
        Registry.block("toilet", new DecorBlock(AbstractBlock.Properties.of(Material.METAL).strength(2.0F, 6.0F).noOcclusion(), 4, 0, 4, 12, 16, 15));
        Registry.block("sink", new DecorBlock(AbstractBlock.Properties.of(Material.METAL).strength(2.0F, 6.0F).noOcclusion(), 3, 0, 8, 13, 15, 16));
        Registry.block("control_desk", new DecorBlock(AbstractBlock.Properties.of(Material.METAL).strength(2.0F, 6.0F).noOcclusion(), 0, 0, 3, 16, 16, 16));
        Registry.block("wall_monitor", new DecorBlock(AbstractBlock.Properties.of(Material.METAL).strength(2.0F, 6.0F).noOcclusion(), 1, 0, 14, 15, 14, 16));
        Registry.block("radio_set", new DecorBlock(AbstractBlock.Properties.of(Material.METAL).strength(2.0F, 6.0F).noOcclusion(), 3, 0, 4, 13, 15, 11));
        Registry.block("generator", new DecorBlock(AbstractBlock.Properties.of(Material.METAL).strength(2.0F, 6.0F).noOcclusion(), 0, 0, 1, 16, 16, 14));
        Registry.block("barrel_yellow", new DecorBlock(AbstractBlock.Properties.of(Material.METAL).strength(2.0F, 6.0F).noOcclusion(), 2, 0, 2, 14, 15, 14));
        Registry.block("barrel_red", new DecorBlock(AbstractBlock.Properties.of(Material.METAL).strength(2.0F, 6.0F).noOcclusion(), 2, 0, 2, 14, 15, 14));
        Registry.block("pallet_boxes", new DecorBlock(AbstractBlock.Properties.of(Material.METAL).strength(2.0F, 6.0F).noOcclusion(), 0, 0, 0, 16, 14, 16));
        Registry.block("vent_grate", new DecorBlock(AbstractBlock.Properties.of(Material.METAL).strength(2.0F, 6.0F).noOcclusion(), 0, 0, 14, 16, 16, 16));
        Registry.block("pipe", new DecorBlock(AbstractBlock.Properties.of(Material.METAL).strength(2.0F, 6.0F).noOcclusion(), 4, 4, 0, 12, 12, 16));
        Registry.block("pipe_vertical", new DecorBlock(AbstractBlock.Properties.of(Material.METAL).strength(2.0F, 6.0F).noOcclusion(), 4, 0, 4, 12, 16, 12));
        Registry.block("railing", new DecorBlock(AbstractBlock.Properties.of(Material.METAL).strength(2.0F, 6.0F).noOcclusion(), 0, 0, 7, 16, 14, 9));
        Registry.block("turnstile", new DecorBlock(AbstractBlock.Properties.of(Material.METAL).strength(2.0F, 6.0F).noOcclusion(), 3, 0, 2, 13, 11, 14));
        Registry.block("sofa", new DecorBlock(AbstractBlock.Properties.of(Material.METAL).strength(2.0F, 6.0F).noOcclusion(), 0, 0, 3, 16, 14, 16));
        Registry.block("door_keypad", new DecorBlock(AbstractBlock.Properties.of(Material.METAL).strength(2.0F, 6.0F).noOcclusion(), 5, 4, 14, 11, 12, 16));
        Registry.block("ammo_crate", new DecorBlock(AbstractBlock.Properties.of(Material.METAL).strength(2.0F, 6.0F).noOcclusion(), 1, 0, 3, 15, 11, 13));
        Registry.block("shelf", new DecorBlock(AbstractBlock.Properties.of(Material.METAL).strength(2.0F, 6.0F).noOcclusion(), 0, 0, 2, 16, 16, 14));
        Registry.block("centrifuge", new DecorBlock(AbstractBlock.Properties.of(Material.METAL).strength(2.0F, 6.0F).noOcclusion(), 3, 0, 2, 13, 9, 13));
        Registry.block("chem_tank", new DecorBlock(AbstractBlock.Properties.of(Material.METAL).strength(2.0F, 6.0F).noOcclusion(), 3, 0, 2, 13, 16, 13));
        Registry.block("monitor_wall", new DecorBlock(AbstractBlock.Properties.of(Material.METAL).strength(2.0F, 6.0F).noOcclusion(), 0, 0, 10, 16, 16, 16));
        Registry.block("cell_toilet", new DecorBlock(AbstractBlock.Properties.of(Material.METAL).strength(2.0F, 6.0F).noOcclusion(), 4, 0, 8, 12, 8, 15));
    }
}
