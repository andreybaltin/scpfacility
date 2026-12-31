package com.example.scpfacility;

import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.particles.ParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvents;
import net.minecraft.util.math.BlockRayTraceResult;
import net.minecraft.util.math.RayTraceContext;
import net.minecraft.util.math.RayTraceResult;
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
    private double lerpX, lerpY, lerpZ, lerpYaw, lerpPitch;
    /** Client only, for drawing: now and one tick ago. */
    float bank, bankO, tilt, tiltO, rotor, rotorO, steer, steerO, gear, gearO;
    private float spin;
    private int reloading;
    private static final DataParameter<Integer> ROCKETS = EntityDataManager.defineId(VehicleEntity.class, DataSerializers.INT);
    private static final DataParameter<Float> LIFT = EntityDataManager.defineId(VehicleEntity.class, DataSerializers.FLOAT);
    private int fired;

    public VehicleEntity(EntityType<? extends VehicleEntity> type, World world) {
        super(type, world);
        blocksBuilding = true;
    }

    public Model model() {
        return Model.valueOf(getType().getRegistryName().getPath().substring(8).toUpperCase(java.util.Locale.ROOT));
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(ROCKETS, 6);
        entityData.define(LIFT, 0F);
    }

    int rockets() {
        return entityData.get(ROCKETS);
    }

    float lift() {
        return entityData.get(LIFT);
    }

    /** The excavator arm and the forklift forks. */
    void raise(boolean up) {
        entityData.set(LIFT, MathHelper.clamp(lift() + (up ? 0.03F : -0.03F), 0, 1));
    }

    /** One rocket from the next pylon towards where the pilot is looking. */
    void fire(LivingEntity pilot) {
        if (model() != Model.FIGHTER_JET || rockets() <= 0 || tickCount - fired < 8) return;
        fired = tickCount;
        int left = rockets() - 1;
        double[] pylons = {-2.35, 2.35, -1.5, 1.5, -2.95, 2.95};
        Vector3d forward = Vector3d.directionFromRotation(xRot, yRot);
        Vector3d right = forward.cross(new Vector3d(0, 1, 0)).normalize();
        Vector3d from = position().add(0, 1.0, 0).add(right.scale(pylons[left])).add(forward.scale(2));
        Vector3d eye = pilot.getEyePosition(1);
        Vector3d far = eye.add(pilot.getLookAngle().scale(160));
        BlockRayTraceResult seen = level.clip(new RayTraceContext(eye, far, RayTraceContext.BlockMode.COLLIDER,
                RayTraceContext.FluidMode.NONE, this));
        Vector3d aim = seen.getLocation().subtract(from);
        // never backwards, even with the crosshair on something right next to the jet
        Vector3d direction = aim.dot(forward) > 3 ? aim.normalize() : forward;
        RocketEntity rocket = new RocketEntity(Creatures.ROCKET.get(), level);
        rocket.launch(this, from, direction.scale(2.5));
        level.addFreshEntity(rocket);
        level.playSound(null, blockPosition(), SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundCategory.PLAYERS, 3.0F, 0.6F);
        entityData.set(ROCKETS, left);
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
        lerpPitch = pitch;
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
                xRot += (lerpPitch - xRot) / lerpSteps;
                lerpSteps--;
            }
        }
        if (level.isClientSide) {
            animate();
        } else if (rockets() < 6 && ++reloading >= 100) {
            // a new rocket is hung every five seconds
            reloading = 0;
            entityData.set(ROCKETS, rockets() + 1);
        }
    }

    /** Everything that only shows: worked out on each client from how the vehicle moves. */
    private void animate() {
        Model model = model();
        boolean manned = !getPassengers().isEmpty();
        // the distance covered since the last tick, along the way the vehicle faces
        double yaw = Math.toRadians(yRot);
        float moved = (float) (-(getX() - xo) * Math.sin(yaw) + (getZ() - zo) * Math.cos(yaw));
        float turned = MathHelper.wrapDegrees(yRot - yRotO);
        float fast = MathHelper.clamp(moved / model.speed, -1, 1);
        boolean airborne = model.type != 0 && level.noCollision(this, getBoundingBox().move(0, -1.2, 0));
        wheelO = wheel;
        wheel -= (float) Math.toDegrees(moved / 0.5);
        bankO = bank;
        float wantedBank = model.type == 0 ? -turned * fast * 1.2F : airborne ? -turned * (model == Model.TRANSPORT_PLANE ? 9 : 16) : 0;
        bank += (MathHelper.clamp(wantedBank, -45, 45) - bank) * 0.15F;
        tiltO = tilt;
        // a helicopter leans into its flight; a car squats and dives a little
        float wantedTilt = model.type == 1 ? (airborne ? -fast * 18 : 0) : model.type == 2 ? -xRot : 0;
        tilt += (wantedTilt - tilt) * 0.25F;
        // rotors take a few seconds to spin up and down
        spin += ((manned ? 1 : 0) - spin) * 0.03F;
        rotorO = rotor;
        rotor += spin * (airborne ? 62 : 47);
        steerO = steer;
        steer += (MathHelper.clamp(-turned * 9, -30, 30) - steer) * 0.3F;
        gearO = gear;
        gear = MathHelper.clamp(gear + (model.type == 2 && airborne ? 0.04F : -0.04F), 0, 1);
        if (manned) effects(model, fast, airborne);
    }

    private void effects(Model model, float fast, boolean airborne) {
        Vector3d forward = Vector3d.directionFromRotation(model.type == 2 ? xRot : 0, yRot);
        Vector3d right = forward.cross(new Vector3d(0, 1, 0)).normalize();
        if (model == Model.FIGHTER_JET && fast > 0.15F) {
            for (int side = -1; side <= 1; side += 2) {
                Vector3d at = position().add(0, 1.45, 0).add(forward.scale(-4.1)).add(right.scale(side * 0.35));
                for (int i = 0; i < 2; i++) {
                    level.addParticle(ParticleTypes.FLAME, at.x, at.y, at.z, -forward.x * 0.3, -forward.y * 0.3, -forward.z * 0.3);
                }
            }
        } else if (model == Model.TRANSPORT_PLANE && airborne) {
            for (double x : new double[]{-6.3, -3.4, 3.4, 6.3}) {
                Vector3d at = position().add(0, 4.4, 0).add(forward.scale(-0.5)).add(right.scale(x));
                if (random.nextInt(3) == 0) level.addParticle(ParticleTypes.CLOUD, at.x, at.y, at.z, -forward.x * 0.2, 0, -forward.z * 0.2);
            }
        } else if (model == Model.HELICOPTER && spin > 0.5F) {
            // the downwash raises dust from the ground below
            BlockRayTraceResult ground = level.clip(new RayTraceContext(position(), position().add(0, -6, 0),
                    RayTraceContext.BlockMode.COLLIDER, RayTraceContext.FluidMode.ANY, this));
            if (ground.getType() != RayTraceResult.Type.MISS) {
                for (int i = 0; i < 4; i++) {
                    double angle = random.nextDouble() * Math.PI * 2;
                    level.addParticle(ParticleTypes.CLOUD, getX() + Math.cos(angle) * 3, ground.getLocation().y + 0.2,
                            getZ() + Math.sin(angle) * 3, Math.cos(angle) * 0.25, 0.02, Math.sin(angle) * 0.25);
                }
            }
        } else if (model.type == 0 && tickCount % (Math.abs(fast) > 0.2F ? 2 : 8) == 0) {
            Vector3d at = position().add(forward.scale(-model.width * 0.9)).add(right.scale(-0.6)).add(0, 0.6, 0);
            level.addParticle(ParticleTypes.SMOKE, at.x, at.y, at.z, -forward.x * 0.05, 0.02, -forward.z * 0.05);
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
            if (model == Model.EXCAVATOR || model == Model.FORKLIFT) {
                if (up != down) Network.CHANNEL.sendToServer(new Network.VehicleAction(up ? 1 : 2));
            }
        }
        float top = model.speed;
        speed = MathHelper.clamp(speed + throttle * top * 0.03F, -top * 0.4F, top);
        if (throttle == 0) speed *= model.type == 2 && !onGround ? 0.995F : 0.94F;
        boolean driven = rider != null;
        maxUpStep = 1.01F;
        if (model.type != 0 && driven) {
            fly(model, rider, turn, up, down);
        } else {
            // on wheels one can only steer while rolling
            float grip = model.type == 0 ? MathHelper.clamp(speed * 4, -1, 1) : 1;
            yRot -= turn * grip * 3.5F;
            xRot *= 0.9F;
            double vertical = onGround ? -0.08 : Math.max(getDeltaMovement().y - 0.04, -0.8);
            double yaw = Math.toRadians(yRot);
            setDeltaMovement(-Math.sin(yaw) * speed, vertical, Math.cos(yaw) * speed);
        }
        move(MoverType.SELF, getDeltaMovement());
        if (horizontalCollision) speed *= 0.5F;
    }

    /** Aircraft turn towards the pilot's crosshair and fly where it points. */
    private void fly(Model model, Entity pilot, float strafe, boolean up, boolean down) {
        float turnRate = model.type == 1 ? 5F : model == Model.FIGHTER_JET ? 3.5F : 2F;
        yRot += MathHelper.clamp(MathHelper.wrapDegrees(pilot.yRot - yRot), -turnRate, turnRate);
        float look = MathHelper.clamp(pilot.xRot, -60, 60);
        // looking almost level flies level: the view from behind is hard to hold exactly straight
        if (Math.abs(look) < 5) look = 0;
        if (model.type == 1) {
            xRot = 0;
            Vector3d forward = Vector3d.directionFromRotation(look, yRot);
            Vector3d side = Vector3d.directionFromRotation(0, yRot - 90);
            double lift = (up ? 0.35 : 0) - (down ? 0.35 : 0);
            Vector3d wanted = forward.scale(speed).add(side.scale(strafe * 0.3)).add(0, lift, 0);
            // a little inertia; with no keys pressed it hovers
            setDeltaMovement(getDeltaMovement().scale(0.6).add(wanted.scale(0.4)));
            return;
        }
        boolean fastEnough = speed > model.speed * 0.35F;
        // on the runway the nose can only come up, and only at flying speed
        float wanted = onGround ? (fastEnough ? Math.min(look, 0) : 0) : look;
        xRot += MathHelper.clamp(wanted - xRot, -2.5F, 2.5F);
        Vector3d velocity = Vector3d.directionFromRotation(fastEnough ? xRot : 0, yRot).scale(speed);
        if (!fastEnough) {
            velocity = velocity.add(0, onGround ? -0.08 : Math.max(getDeltaMovement().y - 0.04, -0.8), 0);
        } else if (up || down) {
            velocity = velocity.add(0, up ? 0.25 : -0.25, 0);
        }
        setDeltaMovement(velocity);
    }
}
