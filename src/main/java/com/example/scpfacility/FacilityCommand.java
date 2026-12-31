package com.example.scpfacility;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.command.CommandSource;
import net.minecraft.command.Commands;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.world.server.ServerWorld;

import java.util.function.BiConsumer;

/** /facility ... - for operators, command blocks and, later, a web bridge over RCON. */
public class FacilityCommand {
    public static void register(CommandDispatcher<CommandSource> dispatcher) {
        dispatcher.register(Commands.literal("facility")
                .requires(s -> s.hasPermission(2))
                .then(toggle("lights", "on", "off", (w, v) -> FacilityData.get(w).setLights(v)))
                .then(toggle("alarm", "on", "off", (w, v) -> FacilityData.get(w).setAlarm(v)))
                .then(toggle("lockdown", "on", "off", (w, v) -> FacilityData.get(w).setLockdown(w, v)))
                .then(toggle("doors", "open", "close", (w, v) -> FacilityData.get(w).setDoors(w, v)))
                .then(Commands.literal("code").then(Commands.argument("digits", StringArgumentType.word()).executes(c -> {
                    boolean ok = FacilityData.get(c.getSource().getLevel()).setCode(StringArgumentType.getString(c, "digits"));
                    c.getSource().sendSuccess(new StringTextComponent(ok ? "code changed" : "code must be 4-8 digits"), false);
                    return ok ? 1 : 0;
                })))
                .then(Commands.literal("city").executes(c -> {
                    boolean started = BaseBuilder.start(c.getSource().getLevel(),
                            new net.minecraft.util.math.BlockPos(c.getSource().getPosition()),
                            c.getSource().getEntity() == null ? java.util.UUID.randomUUID() : c.getSource().getEntity().getUUID(), true);
                    c.getSource().sendSuccess(new StringTextComponent(started ? "building started" : "already building"), true);
                    return started ? 1 : 0;
                }))
                .then(Commands.literal("build").executes(c -> {
                    boolean started = BaseBuilder.start(c.getSource().getLevel(),
                            new net.minecraft.util.math.BlockPos(c.getSource().getPosition()),
                            c.getSource().getEntity() == null ? java.util.UUID.randomUUID() : c.getSource().getEntity().getUUID());
                    c.getSource().sendSuccess(new StringTextComponent(started ? "building started" : "already building"), true);
                    return started ? 1 : 0;
                }))
                .then(Commands.literal("mission").then(Commands.argument("type",
                        com.mojang.brigadier.arguments.StringArgumentType.word()).executes(c -> {
                    String wanted = com.mojang.brigadier.arguments.StringArgumentType.getString(c, "type");
                    for (Missions.Type type : Missions.Type.values()) {
                        if (!type.id().equals(wanted)) continue;
                        net.minecraft.util.text.ITextComponent problem = Missions.start(c.getSource().getLevel(),
                                new net.minecraft.util.math.BlockPos(c.getSource().getPosition()),
                                c.getSource().getEntity() == null ? null : c.getSource().getEntity().getUUID(), type);
                        if (problem == null) return 1;
                        c.getSource().sendFailure(problem);
                        org.apache.logging.log4j.LogManager.getLogger(ScpFacility.ID).info("mission {} refused: {} alarm={} staff={}", wanted,
                                problem.getString(), FacilityData.get(c.getSource().getLevel()).alarm(), c.getSource().getLevel().getEntitiesOfClass(NpcEntity.class,
                                        new net.minecraft.util.math.AxisAlignedBB(new net.minecraft.util.math.BlockPos(c.getSource().getPosition())).inflate(250)).size());
                    }
                    return 0;
                })))
                .then(Commands.literal("system").then(Commands.argument("section",
                        com.mojang.brigadier.arguments.StringArgumentType.greedyString()).executes(c -> site(c.getSource(),
                        com.mojang.brigadier.arguments.StringArgumentType.getString(c, "section"), ""))))
                .then(Commands.literal("run").then(Commands.argument("command",
                        com.mojang.brigadier.arguments.StringArgumentType.greedyString()).executes(c -> site(c.getSource(), "",
                        com.mojang.brigadier.arguments.StringArgumentType.getString(c, "command")))))
                .then(Commands.literal("status").executes(c -> report(c.getSource()))));
    }

    private static LiteralArgumentBuilder<CommandSource> toggle(String name, String on, String off,
                                                                BiConsumer<ServerWorld, Boolean> action) {
        return Commands.literal(name)
                .then(Commands.literal(on).executes(c -> {
                    action.accept(c.getSource().getLevel(), true);
                    return report(c.getSource());
                }))
                .then(Commands.literal(off).executes(c -> {
                    action.accept(c.getSource().getLevel(), false);
                    return report(c.getSource());
                }));
    }

