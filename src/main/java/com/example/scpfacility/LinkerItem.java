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
                boolean linked = FacilityData.get((ServerWorld) world).toggleDoor(pos);
                player.displayClientMessage(new TranslationTextComponent(
                        linked ? "message.scpfacility.linked" : "message.scpfacility.unlinked"), true);
            }
        }
        return ActionResultType.sidedSuccess(world.isClientSide);
    }
}
