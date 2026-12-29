package com.example.scpfacility;

import net.minecraft.util.Direction;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.server.ServerWorld;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * The floor area of every containment cell: everything reachable from a containment waypoint without
 * passing a wall or a door. Only Class-D may walk there.
 */
public class CellZones {
    private static final int LIMIT = 220;

    private static class Cache {
        long time;
        Set<BlockPos> blocks;
    }

    private static final Map<ServerWorld, Cache> CACHE = new WeakHashMap<>();

    public static Set<BlockPos> get(ServerWorld world) {
        Cache cache = CACHE.computeIfAbsent(world, w -> new Cache());
        if (cache.blocks == null || world.getGameTime() - cache.time >= 100) {
            cache.time = world.getGameTime();
            cache.blocks = new HashSet<>();
            java.util.List<BlockPos> points = new java.util.ArrayList<>(FacilityData.get(world).points("cell"));
            points.addAll(FacilityData.get(world).points("scp"));
            for (BlockPos point : points) {
                for (BlockPos floor : room(world, point)) {
                    cache.blocks.add(floor);
                    cache.blocks.add(floor.above());
                }
            }
        }
        return cache.blocks;
    }

    private static Set<BlockPos> room(ServerWorld world, BlockPos start) {
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        seen.add(start);
        queue.add(start);
        while (!queue.isEmpty()) {
            BlockPos pos = queue.poll();
            for (Direction side : Direction.Plane.HORIZONTAL) {
                BlockPos next = pos.relative(side);
                if (seen.contains(next) || !world.hasChunkAt(next) || DoorOps.base(world, next) != null
                        || !(world.getBlockState(next).getBlock() instanceof LongBlock
                        || world.getBlockState(next).getBlock() instanceof DecorBlock)
                        && !world.getBlockState(next).getCollisionShape(world, next).isEmpty()) continue;
                seen.add(next);
                queue.add(next);
                if (seen.size() > LIMIT) {
                    // not enclosed: protect only the spot around the waypoint
                    Set<BlockPos> small = new HashSet<>();
                    BlockPos.betweenClosed(start.offset(-2, 0, -2), start.offset(2, 0, 2)).forEach(p -> small.add(p.immutable()));
                    return small;
                }
            }
        }
        return seen;
    }

    /** A door that leads into a cell. */
    public static boolean isCellDoor(ServerWorld world, BlockPos door) {
        return isAnomalyDoor(world, door) || FacilityData.get(world).points("cell").stream().anyMatch(p -> p.distSqr(door) <= 18);
    }

    /** A door of an anomaly chamber: the staff never open those. */
    public static boolean isAnomalyDoor(ServerWorld world, BlockPos door) {
        return FacilityData.get(world).points("scp").stream().anyMatch(p -> p.distSqr(door) <= 70);
    }
}
