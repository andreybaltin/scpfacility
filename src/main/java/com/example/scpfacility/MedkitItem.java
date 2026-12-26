package com.example.scpfacility;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.ActionResultType;
import net.minecraft.util.Hand;
import net.minecraft.world.World;

/** Heals the holder, or the creature it is used on. */
public class MedkitItem extends Item {
    public MedkitItem(Properties properties) {
        super(properties);
    }

    private ActionResultType heal(PlayerEntity player, ItemStack stack, LivingEntity target) {
        if (player.getCooldowns().isOnCooldown(this) || target.getHealth() >= target.getMaxHealth()) return ActionResultType.PASS;
        if (!player.level.isClientSide) {
            target.heal(10);
            stack.hurtAndBreak(1, player, p -> { });
            player.getCooldowns().addCooldown(this, 30);
        }
        return ActionResultType.sidedSuccess(player.level.isClientSide);
    }

    @Override
    public ActionResult<ItemStack> use(World world, PlayerEntity player, Hand hand) {
        ItemStack stack = player.getItemInHand(hand);
        return new ActionResult<>(heal(player, stack, player), stack);
    }

    @Override
    public ActionResultType interactLivingEntity(ItemStack stack, PlayerEntity player, LivingEntity target, Hand hand) {
        return heal(player, stack, target);
    }
}
