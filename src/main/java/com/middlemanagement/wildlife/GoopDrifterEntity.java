package com.middlemanagement.wildlife;

import com.middlemanagement.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.List;

/**
 * Goop Drifter (round 18): a small jelly of goop that floats a few blocks over goop land at night, drifting with the
 * others nearby so they move as a loose flock. Harmless, and nothing hunts it. They come up out of the lawn and out of
 * Goop Nests after dark, and sink back into the goop once the sun is up.
 */
public class GoopDrifterEntity extends PathfinderMob {
    /** How far a drifter looks for its flock. */
    public static final double FLOCK_RADIUS = 12.0;

    public GoopDrifterEntity(EntityType<? extends GoopDrifterEntity> type, Level level) {
        super(type, level);
        moveControl = new FlyingMoveControl(this, 10, true);
        setNoGravity(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 4.0)
                .add(Attributes.FLYING_SPEED, 0.3)
                .add(Attributes.MOVEMENT_SPEED, 0.15)
                .add(Attributes.FOLLOW_RANGE, 16.0);
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        FlyingPathNavigation nav = new FlyingPathNavigation(this, level);
        nav.setCanOpenDoors(false);
        nav.setCanFloat(true);
        nav.setCanPassDoors(true);
        return nav;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new DriftGoal());
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level() instanceof ServerLevel server) {
            // Daylight: one by one they sink back into the goop.
            if (server.isDay() && !isPersistenceRequired() && random.nextInt(400) == 0) {
                server.sendParticles(ParticleTypes.WHITE_ASH, getX(), getY() + 0.25, getZ(), 16, 0.25, 0.25, 0.25, 0.01);
                playSound(SoundEvents.SLIME_SQUISH_SMALL, 0.6F, 0.6F);
                discard();
            }
        } else if (random.nextInt(6) == 0) {
            level().addParticle(ParticleTypes.WHITE_ASH, getRandomX(0.4), getY() + 0.1, getRandomZ(0.4), 0, -0.02, 0);
        }
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) {
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return true;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Nullable
    @Override
    protected SoundEvent getAmbientSound() {
        return random.nextInt(3) == 0 ? SoundEvents.SLIME_SQUISH_SMALL : null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.SLIME_HURT_SMALL;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.SLIME_DEATH_SMALL;
    }

    @Override
    public float getVoicePitch() {
        return 0.5F + random.nextFloat() * 0.2F;
    }

    /** Where this drifter's flock is: the middle of the drifters around it, itself included. */
    public Vec3 flockCentre() {
        List<GoopDrifterEntity> flock = level().getEntitiesOfClass(GoopDrifterEntity.class, getBoundingBox().inflate(FLOCK_RADIUS));
        double x = 0, y = 0, z = 0;
        for (GoopDrifterEntity d : flock) {
            x += d.getX();
            y += d.getY();
            z += d.getZ();
        }
        int n = Math.max(1, flock.size());
        return new Vec3(x / n, y / n, z / n);
    }

    /** Picks a spot a few blocks over the ground near the flock, goop grass if there is any, and floats there. */
    final class DriftGoal extends Goal {
        DriftGoal() {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return navigation.isDone() && random.nextInt(8) == 0;
        }

        @Override
        public boolean canContinueToUse() {
            return navigation.isInProgress();
        }

        @Override
        public void start() {
            Vec3 c = flockCentre();
            Vec3 fallback = null;
            for (int i = 0; i < 8; i++) {
                int x = (int) Math.floor(c.x + random.nextInt(17) - 8);
                int z = (int) Math.floor(c.z + random.nextInt(17) - 8);
                if (!level().hasChunkAt(new BlockPos(x, 0, z))) continue;
                int ground = level().getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
                Vec3 spot = new Vec3(x + 0.5, ground + 3 + random.nextInt(6), z + 0.5);
                if (level().getBlockState(new BlockPos(x, ground - 1, z)).is(ModBlocks.GOOP_GRASS.get())) {
                    navigation.moveTo(spot.x, spot.y, spot.z, 1.0);
                    return;
                }
                if (fallback == null) fallback = spot;
            }
            if (fallback != null) navigation.moveTo(fallback.x, fallback.y, fallback.z, 1.0);
        }
    }
}
