package com.middlemanagement.boss;

import com.middlemanagement.ending.LivingGoopEntity;
import com.middlemanagement.registry.ModEntities;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * A Nest Queen's egg sac: a quivering lump of goop that can't move. Every {@link #BIRTH_TICKS} it bursts out a small
 * living goop that goes straight for the nearest player. While any sac is alive the Queen can't be hurt.
 */
public class EggSacEntity extends Mob {
    public static final int BIRTH_TICKS = 200;

    public EggSacEntity(EntityType<? extends EggSacEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 16.0).add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
    }

    @Override
    public void tick() {
        super.tick();
        setDeltaMovement(Vec3.ZERO.add(0, getDeltaMovement().y, 0));
        if (!(level() instanceof ServerLevel level) || tickCount % BIRTH_TICKS != BIRTH_TICKS - 1) return;
        Player prey = level.getNearestPlayer(this, 24);
        if (prey == null || prey.isCreative() || prey.isSpectator()) return;
        LivingGoopEntity goop = ModEntities.LIVING_GOOP.get().create(level);
        if (goop == null) return;
        goop.setSize(1, true);
        goop.moveTo(getX(), getY() + 0.5, getZ(), random.nextFloat() * 360, 0);
        level.addFreshEntity(goop);
        goop.provoke(prey);
        level.sendParticles(ParticleTypes.WHITE_ASH, getX(), getY() + 0.5, getZ(), 16, 0.3, 0.3, 0.3, 0.02);
        level.playSound(null, blockPosition(), SoundEvents.SLIME_SQUISH, SoundSource.HOSTILE, 1.0F, 0.6F);
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }
}
