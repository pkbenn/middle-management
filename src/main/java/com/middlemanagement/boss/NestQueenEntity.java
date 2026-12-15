package com.middlemanagement.boss;

import com.middlemanagement.ending.GoopBoltEntity;
import com.middlemanagement.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * The Nest Queen: a swollen goop mother, the early-to-mid boss (iron to diamond gear). She lays {@link #SACS} egg sacs
 * round her when she rises, and again at two thirds and one third health; while any sac is alive nothing hurts her.
 * The sacs birth living goop. She spits globs of goop at range and bites up close. Called with Nest Bait at night.
 */
public class NestQueenEntity extends Monster {
    public static final int SACS = 4, SPIT_TICKS = 50;
    public static final float MAX_HEALTH = 300;
    private final ServerBossEvent boss = new ServerBossEvent(Component.translatable("entity.middlemanagement.nest_queen"),
            BossEvent.BossBarColor.WHITE, BossEvent.BossBarOverlay.NOTCHED_6);
    private int laid;

    public NestQueenEntity(EntityType<? extends NestQueenEntity> type, Level level) {
        super(type, level);
        xpReward = 150;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, MAX_HEALTH)
                .add(Attributes.ATTACK_DAMAGE, 12.0)
                .add(Attributes.ARMOR, 8.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.MOVEMENT_SPEED, 0.18)
                .add(Attributes.FOLLOW_RANGE, 40.0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, true));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 16.0F));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    public int sacsAlive() {
        return level().getEntitiesOfClass(EggSacEntity.class, getBoundingBox().inflate(32)).size();
    }

    /** Lays {@link #SACS} sacs in a ring round her. */
    public void lay(ServerLevel level) {
        laid++;
        for (int i = 0; i < SACS; i++) {
            double a = Math.PI * 2 * i / SACS + random.nextDouble() * 0.4;
            int x = (int) Math.floor(getX() + Math.cos(a) * 6), z = (int) Math.floor(getZ() + Math.sin(a) * 6);
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            if (Math.abs(y - getY()) > 6) y = getBlockY();
            EggSacEntity sac = ModEntities.EGG_SAC.get().create(level);
            if (sac == null) continue;
            sac.moveTo(x + 0.5, y, z + 0.5, random.nextFloat() * 360, 0);
            level.addFreshEntity(sac);
        }
        level.playSound(null, blockPosition(), SoundEvents.SLIME_SQUISH, SoundSource.HOSTILE, 2.0F, 0.4F);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        float frac = getHealth() / getMaxHealth();
        int wanted = frac > 2F / 3 ? 1 : frac > 1F / 3 ? 2 : 3;
        if (laid < wanted) lay(level);
        boss.setProgress(frac);
        boss.setColor(sacsAlive() > 0 ? BossEvent.BossBarColor.WHITE : BossEvent.BossBarColor.RED);
        LivingEntity target = getTarget();
        if (target != null && tickCount % SPIT_TICKS == 0 && distanceToSqr(target) > 16 && hasLineOfSight(target)) {
            GoopBoltEntity glob = new GoopBoltEntity(level, this, 8.0F, GoopBoltEntity.GLOB, false);
            glob.setPos(getX(), getEyeY(), getZ());
            double dx = target.getX() - getX(), dy = target.getY(0.5) - glob.getY(), dz = target.getZ() - getZ();
            glob.shoot(dx, dy + Math.sqrt(dx * dx + dz * dz) * 0.1, dz, 1.1F, 2.0F);
            level.addFreshEntity(glob);
            level.playSound(null, blockPosition(), SoundEvents.LLAMA_SPIT, SoundSource.HOSTILE, 1.5F, 0.5F);
        }
    }

    /** Untouchable while her sacs live. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && sacsAlive() > 0) {
            if (source.getEntity() instanceof ServerPlayer p && tickCount % 10 == 0) {
                p.displayClientMessage(Component.translatable("middlemanagement.nest_queen.shielded"), true);
            }
            return false;
        }
        return super.hurt(source, amount);
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        boss.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        boss.removePlayer(player);
    }

    @Override
    public void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("laid", laid);
    }

    @Override
    public void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        laid = tag.getInt("laid");
    }

    /** Raises a Queen at {@code pos}. */
    public static NestQueenEntity summon(ServerLevel level, BlockPos pos) {
        NestQueenEntity queen = ModEntities.NEST_QUEEN.get().create(level);
        if (queen == null) return null;
        queen.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, level.random.nextFloat() * 360, 0);
        level.addFreshEntity(queen);
        level.playSound(null, pos, SoundEvents.ELDER_GUARDIAN_CURSE, SoundSource.HOSTILE, 2.0F, 0.6F);
        return queen;
    }
}
