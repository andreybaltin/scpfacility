package com.example.scpfacility;

import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.MoverType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.network.IPacket;
import net.minecraft.util.ActionResultType;
import net.minecraft.util.DamageSource;
import net.minecraft.util.Hand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.World;
import net.minecraftforge.fml.network.NetworkHooks;
import net.minecraftforge.registries.ForgeRegistries;
import javax.annotation.Nullable;

/**
 * A drivable vehicle. It appears when somebody gets into a parked vehicle block. The driver's own computer
 * moves it (like a boat). W/S throttle, A/D steer, space climbs, sprint descends, sneak gets out.
 */
public class VehicleEntity extends Entity {
    /** name, width, height, top speed (blocks per tick), seats, seat height, seat forward, kind 0 car 1 helicopter 2 plane */
    public enum Model {
        CAR(2.2F, 1.9F, 0.8F, 4, 1.0, 0, 0), JEEP(2.4F, 2.4F, 0.7F, 4, 1.4, 0, 0), TRUCK(2.8F, 3.2F, 0.55F, 2, 2.0, 1.6, 0),
        APC(3.0F, 2.8F, 0.5F, 4, 2.4, 0.5, 0), BUS(2.8F, 3.3F, 0.55F, 8, 1.8, 2.5, 0), AMBULANCE(2.6F, 3.3F, 0.7F, 4, 1.9, 1.2, 0),
        FIRE_TRUCK(2.8F, 3.1F, 0.6F, 4, 2.2, 2.0, 0), EXCAVATOR(2.8F, 3.4F, 0.25F, 1, 2.2, 0, 0), FORKLIFT(2.0F, 2.8F, 0.3F, 1, 1.1, -0.3, 0),
        HELICOPTER(3.6F, 3.8F, 0.9F, 4, 1.2, 1.6, 1), FIGHTER_JET(4.0F, 3.2F, 1.8F, 1, 1.4, 2.4, 2), TRANSPORT_PLANE(6.0F, 6.0F, 1.3F, 8, 4.9, 4.0, 2);

        public final float width, height, speed;
        public final int seats, type;
        public final double seatHeight, seatForward;

        Model(float width, float height, float speed, int seats, double seatHeight, double seatForward, int type) {
            this.width = width;
            this.height = height;
            this.speed = speed;
            this.seats = seats;
            this.seatHeight = seatHeight;
            this.seatForward = seatForward;
            this.type = type;
        }

        public String id() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /** How far the wheels have turned, in degrees; only used to draw them. */
    float wheel, wheelO;
    private float speed;
    private int lerpSteps;
    private double lerpX, lerpY, lerpZ, lerpYaw;

    public VehicleEntity(EntityType<? extends VehicleEntity> type, World world) {
        super(type, world);
        blocksBuilding = true;
    }

    public Model model() {
        return Model.valueOf(getType().getRegistryName().getPath().substring(8).toUpperCase(java.util.Locale.ROOT));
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
    public boolean isPickable() {
        return isAlive();
    }

    @Override
    public boolean canBeCollidedWith() {
        return true;
    }

    /** Sneak and click to park it again: it turns back into the item. */
    private void pack(@Nullable PlayerEntity player) {
        if (player == null || !player.isCreative()) {
            Block block = ForgeRegistries.BLOCKS.getValue(new ResourceLocation(ScpFacility.ID, model().id()));
            spawnAtLocation(new ItemStack(block));
        }
        remove();
    }

    @Override
    public ActionResultType interact(PlayerEntity player, Hand hand) {
        if (level.isClientSide) return ActionResultType.SUCCESS;
        if (player.isSecondaryUseActive()) {
            if (getPassengers().isEmpty()) pack(player);
        } else {
            player.startRiding(this);
        }
        return ActionResultType.CONSUME;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!level.isClientSide && isAlive() && source.getEntity() instanceof PlayerEntity && getPassengers().isEmpty()
                && ((PlayerEntity) source.getEntity()).isShiftKeyDown()) {
            pack((PlayerEntity) source.getEntity());
            return true;
        }
        return false;
    }

