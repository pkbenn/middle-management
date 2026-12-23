package com.middlemanagement.upkeep;

import com.middlemanagement.economy.EconomyService;
import com.middlemanagement.economy.SampleEntry;
import com.middlemanagement.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Biodiversity Drop Box: hoppers and pipes feed it mob drops the company buys, and it sells them to its owner's account
 * a lot at a time (the weekly per-type and budget limits still apply). While the owner is offline, or once the week's
 * allowance is used up, it simply holds what it's given, up to {@link #CAPACITY} items.
 */
public class DropBoxBlockEntity extends BlockEntity {
    public static final int CAPACITY = 27 * 64;
    private static final int SELL_EVERY = 100;

    @Nullable
    private UUID owner;
    private String ownerName = "";
    /** Held drops by item id. */
    private final Map<String, Integer> held = new LinkedHashMap<>();

    public final IItemHandler input = new IItemHandler() {
        @Override
        public int getSlots() {
            return 1;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return ItemStack.EMPTY;
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return insert(stack, simulate);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return 64;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return accepts(stack);
        }
    };

    public DropBoxBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.DROP_BOX.get(), pos, state);
    }

    public void setOwner(ServerPlayer player) {
        owner = player.getUUID();
        ownerName = player.getGameProfile().getName();
        setChanged();
    }

    @Nullable
    public UUID owner() {
        return owner;
    }

    public String ownerName() {
        return ownerName;
    }

    public int total() {
        int n = 0;
        for (int c : held.values()) n += c;
        return n;
    }

    public static boolean accepts(ItemStack stack) {
        return !stack.isEmpty() && stack.getComponentsPatch().isEmpty() && EconomyService.takesLoose(stack.getItem())
                && EconomyService.sampleMap().containsKey(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
    }

    public ItemStack insert(ItemStack stack, boolean simulate) {
        if (!accepts(stack)) return stack;
        int fits = Math.min(stack.getCount(), CAPACITY - total());
        if (fits <= 0) return stack;
        if (!simulate) {
            held.merge(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(), fits, Integer::sum);
            setChanged();
        }
        return stack.copyWithCount(stack.getCount() - fits);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, DropBoxBlockEntity box) {
        if (level.getGameTime() % SELL_EVERY != 0 || box.owner == null || box.held.isEmpty()) return;
        ServerPlayer player = ((ServerLevel) level).getServer().getPlayerList().getPlayer(box.owner);
        if (player != null) box.sellTo(player);
    }

    /** Hands everything to {@code player}'s Direct Deposit (which keeps any part of a lot until the rest arrives). */
    public void sellTo(ServerPlayer player) {
        DropBoxBlockEntity box = this;
        Map<String, SampleEntry> samples = EconomyService.sampleMap();
        boolean changed = false;
        var it = box.held.entrySet().iterator();
        while (it.hasNext()) {
            var e = it.next();
            SampleEntry entry = samples.get(e.getKey());
            if (entry == null) continue;
            if (EconomyService.deposit(player, entry, e.getValue())) {
                it.remove();
                changed = true;
            }
        }
        if (changed) box.setChanged();
    }

    /** Everything it holds, as stacks (for when it's broken). */
    public java.util.List<ItemStack> contents() {
        java.util.List<ItemStack> out = new java.util.ArrayList<>();
        held.forEach((id, count) -> {
            Item item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
            for (int left = count; left > 0; left -= 64) out.add(new ItemStack(item, Math.min(64, left)));
        });
        return out;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (owner != null) tag.putUUID("owner", owner);
        tag.putString("ownerName", ownerName);
        CompoundTag h = new CompoundTag();
        held.forEach(h::putInt);
        tag.put("held", h);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        owner = tag.hasUUID("owner") ? tag.getUUID("owner") : null;
        ownerName = tag.getString("ownerName");
        held.clear();
        CompoundTag h = tag.getCompound("held");
        for (String k : h.getAllKeys()) held.put(k, h.getInt(k));
    }
}
