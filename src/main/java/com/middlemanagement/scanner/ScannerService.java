package com.middlemanagement.scanner;

import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerLevels;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.economy.ItemValues;
import com.middlemanagement.economy.ShopRules;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;

/**
 * The Company Scanner catalog. Everything from base Minecraft is already on file. Anything else has to be scanned
 * once before the shop will sell it to you. The scanner reads the item and hands it straight back, and one scan files
 * the whole material family: scan an ingot and its ore, raw form, dust, nugget and block go on file too.
 */
public final class ScannerService {
    public static final int LEVEL = CareerLevels.CREDITS_LEVEL;

    private ScannerService() {}

    /** Common-tag forms that make up one material's family (c:ingots/tin, c:nuggets/tin ...). */
    private static final String[] FORMS = {"ingots", "nuggets", "storage_blocks", "dusts", "raw_materials", "ores",
            "gems", "plates", "gears", "rods", "wires"};

    /** Scans {@code stack}. Returns true if it was filed. The item is never used up. */
    public static boolean scan(ServerPlayer player, ItemStack stack) {
        CareerData data = CareerService.get(player);
        if (!data.hired || (data.level < LEVEL && !player.isCreative())) {
            player.displayClientMessage(Component.translatable("middlemanagement.machine.locked", LEVEL).withStyle(ChatFormatting.RED), true);
            return false;
        }
        if (stack.isEmpty()) {
            player.displayClientMessage(Component.translatable("middlemanagement.scanner.hint").withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        if (!ShopRules.needsScan(stack.getItem())) {
            player.displayClientMessage(Component.translatable("middlemanagement.scanner.already_known", stack.getHoverName())
                    .withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        if (data.scanned.contains(id)) {
            player.displayClientMessage(Component.translatable("middlemanagement.scanner.on_file", stack.getHoverName())
                    .withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        if (ShopRules.isExcluded(stack.getItem()) || ItemValues.get(stack.getItem()) <= 0) {
            player.displayClientMessage(Component.translatable("middlemanagement.scanner.unpriced", stack.getHoverName())
                    .withStyle(ChatFormatting.RED), true);
            return false;
        }
        Component name = stack.getHoverName().copy();
        data.scanned.add(id);
        int family = 0;
        for (String other : family(stack.getItem())) {
            if (data.scanned.add(other)) family++;
        }
        com.middlemanagement.company.TeamGoals.onScan(player);
        com.middlemanagement.department.DepartmentService.onScan(player);
        player.level().playSound(null, player.blockPosition(), SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, SoundSource.PLAYERS, 0.8F, 1.3F);
        player.sendSystemMessage(Component.translatable(family > 0 ? "middlemanagement.scanner.filed_family" : "middlemanagement.scanner.filed",
                name, data.scanned.size(), family).withStyle(ChatFormatting.GREEN));
        CareerService.sync(player);
        return true;
    }

    /**
     * Other items of the same material: everything in c:&lt;form&gt;/&lt;material&gt; (and c:storage_blocks/raw_&lt;material&gt;)
     * for each material this item is tagged with, that the shop could sell after a scan.
     */
    public static java.util.Set<String> family(net.minecraft.world.item.Item item) {
        java.util.Set<String> materials = new java.util.HashSet<>();
        item.builtInRegistryHolder().tags().forEach(tag -> {
            if (!tag.location().getNamespace().equals("c")) return;
            String[] parts = tag.location().getPath().split("/");
            if (parts.length != 2) return;
            for (String form : FORMS) {
                if (form.equals(parts[0])) materials.add(parts[1].startsWith("raw_") ? parts[1].substring(4) : parts[1]);
            }
        });
        java.util.Set<String> out = new java.util.HashSet<>();
        for (String material : materials) {
            for (String form : FORMS) add(out, form + "/" + material);
            add(out, "storage_blocks/raw_" + material);
        }
        out.remove(BuiltInRegistries.ITEM.getKey(item).toString());
        return out;
    }

    private static void add(java.util.Set<String> out, String path) {
        var key = net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM,
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("c", path));
        for (var holder : BuiltInRegistries.ITEM.getTagOrEmpty(key)) {
            net.minecraft.world.item.Item other = holder.value();
            if (!ShopRules.needsScan(other) || ShopRules.isExcluded(other) || ItemValues.get(other) <= 0) continue;
            out.add(BuiltInRegistries.ITEM.getKey(other).toString());
        }
    }
}
