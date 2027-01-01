package com.example.scpfacility;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.DoorBlock;
import net.minecraft.block.WallSignBlock;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.state.properties.BlockStateProperties;
import net.minecraft.state.properties.DoubleBlockHalf;
import net.minecraft.tileentity.SignTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.Direction;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.world.server.ServerWorld;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Builds the layout from data/scpfacility/base.txt a little every tick, so that the server does not freeze.
 * Coordinates are relative: y=0 is the ground, the main gate is at z=0, the base extends to -z (north).
 */
public class BaseBuilder {
    private static final int CLEAR_HEIGHT = 20;
    private static final Map<ServerWorld, BaseBuilder> RUNNING = new HashMap<>();

    private final List<String> lines;
    private final BlockPos origin;
    private final UUID owner;
    private int lift;
    /** The town instead of the facility. */
    private boolean city;
    private static final int MIN_HEIGHT = 8;
    private int line;
    /** Cursor inside the current box. */
    private int x, y, z;
    private boolean inBox;

    private BaseBuilder(List<String> lines, BlockPos origin, UUID owner) {
        this.lines = lines;
        this.origin = origin;
        this.owner = owner;
    }

    public static boolean start(ServerWorld world, BlockPos builderPos, UUID owner) {
        return start(world, builderPos, owner, false);
    }

    public static boolean start(ServerWorld world, BlockPos builderPos, UUID owner, boolean city) {
        if (RUNNING.containsKey(world)) return false;
        InputStream in = BaseBuilder.class.getResourceAsStream(city ? "/data/scpfacility/city.txt" : "/data/scpfacility/base.txt");
        if (in == null) return false;
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            // the gate ends up three blocks north of the builder block
            BlockPos origin = builderPos.offset(0, -1, -5);
            // floor -1 needs solid depth; on flat worlds the whole site is raised on an earth terrace
            int lift = city ? 0 : Math.max(0, MIN_HEIGHT - origin.getY());
            BaseBuilder job = new BaseBuilder(reader.lines().collect(Collectors.toList()), origin.above(lift), owner);
            job.lift = lift;
            job.city = city;
            RUNNING.put(world, job);
            if (!city) FacilityData.get(world).rooms.clear();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return true;
    }

    public static void tick(ServerWorld world) {
        BaseBuilder job = RUNNING.get(world);
        if (job == null) return;
        long end = System.nanoTime() + 25_000_000L;
        while (job.line < job.lines.size() && System.nanoTime() < end) job.step(world);
        if (job.line >= job.lines.size()) {
            RUNNING.remove(world);
            job.stairsUp(world);
            if (job.city) job.forgetPoints(world);
            org.apache.logging.log4j.LogManager.getLogger(ScpFacility.ID).info("{} built: {} steps",
                    job.city ? "City" : "Facility", job.lines.size());
            ServerPlayerEntity player = world.getServer().getPlayerList().getPlayer(job.owner);
            if (player != null && job.lift > 0) {
                player.teleportTo(job.origin.getX() + 0.5, job.origin.getY() + 1, job.origin.getZ() - 2.5);
            }
            if (player != null) {
                player.displayClientMessage(new TranslationTextComponent(job.city ? "message.scpfacility.city_built"
                        : "message.scpfacility.built"), false);
            }
        }
    }

    private void forgetPoints(ServerWorld world) {
        FacilityData data = FacilityData.get(world);
        for (String text : lines) {
            String[] p = text.split(" ");
            if (!p[0].equals("B")) continue;
            BlockPos pos = at(p, 3);
            for (String kind : new String[]{"vehicle", "bed", "medbed"}) data.removePoint(kind, pos);
        }
    }

    /** A raised site gets steps up to its gate. */
    private void stairsUp(ServerWorld world) {
        for (int k = 0; k < lift; k++) {
            for (int dx = -5; dx <= 4; dx++) {
                BlockPos step = origin.offset(dx, -k, 5 + k);
                world.setBlock(step, mod("stairs_n"), 3);
                for (int up = 1; up <= 3; up++) world.setBlock(step.above(up), Blocks.AIR.defaultBlockState(), 3);
                for (int down = 1; down <= lift - k; down++) world.setBlock(step.below(down), Blocks.DIRT.defaultBlockState(), 2);
            }
        }
    }

