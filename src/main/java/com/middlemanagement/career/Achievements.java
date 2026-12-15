package com.middlemanagement.career;

import com.middlemanagement.MiddleManagement;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Round 24: the mod's advancements (data/middlemanagement/advancement). Most fire on their own (items, kills, blocks
 * placed); the career ones have no vanilla trigger, so this grants them when you're hired or promoted, and on login
 * for anyone who got there before the advancements existed.
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class Achievements {
    private Achievements() {}

    public static void award(ServerPlayer player, String path) {
        var holder = player.server.getAdvancements().get(ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, path));
        if (holder != null) player.getAdvancements().award(holder, "done");
    }

    /** Grants every career advancement up to {@code level}. */
    public static void career(ServerPlayer player, int level) {
        if (level >= 1) award(player, "hired");
        if (level >= 4) award(player, "level_4");
        if (level >= 8) award(player, "level_8");
        if (level >= 12) award(player, "level_12");
    }

    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            CareerData data = CareerService.get(player);
            if (data.hired) career(player, data.level);
        }
    }
}
