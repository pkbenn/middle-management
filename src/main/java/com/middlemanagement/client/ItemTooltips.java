package com.middlemanagement.client;

import com.middlemanagement.MiddleManagement;
import net.minecraft.ChatFormatting;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** One grey help line under any of our items that has a "middlemanagement.tooltip.<item>" lang key. */
@EventBusSubscriber(modid = MiddleManagement.MODID, value = Dist.CLIENT)
public final class ItemTooltips {
    private ItemTooltips() {}

    @SubscribeEvent
    static void onTooltip(ItemTooltipEvent event) {
        companyValue(event);
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(event.getItemStack().getItem());
        if (!MiddleManagement.MODID.equals(id.getNamespace())) return;
        for (int i = 0; i <= 2; i++) {
            String key = "middlemanagement.tooltip." + id.getPath() + (i == 0 ? "" : String.valueOf(i));
            if (I18n.exists(key)) event.getToolTip().add(Component.translatable(key).withStyle(ChatFormatting.GRAY));
        }
    }

    /**
     * For employees, on any item: hold Shift to see what the company thinks it's worth, what a Reclamation Unit pays
     * for it, its shop price (or why it isn't on your shelves) and what the Biodiversity Program pays.
     */
    /** The screenshot QA sets this to read the Shift lines without a keyboard. */
    public static boolean forceShift;

    private static void companyValue(ItemTooltipEvent event) {
        var stack = event.getItemStack();
        if (stack.isEmpty() || event.getEntity() == null) return;
        com.middlemanagement.career.CareerData d = ClientCareer.get();
        if (d == null || !d.hired) return;
        var item = stack.getItem();
        String id = BuiltInRegistries.ITEM.getKey(item).toString();
        long value = ClientValues.values().getOrDefault(item, 0L);
        var samples = ClientValues.sampleMap();
        var sample = samples.get(id);
        if (value <= 0 && sample == null) return;
        var lines = event.getToolTip();
        if (!forceShift && !net.minecraft.client.gui.screens.Screen.hasShiftDown()) {
            lines.add(Component.translatable("middlemanagement.value.hint").withStyle(ChatFormatting.DARK_GRAY));
            return;
        }
        if (value > 0) {
            lines.add(Component.translatable("middlemanagement.value.worth", credits(value)).withStyle(ChatFormatting.GOLD));
            if (reclaimable(stack)) {
                double goop = value * com.middlemanagement.machine.ReclamationBlockEntity.RATE / com.middlemanagement.machine.ReclamationBlockEntity.GOOP_VALUE;
                Component line = goop >= 1
                        ? Component.translatable("middlemanagement.value.reclaim_each", goop >= 10 ? String.format("%,d", (long) goop) : String.format("%.1f", goop))
                        : Component.translatable("middlemanagement.value.reclaim_per", (long) Math.ceil(1 / goop));
                lines.add(line.copy().withStyle(ChatFormatting.GRAY));
            }
        }
        int level = d.shopLevel();
        var verdict = com.middlemanagement.economy.ShopRules.check(item, level, value, samples, d.scanned);
        Component shop = switch (verdict) {
            case OK -> Component.translatable("middlemanagement.value.shop",
                    credits(com.middlemanagement.economy.ShopRules.unitPrice(item, level, value, samples)));
            case UNSCANNED -> Component.translatable("middlemanagement.value.unscanned");
            case GATED -> Component.translatable("middlemanagement.value.gated");
            case OVER_CAP -> Component.translatable("middlemanagement.value.over_cap");
            case NO_SHOP -> Component.translatable("middlemanagement.value.no_shop", com.middlemanagement.career.CareerLevels.CREDITS_LEVEL);
            default -> null;
        };
        if (shop != null) lines.add(shop.copy().withStyle(ChatFormatting.GRAY));
        if (sample != null && d.level >= com.middlemanagement.career.CareerLevels.CREDITS_LEVEL) {
            long pay = (long) (com.middlemanagement.career.CareerLevels.samplePay(d.level) * sample.pay());
            lines.add(Component.translatable("middlemanagement.value.sample", credits(pay), sample.lot()).withStyle(ChatFormatting.GREEN));
        }
    }

    private static boolean reclaimable(net.minecraft.world.item.ItemStack stack) {
        if (stack.is(com.middlemanagement.registry.ModItems.COMPANY_GOOP.get()) || stack.is(com.middlemanagement.registry.ModItems.GOOP_BLOCK.get())
                || stack.is(com.middlemanagement.registry.ModItems.GOOP_BLOB.get()) || stack.is(com.middlemanagement.registry.ModItems.KEYCARD.get())) {
            return false;
        }
        return !com.middlemanagement.economy.ShopRules.isExcluded(stack.getItem());
    }

    private static String credits(long amount) {
        return String.format("%,d", amount);
    }
}
