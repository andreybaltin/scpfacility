package com.example.scpfacility;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.world.World;

/** The facility system carried in the hand; the access level comes from the card in the other hand. */
public class TabletItem extends Item {
    public TabletItem(Properties properties) {
        super(properties);
    }

    @Override
    public ActionResult<ItemStack> use(World world, PlayerEntity player, Hand hand) {
        if (player instanceof ServerPlayerEntity) Network.sendPage((ServerPlayerEntity) player, 0, "dashboard", "", true);
        return ActionResult.sidedSuccess(player.getItemInHand(hand), world.isClientSide);
    }
}
