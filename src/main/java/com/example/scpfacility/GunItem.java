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
        PISTOL(6, 6, 1, 0.015F, 12, 30, 48, 1.6F),
        RIFLE(6, 3, 1, 0.025F, 30, 45, 64, 1.0F),
        SMG(4, 2, 1, 0.045F, 32, 35, 40, 0.7F),
        SHOTGUN(3, 18, 8, 0.10F, 6, 50, 24, 5.0F),
        SNIPER(22, 30, 1, 0.001F, 5, 60, 128, 7.0F),
        TASER(2, 40, 1, 0.01F, 1, 40, 10, 0.3F);

        final float damage, spread, kick;
        final int cooldown, pellets, magazine, reload, range;

        Gun(float damage, int cooldown, int pellets, float spread, int magazine, int reload, int range, float kick) {
            this.kick = kick;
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

    static int loaded(ItemStack stack) {
        return stack.hasTag() ? stack.getTag().getInt("loaded") : 0;
    }

    @Override
    public ActionResult<ItemStack> use(World world, PlayerEntity player, Hand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.getCooldowns().isOnCooldown(this)) return ActionResult.pass(stack);
        int rounds = loaded(stack);
        if (world.isClientSide) {
            if (rounds > 0) {
                // the kick: the sight climbs a little
                GunAnim.shot = System.currentTimeMillis();
                GunAnim.reloadEnd = 0;
                float kick = gun.kick * (player.isShiftKeyDown() ? 0.5F : 1);
                player.xRot -= kick;
                player.yRot += (player.getRandom().nextFloat() - 0.5F) * kick * 0.6F;
            }
            return ActionResult.consume(stack);
        }
        if (rounds <= 0) {
            reload(player, stack, rounds);
            return ActionResult.consume(stack);
        }
        stack.getOrCreateTag().putInt("loaded", rounds - 1);
        fire((ServerWorld) world, player);
        player.getCooldowns().addCooldown(this, gun.cooldown);
        return ActionResult.consume(stack);
    }

    /** The reload key. */
    public void reloadHeld(PlayerEntity player, ItemStack stack) {
        int rounds = loaded(stack);
        if (rounds < gun.magazine && !player.getCooldowns().isOnCooldown(this)) reload(player, stack, rounds);
    }

    /** Ticks a reload takes. */
    int reloadTicks() {
        return gun.reload;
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
            player.level.playSound(null, player.blockPosition(), Registry.voice("empty"), SoundCategory.PLAYERS, 1.0F, 1.0F);
            player.displayClientMessage(new TranslationTextComponent("message.scpfacility.no_ammo"), true);
            return;
        }
        stack.getOrCreateTag().putInt("loaded", rounds + got);
        player.getCooldowns().addCooldown(this, gun.reload);
        player.level.playSound(null, player.blockPosition(), Registry.RELOAD_SOUND.get(), SoundCategory.PLAYERS, 1.0F, 1.0F);
        player.displayClientMessage(new TranslationTextComponent("message.scpfacility.reload"), true);
        if (player instanceof ServerPlayerEntity) Network.sendReloading((ServerPlayerEntity) player, gun.reload);
    }

    /** One trigger pull; also used by the staff. */
    public void fire(ServerWorld world, LivingEntity shooter) {
        world.playSound(null, shooter.blockPosition(), sound(), SoundCategory.PLAYERS, 2.0F, 1.0F);
        Vector3d start = shooter.getEyePosition(1);
        Vector3d look = shooter.getLookAngle();
        // aiming (sneaking) tightens the spread
        float spread = shooter.isShiftKeyDown() ? gun.spread * 0.35F : gun.spread;
        if (gun != Gun.TASER) {
            Vector3d side = look.cross(new Vector3d(0, 1, 0)).normalize().scale(shooter.isShiftKeyDown() ? 0 : 0.22);
            Vector3d muzzle = start.add(look.scale(1.1)).add(side).add(0, -0.18, 0);
            world.sendParticles(ParticleTypes.FLAME, muzzle.x, muzzle.y, muzzle.z, 0, look.x, look.y, look.z, 0.08);
        }
        for (int pellet = 0; pellet < gun.pellets; pellet++) {
            Vector3d direction = look.add(world.random.nextGaussian() * spread, world.random.nextGaussian() * spread,
                    world.random.nextGaussian() * spread).normalize();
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

    /** The ammunition count changes with every shot; that must not replay the drawing animation. */
    @Override
    public boolean shouldCauseReequipAnimation(ItemStack old, ItemStack now, boolean slotChanged) {
        return slotChanged || old.getItem() != now.getItem();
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
