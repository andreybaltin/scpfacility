package com.example.scpfacility;

import net.minecraft.entity.MobEntity;
import net.minecraft.pathfinding.GroundPathNavigator;
import net.minecraft.pathfinding.PathFinder;
import net.minecraft.pathfinding.PathNodeType;
import net.minecraft.pathfinding.WalkNodeProcessor;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockReader;
import net.minecraft.world.Region;
import net.minecraft.world.World;
import net.minecraft.world.server.ServerWorld;

import java.util.Collections;
import java.util.Set;

/** Paths of the staff treat containment cells as walls. */
public class StaffNavigator extends GroundPathNavigator {
    public StaffNavigator(NpcEntity npc, World world) {
        super(npc, world);
    }

    @Override
    protected PathFinder createPathFinder(int range) {
        nodeEvaluator = new Nodes();
        nodeEvaluator.setCanPassDoors(true);
        // rooms and corridors need a longer search than open land
        return new PathFinder(nodeEvaluator, range * 3);
    }

    private static class Nodes extends WalkNodeProcessor {
        private Set<BlockPos> closed = Collections.emptySet();

        @Override
        public void prepare(Region region, MobEntity mob) {
            super.prepare(region, mob);
            closed = Collections.emptySet();
            if (mob.level instanceof ServerWorld && mob instanceof NpcEntity && ((NpcEntity) mob).role() != NpcEntity.Role.CLASS_D) {
                Set<BlockPos> zones = CellZones.get((ServerWorld) mob.level);
                // someone who is already inside must be able to get out
                if (!zones.contains(mob.blockPosition())) closed = zones;
            }
        }

        @Override
        public PathNodeType getBlockPathType(IBlockReader reader, int x, int y, int z) {
            if (!closed.isEmpty() && closed.contains(new BlockPos(x, y, z))) return PathNodeType.BLOCKED;
            // plan through shut facility doors: they are opened on arrival
            net.minecraft.block.Block block = reader.getBlockState(new BlockPos(x, y, z)).getBlock();
            if (block instanceof HermeticDoorBlock || block instanceof BlastDoorBlock || block instanceof GarageDoorBlock) {
                return PathNodeType.WALKABLE;
            }
            return super.getBlockPathType(reader, x, y, z);
        }
    }
}
