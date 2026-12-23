package com.middlemanagement.career;

import com.middlemanagement.MiddleManagement;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Keeps each player's career fresh: syncs on login and respawn, and tops up daily things. */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class CareerEvents {
    private CareerEvents() {}

    /** Raise by one to clear every player's scans again the next time they log in. */
    private static final int STORE_RESET = 1;

    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            CareerData data = CareerService.get(player);
            // 0.9.5 rebuilt the store, so everyone's scans start over once.
            if (data.extras.getInt("storeReset") < STORE_RESET) {
                if (!data.scanned.isEmpty()) {
                    player.sendSystemMessage(net.minecraft.network.chat.Component.translatable("middlemanagement.shop.reset")
                            .withStyle(net.minecraft.ChatFormatting.YELLOW));
                }
                data.scanned.clear();
                data.extras.putInt("storeReset", STORE_RESET);
            }
            CareerService.tick(player, data);
            CareerService.sync(player);
            if (data.hired) com.middlemanagement.ending.TakeoverService.notePeak(player, data.level);
        }
    }

    @SubscribeEvent
    static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            CareerService.sync(player);
        }
    }

    @SubscribeEvent
    static void onChangeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            CareerService.sync(player);
        }
    }

    @SubscribeEvent
    static void onTick(PlayerTickEvent.Post event) {
        // Once every 5 seconds is plenty for daily resets.
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % 100 == 0) {
            CareerData data = CareerService.get(player);
            if (!data.hired) return;
            long boardDay = data.boardDay;
            boolean hadOffer = data.directiveOffer != null;
            int charges = data.directiveCharges;
            CareerService.tick(player, data);
            if (boardDay != data.boardDay || hadOffer != (data.directiveOffer != null) || charges != data.directiveCharges) {
                CareerService.sync(player);
            }
        }
    }
}
