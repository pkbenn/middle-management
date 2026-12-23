package com.middlemanagement.machine;

import com.middlemanagement.career.CareerService;
import com.middlemanagement.economy.GoopAccounts;
import com.middlemanagement.economy.GoopWallet;
import com.middlemanagement.goop.GoopFluids;
import com.middlemanagement.registry.ModBlockEntities;
import com.middlemanagement.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Holds the Synthesizer's power (FE, from any mod's cables or generators) and the goop waiting to be processed. Goop put
 * in by hand is saved to that player's {@link GoopAccounts} account, goop from hoppers and pipes to the owner's.
 */
public class SynthesizerBlockEntity extends BlockEntity {
    public static final int CAPACITY = 4_000_000;
    public static final int MAX_INPUT = 40_000;

    /** Pipes and hoppers wait once this many blobs are queued (a stack of Enriched Goop Blocks). Hands never do. */
    public static final int INTAKE = 64 * 324;
    /** A Goop Block a tick. */
    public static final int BLOBS_PER_TICK = 81;
    public static final int FE_PER_TICK = 50;

    /** Keeps spinning this long after the last goop, so a handful still shows and a slow pipe doesn't flicker. */
    private static final int SPIN_DOWN = 40;

    private int lastSynced = -1;
    private long spinUntil;

    @Nullable
    private UUID owner;
    /** Blobs waiting, by whose account they go to. */
    private final Map<UUID, Long> queue = new LinkedHashMap<>();
    /** Accounts paid into since the last screen update. */
    private final Set<UUID> paid = new HashSet<>();

    /** Accepts power from cables; never gives any back. */
    public final class Battery extends EnergyStorage {
        Battery() {
            super(CAPACITY, MAX_INPUT, 0);
        }

        @Override
        public int receiveEnergy(int amount, boolean simulate) {
            int got = super.receiveEnergy(amount, simulate);
            if (got > 0 && !simulate) setChanged();
            return got;
        }

        boolean spend(int amount) {
            if (energy < amount) return false;
            energy -= amount;
            return true;
        }

        /** Client side: the stored amount from the last block update. */
        void set(int amount) {
            energy = Math.max(0, Math.min(capacity, amount));
        }
    }

    public final Battery energy = new Battery();

