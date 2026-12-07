package com.middlemanagement.keycard;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.SimpleContainer;
import net.neoforged.neoforge.common.util.INBTSerializable;

/**
 * A player's personal filing drawer: 27 slots, the same in every Office Filing Cabinet (like an ender chest).
 * Attached to the player and kept through death.
 */
public final class FilingCabinetData implements INBTSerializable<CompoundTag> {
    public static final int SIZE = 27;
    public final SimpleContainer items = new SimpleContainer(SIZE);

    @Override
    public CompoundTag serializeNBT(HolderLookup.Provider provider) {
        CompoundTag tag = new CompoundTag();
        tag.put("items", com.middlemanagement.util.SlotSaves.save(items, provider));
        return tag;
    }

    @Override
    public void deserializeNBT(HolderLookup.Provider provider, CompoundTag tag) {
        com.middlemanagement.util.SlotSaves.load(items, tag.getList("items", Tag.TAG_COMPOUND), provider);
    }
}
