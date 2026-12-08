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
 * Goop Nests after dark, and sink back into the goop once the sun is up. Round 19b (the person's design): they carry
 * the infection. After drifting a while, a drifter picks plain ground near the lawn's edge, flies there and sinks into
 * it, turning a small patch to goop grass, and is gone (see {@link #seedSpot} and {@link #sinkInto}).
 */
public class GoopDrifterEntity extends PathfinderMob {
    /** How far a drifter looks for its flock. */
    public static final double FLOCK_RADIUS = 12.0;
    /** Round 19b: it drifts this long first, then about once in SEED_ODDS ticks sets off to seed. */
    public static final int SEED_AFTER = 600, SEED_ODDS = 400;
    /** How far it looks for plain ground to seed, and how close to goop grass that ground must be. */
    public static final int SEED_SEARCH = 12, EDGE = 4;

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
        goalSelector.addGoal(0, new SeedGoal());
        goalSelector.addGoal(1, new DriftGoal());
    }

    /**
     * Plain ground near {@code from} that a drifter could seed: bare soil the goop can take, open to the sky, within
     * {@link #EDGE} blocks of goop grass, and where infection may reach yet. Null if none turned up.
     */
    @Nullable
    public static BlockPos seedSpot(ServerLevel level, BlockPos from, net.minecraft.util.RandomSource random) {
        java.util.function.Predicate<BlockPos> allowed = com.middlemanagement.ending.TakeoverService.infectionLimit(level,
                com.middlemanagement.ending.TakeoverData.get(level.getServer()));
        for (int attempt = 0; attempt < 16; attempt++) {
            int x = from.getX() + random.nextInt(SEED_SEARCH * 2 + 1) - SEED_SEARCH;
            int z = from.getZ() + random.nextInt(SEED_SEARCH * 2 + 1) - SEED_SEARCH;
            if (!level.hasChunk(x >> 4, z >> 4)) continue;
            BlockPos top = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1, z);
            if (!com.middlemanagement.ending.TakeoverService.canTake(level, top) || (allowed != null && !allowed.test(top))
                    || com.middlemanagement.union.UnionService.shielded(level, top) || !nearGoop(level, top)) continue;
            return top;
        }
        return null;
    }

    static boolean nearGoop(ServerLevel level, BlockPos p) {
        for (BlockPos q : BlockPos.betweenClosed(p.offset(-EDGE, -2, -EDGE), p.offset(EDGE, 2, EDGE))) {
            if (level.getBlockState(q).is(ModBlocks.GOOP_GRASS.get())) return true;
        }
        return false;
    }

    /**
     * Sinks into {@code spot}: it and some of the ground beside it turn to goop grass (where infection may reach), and
     * the drifter is gone. Returns how many blocks turned.
     */
    public int sinkInto(ServerLevel level, BlockPos spot) {
        java.util.function.Predicate<BlockPos> allowed = com.middlemanagement.ending.TakeoverService.infectionLimit(level,
                com.middlemanagement.ending.TakeoverData.get(level.getServer()));
        int turned = 0;
        if ((allowed == null || allowed.test(spot)) && com.middlemanagement.ending.TakeoverService.take(level, spot, random, true)) turned++;
        for (net.minecraft.core.Direction d : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            if (random.nextInt(4) == 0) continue;
            for (int dy : new int[] {0, 1, -1}) {
                BlockPos p = spot.relative(d).above(dy);
                if ((allowed == null || allowed.test(p)) && com.middlemanagement.ending.TakeoverService.take(level, p, random, false)) {
                    turned++;
                    break;
                }
            }
        }
        level.sendParticles(ParticleTypes.WHITE_ASH, spot.getX() + 0.5, spot.getY() + 1.2, spot.getZ() + 0.5, 30, 0.6, 0.3, 0.6, 0.02);
        level.playSound(null, spot, SoundEvents.SLIME_SQUISH, net.minecraft.sounds.SoundSource.NEUTRAL, 0.8F, 0.5F);
        discard();
        return turned;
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

    /** Round 19b: at night, after drifting a while, it flies to plain ground near the lawn's edge and sinks into it. */
    final class SeedGoal extends Goal {
        @Nullable
        private BlockPos target;
        private int timeout;

        SeedGoal() {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (!(level() instanceof ServerLevel server) || tickCount < SEED_AFTER || isPersistenceRequired()
                    || random.nextInt(SEED_ODDS) != 0) return false;
            if (!GoopNestBlock.night(server) || !Assimilated.awake(server)) return false;
            target = seedSpot(server, blockPosition(), random);
            return target != null;
        }

        @Override
        public boolean canContinueToUse() {
            return target != null && timeout > 0 && isAlive();
        }

        @Override
        public void start() {
            timeout = 400;
            fly();
        }

        private void fly() {
            if (target != null) navigation.moveTo(target.getX() + 0.5, target.getY() + 1.6, target.getZ() + 0.5, 1.3);
        }

        @Override
        public void tick() {
            if (target == null || !(level() instanceof ServerLevel server)) return;
            timeout--;
            double dx = getX() - (target.getX() + 0.5), dz = getZ() - (target.getZ() + 0.5), dy = getY() - (target.getY() + 1);
            boolean there = dx * dx + dz * dz < 2.25 && dy < 3;
            // Close enough when the path runs out (or time does): it lets go and drops the rest of the way.
            if (there || ((navigation.isDone() || timeout <= 0) && dx * dx + dz * dz < 25)) {
                sinkInto(server, target);
                target = null;
            } else if (navigation.isDone()) {
                fly();
            }
        }

        @Override
        public void stop() {
            target = null;
            navigation.stop();
        }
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