    /** The facility system from the console or a command: run one action, or print a section. */
    private static int site(CommandSource source, String section, String command) {
        net.minecraft.util.math.BlockPos at = new net.minecraft.util.math.BlockPos(source.getPosition());
        net.minecraft.entity.player.ServerPlayerEntity player = source.getEntity() instanceof net.minecraft.entity.player.ServerPlayerEntity
                ? (net.minecraft.entity.player.ServerPlayerEntity) source.getEntity() : null;
        org.apache.logging.log4j.Logger log = org.apache.logging.log4j.LogManager.getLogger(ScpFacility.ID);
        if (!command.isEmpty()) {
            net.minecraft.util.text.ITextComponent problem = SiteSystem.act(source.getLevel(), at, player, 5, command);
            log.info("system run {}: {}", command, problem == null ? "ok" : problem.getString());
            if (problem != null) source.sendFailure(problem);
            return problem == null ? 1 : 0;
        }
        SitePage page = SiteSystem.page(source.getLevel(), at, 5, section);
        log.info("system page {} rows={} rooms={} dots={}", page.section, page.rows.size(), page.rooms.size(), page.dots.size());
        for (SitePage.Row row : page.rows) {
            source.sendSuccess(new StringTextComponent("").append(row.text).append(" ").append(row.value), false);
        }
        return page.rows.size();
    }

    private static int report(CommandSource source) {
        FacilityData d = FacilityData.get(source.getLevel());
        source.sendSuccess(new StringTextComponent("lights=" + d.lights() + " alarm=" + d.alarm()
                + " lockdown=" + d.lockdown() + " doors=" + d.doorCount()), false);
        java.util.Set<net.minecraft.util.math.BlockPos> cells = CellZones.get(source.getLevel());
        int intruders = 0;
        int prisoners = 0;
        for (NpcEntity npc : source.getLevel().getEntitiesOfClass(NpcEntity.class,
                new net.minecraft.util.math.AxisAlignedBB(new net.minecraft.util.math.BlockPos(source.getPosition())).inflate(250))) {
            if (!cells.contains(npc.blockPosition())) continue;
            if (npc.role() == NpcEntity.Role.CLASS_D) prisoners++;
            else intruders++;
        }
        // the server console also gets where everybody is, for finding stuck staff
        if (source.getEntity() == null) {
            for (NpcEntity npc : source.getLevel().getEntitiesOfClass(NpcEntity.class,
                    new net.minecraft.util.math.AxisAlignedBB(new net.minecraft.util.math.BlockPos(source.getPosition())).inflate(250))) {
                org.apache.logging.log4j.LogManager.getLogger(ScpFacility.ID).info("staff {} at {} station {} working {} moving {}",
                        npc.role(), at(npc.blockPosition()), npc.station == null ? "-" : at(npc.station),
                        npc.working, !npc.getNavigation().isDone());
            }
        }
        source.sendSuccess(new StringTextComponent("intruders=" + intruders + " prisoners_in_cells=" + prisoners + " working=" + source.getLevel()
                .getEntitiesOfClass(NpcEntity.class, new net.minecraft.util.math.AxisAlignedBB(
                        new net.minecraft.util.math.BlockPos(source.getPosition())).inflate(250), NpcEntity::isWorking).size()
                + " resting=" + source.getLevel().getEntitiesOfClass(NpcEntity.class, new net.minecraft.util.math.AxisAlignedBB(
                        new net.minecraft.util.math.BlockPos(source.getPosition())).inflate(250), NpcEntity::resting).size()
                + " evacuated=" + source.getLevel().getEntitiesOfClass(NpcEntity.class, new net.minecraft.util.math.AxisAlignedBB(
                        new net.minecraft.util.math.BlockPos(source.getPosition())).inflate(250), n -> n.role() != NpcEntity.Role.CLASS_D
                        && d.points("exit").stream().anyMatch(p -> p.distSqr(n.blockPosition()) < 100)).size()
                + " contained=" + source.getLevel().getEntitiesOfClass(AnomalyEntity.class, new net.minecraft.util.math.AxisAlignedBB(
                        new net.minecraft.util.math.BlockPos(source.getPosition())).inflate(250), e -> e.home() != null).size()), false);
        return 1;
    }

    private static String at(net.minecraft.util.math.BlockPos pos) {
        return pos.getX() + " " + pos.getY() + " " + pos.getZ();
    }
}
