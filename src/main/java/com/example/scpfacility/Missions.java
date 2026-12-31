package com.example.scpfacility;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.item.ItemEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.nbt.ListNBT;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.registries.ForgeRegistries;
import org.apache.logging.log4j.LogManager;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Teams sent away from the facility. They walk to the assembly point, leave the world (kept in the save),
 * and come back there after a while with a result.
 */
public class Missions {
    public enum Type {
        PATROL(90, 0.95F, NpcEntity.Role.GUARD, NpcEntity.Role.GUARD),
        SUPPLY(120, 0.9F, NpcEntity.Role.MECHANIC, NpcEntity.Role.GUARD),
        RECON(150, 0.85F, NpcEntity.Role.MTF, NpcEntity.Role.MTF),
        RESCUE(180, 0.8F, NpcEntity.Role.MEDIC, NpcEntity.Role.MTF, NpcEntity.Role.MTF),
        CAPTURE(240, 0.7F, NpcEntity.Role.SCIENTIST, NpcEntity.Role.MTF, NpcEntity.Role.MTF, NpcEntity.Role.MTF);

        final int seconds;
        final float chance;
        final NpcEntity.Role[] team;

        Type(int seconds, float chance, NpcEntity.Role... team) {
            this.seconds = seconds;
            this.chance = chance;
            this.team = team;
        }

        public String id() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    public static class Mission {
        int id;
        Type type;
        boolean away;
        long deadline;
        BlockPos exit;
        UUID owner;
        final List<UUID> members = new ArrayList<>();
        /** The people while they are away. */
        ListNBT stored = new ListNBT();

        CompoundNBT save() {
            CompoundNBT tag = new CompoundNBT();
            tag.putInt("id", id);
            tag.putString("type", type.name());
            tag.putBoolean("away", away);
            tag.putLong("deadline", deadline);
            tag.putLong("exit", exit.asLong());
            if (owner != null) tag.putUUID("owner", owner);
            ListNBT list = new ListNBT();
            for (UUID member : members) {
                CompoundNBT entry = new CompoundNBT();
                entry.putUUID("id", member);
                list.add(entry);
            }
            tag.put("members", list);
            tag.put("stored", stored);
            return tag;
        }

        static Mission load(CompoundNBT tag) {
            Mission m = new Mission();
            m.id = tag.getInt("id");
            m.type = Type.valueOf(tag.getString("type"));
            m.away = tag.getBoolean("away");
            m.deadline = tag.getLong("deadline");
            m.exit = BlockPos.of(tag.getLong("exit"));
            if (tag.hasUUID("owner")) m.owner = tag.getUUID("owner");
            ListNBT list = tag.getList("members", 10);
            for (int i = 0; i < list.size(); i++) m.members.add(list.getCompound(i).getUUID("id"));
            m.stored = tag.getList("stored", 10);
            return m;
        }
    }

    public static Mission find(FacilityData data, Type type) {
        return data.missions.stream().filter(m -> m.type == type).findFirst().orElse(null);
    }

    /** Null when the team left, otherwise why it could not. */
    public static ITextComponent start(ServerWorld world, BlockPos from, UUID owner, Type type) {
        FacilityData data = FacilityData.get(world);
        if (data.alarm() || data.lockdown()) return new TranslationTextComponent("message.scpfacility.mission_alarm");
        if (find(data, type) != null) return new TranslationTextComponent("message.scpfacility.mission_busy");
        List<NpcEntity> team = new ArrayList<>();
        for (NpcEntity.Role role : type.team) {
            NpcEntity next = world.getEntitiesOfClass(NpcEntity.class, new AxisAlignedBB(from).inflate(250),
                            e -> e.isAlive() && e.role() == role && e.mission == 0 && e.escorting == null && !team.contains(e))
                    .stream().min(Comparator.comparingDouble(e -> e.blockPosition().distSqr(from))).orElse(null);
            if (next == null) {
                return new TranslationTextComponent("message.scpfacility.mission_short",
                        new TranslationTextComponent("entity.scpfacility.npc_" + role.id()));
            }
            team.add(next);
        }
        Mission m = new Mission();
        m.id = data.nextMission++;
        m.type = type;
        m.owner = owner;
        m.exit = data.points("exit").stream().min(Comparator.comparingDouble(p -> p.distSqr(from))).orElse(from);
        m.deadline = world.getGameTime() + 20 * 60;
        for (NpcEntity npc : team) {
            npc.stand();
            npc.chat = 0;
            npc.mission = m.id;
            m.members.add(npc.getUUID());
        }
        data.missions.add(m);
        data.setDirty();
        log(m, "gathering " + team.size());
        return null;
    }

    public static void tick(ServerWorld world) {
        FacilityData data = FacilityData.get(world);
        if (data.missions.isEmpty()) return;
        long now = world.getGameTime();
        for (Mission m : new ArrayList<>(data.missions)) {
            if (!m.away) gather(world, data, m, now);
            else if (now >= m.deadline && world.hasChunkAt(m.exit)) finish(world, data, m);
        }
    }

