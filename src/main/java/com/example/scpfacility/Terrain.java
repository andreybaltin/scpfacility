package com.example.scpfacility;

import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.GlassBlock;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;

/** Plain building blocks. Generated list; the textures are drawn by the asset script. */
public class Terrain {
    public static final String[] GLASS = {"window_glass", "cell_glass"};

    static void init() {
        for (String name : new String[]{"wall_panel", "wall_panel_dark", "wall_white", "wall_hazard", "wall_red", "wall_concrete", "floor_tile", "floor_steel", "floor_hazard", "ceiling_tile", "roof_plate", "asphalt", "asphalt_line_x", "asphalt_dash_x", "crosswalk_x", "asphalt_line_z", "asphalt_dash_z", "crosswalk_z", "sidewalk", "curb", "runway", "marking_white"}) {
            boolean metal = name.startsWith("wall_panel") || name.startsWith("roof") || name.startsWith("floor_steel");
            Registry.block(name, new Block(AbstractBlock.Properties.of(metal ? Material.METAL : Material.STONE)
                    .strength(3.0F, 9.0F).sound(metal ? SoundType.METAL : SoundType.STONE)));
        }
        for (String name : GLASS) {
            Registry.block(name, new GlassBlock(AbstractBlock.Properties.of(Material.GLASS).strength(1.5F, 6.0F)
                    .sound(SoundType.GLASS).noOcclusion()));
        }
    }
}
