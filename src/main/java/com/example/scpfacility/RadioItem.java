package com.example.scpfacility;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.world.World;

/** A hand radio: calls the staff and talks to other players who carry one. */
public class RadioItem extends Item {
    public RadioItem(Properties properties) {
        super(properties);
    }

    @Override
    public ActionResult<ItemStack> use(World world, PlayerEntity player, Hand hand) {
        if (player instanceof ServerPlayerEntity) Network.openRadio((ServerPlayerEntity) player);
        return ActionResult.sidedSuccess(player.getItemInHand(hand), world.isClientSide);
    }
}
