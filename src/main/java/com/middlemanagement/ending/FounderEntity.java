package com.middlemanagement.ending;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Founder, standing on his grass at the edge of the light. He doesn't move, doesn't fight and can't be hurt. He
 * watches the nearest player, and he is gone the moment they look straight at him for a second, walk toward him, or
 * swing at him. He is never saved with the world.
 */
public class FounderEntity extends PathfinderMob {
    /** How long he stands there if nobody notices. */
    static final int LIFETIME = 1200;
    /** Closer than this and he's gone. */
    static final double TOO_CLOSE = 12.0;
    /** Ticks of being looked at before he goes. */
    static final int STARE_TICKS = 12;

    private int stared;

    public FounderEntity(EntityType<? extends FounderEntity> type, Level level) {
        super(type, level);
        setInvulnerable(true);
        setNoAi(false);
        setSilent(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0)
                .add(Attributes.MOVEMENT_SPEED, 0.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
    }

    @Override
    protected void registerGoals() {
        // He doesn't need any.
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel server) || isNoAi()) return;          // a statue, for screenshots
        Player watcher = server.getNearestPlayer(this, 160.0);
        if (watcher == null || tickCount > LIFETIME || server.isDay()) {
            vanish(server, false);
            return;
        }
        getLookControl().setLookAt(watcher, 180.0F, 180.0F);
        Vec3 toward = watcher.position().subtract(position());
        float yaw = (float) Math.toDegrees(Math.atan2(-toward.x, toward.z));
        setYRot(yaw);
        yBodyRot = yaw;
        yHeadRot = yaw;
        if (watcher.distanceTo(this) < TOO_CLOSE) {
            vanish(server, true);
            return;
        }
        stared = isLookedAtBy(watcher) ? stared + 1 : Math.max(0, stared - 1);
        if (stared >= STARE_TICKS) vanish(server, true);
    }

    /** Whether {@code player} is looking right at him with nothing in the way. */
    public boolean isLookedAtBy(Player player) {
        Vec3 look = player.getViewVector(1.0F).normalize();
        Vec3 toHim = new Vec3(getX() - player.getX(), getEyeY() - player.getEyeY(), getZ() - player.getZ());
        double dist = toHim.length();
        if (dist < 0.01) return true;
        double dot = look.dot(toHim.scale(1.0 / dist));
        return dot > 1.0 - 0.025 / Math.max(1.0, dist / 16.0) && player.hasLineOfSight(this);
    }

    private void vanish(ServerLevel level, boolean seen) {
        if (isRemoved()) return;
        if (seen) {
            level.sendParticles(ParticleTypes.WHITE_ASH, getX(), getY() + 1.0, getZ(), 60, 0.3, 0.9, 0.3, 0.02);
            level.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 1.0, getZ(), 8, 0.2, 0.6, 0.2, 0.0);
            for (ServerPlayer p : level.players()) {
                if (p.distanceToSqr(this) < 64 * 64) {
                    p.playNotifySound(SoundEvents.AMBIENT_CAVE.value(), SoundSource.AMBIENT, 0.8F, 0.6F);
                }
            }
        }
        discard();
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.getEntity() instanceof Player && level() instanceof ServerLevel server) {
            vanish(server, true);
        }
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(net.minecraft.world.entity.Entity entity) {
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return true;
    }

    @Override
    public boolean isPersistenceRequired() {
        return false;
    }

    @Nullable
    @Override
    protected net.minecraft.sounds.SoundEvent getAmbientSound() {
        return null;
    }
}
