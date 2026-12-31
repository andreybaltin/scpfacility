package com.example.scpfacility;

import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.util.DamageSource;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.world.server.ServerWorld;
import org.apache.logging.log4j.LogManager;
import java.util.Comparator;
import java.util.UUID;

/**
 * A test on a contained anomaly. The team gathers at the chamber window, then the test runs: a Class-D stands
 * outside (observation), goes in (contact) or the anomaly is provoked (stimulus). A report and research points follow.
 */
public class Experiments {
    public enum Test {
        OBSERVE(15, 5, 0.0F, 0.0F),
        CONTACT(20, 15, 0.45F, 0.02F),
        STIMULUS(20, 25, 0.25F, 0.15F);

        final int seconds, points;
        /** Chance that the subject dies and that the chamber fails, for a hostile anomaly. */
        final float death, breach;

        Test(int seconds, int points, float death, float breach) {
            this.seconds = seconds;
            this.points = points;
            this.death = death;
            this.breach = breach;
        }

        public String id() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    public static class Running {
        AnomalyEntity.Kind kind;
        Test test;
        UUID anomaly, subject, observer, owner;
        BlockPos home;
        boolean inside;
        long deadline;

        CompoundNBT save() {
            CompoundNBT tag = new CompoundNBT();
            tag.putString("kind", kind.name());
            tag.putString("test", test.name());
            tag.putUUID("anomaly", anomaly);
            tag.putUUID("subject", subject);
            tag.putUUID("observer", observer);
            if (owner != null) tag.putUUID("owner", owner);
            tag.putLong("home", home.asLong());
            tag.putBoolean("inside", inside);
            tag.putLong("deadline", deadline);
            return tag;
        }

        static Running load(CompoundNBT tag) {
            Running r = new Running();
            r.kind = AnomalyEntity.Kind.valueOf(tag.getString("kind"));
            r.test = Test.valueOf(tag.getString("test"));
            r.anomaly = tag.getUUID("anomaly");
            r.subject = tag.getUUID("subject");
            r.observer = tag.getUUID("observer");
            if (tag.hasUUID("owner")) r.owner = tag.getUUID("owner");
            r.home = BlockPos.of(tag.getLong("home"));
            r.inside = tag.getBoolean("inside");
            r.deadline = tag.getLong("deadline");
            return r;
        }
    }

    /** Null when the test was ordered, otherwise why it could not be. */
    public static ITextComponent start(ServerWorld world, BlockPos from, UUID owner, AnomalyEntity.Kind kind, Test test) {
        FacilityData data = FacilityData.get(world);
        if (data.alarm() || data.lockdown()) return new TranslationTextComponent("message.scpfacility.mission_alarm");
        if (data.experiment != null) return new TranslationTextComponent("message.scpfacility.test_busy");
        AxisAlignedBB around = new AxisAlignedBB(from).inflate(250);
        AnomalyEntity anomaly = world.getEntitiesOfClass(AnomalyEntity.class, around,
                        a -> a.isAlive() && a.kind() == kind && a.home() != null).stream()
                .min(Comparator.comparingDouble(a -> a.blockPosition().distSqr(from))).orElse(null);
        if (anomaly == null) return new TranslationTextComponent("message.scpfacility.test_no_anomaly");
        BlockPos home = anomaly.home();
        NpcEntity subject = nearest(world, around, home, NpcEntity.Role.CLASS_D);
        NpcEntity observer = nearest(world, around, home, NpcEntity.Role.SCIENTIST);
        if (subject == null || observer == null) {
            return new TranslationTextComponent("message.scpfacility.mission_short", new TranslationTextComponent(
                    "entity.scpfacility.npc_" + (subject == null ? "class_d" : "scientist")));
        }
        Running r = new Running();
        r.kind = kind;
        r.test = test;
        r.anomaly = anomaly.getUUID();
        r.subject = subject.getUUID();
        r.observer = observer.getUUID();
        r.owner = owner;
        r.home = home;
        r.deadline = world.getGameTime() + 20 * 20;
        data.experiment = r;
        data.log("test_start", anomaly.getType().getDescription(), new TranslationTextComponent("test.scpfacility." + test.id()));
        data.setDirty();
        Announcer.play(world, Registry.voice("test_start"));
        LogManager.getLogger(ScpFacility.ID).info("experiment {} {} gathering", kind.id(), test.id());
        return null;
    }

    private static NpcEntity nearest(ServerWorld world, AxisAlignedBB around, BlockPos to, NpcEntity.Role role) {
        return world.getEntitiesOfClass(NpcEntity.class, around,
                        e -> e.isAlive() && e.role() == role && e.mission == 0 && e.escorting == null && !e.testing())
                .stream().min(Comparator.comparingDouble(e -> e.blockPosition().distSqr(to))).orElse(null);
    }

