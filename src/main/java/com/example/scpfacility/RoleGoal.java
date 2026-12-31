package com.example.scpfacility;

import net.minecraft.block.BlockState;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.RandomPositionGenerator;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.particles.ParticleTypes;
import net.minecraft.util.Hand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.server.ServerWorld;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The simple brain of the staff: decide where to go, open doors on the way, do the job. */
public class RoleGoal extends Goal {
    private final NpcEntity npc;
    private final Map<BlockPos, Long> opened = new HashMap<>();
    private BlockPos errand;
        private int cooldown;

    public RoleGoal(NpcEntity npc) {
        this.npc = npc;
        setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        return true;
    }

    @Override
    public void tick() {
        ServerWorld world = (ServerWorld) npc.level;
        FacilityData data = FacilityData.get(world);
        int time = npc.tickCount + npc.getId();
        if (cooldown > 0) cooldown--;
        if (time % 10 == 0 && !npc.resting()) doors(world, data);
        if (npc.role() == NpcEntity.Role.GUARD || npc.role() == NpcEntity.Role.MTF) combat(world);
        if (time % 20 != 0) return;
        if (npc.role() != NpcEntity.Role.CLASS_D && !npc.resting() && inCell(npc)) {
            // never stay in a containment cell
            BlockPos out = nearest(data, "patrol");
            if (out != null) {
                go(out, 1.0);
                return;
            }
        }
        npc.working = false;
        if (world.getGameTime() >= npc.orderUntil) npc.experiment = false;
        if ((npc.role() != NpcEntity.Role.CLASS_D || npc.experiment) && world.getGameTime() < npc.orderUntil) {
            order(data);
            return;
        }
        if (data.alarm()) {
            npc.stand();
            npc.chat = 0;
            alarm(world, data);
            return;
        }
        if (npc.chat > 0) {
            talk(world);
            return;
        }
        switch (npc.role()) {
            case CLASS_D: prisoner(); break;
            case GUARD: guard(world, data); break;
            case SCIENTIST: scientist(world, data); break;
            case MTF: rescue(world, data); break;
            case MEDIC: medic(world, data); break;
            case ENGINEER: engineer(world, data); break;
            case MECHANIC: mechanic(world, data); break;
            default: break;
        }
    }

    // ---- movement

    private boolean close(BlockPos pos, double range) {
        return npc.distanceToSqr(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5) <= range * range;
    }

    private BlockPos heading;