    public static void clear() {
        RUNNING.clear();
    }

    private static BlockState mod(String name) {
        return net.minecraftforge.registries.ForgeRegistries.BLOCKS.getValue(
                new net.minecraft.util.ResourceLocation(ScpFacility.ID, name)).defaultBlockState();
    }

    /** "mc:oak_door[half=upper]": any block of the game, with the given properties. */
    private static BlockState vanilla(String code) {
        String[] parts = code.substring(3).split("[\\[\\]]");
        BlockState state = net.minecraftforge.registries.ForgeRegistries.BLOCKS.getValue(
                new net.minecraft.util.ResourceLocation(parts[0])).defaultBlockState();
        if (parts.length > 1) {
            for (String pair : parts[1].split(",")) {
                String[] kv = pair.split("=");
                state = with(state, state.getBlock().getStateDefinition().getProperty(kv[0]), kv[1]);
            }
        }
        return state;
    }

    private static <T extends Comparable<T>> BlockState with(BlockState state, net.minecraft.state.Property<T> property, String value) {
        return property.getValue(value).map(v -> state.setValue(property, v)).orElse(state);
    }

    private static BlockState block(String code) {
        if (code.startsWith("mc:")) return vanilla(code);
        switch (code) {
            case "grass": return Blocks.GRASS_BLOCK.defaultBlockState();
            case "road": return mod("asphalt");
            case "line": return Blocks.YELLOW_CONCRETE.defaultBlockState();
            case "white": return Blocks.WHITE_CONCRETE.defaultBlockState();
            case "black": return mod("runway");
            case "wall": return mod("wall_panel");
            case "dark": return mod("wall_concrete");
            case "floor": return mod("floor_tile");
            case "roof": return mod("roof_plate");
            case "glass": return Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState();
            case "red": return mod("wall_red");
            case "bars": return Blocks.IRON_BARS.defaultBlockState();
            case "glow": return Blocks.GLOWSTONE.defaultBlockState();
            case "lamp": return Registry.LAMP.get().defaultBlockState();
            case "air": return Blocks.AIR.defaultBlockState();
            default: return mod(code);
        }
    }

    private BlockPos at(String[] p, int i) {
        return origin.offset(Integer.parseInt(p[i]), Integer.parseInt(p[i + 1]), Integer.parseInt(p[i + 2]));
    }

