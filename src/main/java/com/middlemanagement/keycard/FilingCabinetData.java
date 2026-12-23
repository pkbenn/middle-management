package com.middlemanagement.keycard;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.util.INBTSerializable;

/**
 * A player's personal filing drawer: 27 slots, the same in every Office Filing Cabinet (like an ender chest), and 27
 * more once Dr. Pike has opened it up. With a backpack mod installed the opened-up drawer is a hidden backpack instead,
 * so it takes that mod's upgrade modules. Attached to the player and kept through death.
 */
public final class FilingCabinetData implements INBTSerializable<CompoundTag> {
    public static final int SIZE = 27;
    public final SimpleContainer items = new SimpleContainer(SIZE);
    /** The second three rows, in use from the first upgrade. */
    public final SimpleContainer lower = new SimpleContainer(SIZE);
    /** The hidden backpack; its contents live in the backpack mod's own world data, under this stack's id. */
    public ItemStack backpack = ItemStack.EMPTY;
    /** The hidden backpack as saved, while its mod is missing: kept so putting the mod back finds the items again. */
    private CompoundTag unreadable;

    /** Not saved: whether the owner carries their keycard, and the backpack as their client last saw it. */
    public boolean linked;
    public ItemStack sent = ItemStack.EMPTY;
    /** On the client: the player's own hidden backpack. */
    public static ItemStack clientBackpack = ItemStack.EMPTY;

    @Override
    public CompoundTag serializeNBT(HolderLookup.Provider provider) {
        CompoundTag tag = new CompoundTag();
        tag.put("items", com.middlemanagement.util.SlotSaves.save(items, provider));
        tag.put("lower", com.middlemanagement.util.SlotSaves.save(lower, provider));
        if (!backpack.isEmpty()) tag.put("backpack", backpack.save(provider));
        else if (unreadable != null) tag.put("backpack", unreadable.copy());
        return tag;
    }

    @Override
    public void deserializeNBT(HolderLookup.Provider provider, CompoundTag tag) {
        com.middlemanagement.util.SlotSaves.load(items, tag.getList("items", Tag.TAG_COMPOUND), provider);
        com.middlemanagement.util.SlotSaves.load(lower, tag.getList("lower", Tag.TAG_COMPOUND), provider);
        CompoundTag saved = tag.getCompound("backpack");
        backpack = saved.isEmpty() ? ItemStack.EMPTY : ItemStack.parse(provider, saved).orElse(ItemStack.EMPTY);
        unreadable = saved.isEmpty() || !backpack.isEmpty() ? null : saved.copy();
    }
}
