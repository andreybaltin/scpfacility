package com.example.scpfacility;

import net.minecraft.block.BlockState;
import net.minecraft.block.DoorBlock;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemUseContext;
import net.minecraft.state.properties.DoubleBlockHalf;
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
        BlockState state = world.getBlockState(pos);
        PlayerEntity player = context.getPlayer();
        if (player == null || !(state.getBlock() instanceof DoorBlock)) return ActionResultType.PASS;
        if (!world.isClientSide) {
            if (!player.hasPermissions(2)) {
                player.displayClientMessage(new TranslationTextComponent("message.scpfacility.denied"), true);
            } else {
                if (state.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER) pos = pos.below();
                FacilityData data = FacilityData.get((ServerWorld) world);
                String message = "message.scpfacility.unlinked";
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
