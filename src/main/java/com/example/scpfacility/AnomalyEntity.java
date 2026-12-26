package com.example.scpfacility;

import net.minecraft.entity.CreatureEntity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.attributes.AttributeModifierMap;
import net.minecraft.entity.ai.attributes.Attributes;
import net.minecraft.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.entity.ai.goal.HurtByTargetGoal;
import net.minecraft.entity.ai.goal.LookAtGoal;
import net.minecraft.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.entity.ai.goal.NearestAttackableTargetGoal;
import net.minecraft.entity.ai.goal.SwimGoal;
import net.minecraft.entity.ai.goal.WaterAvoidingRandomWalkingGoal;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.potion.EffectInstance;
import net.minecraft.potion.Effects;
import net.minecraft.particles.ParticleTypes;
import net.minecraft.util.DamageSource;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.World;
import net.minecraft.world.server.ServerWorld;
import net.minecraft.block.BlockState;

/** An anomaly of our own design. All kinds share this class and differ by Kind. */
public class AnomalyEntity extends CreatureEntity {
    public enum Kind {
        QUARTZ_CRAB(true, 40, 0.20, 5, 12, 1.2F, 0.8F),
        LANTERN_WISP(true, 16, 0.28, 2, 0, 0.6F, 1.8F),
        MAGNET_KNOT(true, 30, 0.18, 3, 6, 1.1F, 1.2F),
        INK_SLUG(true, 24, 0.16, 3, 0, 1.0F, 0.7F),
        SPRING_HOPPER(true, 22, 0.30, 4, 0, 0.8F, 1.1F),
        MOSS_GIANT(true, 120, 0.22, 10, 6, 1.6F, 3.0F),
        FROST_SHADE(false, 30, 0.24, 4, 0, 0.7F, 1.9F),
        WARM_STONE(false, 14, 0.14, 0, 8, 0.6F, 0.6F),
        GLASS_DEER(false, 18, 0.32, 0, 0, 0.8F, 1.8F);

        public final boolean hostile;
        public final double health, speed, damage, armor;
        public final float width, height;

        Kind(boolean hostile, double health, double speed, double damage, double armor, float width, float height) {
            this.hostile = hostile;
            this.health = health;
            this.speed = speed;
            this.damage = damage;
            this.armor = armor;
            this.width = width;
            this.height = height;
        }

        public String id() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    public AnomalyEntity(EntityType<? extends AnomalyEntity> type, World world) {
        super(type, world);
        setPersistenceRequired();
        // goals need the kind, which is only known after the type is set
        addGoals();
    }

    public Kind kind() {
        return Kind.valueOf(getType().getRegistryName().getPath().toUpperCase(java.util.Locale.ROOT));
    }

    public static AttributeModifierMap.MutableAttribute attributes(Kind kind) {
        return CreatureEntity.createMobAttributes()
                .add(Attributes.MAX_HEALTH, kind.health)
                .add(Attributes.MOVEMENT_SPEED, kind.speed)
                .add(Attributes.ATTACK_DAMAGE, kind.damage)
                .add(Attributes.ARMOR, kind.armor)
                .add(Attributes.FOLLOW_RANGE, 24);
    }

    private void addGoals() {
        if (level == null || level.isClientSide) return;
        Kind kind = kind();
        goalSelector.addGoal(0, new SwimGoal(this));
        goalSelector.addGoal(6, new WaterAvoidingRandomWalkingGoal(this, 0.8));
        goalSelector.addGoal(7, new LookAtGoal(this, PlayerEntity.class, 8));
        if (kind == Kind.GLASS_DEER) {
            goalSelector.addGoal(2, new AvoidEntityGoal<>(this, PlayerEntity.class, 8, 1.0, 1.3));
            return;
        }
        if (kind == Kind.WARM_STONE) return;
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.1, true));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        if (kind.hostile) {
            targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, PlayerEntity.class, true));
            targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, NpcEntity.class, true));
        }
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level.isClientSide || !isAlive()) return;
        Kind kind = kind();
        LivingEntity target = getTarget();
        if (kind == Kind.LANTERN_WISP && tickCount % 40 == 0 && target != null && distanceToSqr(target) < 49) {
            target.addEffect(new EffectInstance(Effects.BLINDNESS, 50));
            ((ServerWorld) level).sendParticles(ParticleTypes.END_ROD, getX(), getY() + 1.3, getZ(), 20, 0.3, 0.3, 0.3, 0.1);
        } else if (kind == Kind.MAGNET_KNOT && target != null && distanceToSqr(target) < 81) {
            Vector3d pull = position().subtract(target.position()).normalize().scale(0.04);
            target.push(pull.x, 0, pull.z);
            target.hurtMarked = true;
        } else if (kind == Kind.SPRING_HOPPER && target != null && onGround && tickCount % 30 == 0 && distanceToSqr(target) > 9) {
            Vector3d jump = target.position().subtract(position()).normalize();
            setDeltaMovement(jump.x * 0.9, 0.6, jump.z * 0.9);
        } else if (kind == Kind.MOSS_GIANT) {
            if (tickCount % 20 == 0) heal(1);
            // it smashes glass and thin walls in its way; engineers put them back
            if (horizontalCollision && tickCount % 10 == 0) smash();
        } else if (kind == Kind.WARM_STONE && tickCount % 40 == 0) {
            for (LivingEntity near : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(5),
                    e -> e instanceof PlayerEntity || e instanceof NpcEntity)) {
                near.addEffect(new EffectInstance(Effects.REGENERATION, 60));
            }
        }
    }

    private void smash() {
        ServerWorld world = (ServerWorld) level;
        if (!net.minecraftforge.event.ForgeEventFactory.getMobGriefingEvent(world, this)) return;
        BlockPos base = blockPosition().relative(getDirection());
        for (int up = 0; up < 3; up++) {
            BlockPos pos = base.above(up);
            BlockState state = world.getBlockState(pos);
            float hardness = state.getDestroySpeed(world, pos);
            if (!state.isAir() && hardness >= 0 && hardness <= 3 && !state.hasTileEntity()
                    && !(state.getBlock() instanceof net.minecraft.block.DoorBlock)) {
                FacilityData.get(world).addDamage(pos, state);
                world.destroyBlock(pos, false);
            }
        }
    }

    @Override
    public boolean doHurtTarget(net.minecraft.entity.Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit && target instanceof LivingEntity) {
            LivingEntity living = (LivingEntity) target;
            if (kind() == Kind.INK_SLUG) living.addEffect(new EffectInstance(Effects.MOVEMENT_SLOWDOWN, 100, 2));
            if (kind() == Kind.FROST_SHADE) living.addEffect(new EffectInstance(Effects.MOVEMENT_SLOWDOWN, 80, 3));
        }
        return hit;
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier) {
        return kind() != Kind.SPRING_HOPPER && super.causeFallDamage(distance, multiplier);
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }
}
