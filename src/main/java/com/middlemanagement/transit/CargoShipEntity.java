package com.middlemanagement.transit;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/**
 * A company cargo ship. Purely scenery: it flies in from the direction of another branch, sets down on a dockyard
 * landing pad, sits there "unloading" for a while, then lifts off and flies away toward another branch.
 *
 * Ships are never saved. One that flies out past the area players keep loaded simply stops existing, and
 * {@link TransitService} sends new ones in near towers that have players around. That keeps traffic going without
 * loading chunks or leaving ships stranded in unloaded parts of the world.
 */
public class CargoShipEntity extends Entity {
    public enum Phase { ARRIVING, DESCENDING, DOCKED, ASCENDING, DEPARTING }

    /** How far above the tower's roof ships cruise. */
    public static final int CRUISE_CLEARANCE = 10;
    private static final double CRUISE_SPEED = 0.7;
    private static final double CLIMB_SPEED = 0.25;
    private static final double LAND_SPEED = 0.4;
    private static final int MAX_AGE = 20 * 60 * 15;
    private static final double LEAVE_DISTANCE = 176;

    private Phase phase = Phase.ARRIVING;
    private Vec3 pad = Vec3.ZERO;
    private Vec3 heading = new Vec3(1, 0, 0);
    private double cruiseY;
    private int timer;
    /** Passing over between two branches: cruises straight through at full speed and never lands. */
    private boolean flyover;
    private static final double FLYOVER_DISTANCE = 320;

    // Client-side smoothing between the server's position updates.
    private int lerpSteps;
    private double lerpX, lerpY, lerpZ;
    private float lerpYRot;

    public CargoShipEntity(EntityType<? extends CargoShipEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    /** Sets where the ship lands and which way it leaves afterwards. */
    public void setRoute(Vec3 pad, Vec3 departHeading, double cruiseY) {
        this.pad = pad;
        this.cruiseY = cruiseY;
        this.heading = departHeading.normalize();
        this.phase = Phase.ARRIVING;
    }

    /** Puts the ship straight onto its pad, already docked (screenshot runs). */
    public void dockAt(Vec3 pad, Vec3 departHeading, double cruiseY, int ticks) {
        setRoute(pad, departHeading, cruiseY);
        this.phase = Phase.DOCKED;
        this.timer = ticks;
        setPos(pad.x, pad.y, pad.z);
    }

    /** Sends the ship cruising from where it is along {@code heading} (a flyover between branches). */
    public void flyOver(Vec3 heading, double cruiseY) {
        this.pad = position();
        this.cruiseY = cruiseY;
        this.heading = heading.normalize();
        this.phase = Phase.DEPARTING;
        this.flyover = true;
    }

    public boolean isFlyover() {
        return flyover;
    }

    public Vec3 pad() {
        return pad;
    }

    public Phase phase() {
        return phase;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {}

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean ignoreExplosion(Explosion explosion) {
        return true;
    }

    @Override
    public boolean isNoGravity() {
        return true;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 256 * 256;
    }

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {
        this.lerpX = x;
        this.lerpY = y;
        this.lerpZ = z;
        this.lerpYRot = yRot;
        this.lerpSteps = Math.max(steps, 3);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            if (lerpSteps > 0) {
                double x = getX() + (lerpX - getX()) / lerpSteps;
                double y = getY() + (lerpY - getY()) / lerpSteps;
                double z = getZ() + (lerpZ - getZ()) / lerpSteps;
                setYRot(getYRot() + Mth.wrapDegrees(lerpYRot - getYRot()) / lerpSteps);
                lerpSteps--;
                setPos(x, y, z);
            }
            return;
        }
        ServerLevel level = (ServerLevel) level();
        if (!TransitService.enabled(level.getServer()) || tickCount > MAX_AGE) {
            discard();
            return;
        }
        Vec3 pos = position();
        Vec3 motion = Vec3.ZERO;
        switch (phase) {
            case ARRIVING -> {
                Vec3 above = new Vec3(pad.x, cruiseY, pad.z);
                Vec3 flat = new Vec3(above.x - pos.x, 0, above.z - pos.z);
                double dist = flat.length();
                // Over the pad, cruise height; on the way in, climb over hills instead of flying through them.
                double wantY = dist < 0.8 ? above.y : clearY(level, pos, flat.scale(1 / Math.max(dist, 1.0E-3)));
                double dy = Mth.clamp(wantY - pos.y, -CLIMB_SPEED, CLIMB_SPEED);
                if (dist < 0.8) {
                    motion = new Vec3(flat.x, dy, flat.z);
                    if (Math.abs(above.y - pos.y) < 0.5) phase = Phase.DESCENDING;
                } else {
                    // Slow down over the last 20 blocks so it doesn't stop dead.
                    double speed = Math.min(CRUISE_SPEED, 0.15 + dist / 30.0);
                    motion = flat.scale(Math.min(speed, dist) / dist).add(0, dy, 0);
                }
            }
            case DESCENDING -> {
                double dy = pad.y - pos.y;
                double speed = Math.max(0.04, Math.min(LAND_SPEED, Math.abs(dy) / 10.0));
                motion = new Vec3(pad.x - pos.x, Math.max(dy, -speed), pad.z - pos.z);
                if (Math.abs(dy) < 0.05) {
                    phase = Phase.DOCKED;
                    timer = 20 * 30 + random.nextInt(20 * 60);
                }
            }
            case DOCKED -> {
                if (--timer <= 0) phase = Phase.ASCENDING;
            }
            case ASCENDING -> {
                motion = new Vec3(0, Math.min(LAND_SPEED, 0.05 + (pos.y - pad.y) / 10.0), 0);
                if (pos.y >= cruiseY) phase = Phase.DEPARTING;
            }
            case DEPARTING -> {
                double flown = new Vec3(pos.x - pad.x, 0, pos.z - pad.z).length();
                double speed = flyover ? CRUISE_SPEED : Math.min(CRUISE_SPEED, 0.1 + flown / 25.0);
                double dy = clearY(level, pos, heading) - pos.y;
                motion = heading.scale(speed).add(0, Mth.clamp(dy, -CLIMB_SPEED, CLIMB_SPEED), 0);
                BlockPos ahead = BlockPos.containing(pos.add(heading.scale(24)));
                if (flown > (flyover ? FLYOVER_DISTANCE : LEAVE_DISTANCE) || !level.isPositionEntityTicking(ahead)) {
                    discard();
                    return;
                }
            }
        }
        if (motion.horizontalDistanceSqr() > 1.0E-4) {
            float target = (float) (Mth.atan2(-motion.x, motion.z) * Mth.RAD_TO_DEG);
            setYRot(getYRot() + Mth.clamp(Mth.wrapDegrees(target - getYRot()), -4F, 4F));
        }
        setDeltaMovement(motion);
        setPos(pos.add(motion));
    }

    /** Blocks of air kept between a ship and the ground (or treetops) under and ahead of it. */
    private static final int TERRAIN_GAP = 10;

    /**
     * Height to fly at here: cruise height, or higher where the ground under or up to 48 blocks ahead rises. Only reads
     * chunks that are already loaded, so a ship never loads terrain.
     */
    private double clearY(ServerLevel level, Vec3 pos, Vec3 dir) {
        double y = cruiseY;
        for (int d = 0; d <= 48; d += 16) {
            BlockPos p = BlockPos.containing(pos.x + dir.x * d, 0, pos.z + dir.z * d);
            if (!level.hasChunkAt(p)) continue;
            y = Math.max(y, level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, p.getX(), p.getZ()) + TERRAIN_GAP);
        }
        return y;
    }
}
