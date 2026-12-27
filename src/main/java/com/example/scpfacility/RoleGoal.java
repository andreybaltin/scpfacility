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
    private NpcEntity escorted;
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
        if (time % 10 == 0) doors(world, data);
        if (npc.role() == NpcEntity.Role.GUARD || npc.role() == NpcEntity.Role.MTF) combat(world);
        if (time % 20 != 0) return;
        if (npc.role() != NpcEntity.Role.CLASS_D && inCell(npc)) {
            // never stay in a containment cell
            BlockPos out = nearest(data, "patrol");
            if (out != null) {
                go(out, 1.0);
                return;
            }
        }
        switch (npc.role()) {
            case CLASS_D: prisoner(); break;
            case GUARD: guard(world, data); break;
            case SCIENTIST: scientist(data); break;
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

    private void go(BlockPos pos, double speed) {
        if (close(pos, 60)) {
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
        if (data.lockdown() || npc.getNavigation().isDone() && !npc.horizontalCollision) return;
        boolean prisoner = npc.role() == NpcEntity.Role.CLASS_D;
        boolean inside = inCell(npc);
        // a Class-D does not open doors without an escort, and never to leave the cell
        if (prisoner && (inside || !guardNear(world))) return;
        for (BlockPos door : data.doors().keySet()) {
            if (!close(door, 4) || !world.hasChunkAt(door) || DoorOps.base(world, door) == null) continue;
            if (CellZones.isCellDoor(world, door) && !prisoner && !inside
                    && (escorted == null || escorted.cell() == null || escorted.cell().distSqr(door) > 18)) continue;
            if (!DoorOps.isOpen(world.getBlockState(door))) {
                DoorOps.setOpen(world, door, true);
                opened.put(door, world.getGameTime() + 60);
            }
        }
    }

    // ---- jobs

    private void combat(ServerWorld world) {
        if (cooldown > 0 || npc.tickCount % 5 != 0) return;
        double range = npc.role() == NpcEntity.Role.MTF ? 28 : 18;
        AnomalyEntity target = world.getEntitiesOfClass(AnomalyEntity.class, npc.getBoundingBox().inflate(range),
                e -> e.isAlive() && (e.kind().hostile || e.getTarget() != null) && npc.canSee(e))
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
        BlockPos cell = npc.cell();
        if (cell == null) wander(npc.blockPosition(), 4);
        else if (close(cell, 3)) wander(cell, 2);
        // otherwise he walks only while a guard escorts him
        else if (!npc.level.getEntitiesOfClass(NpcEntity.class, npc.getBoundingBox().inflate(8),
                e -> e.role() == NpcEntity.Role.GUARD).isEmpty()) go(cell, 0.8);
        else npc.getNavigation().stop();
    }

    private void guard(ServerWorld world, FacilityData data) {
        if (data.alarm()) {
            escorted = null;
            NpcEntity ward = npcs(world, 64, NpcEntity.Role.SCIENTIST);
            if (ward != null) go(ward.blockPosition(), 1.1);
            else patrol(data, "patrol");
            return;
        }
        if (escorted == null || !escorted.isAlive() || inCell(escorted)) {
            escorted = null;
            for (NpcEntity other : world.getEntitiesOfClass(NpcEntity.class, npc.getBoundingBox().inflate(48),
                    e -> e.role() == NpcEntity.Role.CLASS_D && e.isAlive())) {
                if (other.cell() == null) other.setCell(freeCell(world, data));
                if (other.cell() != null && !inCell(other)) {
                    escorted = other;
                    break;
                }
            }
        }
        if (escorted == null) patrol(data, "patrol");
        else if (npc.distanceToSqr(escorted) > 9) go(escorted.blockPosition(), 1.0);
        else go(escorted.cell(), 0.75);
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

    private void scientist(FacilityData data) {
        BlockPos exit = data.alarm() ? nearest(data, "exit") : null;
        if (exit != null) go(exit, 1.2);
        else patrol(data, "patrol");
    }

    private void rescue(ServerWorld world, FacilityData data) {
        if (!data.alarm()) {
            wander(npc.blockPosition(), 5);
            return;
        }
        AnomalyEntity threat = world.getEntitiesOfClass(AnomalyEntity.class, npc.getBoundingBox().inflate(96),
                e -> e.isAlive() && e.kind().hostile)
                .stream().min(Comparator.comparingDouble(npc::distanceToSqr)).orElse(null);
        if (threat != null) {
            if (npc.distanceToSqr(threat) > 100 || !npc.canSee(threat)) go(threat.blockPosition(), 1.2);
            else npc.getNavigation().stop();
            return;
        }
        NpcEntity civilian = npcs(world, 96, NpcEntity.Role.SCIENTIST);
        if (civilian != null) go(civilian.blockPosition(), 1.1);
        else patrol(data, "patrol");
    }

    private void medic(ServerWorld world, FacilityData data) {
        // whoever has three hearts or less; once treating, finish the job
        LivingEntity patient = world.getEntitiesOfClass(LivingEntity.class, npc.getBoundingBox().inflate(48),
                e -> e != npc && e.isAlive() && !inCell(e) && (e instanceof NpcEntity || e instanceof PlayerEntity && !((PlayerEntity) e).isCreative())
                        && (e.getHealth() <= 6 || e.getId() == treating && e.getHealth() < e.getMaxHealth()))
                .stream().min(Comparator.comparingDouble(npc::distanceToSqr)).orElse(null);
        if (patient == null) {
            treating = -1;
            patrol(data, "patrol");
        } else if (npc.distanceToSqr(patient) > 6) {
            go(patient.blockPosition(), 1.2);
        } else {
            treating = patient.getId();
            npc.swing(Hand.MAIN_HAND);
            patient.heal(4);
            world.sendParticles(ParticleTypes.HEART, patient.getX(), patient.getY() + 1.8, patient.getZ(), 3, 0.3, 0.2, 0.3, 0);
        }
    }

    private int treating = -1;

    private void engineer(ServerWorld world, FacilityData data) {
        BlockPos broken = data.alarm() ? null : data.damage().keySet().stream()
                .filter(p -> close(p, 96)).min(Comparator.comparingDouble(p -> p.getY() * 10000 + p.distSqr(npc.blockPosition())))
                .orElse(null);
        if (broken == null) {
            patrol(data, "work");
            return;
        }
        double dx = broken.getX() + 0.5 - npc.getX();
        double dz = broken.getZ() + 0.5 - npc.getZ();
        if (dx * dx + dz * dz > 16) {
            go(broken, 1.0);
            return;
        }
        npc.getNavigation().stop();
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
        if (data.alarm()) {
            patrol(data, "exit");
            return;
        }
        if (errand == null || !data.points("vehicle").contains(errand)) errand = pick(data, "vehicle");
        if (errand == null) {
            wander(npc.blockPosition(), 8);
        } else if (!close(errand, 3.5)) {
            go(errand, 0.9);
        } else {
            npc.getNavigation().stop();
            npc.getLookControl().setLookAt(errand.getX() + 0.5, errand.getY() + 0.5, errand.getZ() + 0.5);
            npc.swing(Hand.MAIN_HAND);
            world.sendParticles(ParticleTypes.CRIT, errand.getX() + 0.5, errand.getY() + 1, errand.getZ() + 0.5, 12, 0.6, 0.3, 0.6, 0.1);
            world.playSound(null, errand, SoundEvents.ANVIL_USE, SoundCategory.BLOCKS, 0.3F, 1.8F);
            if (npc.getRandom().nextInt(8) == 0) errand = null;
        }
    }
}
