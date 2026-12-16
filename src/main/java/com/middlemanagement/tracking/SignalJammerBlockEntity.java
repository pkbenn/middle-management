package com.middlemanagement.tracking;

import com.middlemanagement.OfficeConfig;
import com.middlemanagement.goop.GoopFuel;
import com.middlemanagement.registry.ModBlockEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * A Signal Jammer's fuel tank (Goop, or FE from any cable) and its optional Detector Module.
 * One Goop runs it for jammer.ticksPerGoop (10 minutes by default); the tank holds 64 Goop's worth.
 * FE fills the same tank at {@link #FE_PER_TICK} per tick of running time, so 20 FE/t keeps it on forever.
 */
public class SignalJammerBlockEntity extends BlockEntity {
    public static final int TANK_GOOP = 64;

    private int fuel;
    private boolean detector;
    @Nullable
    private UUID owner;
    private String ownerName = "";
    /** Who the detector saw last scan (names), to announce new arrivals once. */
    private final Set<String> seen = new LinkedHashSet<>();
    private int signal;
    private boolean registered;

    public final GoopFuel.Input input = new GoopFuel.Input(new GoopFuel.Tank() {
        @Override
        public int room() {
            return (capacity() - fuel) / OfficeConfig.jammerTicksPerGoop();
        }

        @Override
        public void add(int goop) {
            fuel = Math.min(capacity(), fuel + goop * OfficeConfig.jammerTicksPerGoop());
            setChanged();
        }
    });

    public static final int FE_PER_TICK = 20;

    /** Power from cables, turned straight into running time; it never gives power back. */
    public final net.neoforged.neoforge.energy.IEnergyStorage energy = new net.neoforged.neoforge.energy.IEnergyStorage() {
        @Override
        public int receiveEnergy(int amount, boolean simulate) {
            int ticks = Math.min(Math.min(amount, 2_000) / FE_PER_TICK, capacity() - fuel);
            if (ticks <= 0) return 0;
            if (!simulate) {
                fuel += ticks;
                setChanged();
            }
            return ticks * FE_PER_TICK;
        }

        @Override
        public int extractEnergy(int amount, boolean simulate) {
            return 0;
        }

        @Override
        public int getEnergyStored() {
            return (int) Math.min(Integer.MAX_VALUE, (long) fuel * FE_PER_TICK);
        }

        @Override
        public int getMaxEnergyStored() {
            return (int) Math.min(Integer.MAX_VALUE, (long) capacity() * FE_PER_TICK);
        }

        @Override
        public boolean canExtract() {
            return false;
        }

        @Override
        public boolean canReceive() {
            return true;
        }
    };

    public SignalJammerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SIGNAL_JAMMER.get(), pos, state);
    }

    public static int capacity() {
        return TANK_GOOP * OfficeConfig.jammerTicksPerGoop();
    }

    public int fuel() {
        return fuel;
    }

    /** Test and setup helper: fills the tank by this many Goop. */
    public void addGoop(int goop) {
        input.insertItem(0, new net.minecraft.world.item.ItemStack(com.middlemanagement.registry.ModItems.COMPANY_GOOP.get(), goop), false);
    }

    public boolean hasDetector() {
        return detector;
    }

    public void installDetector() {
        detector = true;
        setChanged();
    }

    public void setOwner(Player player) {
        owner = player.getUUID();
        ownerName = player.getGameProfile().getName();
        setChanged();
    }

    public boolean running() {
        return getBlockState().getValue(SignalJammerBlock.LIT);
    }

    /** Redstone strength from the Detector Module: how many people (not the owner) are in range, up to 15. */
    public int signal() {
        return signal;
    }

    public List<String> seenNow() {
        return new ArrayList<>(seen);
    }

    public void serverTick() {
        if (!(level instanceof ServerLevel server)) return;
        if (!registered) {
            JammerService.add(level, worldPosition);
            registered = true;
        }
        boolean on = fuel > 0;
        if (on) {
            fuel--;
            if (level.getGameTime() % 100 == 0) setChanged();
        }
        if (getBlockState().getValue(SignalJammerBlock.LIT) != on) {
            level.setBlock(worldPosition, getBlockState().setValue(SignalJammerBlock.LIT, on), Block.UPDATE_ALL);
        }
        if (detector && level.getGameTime() % 20 == 0) scan(server, on);
    }

    /** Detector Module: sees everyone in the jammer's area (jammed or not), tells the owner about new arrivals. */
    private void scan(ServerLevel server, boolean on) {
        Set<String> now = new LinkedHashSet<>();
        if (on) {
            int r = OfficeConfig.jammerRadius();
            for (ServerPlayer p : server.players()) {
                if (p.getUUID().equals(owner) || p.isSpectator()) continue;
                if (Math.abs(p.getBlockX() - worldPosition.getX()) <= r && Math.abs(p.getBlockZ() - worldPosition.getZ()) <= r) {
                    now.add(p.getGameProfile().getName());
                }
            }
        }
        ServerPlayer ownerPlayer = owner == null ? null : server.getServer().getPlayerList().getPlayer(owner);
        for (String name : now) {
            if (!seen.contains(name) && ownerPlayer != null) {
                ServerPlayer arrival = server.getServer().getPlayerList().getPlayerByName(name);
                BlockPos at = arrival != null ? arrival.blockPosition() : worldPosition;
                ownerPlayer.sendSystemMessage(Component.translatable("middlemanagement.detector.arrived", name,
                        at.getX(), at.getY(), at.getZ()).withStyle(ChatFormatting.GOLD));
                ownerPlayer.playNotifySound(SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 0.8F, 1.6F);
            }
        }
        for (String name : seen) {
            if (!now.contains(name) && ownerPlayer != null) {
                ownerPlayer.displayClientMessage(Component.translatable("middlemanagement.detector.left", name)
                        .withStyle(ChatFormatting.GRAY), true);
            }
        }
        seen.clear();
        seen.addAll(now);
        int newSignal = Math.min(15, now.size());
        if (newSignal != signal) {
            signal = newSignal;
            level.updateNeighborsAt(worldPosition, getBlockState().getBlock());
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide()) {
            JammerService.add(level, worldPosition);
            registered = true;
        }
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (level != null && !level.isClientSide()) JammerService.remove(level, worldPosition);
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        if (level != null && !level.isClientSide()) JammerService.remove(level, worldPosition);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("fuel", fuel);
        tag.putBoolean("detector", detector);
        if (owner != null) {
            tag.putUUID("owner", owner);
            tag.putString("ownerName", ownerName);
        }
        ListTag list = new ListTag();
        for (String name : seen) list.add(StringTag.valueOf(name));
        tag.put("seen", list);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        fuel = tag.getInt("fuel");
        detector = tag.getBoolean("detector");
        owner = tag.hasUUID("owner") ? tag.getUUID("owner") : null;
        ownerName = tag.getString("ownerName");
        seen.clear();
        for (var t : tag.getList("seen", 8)) seen.add(t.getAsString());
    }
}
