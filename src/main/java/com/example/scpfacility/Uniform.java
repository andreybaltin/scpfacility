package com.example.scpfacility;

import net.minecraft.inventory.EquipmentSlotType;
import net.minecraft.item.ArmorItem;
import net.minecraft.item.IArmorMaterial;
import net.minecraft.item.Item;
import net.minecraft.item.crafting.Ingredient;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.SoundEvents;

/** Clothing of the facility factions. The texture is chosen by the material name. */
public class Uniform implements IArmorMaterial {
    private static final int[] DURABILITY = {195, 225, 240, 165};
    private final String name;
    private final int[] defense;
    private final float toughness;

    /** defense: boots, legs, chest, head */
    private Uniform(String name, float toughness, int... defense) {
        this.name = name;
        this.toughness = toughness;
        this.defense = defense;
    }

    public static void register() {
        add(new Uniform("class_d", 0, 1, 1, 2, 0), false);
        add(new Uniform("scientist", 0, 1, 2, 2, 0), false);
        add(new Uniform("medic", 0, 1, 2, 3, 1), true);
        add(new Uniform("engineer", 0, 2, 3, 4, 2), true);
        add(new Uniform("guard", 1, 2, 5, 6, 2), true);
        add(new Uniform("mtf", 2, 3, 6, 8, 3), true);
    }

    private static void add(Uniform material, boolean helmet) {
        if (helmet) piece(material, "helmet", EquipmentSlotType.HEAD);
        piece(material, "chest", EquipmentSlotType.CHEST);
        piece(material, "legs", EquipmentSlotType.LEGS);
        piece(material, "boots", EquipmentSlotType.FEET);
    }

    private static void piece(Uniform material, String part, EquipmentSlotType slot) {
        Registry.ITEMS.register(material.name + "_" + part,
                () -> new ArmorItem(material, slot, new Item.Properties().tab(Registry.TAB)));
    }

    @Override public int getDurabilityForSlot(EquipmentSlotType slot) { return DURABILITY[slot.getIndex()]; }
    @Override public int getDefenseForSlot(EquipmentSlotType slot) { return defense[slot.getIndex()]; }
    @Override public int getEnchantmentValue() { return 9; }
    @Override public SoundEvent getEquipSound() { return SoundEvents.ARMOR_EQUIP_LEATHER; }
    @Override public Ingredient getRepairIngredient() { return Ingredient.EMPTY; }
    @Override public String getName() { return ScpFacility.ID + ":" + name; }
    @Override public float getToughness() { return toughness; }
    @Override public float getKnockbackResistance() { return 0; }
}