    private static void gather(ServerWorld world, FacilityData data, Mission m, long now) {
        List<NpcEntity> team = new ArrayList<>();
        for (UUID id : m.members) {
            Entity entity = world.getEntity(id);
            if (entity instanceof NpcEntity && entity.isAlive()) team.add((NpcEntity) entity);
        }
        if (data.alarm() || team.isEmpty()) {
            team.forEach(Missions::release);
            data.missions.remove(m);
            data.setDirty();
            log(m, "cancelled");
            return;
        }
        boolean there = true;
        for (NpcEntity npc : team) {
            npc.mission = m.id;
            npc.orderPos = m.exit;
            npc.orderUntil = now + 60;
            if (npc.blockPosition().distSqr(m.exit) > 36) there = false;
        }
        // whoever is stuck somewhere catches up with the transport after a minute
        if (!there && now < m.deadline) return;
        for (NpcEntity npc : team) {
            release(npc);
            CompoundNBT tag = new CompoundNBT();
            if (npc.saveAsPassenger(tag)) {
                m.stored.add(tag);
                npc.remove();
            }
        }
        m.away = true;
        m.deadline = now + 20L * m.type.seconds;
        data.setDirty();
        Announcer.play(world, Registry.voice("mission_start"));
        tell(world, m, new TranslationTextComponent("message.scpfacility.mission_left", name(m.type)));
        log(m, "left");
    }

    private static void release(NpcEntity npc) {
        npc.mission = 0;
        npc.orderUntil = 0;
        npc.task(null);
    }

    private static void finish(ServerWorld world, FacilityData data, Mission m) {
        boolean success = world.random.nextFloat() < m.type.chance;
        int lost = 0;
        for (int i = 0; i < m.stored.size(); i++) {
            if (!success && world.random.nextFloat() < 0.35F) {
                lost++;
                data.count("deaths");
                continue;
            }
            Entity back = EntityType.loadEntityRecursive(m.stored.getCompound(i), world, entity -> {
                entity.moveTo(m.exit.getX() + 0.5, m.exit.getY(), m.exit.getZ() + 0.5, entity.yRot, 0);
                return entity;
            });
            if (back == null) continue;
            if (!success && back instanceof NpcEntity) {
                NpcEntity npc = (NpcEntity) back;
                npc.setHealth(Math.max(2, npc.getHealth() * 0.3F));
            }
            world.addFreshEntity(back);
        }
        data.missions.remove(m);
        data.count(success ? "missions_done" : "missions_failed");
        data.log(success ? "mission_done" : "mission_failed", name(m.type));
        data.setDirty();
        Announcer.play(world, Registry.voice(success ? "mission_done" : "mission_failed"));
        if (success) {
            tell(world, m, new TranslationTextComponent("message.scpfacility.mission_done", name(m.type)));
            reward(world, m);
        } else {
            tell(world, m, new TranslationTextComponent("message.scpfacility.mission_failed", name(m.type), lost));
        }
        log(m, (success ? "done" : "failed") + " lost " + lost);
    }

    private static ItemStack mod(String id, int count) {
        return new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation(ScpFacility.ID, id)), count);
    }

    private static void reward(ServerWorld world, Mission m) {
        List<ItemStack> loot = new ArrayList<>();
        switch (m.type) {
            case PATROL: loot.add(mod("ammo_9mm", 24)); break;
            case SUPPLY:
                loot.add(mod("ammo_9mm", 32));
                loot.add(mod("ammo_rifle", 32));
                loot.add(mod("ammo_shell", 16));
                loot.add(new ItemStack(Items.BREAD, 16));
                break;
            case RECON:
                loot.add(mod("ammo_rifle", 48));
                loot.add(new ItemStack(Items.GOLD_INGOT, 4));
                break;
            case RESCUE:
                loot.add(mod("medkit", 1));
                loot.add(new ItemStack(Items.GOLDEN_APPLE, 2));
                break;
            default:
                String[] found = {"quartz_crab", "lantern_wisp", "magnet_knot", "ink_slug", "spring_hopper", "moss_giant", "frost_shade", "glass_deer", "warm_stone"};
                loot.add(mod(found[world.random.nextInt(found.length)] + "_spawn_egg", 1));
                loot.add(new ItemStack(Items.DIAMOND, 3));
                break;
        }
        ServerPlayerEntity owner = m.owner == null ? null : world.getServer().getPlayerList().getPlayer(m.owner);
        for (ItemStack stack : loot) {
            if (owner != null && owner.getLevel() == world && owner.inventory.add(stack)) continue;
            world.addFreshEntity(new ItemEntity(world, m.exit.getX() + 0.5, m.exit.getY() + 0.5, m.exit.getZ() + 0.5, stack));
        }
    }

    private static ITextComponent name(Type type) {
        return new TranslationTextComponent("mission.scpfacility." + type.id());
    }

    private static void tell(ServerWorld world, Mission m, ITextComponent text) {
        ServerPlayerEntity owner = m.owner == null ? null : world.getServer().getPlayerList().getPlayer(m.owner);
        if (owner != null) owner.displayClientMessage(text, false);
    }

    private static void log(Mission m, String what) {
        LogManager.getLogger(ScpFacility.ID).info("mission {} {}", m.type.id(), what);
    }
}
