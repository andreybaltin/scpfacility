package com.example.scpfacility;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.world.server.ServerWorld;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/** What the radio buttons do on the server. */
public class Radio {
    public enum Call { GUARDS, MTF, MEDIC, ENGINEER, REPORT, CANCEL, MESSAGE }

    private static boolean carries(PlayerEntity player) {
        return player.inventory.items.stream().anyMatch(s -> s.getItem() instanceof RadioItem)
                || player.getOffhandItem().getItem() instanceof RadioItem;
    }

    public static void handle(ServerPlayerEntity player, Call call, String text) {
        if (!carries(player)) return;
        ServerWorld world = player.getLevel();
        world.playSound(null, player.blockPosition(), Registry.voice("radio_send"), SoundCategory.PLAYERS, 0.8F, 1.0F);
        if (call == Call.MESSAGE) {
            String clean = text.trim();
            if (clean.isEmpty()) return;
            for (ServerPlayerEntity other : world.getServer().getPlayerList().getPlayers()) {
                if (!carries(other)) continue;
                other.displayClientMessage(new TranslationTextComponent("message.scpfacility.radio",
                        player.getDisplayName(), clean).withStyle(TextFormatting.GREEN), false);
                other.playNotifySound(Registry.voice("radio_receive"), SoundCategory.PLAYERS, 0.8F, 1.0F);
            }
            return;
        }
        AxisAlignedBB around = new AxisAlignedBB(player.blockPosition()).inflate(250);
        if (call == Call.REPORT) {
            int staff = world.getEntitiesOfClass(NpcEntity.class, around, e -> e.isAlive() && e.role() != NpcEntity.Role.CLASS_D).size();
            int loose = world.getEntitiesOfClass(AnomalyEntity.class, around, e -> e.isAlive() && e.home() == null).size();
            reply(player, new TranslationTextComponent("message.scpfacility.radio_report", staff, loose, Schedule.hour(world)));
            return;
        }
        if (call == Call.CANCEL) {
            world.getEntitiesOfClass(NpcEntity.class, around).forEach(n -> n.orderUntil = 0);
            reply(player, new TranslationTextComponent("message.scpfacility.radio_cancel"));
            return;
        }
        NpcEntity.Role role = call == Call.GUARDS ? NpcEntity.Role.GUARD : call == Call.MTF ? NpcEntity.Role.MTF
                : call == Call.MEDIC ? NpcEntity.Role.MEDIC : NpcEntity.Role.ENGINEER;
        int wanted = call == Call.GUARDS ? 3 : call == Call.MTF ? 4 : call == Call.MEDIC ? 1 : 2;
        List<NpcEntity> coming = world.getEntitiesOfClass(NpcEntity.class, around,
                        e -> e.isAlive() && e.role() == role && e.mission == 0 && e.escorting == null)
                .stream().sorted(Comparator.comparingDouble(player::distanceToSqr)).limit(wanted).collect(Collectors.toList());
        for (NpcEntity npc : coming) {
            npc.stand();
            npc.chat = 0;
            npc.orderPos = player.blockPosition();
            npc.orderUntil = world.getGameTime() + 20 * 60;
        }
        reply(player, coming.isEmpty() ? new TranslationTextComponent("message.scpfacility.radio_nobody")
                : new TranslationTextComponent("message.scpfacility.radio_coming", coming.size()));
    }

    private static void reply(ServerPlayerEntity player, net.minecraft.util.text.ITextComponent text) {
        player.displayClientMessage(new StringTextComponent("").append(text).withStyle(TextFormatting.GREEN), false);
        player.playNotifySound(Registry.voice("radio_receive"), SoundCategory.PLAYERS, 0.8F, 1.0F);
    }
}
