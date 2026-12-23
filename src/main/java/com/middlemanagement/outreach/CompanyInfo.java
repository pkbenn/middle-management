package com.middlemanagement.outreach;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;

/** The "company" part of the desk sync: everything outside the job itself that the desk computer shows. */
public final class CompanyInfo {
    private CompanyInfo() {}

    public static CompoundTag build(ServerPlayer player) {
        CompoundTag tag = new CompoundTag();
        tag.put("cameras", CameraService.listFor(player));
        tag.put("territory", TerritoryService.listFor(player));
        tag.put("transit", com.middlemanagement.transit.PadService.view(player));
        tag.put("access", AccessService.view(player));
        if (com.middlemanagement.reassembler.TemporalReassemblerItem.isHolding(player)) {
            tag.put("reassembler", com.middlemanagement.reassembler.ReassemblerService.view(player));
        }
        tag.putLong("goop", com.middlemanagement.economy.GoopAccounts.get(player.server).balance(player.getUUID()));
        tag.put("eotm", com.middlemanagement.company.EmployeeOfMonth.info(player));
        com.middlemanagement.company.DroneEntity drone = com.middlemanagement.company.DroneEntity.find(player);
        if (drone != null) {
            CompoundTag d = new CompoundTag();
            d.putLong("pos", drone.blockPosition().asLong());
            d.putString("dim", drone.level().dimension().location().toString());
            d.putInt("fuel", drone.fuel());
            d.putBoolean("stay", drone.staying());
            tag.put("drone", d);
        }
        CompoundTag mayor = MayorService.view(player);
        if (mayor != null) tag.put("mayor", mayor);
        CompoundTag board = com.middlemanagement.town.RequestService.view(player);
        if (board != null) tag.put("board", board);
        return tag;
    }
}
