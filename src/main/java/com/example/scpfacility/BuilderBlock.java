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
import net.minecraft.world.server.ServerWorld;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Right-click twice to build the whole facility to the north of this block. */
public class BuilderBlock extends Block {
    private final Map<UUID, Long> confirm = new HashMap<>();

    private final boolean city;

    public BuilderBlock(Properties properties) {
        this(properties, false);
    }

    public BuilderBlock(Properties properties, boolean city) {
        super(properties);
        this.city = city;
    }

    @Override
    public ActionResultType use(BlockState state, World world, BlockPos pos, PlayerEntity player,
                                Hand hand, BlockRayTraceResult hit) {
        if (world.isClientSide || hand != Hand.MAIN_HAND) return ActionResultType.sidedSuccess(world.isClientSide);
        String message;
        Long asked = confirm.get(player.getUUID());
        if (!player.hasPermissions(2) && !player.isCreative()) {
            message = "message.scpfacility.denied";
        } else if (pos.getY() < 2 || pos.getY() > 230) {
            message = "message.scpfacility.bad_height";
        } else if (asked == null || world.getGameTime() - asked > 200) {
            confirm.put(player.getUUID(), world.getGameTime());
            message = city ? "message.scpfacility.city_confirm" : "message.scpfacility.confirm";
        } else {
            confirm.remove(player.getUUID());
            message = BaseBuilder.start((ServerWorld) world, pos, player.getUUID(), city)
                    ? "message.scpfacility.building" : "message.scpfacility.busy";
        }
        player.displayClientMessage(new TranslationTextComponent(message), false);
        return ActionResultType.SUCCESS;
    }
}
