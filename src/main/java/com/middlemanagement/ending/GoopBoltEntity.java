package com.middlemanagement.ending;

import com.middlemanagement.registry.ModDamageTypes;
import com.middlemanagement.registry.ModEntities;
import com.middlemanagement.registry.ModItems;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Herobrine's goop, fired like a weapon. Three kinds:
 * <ul>
 *   <li>{@link #BOLT}: flies straight, hits hard, and the goop clings (slowness);</li>
 *   <li>{@link #PELLET}: one of a shotgun spray, short-lived;</li>
 *   <li>{@link #GLOB}: falls from the sky in a barrage and splashes where it lands, hurting anyone close who isn't behind
 *       a block.</li>
 * </ul>
 * In his second phase the goop is "ruinous": it ignores armor (see the middlemanagement:goop_ruin damage type), but it
 * still stops at blocks like any projectile, and no single hit is big enough to kill a healthy player.
 */
public class GoopBoltEntity extends ThrowableItemProjectile {
    public static final byte BOLT = 0, PELLET = 1, GLOB = 2;
    /** How far a glob's splash reaches. */
    public static final double SPLASH = 2.5;
    private float damage = 6.0F;
    private byte kind = BOLT;
    private boolean ruin;

    public GoopBoltEntity(EntityType<? extends GoopBoltEntity> type, Level level) {
        super(type, level);
    }

    public GoopBoltEntity(Level level, LivingEntity owner, float damage) {
        this(level, owner, damage, BOLT, false);
    }

    public GoopBoltEntity(Level level, LivingEntity owner, float damage, byte kind, boolean ruin) {
        super(ModEntities.GOOP_BOLT.get(), owner, level);
        this.damage = damage;
        this.kind = kind;
        this.ruin = ruin;
    }

    public byte kind() {
        return kind;
    }

    public boolean ruinous() {
        return ruin;
    }

    @Override
    protected Item getDefaultItem() {
        return ModItems.GOOP_BLOB.get();
    }

    @Override
    protected double getDefaultGravity() {
        return kind == GLOB ? 0.05 : 0.0;
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide() && tickCount > (kind == PELLET ? 20 : kind == GLOB ? 200 : 100)) discard();
    }

    @Override
    protected boolean canHitEntity(Entity target) {
        return !com.middlemanagement.goopified.Goopified.is(target) && !(target instanceof BrianEntity) && !(target instanceof GoopCoreEntity)
                && !(target instanceof GoopBoltEntity) && super.canHitEntity(target);
    }

    DamageSource source() {
        LivingEntity owner = getOwner() instanceof LivingEntity l ? l : null;
        return ruin ? ModDamageTypes.goopRuin(level(), this, owner) : damageSources().mobProjectile(this, owner);
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        if (kind == GLOB) return;   // globs splash in onHit
        Entity e = result.getEntity();
        e.hurt(source(), damage);
        if (kind == BOLT && e instanceof LivingEntity living) {
            living.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1), getEffectSource());
        }
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (level() instanceof ServerLevel server) {
            if (kind == GLOB) splash(server, result.getLocation());
            server.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, getItem()), getX(), getY(), getZ(),
                    kind == GLOB ? 30 : 10, 0.2, 0.2, 0.2, kind == GLOB ? 0.2 : 0.08);
            discard();
        }
    }

    /** A glob lands: everyone within {@link #SPLASH} blocks with a clear line to the splash takes it. */
    /** Splashes at {@code at}; returns how many players it hurt. */
    public int splash(ServerLevel level, Vec3 at) {
        level.playSound(null, at.x, at.y, at.z, SoundEvents.SLIME_BLOCK_BREAK, SoundSource.HOSTILE, 1.2F, 0.6F);
        int hit = 0;
        for (Player p : level.getEntitiesOfClass(Player.class, new AABB(at, at).inflate(SPLASH))) {
            if (p.isSpectator() || p.isCreative()) continue;
            Vec3 body = p.position().add(0, p.getBbHeight() * 0.5, 0);
            if (body.distanceTo(at) > SPLASH + 0.5) continue;
            if (level.clip(new ClipContext(at.add(0, 0.1, 0), body, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType()
                    == HitResult.Type.BLOCK) continue;   // behind cover
            if (p.hurt(source(), damage)) hit++;
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 1), getEffectSource());
        }
        return hit;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putFloat("damage", damage);
        tag.putByte("kind", kind);
        tag.putBoolean("ruin", ruin);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("damage")) damage = tag.getFloat("damage");
        kind = tag.getByte("kind");
        ruin = tag.getBoolean("ruin");
    }
}
