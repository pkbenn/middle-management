package com.middlemanagement.ending;

import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * A goop core: a floating lump of Enriched Goop on top of one of the pillars Herobrine raises. While any of his cores
 * stands, his goop shell grows back (see BrianEntity). Only players can hurt one, and only so much per hit.
 */
public class GoopCoreEntity extends Entity {
    public static final float HIT_CAP = 30.0F;
    private static final EntityDataAccessor<Float> HEALTH = SynchedEntityData.defineId(GoopCoreEntity.class, EntityDataSerializers.FLOAT);
    @Nullable
    private UUID owner;
    private float maxHealth = 120.0F;
    private int orphan;
    private final Map<UUID, Integer> lastHit = new HashMap<>();

    public GoopCoreEntity(EntityType<? extends GoopCoreEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    public void setup(UUID owner, float health) {
        this.owner = owner;
        this.maxHealth = health;
        entityData.set(HEALTH, health);
    }

    @Nullable
    public UUID owner() {
        return owner;
    }

    public float health() {
        return entityData.get(HEALTH);
    }

    public float maxHealth() {
        return maxHealth;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(HEALTH, 120.0F);
    }

    @Override
    public boolean isPickable() {
        return !isRemoved();
    }

    @Override
    public boolean canBeHitByProjectile() {
        return !isRemoved();
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide() || isRemoved()) return false;
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            shatter((ServerLevel) level());
            return true;
        }
        if (!(source.getEntity() instanceof Player player) || amount <= 0) return false;
        Integer last = lastHit.get(player.getUUID());
        if (last != null && tickCount - last < 6) return false;   // each player's own hit cooldown (a rifle at full rate still lands every shot)
        lastHit.put(player.getUUID(), tickCount);
        float left = health() - Math.min(amount, HIT_CAP);
        ServerLevel level = (ServerLevel) level();
        level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(com.middlemanagement.registry.ModItems.ENRICHED_GOOP.get())),
                getX(), getY(0.5), getZ(), 12, 0.3, 0.3, 0.3, 0.1);
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.HOSTILE, 1.0F, 0.6F);
        if (left <= 0) {
            shatter(level);
        } else {
            entityData.set(HEALTH, left);
        }
        return true;
    }

    void shatter(ServerLevel level) {
        level.sendParticles(ParticleTypes.WHITE_ASH, getX(), getY(0.5), getZ(), 80, 0.5, 0.5, 0.5, 0.1);
        level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(com.middlemanagement.registry.ModItems.ENRICHED_GOOP.get())),
                getX(), getY(0.5), getZ(), 40, 0.4, 0.4, 0.4, 0.25);
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.HOSTILE, 2.0F, 0.5F);
        discard();
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        // A core outlives its Herobrine by half a minute at most (he cleans up after himself; this is for crashes).
        if (tickCount % 20 == 0) {
            boolean found = owner != null && level.getEntity(owner) instanceof BrianEntity b && b.isAlive();
            orphan = found ? 0 : orphan + 20;
            if (orphan >= 600) discard();
        }
        if (tickCount % 10 == 0) level.sendParticles(ParticleTypes.WHITE_ASH, getX(), getY(0.5), getZ(), 3, 0.4, 0.4, 0.4, 0.01);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.hasUUID("owner")) owner = tag.getUUID("owner");
        if (tag.contains("max")) maxHealth = tag.getFloat("max");
        if (tag.contains("health")) entityData.set(HEALTH, tag.getFloat("health"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        if (owner != null) tag.putUUID("owner", owner);
        tag.putFloat("max", maxHealth);
        tag.putFloat("health", health());
    }
}
