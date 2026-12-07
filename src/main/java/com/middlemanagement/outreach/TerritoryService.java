package com.middlemanagement.outreach;

import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.transit.PadService;
import net.minecraft.core.BlockPos;
import com.middlemanagement.registry.ModBlocks;
import com.middlemanagement.worldgen.TowerData;
import com.middlemanagement.worldgen.TowerService;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;

/** What the lobby's Territory Terminal shows (towers, pads, company villages) and its GO buttons. */
public final class TerritoryService {
    private TerritoryService() {}

    public static CompoundTag listFor(ServerPlayer player) {
        CompoundTag tag = new CompoundTag();
        ListTag towers = new ListTag();
        for (ServerLevel level : player.server.getAllLevels()) {
            for (TowerData.Tower t : TowerService.towers(level)) {
                CompoundTag c = new CompoundTag();
                c.putString("dim", level.dimension().location().toString());
                c.putLong("pos", t.origin.asLong());
                c.putInt("floors", t.builtFloors);
                c.putBoolean("fortified", t.fortified);
                towers.add(c);
            }
        }
        tag.put("towers", towers);
        TerritoryData data = TerritoryData.get(player.server);
        // Free trips from the lobby: company pads, your branch pads, every public pad, plus any private network
        // whose code you typed. Built by PadService so the GO button and this list always agree.
        ListTag pads = PadService.save(PadService.terminalList(player));
        tag.put("pads", pads);
        ListTag villages = new ListTag();
        for (TerritoryData.Village v : data.villages) {
            CompoundTag c = new CompoundTag();
            c.putString("name", v.name);
            c.putString("dim", v.dim.location().toString());
            c.putLong("bell", v.bell.asLong());
            c.putString("by", v.byName);
            c.putString("mayor", v.mayorName);
            c.putLong("day", v.day);
            villages.add(c);
        }
        tag.put("villages", villages);
        return tag;
    }

    private static CareerData career(ServerPlayer player) {
        return CareerService.get(player);
    }

    /** GO from the terminal: arg is the destination id the screen showed. Free. */
    public static void go(ServerPlayer player, BlockPos terminal, String id) {
        if (!career(player).hired) return;
        PadService.go(player, terminal, id);
    }

    /** Remembers the terminal as the player's last source, so codes typed there apply. */
    public static void opened(ServerPlayer player, BlockPos terminal) {
        PadService.openTerminal(player, terminal);
    }
}