    public SynthesizerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SYNTHESIZER.get(), pos, state);
    }

    /** Insert-only: every kind of goop, for hoppers and pipes. */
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
            return stack.copyWithCount(stack.getCount() - pipe(GoopWallet.blobsIn(stack.getItem()), stack.getCount(), simulate));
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
            return GoopWallet.blobsIn(stack.getItem()) > 0;
        }
    };

    /** Liquid Goop and Liquid Enriched Goop in, whole items' worth only, like the Goop Canister. */
    public final IFluidHandler liquid = new IFluidHandler() {
        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return FluidStack.EMPTY;
        }

        @Override
        public int getTankCapacity(int tank) {
            return INTAKE / GoopWallet.BLOBS_PER_GOOP * GoopFluids.MB_PER_ITEM;
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return !GoopFluids.itemFor(stack).isEmpty();
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            return GoopFluids.MB_PER_ITEM * pipe(GoopWallet.blobsIn(GoopFluids.itemFor(resource).getItem()),
                    resource.getAmount() / GoopFluids.MB_PER_ITEM, action.simulate());
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            return FluidStack.EMPTY;
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            return FluidStack.EMPTY;
        }
    };

    /** Queues up to {@code count} goop items worth {@code each} blobs for the owner; returns how many it took. */
    private int pipe(int each, int count, boolean simulate) {
        if (each <= 0 || owner == null) return 0;
        int n = (int) Math.min(count, Math.max(0, INTAKE - queued()) / each);
        if (n > 0 && !simulate) enqueue(owner, (long) n * each);
        return n;
    }

    private void enqueue(UUID account, long blobs) {
        queue.merge(account, blobs, Long::sum);
        setChanged();
    }

    /** The first player to place or use the machine owns it: goop from pipes goes to them. */
    public void claim(ServerPlayer player) {
        if (owner != null) return;
        owner = player.getUUID();
        setChanged();
    }

    public long queued() {
        long n = 0;
        for (long q : queue.values()) n += q;
        return n;
    }

    /** Goop from {@code player}'s hands, for their own account. */
    public void deposit(ServerPlayer player, long blobs) {
        enqueue(player.getUUID(), blobs);
        if (level != null) level.playSound(null, worldPosition, SoundEvents.HONEY_BLOCK_PLACE, SoundSource.BLOCKS, 0.7F, 1.0F);
        boolean power = stored() >= FE_PER_TICK;
        player.displayClientMessage(Component.translatable(power ? "middlemanagement.synth.deposited" : "middlemanagement.synth.deposited_no_power",
                String.format("%,d", blobs)).withStyle(power ? ChatFormatting.GREEN : ChatFormatting.YELLOW), true);
    }

    /** The screen's button: all the goop {@code player} carries. */
    public void depositAll(ServerPlayer player) {
        if (CareerService.get(player).level < SynthesisService.FIRST_TIER && !player.isCreative()) return;
        long blobs = GoopWallet.takeAll(player);
        if (blobs > 0) deposit(player, blobs);
    }

    /** A bucket or tank of Liquid Goop from {@code player}'s hand. */
    void pour(ServerPlayer player, InteractionHand hand) {
        // Pouring fills through a tank that counts for the player, not the owner.
        UUID keep = owner;
        owner = player.getUUID();
        FluidUtil.interactWithFluidHandler(player, hand, liquid);
        owner = keep;
    }

    /** Processes up to {@code blobs} of the queue into accounts. */
    private void upload(long blobs) {
        if (!(level instanceof ServerLevel server)) return;
        GoopAccounts accounts = GoopAccounts.get(server.getServer());
        var it = queue.entrySet().iterator();
        while (it.hasNext() && blobs > 0) {
            var e = it.next();
            long n = Math.min(blobs, e.getValue());
            accounts.add(e.getKey(), n);
            paid.add(e.getKey());
            blobs -= n;
            if (n == e.getValue()) it.remove();
            else e.setValue(e.getValue() - n);
        }
        setChanged();
    }

    /** Broken mid-job: what's still waiting goes to the accounts at once, so none is lost. */
    void uploadAll() {
        upload(Long.MAX_VALUE);
    }

    public int stored() {
        return energy.getEnergyStored();
    }

    /** Spends power; returns false (and spends nothing) if there isn't enough. */
    public boolean spend(int amount) {
        if (!energy.spend(amount)) return false;
        setChanged();
        sync();
        return true;
    }

    public void serverTick() {
        if (level == null) return;
        long now = level.getGameTime();
        if (!queue.isEmpty() && energy.spend(FE_PER_TICK)) {
            upload(BLOBS_PER_TICK);
            spinUntil = now + SPIN_DOWN;
        }
        boolean spinning = now < spinUntil;
        BlockState state = getBlockState();
        if (state.getValue(SynthesizerBlock.LIT) != spinning) {
            level.setBlock(worldPosition, state.setValue(SynthesizerBlock.LIT, spinning), Block.UPDATE_ALL);
        }
        if (spinning && now % SPIN_DOWN == 0) {
            level.playSound(null, worldPosition, ModSounds.SYNTHESIZER_RUN.get(), SoundSource.BLOCKS, 0.4F, 0.9F);
        }
        if (now % 100 == 0) {
            // The whole career record goes out, so not every second. Only people standing at the machine need the new balance now; any desk they open later sends it anyway.
            for (UUID id : paid) {
                if (level.getPlayerByUUID(id) instanceof ServerPlayer p && p.blockPosition().closerThan(worldPosition, 16)) CareerService.sync(p);
            }
            paid.clear();
        }
        // Keep open screens roughly up to date without spamming packets.
        if (now % 20 == 0 && lastSynced != stored()) sync();
    }

    private void sync() {
        if (level == null || level.isClientSide()) return;
        lastSynced = stored();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("energy", energy.serializeNBT(registries));
        if (owner != null) tag.putUUID("owner", owner);
        CompoundTag q = new CompoundTag();
        queue.forEach((id, n) -> q.putLong(id.toString(), n));
        tag.put("queue", q);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("energy")) energy.set(tag.getInt("energy"));
        owner = tag.hasUUID("owner") ? tag.getUUID("owner") : null;
        queue.clear();
        CompoundTag q = tag.getCompound("queue");
        for (String id : q.getAllKeys()) queue.put(UUID.fromString(id), q.getLong(id));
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