    private void go(BlockPos pos, double speed) {
        // searching a long way through the building is costly: keep the path while it is being walked
        if (pos.equals(heading) && !npc.getNavigation().isDone() && npc.getRandom().nextInt(6) != 0) return;
        heading = pos;
        if (close(pos, 90)) {
            npc.getNavigation().moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, speed);
            return;
        }
        // too far for one path: walk part of the way
        Vector3d step = RandomPositionGenerator.getPosTowards(npc, 16, 5, Vector3d.atCenterOf(pos));
        if (step != null) npc.getNavigation().moveTo(step.x, step.y, step.z, speed);
    }

    private void wander(BlockPos around, int radius) {
        if (!npc.getNavigation().isDone() || npc.getRandom().nextInt(3) != 0) return;
        BlockPos pos = around.offset(npc.getRandom().nextInt(radius * 2 + 1) - radius, 0, npc.getRandom().nextInt(radius * 2 + 1) - radius);
        go(pos, 0.7);
    }

    private void patrol(FacilityData data, String kind) {
        if (errand == null || close(errand, 3) || npc.getRandom().nextInt(60) == 0) errand = pick(data, kind);
        if (errand == null) wander(npc.blockPosition(), 10);
        else go(errand, 0.8);
    }

    private BlockPos pick(FacilityData data, String kind) {
        List<BlockPos> near = new ArrayList<>();
        for (BlockPos pos : data.points(kind)) {
            if (close(pos, 140)) near.add(pos);
        }
        return near.isEmpty() ? null : near.get(npc.getRandom().nextInt(near.size()));
    }

    private BlockPos nearest(FacilityData data, String kind) {
        return data.points(kind).stream().min(Comparator.comparingDouble(p -> p.distSqr(npc.blockPosition()))).orElse(null);
    }

    private boolean inCell(LivingEntity entity) {
        return CellZones.get((ServerWorld) npc.level).contains(entity.blockPosition());
    }

    private boolean guardNear(ServerWorld world) {
        return !world.getEntitiesOfClass(NpcEntity.class, npc.getBoundingBox().inflate(8),
                e -> e.role() == NpcEntity.Role.GUARD).isEmpty();
    }

    /** Staff open doors in front of them and shut them behind; nothing opens during a lockdown. */
    private void doors(ServerWorld world, FacilityData data) {
        opened.entrySet().removeIf(entry -> {
            BlockPos door = entry.getKey();
            if (entry.getValue() > world.getGameTime()) return false;
            // cell doors shut as soon as the doorway is free, other doors once the opener has left
            if (CellZones.isCellDoor(world, door)
                    ? !world.getEntitiesOfClass(LivingEntity.class, new net.minecraft.util.math.AxisAlignedBB(door)).isEmpty()
                    : close(door, 7)) return false;
            if (world.hasChunkAt(door)) DoorOps.setOpen(world, door, false);
            return true;
        });
        if (npc.getNavigation().isDone() && !npc.horizontalCollision) return;
        boolean prisoner = npc.role() == NpcEntity.Role.CLASS_D;
        // in a lockdown only the staff have the clearance to pass
        if (data.lockdown() && prisoner) return;
        boolean inside = inCell(npc);
        // a Class-D does not open doors without an escort, and never to leave the cell
        if (prisoner && (inside || !guardNear(world))) return;
        for (BlockPos door : data.doors().keySet()) {
            if (!close(door, 4) || !world.hasChunkAt(door) || DoorOps.base(world, door) == null
                    || CellZones.isAnomalyDoor(world, door)) continue;
            if (CellZones.isCellDoor(world, door) && !prisoner && !inside
                    && (npc.escorting == null || npc.escorting.cell() == null || npc.escorting.cell().distSqr(door) > 18)) continue;
            if (!DoorOps.isOpen(world.getBlockState(door))) {
                if (data.lockdown()) data.grant(world, door);
                else DoorOps.setOpen(world, door, true);
                opened.put(door, world.getGameTime() + 60);
            }
        }
    }

    // ---- jobs

    private void combat(ServerWorld world) {
        if (cooldown > 0 || npc.tickCount % 5 != 0) return;
        double range = npc.role() == NpcEntity.Role.MTF ? 28 : 18;
        AnomalyEntity target = world.getEntitiesOfClass(AnomalyEntity.class, npc.getBoundingBox().inflate(range),
                e -> e.isAlive() && e.home() == null && (e.kind().hostile || e.getTarget() != null) && npc.canSee(e))
                .stream().min(Comparator.comparingDouble(npc::distanceToSqr)).orElse(null);
        Item held = npc.getMainHandItem().getItem();
        if (target == null || !(held instanceof GunItem)) return;
        double dx = target.getX() - npc.getX();
        double dz = target.getZ() - npc.getZ();
        double dy = target.getY(0.6) - npc.getEyeY();
        npc.yRot = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90;
        npc.xRot = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        npc.yHeadRot = npc.yBodyRot = npc.yRot;
        ((GunItem) held).fire(world, npc);
        npc.swing(Hand.MAIN_HAND);
        cooldown = npc.role() == NpcEntity.Role.MTF ? 8 : 20;
    }

    private void prisoner() {
        ServerWorld world = (ServerWorld) npc.level;
        BlockPos cell = npc.cell();
        if (cell == null) {
            wander(npc.blockPosition(), 4);
            return;
        }
        boolean escorted = !world.getEntitiesOfClass(NpcEntity.class, npc.getBoundingBox().inflate(8),
                e -> e.role() == NpcEntity.Role.GUARD).isEmpty();
        if (npc.testing()) {
            npc.stand();
            npc.task("test");
            if (!close(npc.testPoint, 2) && escorted) go(npc.testPoint, 0.8);
            return;
        }
        if (inCell(npc)) {
            Schedule.Activity now = Schedule.prisoner(world);
            if (now == Schedule.Activity.SLEEP) {
                BlockPos bed = FacilityData.get(world).points("bed").stream()
                        .filter(p -> Math.abs(p.getX() - cell.getX()) <= 3 && Math.abs(p.getZ() - cell.getZ()) <= 14)
                        .findFirst().orElse(null);
                if (bed != null) {
                    sleep(bed);
                    return;
                }
            }
            npc.stand();
            if (now == Schedule.Activity.EAT) {
                npc.task("eat");
                npc.getNavigation().stop();
                eat(world);
            } else {
                npc.task(null);
                wander(cell, 2);
            }
        } else if (escorted) {
            // otherwise he walks only while a guard escorts him
            npc.stand();
            npc.task(null);
            go(cell, 0.8);
        } else {
            npc.getNavigation().stop();
        }
    }

    private void eat(ServerWorld world) {
        if (npc.getRandom().nextInt(3) != 0) return;
        npc.swing(Hand.MAIN_HAND);
        world.sendParticles(new net.minecraft.particles.ItemParticleData(ParticleTypes.ITEM,
                new net.minecraft.item.ItemStack(net.minecraft.item.Items.BREAD)),
                npc.getX(), npc.getY() + 1.1, npc.getZ(), 6, 0.15, 0.05, 0.15, 0.02);
        world.playSound(null, npc.blockPosition(), SoundEvents.GENERIC_EAT, SoundCategory.NEUTRAL, 0.3F, 1.0F);
    }

    /** In testing hours a guard now and then takes one prisoner to a laboratory. */
    private void startTest(ServerWorld world, FacilityData data) {
        if (!Schedule.testingHours(world) || data.lockdown() || npc.getRandom().nextInt(25) != 0) return;
        List<BlockPos> points = new ArrayList<>(data.points("job_test"));
        List<NpcEntity> prisoners = world.getEntitiesOfClass(NpcEntity.class, npc.getBoundingBox().inflate(120),
                e -> e.role() == NpcEntity.Role.CLASS_D && e.isAlive() && e.cell() != null);
        if (points.isEmpty() || prisoners.isEmpty() || prisoners.stream().anyMatch(NpcEntity::testing)) return;
        NpcEntity subject = prisoners.get(npc.getRandom().nextInt(prisoners.size()));
        subject.testPoint = points.get(npc.getRandom().nextInt(points.size()));
        subject.testUntil = world.getGameTime() + 20 * 90;
        npc.escorting = subject;
        npc.station = null;
    }

    private void guard(ServerWorld world, FacilityData data) {
        if (npc.escorting == null) startTest(world, data);
        if (npc.escorting == null || !npc.escorting.isAlive() || inCell(npc.escorting) && !npc.escorting.testing()) {
            npc.escorting = null;
            // one guard for one prisoner: a crowd would jam the narrow cell door
            List<NpcEntity> guards = world.getEntitiesOfClass(NpcEntity.class, npc.getBoundingBox().inflate(200),
                    e -> e != npc && e.role() == NpcEntity.Role.GUARD && e.isAlive());
            for (NpcEntity other : world.getEntitiesOfClass(NpcEntity.class, npc.getBoundingBox().inflate(48),
                    e -> e.role() == NpcEntity.Role.CLASS_D && e.isAlive()
                            && guards.stream().noneMatch(g -> g.escorting == e))) {
                if (other.cell() == null) other.setCell(freeCell(world, data));
                if (other.cell() != null && !inCell(other)) {
                    npc.escorting = other;
                    break;
                }
            }
        }
        if (npc.escorting == null) {
            work(world, data);
            return;
        }
        npc.stand();
        npc.task("escort");
        BlockPos cell = npc.escorting.cell();
        if (inCell(npc.escorting)) {
            // fetching him for a test: unlock the door from the corridor
            BlockPos door = cell.offset(0, 0, 3);
            if (!close(door, 3.5)) go(cell.offset(0, 0, 5), 1.0);
            else if (DoorOps.base(world, door) != null) {
                DoorOps.setOpen(world, door, true);
                opened.put(door, world.getGameTime() + 100);
            }
        } else if (npc.distanceToSqr(npc.escorting) > 9) {
            go(npc.escorting.blockPosition(), 1.0);
        } else {
            go(npc.escorting.testing() ? npc.escorting.testPoint.offset(1, 0, 1) : cell.offset(2, 0, 5), 0.75);
        }
    }

    private BlockPos freeCell(ServerWorld world, FacilityData data) {
        List<NpcEntity> prisoners = world.getEntitiesOfClass(NpcEntity.class, npc.getBoundingBox().inflate(160),
                e -> e.role() == NpcEntity.Role.CLASS_D && e.cell() != null);
        return data.points("cell").stream()
                .filter(pos -> prisoners.stream().noneMatch(p -> pos.equals(p.cell())))
                .min(Comparator.comparingDouble(p -> p.distSqr(npc.blockPosition()))).orElse(null);
    }

    private NpcEntity npcs(ServerWorld world, double range, NpcEntity.Role role) {
        return world.getEntitiesOfClass(NpcEntity.class, npc.getBoundingBox().inflate(range), e -> e != npc && e.isAlive() && e.role() == role)
                .stream().min(Comparator.comparingDouble(npc::distanceToSqr)).orElse(null);
    }

    private void scientist(ServerWorld world, FacilityData data) {
        work(world, data);
    }

    private void rescue(ServerWorld world, FacilityData data) {
        work(world, data);
    }

    /** Called by radio or sent on a mission: go there and wait. */
    private void order(FacilityData data) {
        npc.stand();
        npc.chat = 0;
        npc.station = null;
        npc.task(npc.experiment ? "test" : npc.mission != 0 ? "mission" : "order");
        if (!close(npc.orderPos, 4)) travel(data, npc.orderPos, 1.1);
        else wander(npc.orderPos, 2);
    }

    // ---- alarm

    private AnomalyEntity threat(ServerWorld world, double range) {
        return world.getEntitiesOfClass(AnomalyEntity.class, npc.getBoundingBox().inflate(range),
                e -> e.isAlive() && e.home() == null && e.kind().hostile)
                .stream().min(Comparator.comparingDouble(npc::distanceToSqr)).orElse(null);
    }

    private void alarm(ServerWorld world, FacilityData data) {
        switch (npc.role()) {
            case CLASS_D:
                npc.task(null);
                if (npc.cell() != null && !inCell(npc)) go(npc.cell(), 1.0);
                else if (npc.cell() != null) wander(npc.cell(), 2);
                break;
            case GUARD:
            case MTF:
                respond(world, data);
                break;
            case MEDIC:
                medic(world, data);
                break;
            default:
                shelter(world, data);
                break;
        }
    }

    /** Only the security goes to where the anomaly broke out. */
    private void respond(ServerWorld world, FacilityData data) {
        npc.task("respond");
        AnomalyEntity threat = threat(world, 200);
        if (threat != null) {
            if (npc.distanceToSqr(threat) > 100 || !npc.canSee(threat)) go(threat.blockPosition(), 1.2);
            else npc.getNavigation().stop();
        } else if (data.breach() != null) {
            if (!close(data.breach(), 8)) go(data.breach(), 1.2);
            else wander(data.breach(), 6);
        } else {
            patrol(data, "patrol");
        }
    }

    /** Everybody else keeps away from the anomaly and waits in a safe room. */
    private void shelter(ServerWorld world, FacilityData data) {
        npc.task("evacuate");
        AnomalyEntity near = threat(world, 12);
        if (near != null) {
            Vector3d away = RandomPositionGenerator.getPosAvoid(npc, 16, 5, near.position());
            if (away != null) npc.getNavigation().moveTo(away.x, away.y, away.z, 1.3);
            return;
        }
        // out of the building, to the assembly point farthest from the breach
        java.util.Set<BlockPos> exits = data.points("exit").isEmpty() ? data.points("job_shelter") : data.points("exit");
        if (npc.station == null || !exits.contains(npc.station)) {
            BlockPos danger = data.breach();
            List<BlockPos> all = new ArrayList<>(exits);
            if (danger != null) all.sort(Comparator.comparingDouble(p -> -p.distSqr(danger)));
            npc.station = all.isEmpty() ? null : all.get(npc.getRandom().nextInt(danger == null ? all.size() : Math.min(3, all.size())));
        }
        if (npc.station == null) wander(npc.blockPosition(), 6);
        else if (!close(npc.station, 4)) travel(data, npc.station, 1.2);
        else wander(npc.station, 3);
    }

    /** A long way: from one corridor waypoint to the next one that is nearer to the goal. */
    private void travel(FacilityData data, BlockPos goal, double speed) {
        if (close(goal, 60)) {
            go(goal, speed);
            return;
        }
        double here = goal.distSqr(npc.blockPosition());
        BlockPos step = data.points("patrol").stream().filter(p -> close(p, 60) && !close(p, 6) && p.distSqr(goal) < here)
                .min(Comparator.comparingDouble(p -> p.distSqr(goal))).orElse(goal);
        go(step, speed);
    }

    // ---- daily life

    private void sleep(BlockPos bed) {
        BlockState state = npc.level.getBlockState(bed);
        if (!(state.getBlock() instanceof LongBlock)) return;
        npc.lie(bed, state.getValue(net.minecraft.state.properties.BlockStateProperties.HORIZONTAL_FACING));
        npc.task("sleep");
    }

    private boolean startTalk(ServerWorld world) {
        if (npc.getRandom().nextInt(12) != 0) return false;
        NpcEntity other = world.getEntitiesOfClass(NpcEntity.class, npc.getBoundingBox().inflate(3),
                e -> e != npc && e.isAlive() && e.role() != NpcEntity.Role.CLASS_D && e.chat == 0 && !e.working
                        && e.escorting == null && npc.canSee(e)).stream().findFirst().orElse(null);
        if (other == null) return false;
        npc.chat = other.chat = 7;
        npc.partner = other;
        other.partner = npc;
        other.getNavigation().stop();
        talk(world);
        return true;
    }

    private void talk(ServerWorld world) {
        npc.chat--;
        npc.getNavigation().stop();
        NpcEntity other = npc.partner;
        if (other == null || !other.isAlive() || npc.distanceToSqr(other) > 25) {
            npc.chat = 0;
            return;
        }
        npc.getLookControl().setLookAt(other.getX(), other.getEyeY(), other.getZ());
        npc.yRot = npc.yBodyRot = (float) Math.toDegrees(Math.atan2(other.getZ() - npc.getZ(), other.getX() - npc.getX())) - 90;
        npc.task("chat");
        if (npc.getRandom().nextInt(3) == 0) {
            world.playSound(null, npc.blockPosition(), SoundEvents.VILLAGER_AMBIENT, SoundCategory.NEUTRAL, 0.25F,
                    0.9F + npc.getRandom().nextFloat() * 0.3F);
        }
    }

    private void medic(ServerWorld world, FacilityData data) {
        // whoever has three hearts or less; once treating, finish the job
        LivingEntity patient = world.getEntitiesOfClass(LivingEntity.class, npc.getBoundingBox().inflate(48),
                e -> e != npc && e.isAlive() && !inCell(e) && (!data.alarm() || world.getEntitiesOfClass(AnomalyEntity.class,
                        e.getBoundingBox().inflate(12), a -> a.home() == null && a.kind().hostile).isEmpty()) && (e instanceof NpcEntity || e instanceof PlayerEntity && !((PlayerEntity) e).isCreative())
                        && (e.getHealth() <= 6 || e.getId() == treating && e.getHealth() < e.getMaxHealth()))
                .stream().min(Comparator.comparingDouble(npc::distanceToSqr)).orElse(null);
        if (patient == null) {
            treating = -1;
            if (!data.alarm()) work(world, data);
            else shelter(world, data);
        } else if (npc.distanceToSqr(patient) > 6) {
            npc.stand();
            go(patient.blockPosition(), 1.2);
        } else {
            npc.stand();
            treating = patient.getId();
            npc.task("heal");
            npc.working = true;
            npc.swing(Hand.MAIN_HAND);
            patient.heal(4);
            world.sendParticles(ParticleTypes.HEART, patient.getX(), patient.getY() + 1.8, patient.getZ(), 3, 0.3, 0.2, 0.3, 0);
        }
    }

    private int treating = -1;

    private void engineer(ServerWorld world, FacilityData data) {
        BlockPos broken = data.damage().keySet().stream()
                .filter(p -> close(p, 96)).min(Comparator.comparingDouble(p -> p.getY() * 10000 + p.distSqr(npc.blockPosition())))
                .orElse(null);
        if (broken == null) {
            work(world, data);
            return;
        }
        npc.stand();
        double dx = broken.getX() + 0.5 - npc.getX();
        double dz = broken.getZ() + 0.5 - npc.getZ();
        if (dx * dx + dz * dz > 16) {
            go(broken, 1.0);
            return;
        }
        npc.getNavigation().stop();
        npc.task("repair");
        npc.working = true;
        int fixed = 0;
        for (Map.Entry<BlockPos, BlockState> entry : new ArrayList<>(data.damage().entrySet())) {
            BlockPos pos = entry.getKey();
            if (pos.distSqr(broken) > 9 || !world.hasChunkAt(pos)) continue;
            if (world.getBlockState(pos).canBeReplaced(net.minecraft.fluid.Fluids.EMPTY)) {
                if (!world.getEntitiesOfClass(LivingEntity.class, new net.minecraft.util.math.AxisAlignedBB(pos)).isEmpty()) continue;
                world.setBlock(pos, entry.getValue(), 3);
                world.playSound(null, pos, SoundEvents.ANVIL_PLACE, SoundCategory.BLOCKS, 0.4F, 1.6F);
            }
            data.repaired(pos);
            npc.swing(Hand.MAIN_HAND);
            if (++fixed >= 3) break;
        }
    }

    private void mechanic(ServerWorld world, FacilityData data) {
        if (Schedule.staff(world, npc) != Schedule.Activity.WORK) {
            work(world, data);
            return;
        }
        npc.stand();
        if (errand == null || !data.points("vehicle").contains(errand)) errand = pick(data, "vehicle");
        if (errand == null) {
            work(world, data);
        } else if (!close(errand, 3.5)) {
            go(errand, 0.9);
        } else {
            npc.getNavigation().stop();
            npc.getLookControl().setLookAt(errand.getX() + 0.5, errand.getY() + 0.5, errand.getZ() + 0.5);
            npc.swing(Hand.MAIN_HAND);
            npc.task("vehicle");
            npc.working = true;
            world.sendParticles(ParticleTypes.CRIT, errand.getX() + 0.5, errand.getY() + 1, errand.getZ() + 0.5, 12, 0.6, 0.3, 0.6, 0.1);
            world.playSound(null, errand, SoundEvents.ANVIL_USE, SoundCategory.BLOCKS, 0.3F, 1.8F);
            if (npc.getRandom().nextInt(8) == 0) errand = null;
        }
    }

    // ---- work at a station

    private int busy;
    private int walking;

    /** The ordinary day: work at a station of the role, eat in the canteen, sleep, chat on the way. */
    private void work(ServerWorld world, FacilityData data) {
        Schedule.Activity now = Schedule.staff(world, npc);
        String kind = now == Schedule.Activity.EAT ? "job_eat" : now == Schedule.Activity.BRIEFING ? "job_brief"
                : now == Schedule.Activity.REST ? "job_rec" : now == Schedule.Activity.SLEEP ? "bed" : "job_" + npc.role().id();
        java.util.Set<BlockPos> stations = data.points(kind);
        boolean tooLong = now == Schedule.Activity.WORK && busy > 20 + npc.getId() % 20;
        if (npc.station == null || !stations.contains(npc.station) || tooLong || walking > 90) {
            npc.stand();
            List<NpcEntity> others = world.getEntitiesOfClass(NpcEntity.class, npc.getBoundingBox().inflate(200),
                    e -> e != npc && e.station != null);
            List<BlockPos> free = new ArrayList<>();
            for (BlockPos pos : stations) {
                if (!pos.equals(npc.station) && close(pos, 130) && !CellZones.get(world).contains(pos) && others.stream().noneMatch(e -> pos.equals(e.station))) free.add(pos);
            }
            // one of the nearest free ones: less walking, more work
            free.sort(Comparator.comparingDouble(p -> p.distSqr(npc.blockPosition())));
            npc.station = free.isEmpty() ? null : free.get(npc.getRandom().nextInt(Math.min(5, free.size())));
            busy = 0;
            walking = 0;
        }
        if (npc.station == null) {
            npc.task(now == Schedule.Activity.WORK && npc.role() == NpcEntity.Role.GUARD ? "patrol" : null);
            if (!startTalk(world)) patrol(data, "patrol");
            return;
        }
        if (!npc.resting() && !close(npc.station, 2.3)) {
            walking++;
            npc.task(null);
            if (!startTalk(world)) go(npc.station, kind.equals("job_eat") ? 0.75 : 0.85);
            return;
        }
        npc.getNavigation().stop();
        walking = 0;
        busy++;
        if (kind.equals("bed")) {
            sleep(npc.station);
            return;
        }
        BlockState seat = world.getBlockState(npc.station);
        boolean chair = seat.getBlock().getRegistryName().getPath().equals("office_chair");
        if (chair && !npc.resting()) npc.sit(npc.station, seat.getValue(net.minecraft.state.properties.BlockStateProperties.HORIZONTAL_FACING));
        if (kind.equals("job_brief") || kind.equals("job_rec")) {
            if (kind.equals("job_brief")) npc.task("briefing");
            else if (!startTalk(world)) npc.task("rest");
            return;
        }
        if (kind.equals("job_eat")) {
            npc.eating = true;
            npc.task("eat");
            eat(world);
            return;
        }
        npc.working = true;
        BlockPos thing = thing(world, npc.station);
        String task = "post";
        if (thing != null) {
            if (!npc.resting()) {
                npc.getLookControl().setLookAt(thing.getX() + 0.5, thing.getY() + 0.5, thing.getZ() + 0.5);
                double dx = thing.getX() + 0.5 - npc.getX();
                double dz = thing.getZ() + 0.5 - npc.getZ();
                npc.yRot = npc.yBodyRot = npc.yHeadRot = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90;
            }
            String name = world.getBlockState(thing).getBlock().getRegistryName().getPath();
            task = TASKS.getOrDefault(name, "post");
        }
        npc.task(task);
        if (!task.equals("post") && !task.equals("observe")) {
            npc.swing(Hand.MAIN_HAND);
            world.sendParticles(task.equals("sample") ? ParticleTypes.WITCH : ParticleTypes.HAPPY_VILLAGER,
                    thing.getX() + 0.5, thing.getY() + 1.1, thing.getZ() + 0.5, 3, 0.25, 0.1, 0.25, 0);
            if (busy % 3 == 0) {
                world.playSound(null, thing, SoundEvents.UI_BUTTON_CLICK, SoundCategory.BLOCKS, 0.15F, 1.8F);
            }
        }
    }

    private static final Map<String, String> TASKS = new HashMap<>();
    static {
        String[][] table = {{"experiment", "lab_bench", "fume_hood", "microscope"}, {"sample", "centrifuge", "chem_tank", "specimen_tank"},
                {"console", "control_desk", "console", "computer", "monitor_wall", "office_table"},
                {"server", "server_rack"}, {"generator", "generator"}, {"reactor", "reactor_casing", "reactor_core"},
                {"observe", "cell_glass"}, {"medbay", "medical_bed", "sink"}, {"stock", "shelf", "crate", "pallet_boxes"},
                {"gear", "locker", "ammo_crate"}};
        for (String[] row : table) {
            for (int i = 1; i < row.length; i++) TASKS.put(row[i], row[0]);
        }
    }

    /** The piece of equipment a station belongs to: the nearest one up to two blocks away. */
    private BlockPos thing(ServerWorld world, BlockPos station) {
        for (int distance = 1; distance <= 2; distance++) {
            for (net.minecraft.util.Direction side : net.minecraft.util.Direction.Plane.HORIZONTAL) {
                for (int up = 0; up <= 1; up++) {
                    BlockPos pos = station.relative(side, distance).above(up);
                    net.minecraft.util.ResourceLocation id = world.getBlockState(pos).getBlock().getRegistryName();
                    if (id != null && TASKS.containsKey(id.getPath())) return pos;
                }
            }
        }
        return null;
    }
}
