package com.example.scpfacility;

import net.minecraft.entity.CreatureEntity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ILivingEntityData;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.ai.attributes.AttributeModifierMap;
import net.minecraft.entity.ai.attributes.Attributes;
import net.minecraft.entity.ai.goal.LookAtGoal;
import net.minecraft.entity.ai.goal.SwimGoal;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.EquipmentSlotType;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.util.DamageSource;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.IServerWorld;
import net.minecraft.world.World;
import net.minecraftforge.registries.ForgeRegistries;
import javax.annotation.Nullable;

/** A member of staff or a prisoner. The role is given by the entity type. */
public class NpcEntity extends CreatureEntity {
    public enum Role {
        CLASS_D(20), GUARD(30), SCIENTIST(20), MTF(40), MEDIC(24), ENGINEER(24), MECHANIC(24);

        public final double health;

        Role(double health) {
            this.health = health;
        }

        public String id() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /** Containment cell of a Class-D. */
    @Nullable
    private BlockPos cell;

    /** Place of work the role logic has chosen. */
    BlockPos station;
    /** True while busy at it. */
    boolean working;
    /** The prisoner a guard is taking to a cell. */
    NpcEntity escorting;

    /** A name tag that says what the person is doing; null removes it. */
    void task(@Nullable String task) {
        if (task == null) {
            if (hasCustomName()) setCustomName(null);
            setCustomNameVisible(false);
            return;
        }
        setCustomName(new net.minecraft.util.text.TranslationTextComponent("task.scpfacility." + task,
                getType().getDescription()));
        setCustomNameVisible(true);
    }

    public boolean isWorking() {
        return working;
    }

    public NpcEntity(EntityType<? extends NpcEntity> type, World world) {
        super(type, world);
        setPersistenceRequired();
        if (world != null && !world.isClientSide) {
            goalSelector.addGoal(0, new SwimGoal(this));
            goalSelector.addGoal(2, new RoleGoal(this));
            goalSelector.addGoal(8, new LookAtGoal(this, PlayerEntity.class, 6));
        }
    }

    @Override
    protected net.minecraft.pathfinding.PathNavigator createNavigation(World world) {
        return new StaffNavigator(this, world);
    }

    public Role role() {
        return Role.valueOf(getType().getRegistryName().getPath().substring(4).toUpperCase(java.util.Locale.ROOT));
    }

    public static AttributeModifierMap.MutableAttribute attributes(Role role) {
        return CreatureEntity.createMobAttributes()
                .add(Attributes.MAX_HEALTH, role.health)
                .add(Attributes.MOVEMENT_SPEED, 0.27)
                .add(Attributes.FOLLOW_RANGE, 96);
    }

    @Nullable
    public BlockPos cell() {
        return cell;
    }

    public void setCell(@Nullable BlockPos pos) {
        cell = pos;
    }

    private static Item item(String name) {
        return ForgeRegistries.ITEMS.getValue(new ResourceLocation(ScpFacility.ID, name));
    }

    private void wear(EquipmentSlotType slot, String name) {
        setItemSlot(slot, new ItemStack(item(name)));
        setDropChance(slot, 0);
    }

    /** Uniform and equipment of the role. */
    public void equip() {
        Role role = role();
        String set = role == Role.MECHANIC ? "engineer" : role.id();
        wear(EquipmentSlotType.CHEST, set + "_chest");
        wear(EquipmentSlotType.LEGS, set + "_legs");
        wear(EquipmentSlotType.FEET, set + "_boots");
        if (role != Role.CLASS_D && role != Role.SCIENTIST) wear(EquipmentSlotType.HEAD, set + "_helmet");
        String hand = role == Role.GUARD ? "pistol" : role == Role.MTF ? "rifle" : role == Role.MEDIC ? "medkit"
                : role == Role.ENGINEER || role == Role.MECHANIC ? "wrench" : null;
        if (hand != null) wear(EquipmentSlotType.MAINHAND, hand);
    }

    @Override
    public ILivingEntityData finalizeSpawn(IServerWorld world, DifficultyInstance difficulty, SpawnReason reason,
                                           @Nullable ILivingEntityData data, @Nullable CompoundNBT tag) {
        equip();
        return super.finalizeSpawn(world, difficulty, reason, data, tag);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        // the staff's stray bullets do not hurt colleagues
        if (source.getEntity() instanceof NpcEntity) return false;
        return super.hurt(source, amount);
    }

    @Override
    public void addAdditionalSaveData(CompoundNBT tag) {
        super.addAdditionalSaveData(tag);
        if (cell != null) tag.putLong("cell", cell.asLong());
    }

    @Override
    public void readAdditionalSaveData(CompoundNBT tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("cell")) cell = BlockPos.of(tag.getLong("cell"));
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }
}
