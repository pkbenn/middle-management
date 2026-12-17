package com.middlemanagement.security;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** A Company Door's lock (on its lower half): the code its Access Cards carry, and who installed it. */
public class CompanyDoorBlockEntity extends BlockEntity {
    int code;
    @Nullable
    UUID owner;

    public CompanyDoorBlockEntity(BlockPos pos, BlockState state) {
        super(Security.DOOR_BE.get(), pos, state);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("code", code);
        if (owner != null) tag.putUUID("owner", owner);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        code = tag.getInt("code");
        owner = tag.hasUUID("owner") ? tag.getUUID("owner") : null;
    }
}
