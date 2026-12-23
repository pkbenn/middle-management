package com.middlemanagement.goopified;

import com.middlemanagement.ending.TakeoverData;
import com.middlemanagement.ending.TakeoverService;
import com.middlemanagement.wildlife.Assimilated;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Round 19b (the person's design): standing on goop grass too long turns you. Every two seconds a kept kind (a zombie,
 * husk, skeleton, stray, spider, creeper or enderman, or a cow, pig, sheep or chicken) spends on goop grass near a
 * player adds a step, and goop flecks rise off it. At {@link #TURN_STEPS} (about 16 seconds) it turns into its goop
 * version on the spot, and the lawn grows from there by half its health in blocks. Every check it spends off the lawn
 * takes a step back off, so walking away lets it fade. Goop BLOCKS are never goop grass: a goop block mob farm stays a
 * farm. Called from {@link TakeoverService}'s bite tick, which only looks at mobs on goop grass.
 */
public final class Exposure {
    private Exposure() {}

    public static final String KEY = "middlemanagement_goop_exposure";
    public static final String KEY_AT = "middlemanagement_goop_exposure_at";
    /** Steps (one per bite tick, two seconds each) before a mob turns. */
    public static final int TURN_STEPS = 8;

    /** What {@code mob} turns into right now, or null if it doesn't (baby, named, ridden, wrong kind, setting off, crowded). */
    @Nullable
    public static EntityType<? extends Mob> turnsInto(ServerLevel level, Mob mob) {
        if (mob.isBaby() || mob.hasCustomName() || mob.isPassenger() || mob.isVehicle() || mob.isLeashed() || mob.isNoAi()) return null;
        EntityType<? extends Mob> monster = Goopified.goopVersion(mob.getType());
        if (monster != null) return Goopified.awake(level) && !Goopified.crowded(level, mob.position()) ? monster : null;
        EntityType<? extends Mob> animal = Assimilated.goopVersion(mob.getType());
        if (animal != null) return Assimilated.awake(level) && !Assimilated.crowded(level, mob.position()) ? animal : null;
        return null;
    }

    /**
     * One check of {@code mob}, which is standing on goop grass. Returns true if the goop is working on it (so it isn't
     * bitten), false if it's not a kind that can turn right now.
     */
    public static boolean expose(ServerLevel level, Mob mob) {
        EntityType<? extends Mob> into = turnsInto(level, mob);
        if (into == null) return false;
        int steps = step(level, mob);
        // The takeover is in more of a hurry.
        if (steps >= (TakeoverService.active(level) ? TURN_STEPS / 2 : TURN_STEPS)) {
            turn(level, mob, into);
        } else {
            level.sendParticles(ParticleTypes.WHITE_ASH, mob.getX(), mob.getY() + 0.2, mob.getZ(), 3 + steps * 3,
                    mob.getBbWidth() * 0.4, 0.15 + steps * mob.getBbHeight() / (TURN_STEPS * 2.0), mob.getBbWidth() * 0.4, 0.01);
            if (steps == TURN_STEPS / 2) level.playSound(null, mob.blockPosition(), SoundEvents.SLIME_SQUISH_SMALL, SoundSource.NEUTRAL, 0.6F, 0.5F);
        }
        return true;
    }

    /** Adds a step for this check, after taking off one for every check missed since the last (time spent off the lawn). */
    static int step(ServerLevel level, Mob mob) {
        CompoundTag tag = mob.getPersistentData();
        long now = level.getGameTime();
        int steps = tag.getInt(KEY);
        if (steps > 0 && tag.contains(KEY_AT)) {
            long missed = (now - tag.getLong(KEY_AT)) / TakeoverService.HARM_TICKS - 1;
            if (missed > 0) steps = (int) Math.max(0, steps - missed);
        }
        steps++;
        tag.putInt(KEY, steps);
        tag.putLong(KEY_AT, now);
        return steps;
    }

    /** How far along {@code mob} is (0 to {@link #TURN_STEPS}). */
    public static int steps(Mob mob) {
        return mob.getPersistentData().getInt(KEY);
    }

    /**
     * Turns {@code mob} into {@code into} where it stands, keeping what it wears and holds, and grows the lawn from there
     * by half its health (only as far as infection may reach yet). Returns the new mob, or null if it couldn't turn.
     */
    @Nullable
    public static Mob turn(ServerLevel level, Mob mob, EntityType<? extends Mob> into) {
        int charge = TakeoverService.charge(mob);
        BlockPos at = mob.blockPosition();
        // What it can't take with it lands on the ground instead of vanishing.
        if (mob instanceof EnderMan enderman) {
            BlockState carried = enderman.getCarriedBlock();
            if (carried != null) {
                mob.spawnAtLocation(carried.getBlock());
                enderman.setCarriedBlock(null);
            }
        }
        if (mob instanceof Pig pig && pig.isSaddled()) mob.spawnAtLocation(Items.SADDLE);
        Mob turned = mob.convertTo(into, true);
        if (turned == null) return null;
        turned.getPersistentData().remove(KEY);
        turned.getPersistentData().remove(KEY_AT);
        if (turned instanceof GoopifiedMob g && turned.getMainHandItem().isEmpty()) g.goopEquip();
        level.sendParticles(ParticleTypes.WHITE_ASH, turned.getX(), turned.getY() + turned.getBbHeight() / 2, turned.getZ(), 40,
                0.4, turned.getBbHeight() / 3, 0.4, 0.02);
        level.playSound(null, at, SoundEvents.SCULK_BLOCK_SPREAD, SoundSource.NEUTRAL, 0.9F, 0.6F);
        level.playSound(null, at, SoundEvents.SLIME_SQUISH, SoundSource.NEUTRAL, 0.9F, 0.5F);
        TakeoverService.grow(level, at, charge, level.getRandom(), TakeoverService.infectionLimit(level, TakeoverData.get(level.getServer())));
        return turned;
    }
}
