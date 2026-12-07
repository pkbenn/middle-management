package com.middlemanagement.office;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * Interoffice package (round 18): turns up at reception during an incident, addressed to someone at the tower (a
 * coworker or another employee). Use it on them to hand it over before it's due back; after that the mailroom takes it
 * back out of your inventory.
 */
public class InterofficePackageItem extends Item {
    public static final String TO = "to", TO_NAME = "toName", DUE = "due";

    public InterofficePackageItem(Properties properties) {
        super(properties);
    }

    public static ItemStack addressed(UUID to, String name, long due) {
        ItemStack stack = new ItemStack(com.middlemanagement.registry.ModItems.INTEROFFICE_PACKAGE.get());
        CompoundTag tag = new CompoundTag();
        tag.putUUID(TO, to);
        tag.putString(TO_NAME, name);
        tag.putLong(DUE, due);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return stack;
    }

    private static CompoundTag data(ItemStack stack) {
        CustomData d = stack.get(DataComponents.CUSTOM_DATA);
        return d == null ? new CompoundTag() : d.copyTag();
    }

    @Nullable
    public static UUID recipient(ItemStack stack) {
        CompoundTag t = data(stack);
        return t.hasUUID(TO) ? t.getUUID(TO) : null;
    }

    public static String recipientName(ItemStack stack) {
        return data(stack).getString(TO_NAME);
    }

    public static long due(ItemStack stack) {
        return data(stack).getLong(DUE);
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        return IncidentService.deliver(sp, stack, target) ? InteractionResult.CONSUME : InteractionResult.PASS;
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity holder, int slot, boolean selected) {
        if (!level.isClientSide() && level.getGameTime() % 20 == 0) expire(stack, level, holder);
    }

    /** Takes an overdue package back. Returns whether it did. */
    public static boolean expire(ItemStack stack, Level level, @Nullable Entity holder) {
        long due = due(stack);
        if (due <= 0 || level.getGameTime() <= due) return false;
        stack.setCount(0);
        if (holder instanceof ServerPlayer sp) {
            sp.sendSystemMessage(Component.translatable("middlemanagement.incident.package.returned").withStyle(ChatFormatting.GRAY));
        }
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        String name = recipientName(stack);
        if (!name.isEmpty()) {
            tooltip.add(Component.translatable("middlemanagement.incident.package.to", name).withStyle(ChatFormatting.GRAY));
        }
    }
}
