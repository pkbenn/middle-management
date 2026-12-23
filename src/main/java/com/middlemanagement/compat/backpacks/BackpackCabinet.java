package com.middlemanagement.compat.backpacks;

import com.middlemanagement.keycard.FilingCabinetData;
import com.middlemanagement.keycard.KeycardService;
import com.middlemanagement.network.CabinetStackPayload;
import com.middlemanagement.network.Net;
import com.middlemanagement.registry.ModAttachments;
import com.middlemanagement.research.BottomDrawer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.BackpackItem;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.wrapper.BackpackWrapper;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.wrapper.IBackpackWrapper;
import net.p3pp3rf1y.sophisticatedbackpacks.common.gui.BackpackContainer;
import net.p3pp3rf1y.sophisticatedbackpacks.common.gui.BackpackContext;
import net.p3pp3rf1y.sophisticatedbackpacks.init.ModItems;
import net.p3pp3rf1y.sophisticatedbackpacks.util.PlayerInventoryProvider;
import net.p3pp3rf1y.sophisticatedcore.init.ModCoreDataComponents;
import net.p3pp3rf1y.sophisticatedcore.util.InventoryHelper;

import java.util.Set;
import java.util.UUID;

/**
 * The upgraded Filing Cabinet when Sophisticated Backpacks is installed: a hidden backpack that never leaves the
 * player's drawer, so every one of that mod's upgrade modules works in it. Only touched when the mod is loaded.
 */
public final class BackpackCabinet {
    private static final String HANDLER = "middlemanagement_cabinet";

    private BackpackCabinet() {}

    public static void register() {
        // No identifiers: the mod's own "open backpack" key and worn-backpack searches must not find the cabinet.
        PlayerInventoryProvider.get().addPlayerInventoryHandler(HANDLER, player -> Set.of(), (player, id) -> 1,
                (player, id, slot) -> player instanceof ServerPlayer sp ? drawer(sp).backpack : FilingCabinetData.clientBackpack,
                false, false, false, false);
        NeoForge.EVENT_BUS.addListener(BackpackCabinet::tick);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, BackpackCabinet::pickUp);
    }

    private static FilingCabinetData drawer(Player player) {
        return player.getData(ModAttachments.FILING_CABINET.get());
    }

    /** The hidden backpack, made on first use and grown to the bays Dr. Pike has fitted, holding everything the drawer held. */
    private static IBackpackWrapper wrapper(ServerPlayer player) {
        FilingCabinetData drawer = drawer(player);
        if (drawer.backpack.isEmpty()) {
            drawer.backpack = new ItemStack(ModItems.BACKPACK.get());
            drawer.backpack.set(ModCoreDataComponents.STORAGE_UUID.get(), UUID.randomUUID());
        }
        drawer.backpack.set(DataComponents.CUSTOM_NAME, title(player));
        IBackpackWrapper wrapper = BackpackWrapper.fromStack(drawer.backpack);
        int bays = BottomDrawer.bays(player);
        if (drawer.backpack.getOrDefault(ModCoreDataComponents.NUMBER_OF_UPGRADE_SLOTS.get(), 0) < bays
                || drawer.backpack.getOrDefault(ModCoreDataComponents.NUMBER_OF_INVENTORY_SLOTS.get(), 0) < 2 * FilingCabinetData.SIZE) {
            wrapper.setSlotNumbers(2 * FilingCabinetData.SIZE, bays);
        }
        moveIn(wrapper, drawer.items, 0);
        moveIn(wrapper, drawer.lower, FilingCabinetData.SIZE);
        return wrapper;
    }

    /** Each stack goes to the slot it was in, or anywhere it fits. */
    private static void moveIn(IBackpackWrapper wrapper, SimpleContainer from, int offset) {
        if (from.isEmpty()) return;
        var to = wrapper.getInventoryHandler();
        for (int i = 0; i < from.getContainerSize(); i++) {
            if (from.getItem(i).isEmpty()) continue;
            ItemStack left = i + offset < to.getSlots() ? to.insertItemOnlyToSlot(i + offset, from.getItem(i), false) : from.getItem(i);
            from.setItem(i, ItemHandlerHelper.insertItem(to, left, false));
        }
    }

    private static Component title(ServerPlayer player) {
        return Component.translatable("container.middlemanagement.filing_cabinet" + (BottomDrawer.finished(player) ? ".bottom" : ""));
    }

    public static void open(ServerPlayer player) {
        wrapper(player);
        FilingCabinetData drawer = drawer(player);
        // What a backpack won't hold (another backpack, say) goes to the owner rather than out of reach.
        boolean refused = false;
        for (SimpleContainer c : new SimpleContainer[]{drawer.items, drawer.lower}) {
            for (int i = 0; i < c.getContainerSize(); i++) {
                if (c.getItem(i).isEmpty()) continue;
                refused = true;
                player.getInventory().add(c.getItem(i));
            }
        }
        if (refused) player.sendSystemMessage(Component.translatable("middlemanagement.drawer.refused"));
        sync(player, drawer);
        BackpackContext context = new BackpackContext.Item(HANDLER, 0);
        player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new BackpackContainer(id, p, context), title(player)),
                buffer -> context.toBuffer(buffer, player));
    }

    /** Files {@code stack}; returns what didn't fit. */
    public static ItemStack insert(ServerPlayer player, ItemStack stack) {
        return ItemHandlerHelper.insertItemStacked(wrapper(player).getInventoryHandler(), stack, false);
    }

    /** The client builds the screen from its own copy of the backpack. */
    private static void sync(ServerPlayer player, FilingCabinetData drawer) {
        drawer.sent = drawer.backpack.copy();
        Net.send(player, new CabinetStackPayload(drawer.backpack.copy()));
    }

    /** The modules run while the owner has their keycard on them, as if the backpack were worn. */
    private static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        FilingCabinetData drawer = drawer(player);
        if (!(drawer.backpack.getItem() instanceof BackpackItem item)) return;
        if (player.tickCount % 20 == 0) drawer.linked = KeycardService.clearance(player) > 0;
        if (drawer.linked) item.inventoryTick(drawer.backpack, player.level(), player, -1, false);
        if (player.containerMenu instanceof BackpackContainer && !ItemStack.matches(drawer.sent, drawer.backpack)) sync(player, drawer);
    }

    /** Pickup modules, the way the mod runs them for a worn backpack (which gets first refusal). */
    private static void pickUp(ItemEntityPickupEvent.Pre event) {
        if (!(event.getPlayer() instanceof ServerPlayer player) || event.canPickup() != TriState.DEFAULT) return;
        FilingCabinetData drawer = drawer(player);
        ItemStack found = event.getItemEntity().getItem();
        if (!drawer.linked || drawer.backpack.isEmpty() || found.isEmpty() || event.getItemEntity().hasPickUpDelay()) return;
        var upgrades = BackpackWrapper.fromStack(drawer.backpack).getUpgradeHandler();
        if (InventoryHelper.runPickupOnPickupResponseUpgrades(player.level(), upgrades, found.copy(), true).getCount() == found.getCount()) return;
        event.getItemEntity().setItem(InventoryHelper.runPickupOnPickupResponseUpgrades(player.level(), player, upgrades, found.copy(), false));
        event.setCanPickup(TriState.FALSE);
    }
}
