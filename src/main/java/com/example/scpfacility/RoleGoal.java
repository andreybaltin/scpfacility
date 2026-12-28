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
        npc.working = false;
        if (data.alarm() && npc.role() != NpcEntity.Role.CLASS_D) npc.task("alarm");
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
        if (data.lockdown() || npc.getNavigation().isDone() && !npc.horizontalCollision) return;
        boolean prisoner = npc.role() == NpcEntity.Role.CLASS_D;
        boolean inside = inCell(npc);
        // a Class-D does not open doors without an escort, and never to leave the cell
        if (prisoner && (inside || !guardNear(world))) return;
        for (BlockPos door : data.doors().keySet()) {
            if (!close(door, 4) || !world.hasChunkAt(door) || DoorOps.base(world, door) == null
                    || CellZones.isAnomalyDoor(world, door)) continue;
            if (CellZones.isCellDoor(world, door) && !prisoner && !inside
                    && (npc.escorting == null || npc.escorting.cell() == null || npc.escorting.cell().distSqr(door) > 18)) continue;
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
            npc.escorting = null;
            NpcEntity ward = npcs(world, 64, NpcEntity.Role.SCIENTIST);
            if (ward != null) go(ward.blockPosition(), 1.1);
            else patrol(data, "patrol");
            return;
        }
        if (npc.escorting == null || !npc.escorting.isAlive() || inCell(npc.escorting)) {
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
        npc.task("escort");
        if (npc.distanceToSqr(npc.escorting) > 9) go(npc.escorting.blockPosition(), 1.0);
        else go(npc.escorting.cell().offset(2, 0, 5), 0.75);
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
        BlockPos exit = data.alarm() ? nearest(data, "exit") : null;
        if (exit != null) go(exit, 1.2);
        else work(world, data);
    }

    private void rescue(ServerWorld world, FacilityData data) {
        if (!data.alarm()) {
            work(world, data);
            return;
        }
        AnomalyEntity threat = world.getEntitiesOfClass(AnomalyEntity.class, npc.getBoundingBox().inflate(96),
                e -> e.isAlive() && e.home() == null && e.kind().hostile)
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
            if (!data.alarm()) work(world, data);
            else patrol(data, "patrol");
        } else if (npc.distanceToSqr(patient) > 6) {
            go(patient.blockPosition(), 1.2);
        } else {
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
        BlockPos broken = data.alarm() ? null : data.damage().keySet().stream()
                .filter(p -> close(p, 96)).min(Comparator.comparingDouble(p -> p.getY() * 10000 + p.distSqr(npc.blockPosition())))
                .orElse(null);
        if (broken == null) {
            if (!data.alarm()) work(world, data);
            else patrol(data, "work");
            return;
        }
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
        if (data.alarm()) {
            patrol(data, "exit");
            return;
        }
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

    /** Go to a free station of the role, do the job there for a while, then take the next one. */
    private void work(ServerWorld world, FacilityData data) {
        java.util.Set<BlockPos> stations = data.points("job_" + npc.role().id());
        if (npc.station == null || !stations.contains(npc.station) || busy > 20 + npc.getId() % 20 || walking > 45) {
            List<NpcEntity> others = world.getEntitiesOfClass(NpcEntity.class, npc.getBoundingBox().inflate(200),
                    e -> e != npc && e.station != null);
            List<BlockPos> free = new ArrayList<>();
            for (BlockPos pos : stations) {
                if (!pos.equals(npc.station) && close(pos, 90) && others.stream().noneMatch(e -> pos.equals(e.station))) free.add(pos);
            }
            // one of the nearest free ones: less walking, more work
            free.sort(Comparator.comparingDouble(p -> p.distSqr(npc.blockPosition())));
            npc.station = free.isEmpty() ? null : free.get(npc.getRandom().nextInt(Math.min(5, free.size())));
            busy = 0;
            walking = 0;
        }
        if (npc.station == null) {
            npc.task(null);
            patrol(data, "patrol");
            return;
        }
        if (!close(npc.station, 2.3)) {
            walking++;
            npc.task(null);
            go(npc.station, 0.9);
            return;
        }
        npc.getNavigation().stop();
        busy++;
        npc.working = true;
        BlockPos thing = thing(world, npc.station);
        String task = "post";
        if (thing != null) {
            npc.getLookControl().setLookAt(thing.getX() + 0.5, thing.getY() + 0.5, thing.getZ() + 0.5);
            double dx = thing.getX() + 0.5 - npc.getX();
            double dz = thing.getZ() + 0.5 - npc.getZ();
            npc.yRot = npc.yBodyRot = npc.yHeadRot = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90;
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
        String[][] table = {{"experiment", "lab_bench"}, {"sample", "centrifuge", "chem_tank"},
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