    /** One block of a box, or one whole special object. */
    private void step(ServerWorld world) {
        String text = lines.get(line);
        String[] p = text.split(" ", text.startsWith("T ") || text.startsWith("R ") ? 7 - (text.startsWith("T ") ? 2 : 0)
                : text.startsWith("C ") ? 6 : 7);
        FacilityData data = FacilityData.get(world);
        switch (p[0]) {
            case "A": clearStep(world, p); return;
            case "E": {
                // "E entity x y z": a creature of the game itself
                net.minecraft.entity.EntityType<?> type = net.minecraftforge.registries.ForgeRegistries.ENTITIES.getValue(
                        new net.minecraft.util.ResourceLocation(p[1]));
                // far parts of a big town may not be loaded yet
                world.getChunkAt(at(p, 2));
                type.spawn(world, (net.minecraft.item.ItemStack) null, null, at(p, 2),
                        net.minecraft.entity.SpawnReason.STRUCTURE, false, false);
                break;
            }
            case "R": {
                // "R floor x1 z1 x2 z2 name"
                data.rooms.add(p[1] + " " + (origin.getX() + Integer.parseInt(p[2])) + " " + (origin.getZ() + Integer.parseInt(p[3])) + " "
                        + (origin.getX() + Integer.parseInt(p[4])) + " " + (origin.getZ() + Integer.parseInt(p[5])) + " " + p[6]);
                data.setDirty();
                break;
            }
            case "F": fillStep(world, p); return;
            case "D": gate(world, data, p); break;
            case "H": door(world, data, p); break;
            case "C": {
                BlockPos pos = at(p, 1);
                world.setBlock(pos, Registry.CAMERA.get().defaultBlockState().setValue(BlockStateProperties.HANGING, true)
                        .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.byName(p[4])), 3);
                data.addCamera(pos, p[5]);
                break;
            }
            case "S": world.setBlock(at(p, 1), Registry.SIREN.get().defaultBlockState()
                    .setValue(BlockStateProperties.FACING, Direction.byName(p[4])), 3); break;
            case "K": world.setBlock(at(p, 1), Registry.CONSOLE.get().defaultBlockState()
                    .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.byName(p[4])), 3); break;
            case "T": sign(world, p); break;
            case "G": garage(world, data, p); break;
            case "N": {
                // "N entity x y z"
                net.minecraft.entity.EntityType<?> type = net.minecraftforge.registries.ForgeRegistries.ENTITIES.getValue(
                        new net.minecraft.util.ResourceLocation(ScpFacility.ID, p[1]));
                net.minecraft.entity.Entity spawned = type.spawn(world, (net.minecraft.item.ItemStack) null, null, at(p, 2),
                        net.minecraft.entity.SpawnReason.STRUCTURE, false, false);
                if (spawned instanceof AnomalyEntity) ((AnomalyEntity) spawned).contain(at(p, 2));
                break;
            }
            case "J": data.addPoint(p[1].equals("scp") ? "scp" : "job_" + p[1], at(p, 2)); break;
            case "B": {
                // "B name facing x y z"
                Block named = net.minecraftforge.registries.ForgeRegistries.BLOCKS.getValue(
                        new net.minecraft.util.ResourceLocation(ScpFacility.ID, p[1]));
                BlockState placed = named.defaultBlockState();
                Direction facing = Direction.byName(p[2]);
                if (placed.hasProperty(BlockStateProperties.FACING)) placed = placed.setValue(BlockStateProperties.FACING, facing);
                else if (placed.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
                    placed = placed.setValue(BlockStateProperties.HORIZONTAL_FACING, facing);
                }
                if (named instanceof LongBlock) {
                    world.setBlock(at(p, 3), placed, 18);
                    world.setBlock(at(p, 3).relative(facing), placed.setValue(LongBlock.HEAD, true), 18);
                    data.addPoint(p[1].equals("bunk_bed") ? "bed" : "medbed", at(p, 3));
                    break;
                }
                world.setBlock(at(p, 3), placed, 3);
                break;
            }
            default: break;
        }
        line++;
    }

    /** "A x1 z1 x2 z2": remove everything above the ground and put earth under it. */
    private void clearStep(ServerWorld world, String[] p) {
        int x1 = Integer.parseInt(p[1]), z1 = Integer.parseInt(p[2]), x2 = Integer.parseInt(p[3]), z2 = Integer.parseInt(p[4]);
        // "A x1 z1 x2 z2 [height]"
        int height = p.length > 5 ? Integer.parseInt(p[5]) : CLEAR_HEIGHT;
        if (!inBox) {
            x = x1;
            y = 0;
            z = z1;
            inBox = true;
        }
        BlockPos pos = origin.offset(x, y, z);
        if (y == 0) {
            world.setBlock(pos.below(), Blocks.DIRT.defaultBlockState(), 18);
            // the terrace under a raised site
            for (int down = 2; down <= lift + 1 && pos.getY() - down > 0; down++) {
                world.setBlock(pos.below(down), Blocks.DIRT.defaultBlockState(), 18);
            }
        }
        if (!world.getBlockState(pos).isAir()) world.setBlock(pos, Blocks.AIR.defaultBlockState(), 18);
        if (++y > height || pos.getY() >= 255) {
            y = 0;
            if (++x > x2) {
                x = x1;
                if (++z > z2) {
                    inBox = false;
                    line++;
                }
            }
        }
    }

    /** "F block x1 y1 z1 x2 y2 z2" */
    private void fillStep(ServerWorld world, String[] p) {
        String[] last = p[6].split(" ");
        int x1 = Integer.parseInt(p[2]), y1 = Integer.parseInt(p[3]), z1 = Integer.parseInt(p[4]);
        int x2 = Integer.parseInt(p[5]), y2 = Integer.parseInt(last[0]), z2 = Integer.parseInt(last[1]);
        if (!inBox) {
            x = x1;
            y = y1;
            z = z1;
            inBox = true;
        }
        BlockState state = block(p[1]);
        world.setBlock(origin.offset(x, y, z), state, state.getBlock() instanceof net.minecraft.block.FourWayBlock ? 3 : 18);
        if (++x > x2) {
            x = x1;
            if (++z > z2) {
                z = z1;
                if (++y > y2) {
                    inBox = false;
                    line++;
                }
            }
        }
    }

    /** "D facing level x y z name": a 3x3 gate with its bottom middle at x y z. */
    private void gate(ServerWorld world, FacilityData data, String[] p) {
        Direction facing = Direction.byName(p[1]);
        BlockPos base = at(p, 3);
        Direction right = facing.getClockWise();
        for (int column = 0; column < 3; column++) {
            for (int row = 0; row < 3; row++) {
                world.setBlock(base.relative(right, column - 1).above(row), Registry.BLAST_DOOR.get().defaultBlockState()
                        .setValue(BlockStateProperties.HORIZONTAL_FACING, facing)
                        .setValue(BlastDoorBlock.X, column).setValue(BlastDoorBlock.Y, row), 18);
            }
        }
        data.link(base, p[6]);
        data.setLevel(base, Integer.parseInt(p[2]));
    }

    /** "G facing level x y z name": a 10x5 garage door; part x=4 of the bottom row is at x y z. */
    private void garage(ServerWorld world, FacilityData data, String[] p) {
        Direction facing = Direction.byName(p[1]);
        BlockPos base = at(p, 3);
        Direction right = facing.getClockWise();
        for (int column = 0; column < 10; column++) {
            for (int row = 0; row < 5; row++) {
                world.setBlock(base.relative(right, column - 4).above(row), Registry.GARAGE_DOOR.get().defaultBlockState()
                        .setValue(BlockStateProperties.HORIZONTAL_FACING, facing)
                        .setValue(GarageDoorBlock.X, column).setValue(GarageDoorBlock.Y, row), 18);
            }
        }
        data.link(base, p[6]);
        data.setLevel(base, Integer.parseInt(p[2]));
    }

    private void door(ServerWorld world, FacilityData data, String[] p) {
        BlockPos base = at(p, 3);
        BlockState lower = Registry.HERMETIC_DOOR.get().defaultBlockState()
                .setValue(DoorBlock.FACING, Direction.byName(p[1]).getOpposite());
        world.setBlock(base, lower, 18);
        world.setBlock(base.above(), lower.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), 18);
        data.link(base, p[6]);
        data.setLevel(base, Integer.parseInt(p[2]));
    }

    /** "T x y z line|line": a sign hanging on the south side of a wall. */
    private void sign(ServerWorld world, String[] p) {
        BlockPos pos = at(p, 1);
        Block block = Blocks.OAK_WALL_SIGN;
        world.setBlock(pos, block.defaultBlockState().setValue(WallSignBlock.FACING, Direction.SOUTH), 18);
        TileEntity tile = world.getBlockEntity(pos);
        if (tile instanceof SignTileEntity) {
            String[] rows = p[4].split("[|]");
            for (int i = 0; i < rows.length && i < 4; i++) ((SignTileEntity) tile).setMessage(i, new StringTextComponent(rows[i]));
            tile.setChanged();
            world.sendBlockUpdated(pos, tile.getBlockState(), tile.getBlockState(), 3);
        }
    }
}