    @Nullable
    @Override
    public Entity getControllingPassenger() {
        return getPassengers().isEmpty() ? null : getPassengers().get(0);
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return getPassengers().size() < model().seats;
    }

    @Override
    public void positionRider(Entity passenger) {
        if (!hasPassenger(passenger)) return;
        int seat = getPassengers().indexOf(passenger);
        double forward = model().seatForward - (seat / 2) * 0.9;
        double side = model().seats == 1 ? 0 : seat % 2 == 0 ? 0.45 : -0.45;
        Vector3d offset = new Vector3d(side, 0, forward).yRot((float) Math.toRadians(-yRot));
        passenger.setPos(getX() + offset.x, getY() + model().seatHeight + passenger.getMyRidingOffset(), getZ() + offset.z);
        passenger.fallDistance = 0;
    }

    @Override
    public AxisAlignedBB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(10, 6, 10);
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier) {
        return false;
    }

    @Override
    public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps, boolean teleport) {
        lerpX = x;
        lerpY = y;
        lerpZ = z;
        lerpYaw = yaw;
        lerpSteps = 8;
    }

    @Override
    public void tick() {
        super.tick();
        if (isControlledByLocalInstance()) {
            lerpSteps = 0;
            setPacketCoordinates(getX(), getY(), getZ());
            drive();
        } else {
            setDeltaMovement(Vector3d.ZERO);
            if (lerpSteps > 0) {
                setPos(getX() + (lerpX - getX()) / lerpSteps, getY() + (lerpY - getY()) / lerpSteps,
                        getZ() + (lerpZ - getZ()) / lerpSteps);
                yRot += MathHelper.wrapDegrees(lerpYaw - yRot) / lerpSteps;
                lerpSteps--;
            }
        }
        if (level.isClientSide) {
            // the distance rolled since the last tick, along the way the vehicle faces
            double yaw = Math.toRadians(yRot);
            double rolled = -(getX() - xo) * Math.sin(yaw) + (getZ() - zo) * Math.cos(yaw);
            wheelO = wheel;
            wheel -= (float) Math.toDegrees(rolled / 0.5);
        }
    }

    private void drive() {
        Model model = model();
        float throttle = 0;
        float turn = 0;
        boolean up = false;
        boolean down = false;
        Entity rider = getControllingPassenger();
        if (level.isClientSide && rider instanceof PlayerEntity) {
            throttle = ((PlayerEntity) rider).zza;
            turn = ((PlayerEntity) rider).xxa;
            up = VehicleInput.up();
            down = VehicleInput.down();
        }
        float top = model.speed;
        speed = MathHelper.clamp(speed + throttle * top * 0.03F, -top * 0.4F, top);
        if (throttle == 0) speed *= model.type == 2 && !onGround ? 0.995F : 0.94F;
        // on wheels one can only steer while rolling
        float grip = model.type == 0 ? MathHelper.clamp(speed * 4, -1, 1) : 1;
        yRot -= turn * grip * (model.type == 2 ? 2.2F : 3.5F);
        double vertical = getDeltaMovement().y;
        boolean driven = rider != null;
        if (model.type == 1 && driven) {
            vertical = up ? 0.35 : down ? -0.35 : vertical * 0.6;
        } else if (model.type == 2 && driven && Math.abs(speed) > top * 0.35F) {
            vertical = up ? 0.3 : down ? -0.35 : 0;
        } else {
            vertical = onGround ? -0.08 : Math.max(vertical - 0.04, -0.8);
        }
        maxUpStep = 1.01F;
        double yaw = Math.toRadians(yRot);
        setDeltaMovement(-Math.sin(yaw) * speed, vertical, Math.cos(yaw) * speed);
        move(MoverType.SELF, getDeltaMovement());
        if (horizontalCollision) speed *= 0.5F;
    }
}
