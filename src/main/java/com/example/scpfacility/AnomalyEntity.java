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

/**
 * An anomaly. All kinds share this class and differ by Kind. The SCP-numbered ones are based on articles of the
 * SCP Foundation wiki (CC BY-SA 3.0, see CREDITS.md). A contained anomaly stays calm until it leaves its chamber.
 */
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
        GLASS_DEER(false, 18, 0.32, 0, 0, 0.8F, 1.8F),
        SCP_173(true, 80, 0.5, 16, 18, 0.7F, 2.1F),
        SCP_049(true, 60, 0.23, 6, 4, 0.6F, 2.2F),
        SCP_096(false, 160, 0.26, 14, 6, 0.7F, 2.4F),
        SCP_106(true, 120, 0.17, 6, 8, 0.7F, 2.0F),
        SCP_682(true, 400, 0.24, 14, 14, 1.9F, 1.6F),
        SCP_939(true, 60, 0.34, 8, 4, 1.2F, 1.2F),
        SCP_999(false, 100, 0.25, 0, 4, 0.9F, 0.8F);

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

    /** Centre of the containment chamber, null for a free anomaly. */
    private BlockPos home;
    /** SCP-173 while somebody looks at it, SCP-096 is never frozen. */
    private boolean watched;

    public BlockPos home() {
        return home;
    }

    /** The chamber it was first put into, for bringing it back. */
    BlockPos chamber;

    /** Puts a loose anomaly back into its chamber. */
    void recontain() {
        if (chamber == null || home != null) return;
        setTarget(null);
        getNavigation().stop();
        moveTo(chamber.getX() + 0.5, chamber.getY(), chamber.getZ() + 0.5, yRot, 0);
        contain(chamber);
        setHealth(getMaxHealth());
    }

    /** The chamber failed. */
    void breakOut() {
        home = null;
        FacilityData data = FacilityData.get((ServerWorld) level);
        data.count("breaches");
        data.log("breach", getType().getDescription());
        data.report(blockPosition());
        data.setAlarm(true);
    }

    public void contain(BlockPos pos) {
        chamber = pos.immutable();
        home = pos.immutable();
    }

    @Override
    public void setTarget(LivingEntity target) {
        super.setTarget(home == null ? target : null);
    }

    @Override
    protected boolean isImmobile() {
        return watched || super.isImmobile();
    }

    @Override
    public void addAdditionalSaveData(net.minecraft.nbt.CompoundNBT tag) {
        super.addAdditionalSaveData(tag);
        if (home != null) tag.putLong("home", home.asLong());
        if (chamber != null) tag.putLong("chamber", chamber.asLong());
    }

    @Override
    public void readAdditionalSaveData(net.minecraft.nbt.CompoundNBT tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("home")) home = BlockPos.of(tag.getLong("home"));
        if (tag.contains("chamber")) chamber = BlockPos.of(tag.getLong("chamber"));
        else chamber = home;
    }

    /** Behind the glass: it watches whoever comes near, and the dangerous ones throw themselves at them. */
    private void notice() {
        Kind kind = kind();
        LivingEntity viewer = level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(12),
                        e -> (e instanceof NpcEntity || e instanceof PlayerEntity && !e.isSpectator()) && e.isAlive())
                .stream().min(java.util.Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
        boolean angry = viewer != null && (kind.hostile || kind == Kind.SCP_096) && !watched;
        setAggressive(angry);
        if (viewer == null || watched) return;
        getLookControl().setLookAt(viewer.getX(), viewer.getEyeY(), viewer.getZ());
        // as near to them as the chamber allows
        double x = net.minecraft.util.math.MathHelper.clamp(viewer.getX(), home.getX() - 2.5, home.getX() + 3.5);
        double z = net.minecraft.util.math.MathHelper.clamp(viewer.getZ(), home.getZ() - 4, home.getZ() + 6.5);
        getNavigation().moveTo(x, home.getY(), z, angry ? 1.0 : 0.6);
        if (angry && tickCount % 60 < 10 && distanceToSqr(viewer) < 64) {
            swing(net.minecraft.util.Hand.MAIN_HAND);
            level.playSound(null, blockPosition(), net.minecraft.util.SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR,
                    net.minecraft.util.SoundCategory.HOSTILE, 0.5F, 0.6F);
            ((ServerWorld) level).sendParticles(ParticleTypes.ANGRY_VILLAGER, getX(), getY() + getBbHeight(), getZ(), 3, 0.3, 0.2, 0.3, 0);
        } else if (kind == Kind.SCP_999 && tickCount % 40 < 10) {
            ((ServerWorld) level).sendParticles(ParticleTypes.HEART, getX(), getY() + 1.2, getZ(), 2, 0.3, 0.2, 0.3, 0);
        }
    }

    private boolean looksAt(LivingEntity viewer, double sharpness) {
        Vector3d to = position().add(0, getBbHeight() * 0.8, 0).subtract(viewer.getEyePosition(1)).normalize();
        return viewer.getViewVector(1).dot(to) > sharpness && viewer.canSee(this);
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
        goalSelector.addGoal(8, new LookAtGoal(this, NpcEntity.class, 8));
        if (kind == Kind.GLASS_DEER) {
            goalSelector.addGoal(2, new AvoidEntityGoal<>(this, PlayerEntity.class, 8, 1.0, 1.3));
            return;
        }
        if (kind == Kind.WARM_STONE) return;
        if (kind == Kind.SCP_999) {
            goalSelector.addGoal(2, new net.minecraft.entity.ai.goal.TemptGoal(this, 1.0,
                    net.minecraft.item.crafting.Ingredient.of(net.minecraft.item.Items.SUGAR, net.minecraft.item.Items.COOKIE), false));
            return;
        }
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.1, true));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        if (kind.hostile) {
            targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, PlayerEntity.class, true));
            targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, NpcEntity.class, true));
        }
    }

    @Override
    public void aiStep() {
        updateSwingTime();
        super.aiStep();
        if (level.isClientSide || !isAlive()) return;
        Kind kind = kind();
        if (home != null && blockPosition().distSqr(home) > 144) {
            // it got out of the chamber
            breakOut();
        }
        if (home != null && tickCount % 10 == 0) notice();
        if (kind == Kind.SCP_173) {
            boolean before = watched;
            // the staff have to blink now and then; that is when it moves
            boolean blink = level.getGameTime() % 100 < 15;
            watched = !level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(32),
                    e -> (e instanceof PlayerEntity && !e.isSpectator() || e instanceof NpcEntity && !blink) && e.isAlive()
                            && looksAt(e, 0.5)).isEmpty();
            if (watched) {
                getNavigation().stop();
                setDeltaMovement(0, getDeltaMovement().y, 0);
            } else if (before && home == null) {
                playSound(net.minecraft.util.SoundEvents.GRINDSTONE_USE, 1.0F, 0.6F);
            }
        } else if (kind == Kind.SCP_096 && home == null && tickCount % 5 == 0 && getTarget() == null) {
            for (LivingEntity player : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(32),
                    p -> (p instanceof NpcEntity || p instanceof PlayerEntity && !((PlayerEntity) p).isCreative() && !p.isSpectator())
                            && p.isAlive() && looksAt(p, 0.985))) {
                setTarget(player);
                playSound(net.minecraft.util.SoundEvents.GHAST_SCREAM, 2.0F, 0.8F);
                addEffect(new EffectInstance(Effects.MOVEMENT_SPEED, 600, 2));
                break;
            }
        } else if (kind == Kind.SCP_682 && tickCount % 20 == 0) {
            heal(4);
            if (home == null && horizontalCollision) smash();
        } else if (kind == Kind.SCP_999 && tickCount % 40 == 0) {
            for (LivingEntity near : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(4),
                    e -> e instanceof PlayerEntity || e instanceof NpcEntity)) {
                near.addEffect(new EffectInstance(Effects.REGENERATION, 80, 1));
                ((ServerWorld) level).sendParticles(ParticleTypes.HEART, near.getX(), near.getY() + 2, near.getZ(), 1, 0.2, 0.1, 0.2, 0);
            }
        }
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
            if (home == null && horizontalCollision && tickCount % 10 == 0) smash();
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
        if (watched) return false;
        boolean hit = super.doHurtTarget(target);
        if (hit && target instanceof LivingEntity) {
            LivingEntity living = (LivingEntity) target;
            if (kind() == Kind.INK_SLUG) living.addEffect(new EffectInstance(Effects.MOVEMENT_SLOWDOWN, 100, 2));
            if (kind() == Kind.SCP_106 || kind() == Kind.SCP_049) {
                living.addEffect(new EffectInstance(Effects.WITHER, 100, 1));
                living.addEffect(new EffectInstance(Effects.MOVEMENT_SLOWDOWN, 100, 1));
            }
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
