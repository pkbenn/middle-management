package com.middlemanagement.tracking;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/**
 * An invisible point a remote view can look out of: made in front of a Company Camera's lens when someone opens its
 * feed, removed when the feed ends. Never saved, can't be hit, doesn't move.
 */
public class CameraEyeEntity extends Entity {
    /** Safety net: an eye nobody is watching through goes away by itself. */
    private static final int MAX_LIFE = 20 * 60 * 60;
    private int life;
    /** The camera block this eye looks out of; null for eyes that aren't a camera's (server side only). */
    @org.jetbrains.annotations.Nullable
    public net.minecraft.core.BlockPos camera;

    public CameraEyeEntity(EntityType<? extends CameraEyeEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
        setInvisible(true);
        setSilent(true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && ++life > MAX_LIFE) {
            discard();
        }
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean isAttackable() {
        return false;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }
}
