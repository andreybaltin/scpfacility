package com.example.scpfacility;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.ActionResultType;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.BlockRayTraceResult;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.world.World;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;

public class ConsoleBlock extends Block {
    public ConsoleBlock(Properties properties) {
        super(properties);
    }

    @Override
    public ActionResultType use(BlockState state, World world, BlockPos pos, PlayerEntity player,
                                Hand hand, BlockRayTraceResult hit) {
        if (world.isClientSide) {
            if (player.getItemInHand(hand).getItem() == Registry.KEYCARD.get()) {
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> PanelScreen.open());
            } else {
                player.displayClientMessage(new TranslationTextComponent("message.scpfacility.denied"), true);
            }
        }
        return ActionResultType.sidedSuccess(world.isClientSide);
    }
}