    public static void tick(ServerWorld world) {
        FacilityData data = FacilityData.get(world);
        Running r = data.experiment;
        if (r == null || !world.hasChunkAt(r.home)) return;
        net.minecraft.entity.Entity a = world.getEntity(r.anomaly);
        net.minecraft.entity.Entity s = world.getEntity(r.subject);
        net.minecraft.entity.Entity o = world.getEntity(r.observer);
        long now = world.getGameTime();
        boolean lost = !(a instanceof AnomalyEntity) || !a.isAlive() || ((AnomalyEntity) a).home() == null
                || !(s instanceof NpcEntity) || !s.isAlive();
        if (lost || data.alarm()) {
            if (s instanceof NpcEntity && s.isAlive()) goBack(world, data, r, (NpcEntity) s);
            data.experiment = null;
            data.log("test_abort");
            data.setDirty();
            LogManager.getLogger(ScpFacility.ID).info("experiment {} aborted", r.kind.id());
            return;
        }
        NpcEntity subject = (NpcEntity) s;
        NpcEntity observer = o instanceof NpcEntity && o.isAlive() ? (NpcEntity) o : null;
        BlockPos window = r.home.offset(0, 0, 10);
        if (observer != null) {
            observer.orderPos = window.offset(-2, 0, 0);
            observer.orderUntil = now + 60;
            observer.experiment = true;
        }
        BlockPos spot = r.inside && r.test != Test.OBSERVE ? r.home.offset(0, 0, 4) : window;
        subject.orderPos = spot;
        subject.orderUntil = now + 60;
        subject.experiment = true;
        if (!r.inside) {
            if (now < r.deadline && subject.blockPosition().distSqr(window) > 4) return;
            // the escort brings the subject to the window, then into the chamber
            subject.stand();
            subject.getNavigation().stop();
            BlockPos to = r.test == Test.OBSERVE ? window : r.home.offset(0, 0, 4);
            subject.teleportTo(to.getX() + 0.5, to.getY(), to.getZ() + 0.5);
            subject.orderPos = to;
            r.inside = true;
            r.deadline = now + 20L * r.test.seconds;
            world.playSound(null, window, Registry.DOOR_SOUND.get(), net.minecraft.util.SoundCategory.BLOCKS, 1.0F, 1.0F);
            data.setDirty();
            return;
        }
        if (observer != null) observer.swing(net.minecraft.util.Hand.MAIN_HAND);
        if (now >= r.deadline) finish(world, data, r, (AnomalyEntity) a, subject);
    }

    private static void goBack(ServerWorld world, FacilityData data, Running r, NpcEntity subject) {
        subject.orderUntil = 0;
        subject.experiment = false;
        BlockPos cell = subject.cell() != null ? subject.cell() : r.home.offset(0, 0, 11);
        subject.stand();
        subject.teleportTo(cell.getX() + 0.5, cell.getY(), cell.getZ() + 0.5);
        subject.getNavigation().stop();
    }

    private static void finish(ServerWorld world, FacilityData data, Running r, AnomalyEntity anomaly, NpcEntity subject) {
        boolean hostile = r.kind.hostile || r.kind == AnomalyEntity.Kind.SCP_096;
        boolean dies = hostile && world.random.nextFloat() < r.test.death;
        boolean breach = hostile && world.random.nextFloat() < r.test.breach;
        ITextComponent name = anomaly.getType().getDescription();
        if (dies) {
            subject.hurt(DamageSource.GENERIC, 1000);
        } else {
            if (r.kind == AnomalyEntity.Kind.SCP_999) subject.setHealth(subject.getMaxHealth());
            else if (hostile && r.test != Test.OBSERVE) subject.setHealth(Math.max(2, subject.getHealth() * 0.5F));
            goBack(world, data, r, subject);
        }
        int points = r.test.points * (hostile ? 2 : 1);
        data.research += points;
        data.studied.merge(r.kind.id(), 1, Integer::sum);
        data.count("experiments");
        data.experiment = null;
        ITextComponent report = new TranslationTextComponent("report.scpfacility." + r.kind.id());
        ITextComponent result = new TranslationTextComponent(dies ? "report.scpfacility.dead" : "report.scpfacility.alive", points);
        data.log("test_done", name, result);
        data.log("test_note", name, report);
        data.setDirty();
        Announcer.play(world, Registry.voice("test_end"));
        ServerPlayerEntity player = r.owner == null ? null : world.getServer().getPlayerList().getPlayer(r.owner);
        if (player != null) {
            player.displayClientMessage(new TranslationTextComponent("message.scpfacility.test_report", name, report, result), false);
        }
        LogManager.getLogger(ScpFacility.ID).info("experiment {} {} done, died={} breach={}", r.kind.id(), r.test.id(), dies, breach);
        if (breach) anomaly.breakOut();
    }
}
