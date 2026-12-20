package com.middlemanagement.gear;

import com.middlemanagement.MiddleManagement;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;

import java.lang.reflect.Method;
import java.util.EnumSet;
import java.util.Optional;

/**
 * Which badges a player is wearing. With Curios installed (it is in the modpack), a badge counts only in a curio slot.
 * Without Curios (a bare test server), anywhere in the inventory counts. Curios is reached by reflection, so the mod
 * has no build-time dependency on it, and if its API ever changes we fall back to the inventory instead of crashing.
 */
public final class Wearables {
    private static boolean resolved;
    private static Method getInventory;   // CuriosApi.getCuriosInventory(LivingEntity) -> Optional<ICuriosItemHandler>
    private static Method findFirst;      // ICuriosItemHandler.findFirstCurio(Item) -> Optional<SlotResult>

    private Wearables() {}

    public static EnumSet<Badge> worn(Player player) {
        EnumSet<Badge> out = EnumSet.noneOf(Badge.class);
        for (Badge b : Badge.values()) {
            if (wearing(player, GearItems.badge(b))) out.add(b);
        }
        return out;
    }

    public static boolean wearing(Player player, Item item) {
        if (curios()) {
            try {
                Object inv = ((Optional<?>) getInventory.invoke(null, player)).orElse(null);
                return inv != null && ((Optional<?>) findFirst.invoke(inv, item)).isPresent();
            } catch (ReflectiveOperationException | RuntimeException e) {
                MiddleManagement.LOGGER.warn("Curios lookup failed; badges will count from the inventory instead", e);
                getInventory = null;
            }
        }
        for (ItemStack stack : player.getInventory().items) if (stack.is(item)) return true;
        return player.getOffhandItem().is(item);
    }

    /**
     * Level 11: company property stays with you when you die, and that includes badges worn in curio slots, which
     * Curios drops on its own. Hooked by reflection like the rest of this class; if Curios changes, badges just drop.
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void hookCurioDeathRules() {
        if (ModList.get() == null || !ModList.get().isLoaded("curios")) return;
        try {
            Class eventClass = Class.forName("top.theillusivec4.curios.api.event.DropRulesEvent");
            Class ruleClass = Class.forName("top.theillusivec4.curios.api.type.capability.ICurio$DropRule");
            Object keep = Enum.valueOf(ruleClass, "ALWAYS_KEEP");
            Method addOverride = eventClass.getMethod("addOverride", java.util.function.Predicate.class, ruleClass);
            java.util.function.Predicate<ItemStack> company = com.middlemanagement.career.PromotionPerks::companyProperty;
            java.util.function.Consumer listener = event -> {
                if (!(((net.neoforged.neoforge.event.entity.living.LivingEvent) event).getEntity()
                        instanceof net.minecraft.server.level.ServerPlayer player)) return;
                try {
                    // Your own keycard stays in its slot through every death, like it does in the inventory.
                    java.util.function.Predicate<ItemStack> ownCard = stack -> {
                        var info = com.middlemanagement.keycard.KeycardService.info(stack);
                        return info != null && !info.override() && info.owner().equals(player.getUUID());
                    };
                    addOverride.invoke(event, ownCard, keep);
                    if (!com.middlemanagement.career.PromotionPerks.keepsCompanyProperty(player)) return;
                    addOverride.invoke(event, company, keep);
                } catch (ReflectiveOperationException | RuntimeException e) {
                    MiddleManagement.LOGGER.warn("Couldn't tell Curios to keep company badges on death", e);
                }
            };
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.NORMAL, false, eventClass, listener);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            MiddleManagement.LOGGER.warn("Curios death rules not found; company badges in curio slots will drop on death", e);
        }
    }

    /** Everything worn in curio slots (charms, belts, rings...), or nothing without Curios. */
    public static java.util.List<ItemStack> curios(LivingEntity entity) {
        java.util.List<ItemStack> out = new java.util.ArrayList<>();
        if (!curios()) return out;
        try {
            Object inv = ((Optional<?>) getInventory.invoke(null, entity)).orElse(null);
            if (inv == null) return out;
            Object items = inv.getClass().getMethod("getEquippedCurios").invoke(inv);
            if (items instanceof net.neoforged.neoforge.items.IItemHandler h) {
                for (int i = 0; i < h.getSlots(); i++) out.add(h.getStackInSlot(i));
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            MiddleManagement.LOGGER.debug("Curios slots unreadable", e);
        }
        return out;
    }

    private static boolean curios() {
        if (!resolved) {
            resolved = true;
            if (ModList.get() != null && ModList.get().isLoaded("curios")) {
                try {
                    Class<?> api = Class.forName("top.theillusivec4.curios.api.CuriosApi");
                    Class<?> handler = Class.forName("top.theillusivec4.curios.api.type.capability.ICuriosItemHandler");
                    getInventory = api.getMethod("getCuriosInventory", LivingEntity.class);
                    findFirst = handler.getMethod("findFirstCurio", Item.class);
                } catch (ReflectiveOperationException | LinkageError e) {
                    MiddleManagement.LOGGER.warn("Curios is installed but its API wasn't found; badges will count from the inventory", e);
                    getInventory = null;
                }
            }
        }
        return getInventory != null && findFirst != null;
    }
}
