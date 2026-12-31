package com.example.scpfacility;

import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.util.ActionResultType;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.BlockRayTraceResult;
import net.minecraft.world.World;

/** The desk terminal of the facility system. */
public class TerminalBlock extends ConsoleBlock {
    public TerminalBlock(Properties properties) {
        super(properties);
    }

    @Override
    public ActionResultType use(BlockState state, World world, BlockPos pos, PlayerEntity player, Hand hand, BlockRayTraceResult hit) {
        if (player instanceof ServerPlayerEntity) Network.sendPage((ServerPlayerEntity) player, pos.asLong(), "dashboard", "", true);
        return ActionResultType.sidedSuccess(world.isClientSide);
    }
}
