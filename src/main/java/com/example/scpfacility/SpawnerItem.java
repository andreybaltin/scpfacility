package com.example.scpfacility;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.item.Item;
import net.minecraft.item.ItemUseContext;
import net.minecraft.util.ActionResultType;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.server.ServerWorld;
import java.util.function.Supplier;

/** A spawn egg that looks its entity type up only when used. */
public class SpawnerItem extends Item {
    private final Supplier<EntityType<?>> type;
    public final int primary;
    public final int secondary;

    public SpawnerItem(Supplier<EntityType<?>> type, int primary, int secondary, Properties properties) {
        super(properties);
        this.type = type;
        this.primary = primary;
        this.secondary = secondary;
    }

    @Override
    public ActionResultType useOn(ItemUseContext context) {
        if (!(context.getLevel() instanceof ServerWorld)) return ActionResultType.SUCCESS;
        BlockPos pos = context.getClickedPos();
        if (!context.getLevel().getBlockState(pos).getCollisionShape(context.getLevel(), pos).isEmpty()) {
            pos = pos.relative(context.getClickedFace());
        }
        Entity spawned = type.get().spawn((ServerWorld) context.getLevel(), context.getItemInHand(), context.getPlayer(),
                pos, SpawnReason.SPAWN_EGG, true, false);
        if (spawned != null && context.getPlayer() != null && !context.getPlayer().isCreative()) context.getItemInHand().shrink(1);
        return ActionResultType.CONSUME;
    }
}
