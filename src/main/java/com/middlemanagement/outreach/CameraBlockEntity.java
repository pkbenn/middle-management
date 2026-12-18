package com.middlemanagement.outreach;

import com.middlemanagement.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Where a Company Camera's head points. While someone watches its feed the viewer's look is sent up a few times a
 * second and kept for {@link #HOLD} ticks; otherwise the renderer sweeps the head slowly from side to side.
 */
public class CameraBlockEntity extends BlockEntity {
    /** How far the head turns from where the camera was mounted, either way, in degrees. */
    public static final float MAX_TURN = 75F, MIN_PITCH = -40F, MAX_PITCH = 70F;
    /** A look stays this long after the last update before the head goes back to sweeping. */
    public static final int HOLD = 40;

    private float yaw, pitch;
    private long until;

    public CameraBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.COMPANY_CAMERA.get(), pos, state);
    }

    /** {@code yaw} is degrees clockwise from the mounting direction. */
    public void look(float yaw, float pitch) {
        if (level == null) return;
        this.yaw = Mth.clamp(yaw, -MAX_TURN, MAX_TURN);
        this.pitch = Mth.clamp(pitch, MIN_PITCH, MAX_PITCH);
        this.until = level.getGameTime() + HOLD;
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
    }

    public boolean watched(long gameTime) {
        return gameTime < until;
    }

    public float yaw() {
        return yaw;
    }

    public float pitch() {
        return pitch;
    }

    /** The idle sweep: 45 degrees either way over 20 seconds. */
    public static float sweep(float time) {
        return 45F * Mth.sin(time * Mth.TWO_PI / 400F);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putFloat("yaw", yaw);
        tag.putFloat("pitch", pitch);
        tag.putLong("until", until);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        yaw = tag.getFloat("yaw");
        pitch = tag.getFloat("pitch");
        until = tag.getLong("until");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
