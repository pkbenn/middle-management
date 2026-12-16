package com.middlemanagement.gear;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;

import java.util.ArrayList;
import java.util.List;

/**
 * Pulls power out of things: anything a creature carries or wears (any mod's batteries, suits and tools that hold FE,
 * plus Synergy Suit charge) and any block that stores FE. Shared by the Energy Siphon and the Severance Pulse.
 * A block only gives up what it lets out through some side; one that never lets power out keeps it.
 */
public final class EnergyDrain {
    /** FE the siphon gets for one unit of Synergy Suit charge (a charge is 60 units). */
    public static final int FE_PER_SUIT_UNIT = 100;

    private EnergyDrain() {}

    public static List<ItemStack> carried(LivingEntity e) {
        List<ItemStack> out = new ArrayList<>();
        if (e instanceof Player p) {
            out.addAll(p.getInventory().items);
            out.addAll(p.getInventory().armor);
            out.addAll(p.getInventory().offhand);
        } else {
            for (EquipmentSlot slot : EquipmentSlot.values()) out.add(e.getItemBySlot(slot));
        }
        out.addAll(Wearables.curios(e));
        return out;
    }

    /** Takes up to {@code max} FE from what {@code e} carries; returns what it got. */
    public static int drainEntity(LivingEntity e, int max) {
        int got = 0;
        for (ItemStack s : carried(e)) {
            if (got >= max) break;
            if (s.isEmpty()) continue;
            if (s.getItem() instanceof SynergyArmorItem) {
                int charge = SuitPower.charge(s);
                int take = Math.min(charge, (max - got) / FE_PER_SUIT_UNIT);
                if (take > 0) {
                    SuitPower.setCharge(s, charge - take);
                    got += take * FE_PER_SUIT_UNIT;
                }
                continue;
            }
            IEnergyStorage es = s.getCapability(Capabilities.EnergyStorage.ITEM);
            if (es != null) got += Math.max(0, es.extractEnergy(max - got, false));
        }
        return got;
    }

    /** Takes up to {@code max} FE out of the block at {@code pos}, trying every side. */
    public static int drainBlock(Level level, BlockPos pos, int max) {
        int got = 0;
        IEnergyStorage es = level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, null);
        if (es != null) got += Math.max(0, es.extractEnergy(max, false));
        for (Direction d : Direction.values()) {
            if (got >= max) break;
            es = level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, d);
            if (es != null) got += Math.max(0, es.extractEnergy(max - got, false));
        }
        return got;
    }

    /** Puts up to {@code max} FE into the block at {@code pos}; returns what it took. */
    public static int fillBlock(Level level, BlockPos pos, Direction side, int max) {
        IEnergyStorage es = level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, side);
        if (es == null) es = level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, null);
        return es == null ? 0 : Math.max(0, es.receiveEnergy(max, false));
    }
}
