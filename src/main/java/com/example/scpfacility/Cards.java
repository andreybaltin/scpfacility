package com.example.scpfacility;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.util.Hand;

/** Access card of level 1-5. A card opens every door of its level and below. */
public class Cards extends Item {
    private final int level;

    public Cards(int level, Properties properties) {
        super(properties);
        this.level = level;
    }

    /** Highest card level held in either hand, 0 without a card. */
    public static int level(PlayerEntity player) {
        // operators in creative mode need no card
        if (player.isCreative()) return 5;
        int best = 0;
        for (Hand hand : Hand.values()) {
            Item item = player.getItemInHand(hand).getItem();
            if (item instanceof Cards) best = Math.max(best, ((Cards) item).level);
        }
        return best;
    }
}
