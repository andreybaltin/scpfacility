package com.example.scpfacility;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemUseContext;
import net.minecraft.util.ActionResultType;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.world.World;
import net.minecraft.world.server.ServerWorld;

public class LinkerItem extends Item {
    public LinkerItem(Properties properties) {
        super(properties);
    }

    @Override
    public ActionResultType onItemUseFirst(net.minecraft.item.ItemStack stack, ItemUseContext context) {
        World world = context.getLevel();
        BlockPos pos = context.getClickedPos();
        PlayerEntity player = context.getPlayer();
        if (player == null || DoorOps.base(world, pos) == null) return ActionResultType.PASS;
        if (!world.isClientSide) {
            if (!player.hasPermissions(2)) {
                player.displayClientMessage(new TranslationTextComponent("message.scpfacility.denied"), true);
            } else {
                pos = DoorOps.base(world, pos);
                FacilityData data = FacilityData.get((ServerWorld) world);
                String message = "message.scpfacility.unlinked";
                if (player.isShiftKeyDown() && data.doors().containsKey(pos)) {
                    // Shift + click on a linked door: next card level
                    data.setLevel(pos, data.level(pos) % 5 + 1);
                    player.displayClientMessage(new TranslationTextComponent("message.scpfacility.level", data.level(pos)), true);
                    return ActionResultType.sidedSuccess(false);
                }
                if (!data.unlink(pos)) {
                    // a linker renamed on an anvil gives its name to the door
                    String name = stack.hasCustomHoverName() ? stack.getHoverName().getString() : "";
                    if (name.length() > 40) name = name.substring(0, 40);
                    message = data.link(pos, name) ? "message.scpfacility.linked" : "message.scpfacility.full";
                }
                player.displayClientMessage(new TranslationTextComponent(message), true);
            }
        }
        return ActionResultType.sidedSuccess(world.isClientSide);
    }
}
