package com.middlemanagement.scanner;

import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerLevels;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.economy.ShopRules;
import com.middlemanagement.economy.ShopTable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;

/**
 * The Company Scanner catalog. Everything from base Minecraft is already on file. Anything else has to be scanned
 * once before the shop will sell it to you. The scanner reads the item and hands it straight back. One scan files that
 * exact item and nothing else.
 */
public final class ScannerService {
    public static final int LEVEL = CareerLevels.CREDITS_LEVEL;

    private ScannerService() {}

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
        if (ShopTable.get(stack.getItem()) == null) {
            player.displayClientMessage(Component.translatable("middlemanagement.scanner.unpriced", stack.getHoverName())
                    .withStyle(ChatFormatting.RED), true);
            return false;
        }
        Component name = stack.getHoverName().copy();
        data.scanned.add(id);
        com.middlemanagement.company.TeamGoals.onScan(player);
        com.middlemanagement.department.DepartmentService.onScan(player);
        player.level().playSound(null, player.blockPosition(), SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, SoundSource.PLAYERS, 0.8F, 1.3F);
        player.sendSystemMessage(Component.translatable("middlemanagement.scanner.filed", name, data.scanned.size()).withStyle(ChatFormatting.GREEN));
        CareerService.sync(player);
        return true;
    }

}
