package com.middlemanagement.career;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.registry.ModItems;
import com.middlemanagement.util.ItemMatch;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * The Shareholder Program: what's left to earn at Level 12. Every assignment earns a company share (a daily directive
 * three, a team directive five). Milestones give a title shown in chat and the player list, a one-off grant, and
 * from 10 shares on a dividend on task pay (1% per 10 shares, up to 20%).
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class Shares {
    public static final String KEY = "shares";
    public static final int TASK = 1, DIRECTIVE = 3, TEAM = 5;
    public static final int[] MILESTONES = {10, 25, 50, 100, 200};
    public static final int MAX_DIVIDEND = 20;

    private Shares() {}

    public static int get(CareerData data) {
        return data.extras.getInt(KEY);
    }

    /** Index of the highest milestone reached, or -1. */
    public static int tier(CareerData data) {
        int shares = get(data);
        int tier = -1;
        for (int i = 0; i < MILESTONES.length; i++) if (shares >= MILESTONES[i]) tier = i;
        return tier;
    }

    /** Next milestone, or 0 past the last one. */
    public static int next(CareerData data) {
        int shares = get(data);
        for (int m : MILESTONES) if (shares < m) return m;
        return 0;
    }

    /** Extra task pay, in percent. */
    public static int dividendPercent(CareerData data) {
        if (data.level < CareerLevels.MAX_LEVEL) return 0;
        return Math.min(MAX_DIVIDEND, get(data) / 10);
    }

    /** Adds shares (Level 12 only) and hands out any milestone passed. */
    public static void add(ServerPlayer player, int n) {
        CareerData data = CareerService.get(player);
        if (data.level < CareerLevels.MAX_LEVEL || n <= 0) return;
        int before = get(data);
        int after = before + n;
        data.extras.putInt(KEY, after);
        player.sendSystemMessage(Component.translatable(n == 1 ? "middlemanagement.shares.earned_one" : "middlemanagement.shares.earned", n, after)
                .withStyle(ChatFormatting.DARK_AQUA));
        for (int i = 0; i < MILESTONES.length; i++) {
            if (before < MILESTONES[i] && after >= MILESTONES[i]) milestone(player, i);
        }
    }

    private static void milestone(ServerPlayer player, int tier) {
        player.sendSystemMessage(Component.translatable("middlemanagement.shares.milestone", MILESTONES[tier], title(tier))
                .withStyle(ChatFormatting.GOLD));
        switch (tier) {
            case 0 -> ItemMatch.give(player, new ItemStack(ModItems.ENRICHED_GOOP.get()), 16);
            case 1 -> ItemMatch.give(player, new ItemStack(ModItems.SYNERGY_BATTERY.get()), 1);
            case 2 -> ItemMatch.give(player, new ItemStack(ModItems.TENURE_GOOP.get()), 1);
            case 3 -> ItemMatch.give(player, new ItemStack(ModItems.TENURE_GOOP.get()), 2);
            default -> ItemMatch.give(player, new ItemStack(ModItems.TENURE_GOOP.get()), 4);
        }
        player.refreshDisplayName();
        player.refreshTabListName();
    }

    public static MutableComponent title(int tier) {
        return Component.translatable("middlemanagement.shares.title." + tier)
                .withStyle(tier >= MILESTONES.length - 1 ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.GOLD);
    }

    private static Component withTitle(Player player, Component name) {
        if (!(player instanceof ServerPlayer sp)) return name;
        int tier = tier(CareerService.get(sp));
        if (tier < 0) return name;
        return Component.empty().append(Component.literal("[").withStyle(ChatFormatting.DARK_GRAY)).append(title(tier))
                .append(Component.literal("] ").withStyle(ChatFormatting.DARK_GRAY)).append(name);
    }

    /** Chat name. Runs early so other mods (and the remote-view scramble) can still change it after. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onName(PlayerEvent.NameFormat event) {
        event.setDisplayname(withTitle(event.getEntity(), event.getDisplayname()));
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onTabName(PlayerEvent.TabListNameFormat event) {
        Component base = event.getDisplayName() != null ? event.getDisplayName() : event.getEntity().getName();
        Component titled = withTitle(event.getEntity(), base);
        if (titled != base) event.setDisplayName(titled);
    }
}
