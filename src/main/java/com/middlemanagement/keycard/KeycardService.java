package com.middlemanagement.keycard;

import com.middlemanagement.compat.backpacks.BackpackCabinet;
import com.middlemanagement.research.BottomDrawer;
import com.middlemanagement.MiddleManagement;
import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.registry.ModAttachments;
import com.middlemanagement.registry.ModDataComponents;
import com.middlemanagement.registry.ModItems;
import com.middlemanagement.util.ItemMatch;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Keycards: one per employee, printed at the lobby terminal, raised to your level at the terminal after each
 * promotion, and never lost on death. A card opens Office Filing Cabinets, keycard readers up to its level, and
 * (from Level 3) your filing drawer from anywhere. Shop tiers follow the card's level too.
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class KeycardService {
    /** From this card level, using the card in the air opens your filing drawer. */
    public static final int WIRELESS_LEVEL = 2;

    /** Players whose card we pulled out of their death drops, to hand back on respawn. */
    private static final Set<UUID> KEPT = new HashSet<>();

    private KeycardService() {}

    @Nullable
    public static KeycardInfo info(ItemStack stack) {
        return stack.is(ModItems.KEYCARD.get()) ? stack.get(ModDataComponents.KEYCARD.get()) : null;
    }

    /** Whether this card works for this player: an override card, or their own card with the current serial. */
    public static boolean worksFor(ServerPlayer player, @Nullable KeycardInfo info) {
        if (info == null) return false;
        if (info.override()) return true;
        CareerData data = CareerService.get(player);
        return data.hired && info.owner().equals(player.getUUID()) && info.serial() == data.keycardSerial;
    }

    /** Best clearance among working cards anywhere in the player's inventory or keycard curio slot. 0 = no card. */
    public static int clearance(Player player) {
        if (!(player instanceof ServerPlayer sp)) return 0;
        int best = 0;
        for (ItemStack stack : carried(sp)) {
            KeycardInfo info = info(stack);
            if (worksFor(sp, info)) best = Math.max(best, info.level());
        }
        return best;
    }

    /** Every stack the player carries, curio slots included (the live stacks, so cards can be raised in place). */
    static java.util.List<ItemStack> carried(ServerPlayer player) {
        java.util.List<ItemStack> out = new java.util.ArrayList<>(com.middlemanagement.gear.Wearables.curios(player));
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) out.add(player.getInventory().getItem(i));
        return out;
    }

    public static ItemStack makeCard(ServerPlayer player, CareerData data) {
        ItemStack card = new ItemStack(ModItems.KEYCARD.get());
        card.set(ModDataComponents.KEYCARD.get(), new KeycardInfo(player.getUUID(), player.getGameProfile().getName(),
                data.keycardSerial, Math.max(1, data.keycardLevel), false));
        return card;
    }

    public static ItemStack overrideCard(int level) {
        ItemStack card = new ItemStack(ModItems.KEYCARD.get());
        card.set(ModDataComponents.KEYCARD.get(), KeycardInfo.override(level));
        return card;
    }

    /** Prints a new card (voiding any older one) at the player's current level. */
    public static void issue(ServerPlayer player, CareerData data) {
        data.keycardSerial++;
        data.keycardLevel = Math.max(1, data.level);
        ItemMatch.give(player, makeCard(player, data), 1);
    }

    /**
     * What the lobby terminal does for an employee: print a card if they have none on them, otherwise raise their
     * cards to their current level.
     */
    public static void serviceAtTerminal(ServerPlayer player) {
        CareerData data = CareerService.get(player);
        if (!data.hired) return;
        boolean found = false;
        boolean raised = false;
        for (ItemStack stack : carried(player)) {
            KeycardInfo info = info(stack);
            if (info == null || info.override() || !worksFor(player, info)) continue;
            found = true;
            if (info.level() < data.level) {
                stack.set(ModDataComponents.KEYCARD.get(), info.withLevel(data.level));
                raised = true;
            }
        }
        if (!found) {
            boolean reprint = data.keycardSerial > 0;
            issue(player, data);
            player.sendSystemMessage(Component.translatable(reprint ? "middlemanagement.keycard.reprinted" : "middlemanagement.keycard.issued",
                    data.keycardLevel).withStyle(ChatFormatting.GREEN));
        } else if (raised) {
            data.keycardLevel = data.level;
            player.sendSystemMessage(Component.translatable("middlemanagement.keycard.upgraded", data.level).withStyle(ChatFormatting.GREEN));
            player.level().playSound(null, player.blockPosition(), SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 0.8F, 1.6F);
        } else {
            player.displayClientMessage(Component.translatable("middlemanagement.keycard.current", data.keycardLevel), true);
        }
        CareerService.sync(player);
    }

    /** Admin and testing: print a card if needed and set every card the player carries to their exact level. */
    public static void matchCardsToLevel(ServerPlayer player, CareerData data) {
        if (data.keycardSerial == 0) {
            issue(player, data);
            return;
        }
        data.keycardLevel = Math.max(1, data.level);
        for (ItemStack stack : carried(player)) {
            KeycardInfo info = info(stack);
            if (info != null && !info.override() && worksFor(player, info)) {
                stack.set(ModDataComponents.KEYCARD.get(), info.withLevel(data.keycardLevel));
            }
        }
    }

    public static void openCabinet(ServerPlayer player) {
        FilingCabinetData drawer = player.getData(ModAttachments.FILING_CABINET.get());
        boolean upgraded = BottomDrawer.bays(player) > 0;
        if (upgraded && BottomDrawer.modular()) {
            BackpackCabinet.open(player);
        } else {
            player.openMenu(new SimpleMenuProvider((id, inventory, p) -> upgraded
                    ? ChestMenu.sixRows(id, inventory, new net.minecraft.world.CompoundContainer(drawer.items, drawer.lower))
                    : ChestMenu.threeRows(id, inventory, drawer.items),
                    Component.translatable("container.middlemanagement.filing_cabinet")));
        }
        if (upgraded) BottomDrawer.whisper(player);
        player.level().playSound(null, player.blockPosition(), SoundEvents.BARREL_OPEN, SoundSource.BLOCKS, 0.6F, 1.2F);
    }

    /** Puts {@code count} of {@code stack} in the player's drawer, whichever kind it is by now. Returns how many didn't fit. */
    public static int fileAway(ServerPlayer player, ItemStack stack, int count) {
        FilingCabinetData drawer = player.getData(ModAttachments.FILING_CABINET.get());
        boolean upgraded = BottomDrawer.bays(player) > 0;
        int left = count;
        while (left > 0) {
            int n = Math.min(left, stack.getMaxStackSize());
            ItemStack part = stack.copyWithCount(n);
            if (upgraded && BottomDrawer.modular()) {
                part = BackpackCabinet.insert(player, part);
            } else {
                part = drawer.items.addItem(part);
                if (upgraded) part = drawer.lower.addItem(part);
            }
            left -= n - part.getCount();
            if (!part.isEmpty()) break;
        }
        return left;
    }

    // ---------------------------------------------------------------- kept on death

    /**
     * Takes the owner's cards out of the inventory the moment they die, before grave mods collect the drops.
     * Life Insurance (HIGHEST) runs first and keeps them with everything else; this catches uninsured deaths.
     */
    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onDeath(net.neoforged.neoforge.event.entity.living.LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (player.serverLevel().getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_KEEPINVENTORY)) return;
        var inv = player.getInventory();
        boolean removed = false;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            KeycardInfo info = info(inv.getItem(i));
            if (info != null && !info.override() && info.owner().equals(player.getUUID())) {
                inv.setItem(i, ItemStack.EMPTY);
                removed = true;
            }
        }
        if (removed) KEPT.add(player.getUUID());
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onDeathDrops(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        boolean removed = event.getDrops().removeIf((ItemEntity drop) -> {
            KeycardInfo info = info(drop.getItem());
            return info != null && !info.override() && info.owner().equals(player.getUUID());
        });
        if (removed) KEPT.add(player.getUUID());
    }

    @SubscribeEvent
    static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.isEndConquered() || !(event.getEntity() instanceof ServerPlayer player)) return;
        if (KEPT.remove(player.getUUID())) {
            CareerData data = CareerService.get(player);
            ItemMatch.give(player, makeCard(player, data), 1);
        }
    }
}
