package com.example.scpfacility;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.projectile.ProjectileHelper;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.network.IPacket;
import net.minecraft.particles.ParticleTypes;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.EntityRayTraceResult;
import net.minecraft.util.math.RayTraceContext;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.Explosion;
import net.minecraft.world.World;
import net.minecraftforge.fml.network.NetworkHooks;
import org.apache.logging.log4j.LogManager;

/** A rocket from the fighter jet: flies straight and explodes on what it meets. It hurts but breaks no blocks. */
public class RocketEntity extends Entity {
    private Entity jet;

    public RocketEntity(EntityType<? extends RocketEntity> type, World world) {
        super(type, world);
    }

    void launch(Entity from, Vector3d at, Vector3d velocity) {
        jet = from;
        setPos(at.x, at.y, at.z);
        setDeltaMovement(velocity);
    }

    @Override
    protected void defineSynchedData() {
    }

    @Override
    protected void readAdditionalSaveData(CompoundNBT tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundNBT tag) {
    }

    @Override
    public IPacket<?> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }

    @Override
    public void tick() {
        super.tick();
        Vector3d velocity = getDeltaMovement();
        Vector3d next = position().add(velocity);
        if (level.isClientSide) {
            for (int i = 0; i < 4; i++) {
                Vector3d at = position().subtract(velocity.scale(i / 4.0));
                level.addParticle(i == 0 ? ParticleTypes.FLAME : ParticleTypes.LARGE_SMOKE, at.x, at.y, at.z, 0, 0, 0);
            }
            setPos(next.x, next.y, next.z);
            return;
        }
        RayTraceResult hit = level.clip(new RayTraceContext(position(), next, RayTraceContext.BlockMode.COLLIDER,
                RayTraceContext.FluidMode.ANY, this));
        if (hit.getType() != RayTraceResult.Type.MISS) next = hit.getLocation();
        EntityRayTraceResult struck = ProjectileHelper.getEntityHitResult(level, this, position(), next,
                new AxisAlignedBB(position(), next).inflate(1),
                e -> e instanceof LivingEntity && e.isAlive() && !e.isSpectator() && (jet == null || e.getVehicle() != jet));
        if (struck != null) next = struck.getLocation();
        if (struck != null || hit.getType() != RayTraceResult.Type.MISS || tickCount > 80) {
            LogManager.getLogger(ScpFacility.ID).info("rocket exploded at {} {} {}", (int) next.x, (int) next.y, (int) next.z);
            level.explode(this, next.x, next.y, next.z, 4.0F, Explosion.Mode.NONE);
            remove();
            return;
        }
        setPos(next.x, next.y, next.z);
    }
}
