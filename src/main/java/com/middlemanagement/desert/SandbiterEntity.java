package com.middlemanagement.desert;

import com.middlemanagement.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * A Sandbiter: a little worm, about a block long, that waits under desert sand. When a player walks within
 * {@link #AMBUSH_RANGE} blocks it bursts out and leaps at them, fights for a while, then burrows again if it is on sand
 * and nobody is close. While buried it can't be seen or hurt. Players wearing a Sandwalker Charm are left alone.
 */
public class SandbiterEntity extends Monster {
    public static final int AMBUSH_RANGE = 10, SURFACE_TICKS = 160;
    private static final EntityDataAccessor<Boolean> BURIED = SynchedEntityData.defineId(SandbiterEntity.class, EntityDataSerializers.BOOLEAN);

    private int surfaced;

    public SandbiterEntity(EntityType<? extends SandbiterEntity> type, Level level) {
        super(type, level);
        xpReward = 6;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 20.0)
                .add(Attributes.ATTACK_DAMAGE, 6.0)
                .add(Attributes.ARMOR, 4.0)
                .add(Attributes.MOVEMENT_SPEED, 0.32)
                .add(Attributes.FOLLOW_RANGE, 24.0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.25, false));
        goalSelector.addGoal(6, new RandomStrollGoal(this, 0.8));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        // Blind: they go by sound, so mustSee is off and only players they can hear are picked.
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, false, e -> e instanceof Player p && !spares(p) && ElderWormEntity.hears(this, p, 16)));
        // Worms hunt the desert's grazers too, so they're busy even when nobody is about.
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, com.middlemanagement.life.DuneStriderEntity.class, true));
    }

    /** Charm wearers are left alone; the Veinworm overrides this. */
    protected boolean spares(Player player) {
        return SandwalkerCharm.worn(player);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(BURIED, false);
    }

    public boolean buried() {
        return entityData.get(BURIED);
    }

    public void setBuried(boolean buried) {
        entityData.set(BURIED, buried);
        noPhysics = buried;
        setNoGravity(buried);
        setNoAi(buried);
        setInvisible(buried);
        if (buried) setDeltaMovement(Vec3.ZERO);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        if (buried()) {
            setDeltaMovement(Vec3.ZERO);
            if (tickCount % 5 != 0) return;
            Player prey = level.getNearestPlayer(getX(), getY(), getZ(), AMBUSH_RANGE,
                    e -> e instanceof Player p && ElderWormEntity.hears(this, p, AMBUSH_RANGE) && !spares(p));
            if (prey != null) leap(level, prey);
            return;
        }
        surfaced++;
        if (surfaced > SURFACE_TICKS && onGround() && level.getBlockState(blockPosition().below()).is(BlockTags.SAND)
                && (getTarget() == null || distanceToSqr(getTarget()) > 36)) {
            burrow(level);
        }
    }

    private void leap(ServerLevel level, Player prey) {
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, getBlockX(), getBlockZ());
        setBuried(false);
        setPos(getX(), top, getZ());
        Vec3 to = prey.position().subtract(position()).multiply(1, 0, 1);
        Vec3 dir = to.lengthSqr() > 0.01 ? to.normalize() : Vec3.ZERO;
        setDeltaMovement(dir.x * 0.8, 0.65, dir.z * 0.8);
        setTarget(prey);
        surfaced = 0;
        spray(level);
        level.playSound(null, blockPosition(), SoundEvents.SILVERFISH_AMBIENT, SoundSource.HOSTILE, 1.5F, 0.5F);
    }

    private void burrow(ServerLevel level) {
        spray(level);
        level.playSound(null, blockPosition(), SoundEvents.SAND_BREAK, SoundSource.HOSTILE, 1.0F, 0.7F);
        setTarget(null);
        setBuried(true);
        setPos(getX(), getY() - 1.5, getZ());
    }

    private void spray(ServerLevel level) {
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState()),
                getX(), getY() + 0.3, getZ(), 24, 0.5, 0.3, 0.5, 0.15);
    }

    @Override
    public boolean isInWall() {
        return !buried() && super.isInWall();
    }

    @Override
    public boolean isPickable() {
        return !buried() && super.isPickable();
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (buried() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
        return super.hurt(source, amount);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("buried", buried());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.getBoolean("buried")) setBuried(true);
    }

    /** Puts {@code count} buried biters in the sand around {@code centre}. */
    public static void bury(ServerLevel level, BlockPos centre, int count, int spread) {
        bury(ModEntities.SANDBITER.get(), level, centre, count, spread);
    }

    /** The open sand surface nearest height {@code y} (within 6 blocks): the air block on top of it, or MIN_VALUE. */
    private static int surface(ServerLevel level, int x, int y, int z) {
        for (int yy = y + 6; yy >= y - 6; yy--) {
            BlockPos above = new BlockPos(x, yy + 1, z);
            if (level.getBlockState(new BlockPos(x, yy, z)).is(BlockTags.SAND) && level.getBlockState(above).getCollisionShape(level, above).isEmpty()) {
                return yy + 1;
            }
        }
        return Integer.MIN_VALUE;
    }

    /** Buries worms of {@code type}; a lit spot (block light 8+, a camp or base) is skipped. */
    public static void bury(EntityType<? extends SandbiterEntity> type, ServerLevel level, BlockPos centre, int count, int spread) {
        for (int i = 0; i < count; i++) {
            int x = centre.getX() + level.random.nextInt(spread * 2 + 1) - spread;
            int z = centre.getZ() + level.random.nextInt(spread * 2 + 1) - spread;
            int top = surface(level, x, centre.getY(), z);
            if (top == Integer.MIN_VALUE) continue;
            if (level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, new BlockPos(x, top, z)) >= 8) continue;
            SandbiterEntity biter = type.create(level);
            if (biter == null) continue;
            biter.moveTo(x + 0.5, top - 1.2, z + 0.5, level.random.nextFloat() * 360, 0);
            biter.setBuried(true);
            level.addFreshEntity(biter);
        }
    }
}
