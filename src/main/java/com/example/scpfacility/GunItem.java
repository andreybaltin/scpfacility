package com.example.scpfacility;

import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.particles.ParticleTypes;
import net.minecraft.potion.EffectInstance;
import net.minecraft.potion.Effects;
import net.minecraft.util.ActionResult;
import net.minecraft.util.DamageSource;
import net.minecraft.util.Hand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.EntityRayTraceResult;
import net.minecraft.util.math.RayTraceContext;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.world.World;
import net.minecraft.world.server.ServerWorld;
import net.minecraft.entity.projectile.ProjectileHelper;
import java.util.function.Supplier;

/** A hitscan firearm. Loaded rounds are kept on the stack; right-click with an empty magazine reloads. */
public class GunItem extends Item {
    public enum Gun {
        PISTOL(6, 6, 1, 0.015F, 12, 30, 48),
        RIFLE(6, 3, 1, 0.025F, 30, 45, 64),
        SMG(4, 2, 1, 0.045F, 32, 35, 40),
        SHOTGUN(3, 18, 8, 0.10F, 6, 50, 24),
        SNIPER(22, 30, 1, 0.001F, 5, 60, 128),
        TASER(2, 40, 1, 0.01F, 1, 40, 10);

        final float damage, spread;
        final int cooldown, pellets, magazine, reload, range;

        Gun(float damage, int cooldown, int pellets, float spread, int magazine, int reload, int range) {
            this.damage = damage;
            this.cooldown = cooldown;
            this.pellets = pellets;
            this.spread = spread;
            this.magazine = magazine;
            this.reload = reload;
            this.range = range;
        }
    }

    private final Gun gun;
    /** Null: recharges without ammunition. */
    private final Supplier<Item> ammo;

    public GunItem(Gun gun, Supplier<Item> ammo, Properties properties) {
        super(properties);
        this.gun = gun;
        this.ammo = ammo;
    }

    public Gun gun() {
        return gun;
    }

    private SoundEvent sound() {
        switch (gun) {
            case RIFLE:
            case SMG: return Registry.RIFLE_SOUND.get();
            case SHOTGUN: return Registry.SHOTGUN_SOUND.get();
            case SNIPER: return Registry.SNIPER_SOUND.get();
            case TASER: return Registry.TASER_SOUND.get();
            default: return Registry.PISTOL_SOUND.get();
        }
    }

    private static int loaded(ItemStack stack) {
        return stack.hasTag() ? stack.getTag().getInt("loaded") : 0;
    }

    @Override
    public ActionResult<ItemStack> use(World world, PlayerEntity player, Hand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.getCooldowns().isOnCooldown(this)) return ActionResult.pass(stack);
        if (world.isClientSide) return ActionResult.consume(stack);
        int rounds = loaded(stack);
        if (rounds <= 0 || player.isShiftKeyDown() && rounds < gun.magazine) {
            reload(player, stack, rounds);
            return ActionResult.consume(stack);
        }
        stack.getOrCreateTag().putInt("loaded", rounds - 1);
        fire((ServerWorld) world, player);
        player.getCooldowns().addCooldown(this, gun.cooldown);
        player.displayClientMessage(net.minecraft.util.text.ITextComponent.nullToEmpty((rounds - 1) + " / " + gun.magazine), true);
        return ActionResult.consume(stack);
    }

    private void reload(PlayerEntity player, ItemStack stack, int rounds) {
        int wanted = gun.magazine - rounds;
        int got = ammo == null || player.isCreative() ? wanted : 0;
        for (int slot = 0; got < wanted && slot < player.inventory.getContainerSize(); slot++) {
            ItemStack other = player.inventory.getItem(slot);
            if (other.getItem() != ammo.get()) continue;
            int take = Math.min(wanted - got, other.getCount());
            other.shrink(take);
            got += take;
        }
        if (got == 0) {
            player.displayClientMessage(new TranslationTextComponent("message.scpfacility.no_ammo"), true);
            return;
        }
        stack.getOrCreateTag().putInt("loaded", rounds + got);
        player.getCooldowns().addCooldown(this, gun.reload);
        player.level.playSound(null, player.blockPosition(), Registry.RELOAD_SOUND.get(), SoundCategory.PLAYERS, 1.0F, 1.0F);
        player.displayClientMessage(new TranslationTextComponent("message.scpfacility.reload"), true);
    }

    /** One trigger pull; also used by the staff. */
    public void fire(ServerWorld world, LivingEntity shooter) {
        world.playSound(null, shooter.blockPosition(), sound(), SoundCategory.PLAYERS, 2.0F, 1.0F);
        Vector3d start = shooter.getEyePosition(1);
        Vector3d look = shooter.getLookAngle();
        for (int pellet = 0; pellet < gun.pellets; pellet++) {
            Vector3d direction = look.add(world.random.nextGaussian() * gun.spread, world.random.nextGaussian() * gun.spread,
                    world.random.nextGaussian() * gun.spread).normalize();
            Vector3d end = start.add(direction.scale(gun.range));
            RayTraceResult wall = world.clip(new RayTraceContext(start, end, RayTraceContext.BlockMode.COLLIDER,
                    RayTraceContext.FluidMode.NONE, shooter));
            if (wall.getType() != RayTraceResult.Type.MISS) end = wall.getLocation();
            EntityRayTraceResult hit = ProjectileHelper.getEntityHitResult(world, shooter, start, end,
                    new AxisAlignedBB(start, end).inflate(1),
                    (Entity e) -> e instanceof LivingEntity && e.isAlive() && !e.isSpectator() && e != shooter);
            if (hit != null) {
                LivingEntity target = (LivingEntity) hit.getEntity();
                end = hit.getLocation();
                target.invulnerableTime = 0;
                DamageSource source = shooter instanceof ServerPlayerEntity
                        ? DamageSource.playerAttack((PlayerEntity) shooter) : DamageSource.mobAttack(shooter);
                target.hurt(source, gun.damage);
                if (gun == Gun.TASER) {
                    target.addEffect(new EffectInstance(Effects.MOVEMENT_SLOWDOWN, 120, 6));
                    target.addEffect(new EffectInstance(Effects.WEAKNESS, 120, 2));
                }
            }
            Vector3d step = end.subtract(start);
            for (int i = 2; i < 14; i++) {
                Vector3d at = start.add(step.scale(i / 14.0));
                world.sendParticles(gun == Gun.TASER ? ParticleTypes.END_ROD : ParticleTypes.SMOKE, at.x, at.y - 0.1, at.z, 1, 0, 0, 0, 0);
            }
            world.sendParticles(ParticleTypes.CRIT, end.x, end.y, end.z, 3, 0.05, 0.05, 0.05, 0.1);
        }
    }

    @Override
    public boolean showDurabilityBar(ItemStack stack) {
        return loaded(stack) < gun.magazine;
    }

    @Override
    public double getDurabilityForDisplay(ItemStack stack) {
        return 1.0 - loaded(stack) / (double) gun.magazine;
    }
}
