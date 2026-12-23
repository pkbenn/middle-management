package com.middlemanagement.gear;

import com.middlemanagement.registry.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.ArrayList;
import java.util.List;

/**
 * A Synergy Suit piece: a light frame that never breaks, holds two modules and takes on the protection of whatever
 * armor is infused into it at an Armor Station. Modules run on the piece's charge (see {@link SuitPower}).
 */
public class SynergyArmorItem extends ArmorItem {
    public SynergyArmorItem(Holder<ArmorMaterial> material, Type type, Properties properties) {
        super(material, type, properties);
    }

    @Override
    public void inventoryTick(ItemStack stack, net.minecraft.world.level.Level level, net.minecraft.world.entity.Entity entity, int slot, boolean selected) {
        super.inventoryTick(stack, level, entity, slot, selected);
        // Issued by R&D only: a piece whose field test you haven't passed goes back.
        if (entity instanceof net.minecraft.server.level.ServerPlayer player && player.tickCount % 40 == 0) {
            com.middlemanagement.research.ResearchService.recall(player, stack, getEquipmentSlot());
        }
    }

    public static List<Module> modules(ItemStack stack) {
        List<Module> out = new ArrayList<>();
        for (String id : stack.getOrDefault(ModDataComponents.MODULES.get(), List.<String>of())) {
            Module m = Module.byId(id);
            if (m != null) out.add(m);
        }
        return out;
    }

    public static void setModules(ItemStack stack, List<Module> modules) {
        List<String> ids = new ArrayList<>();
        for (Module m : modules) ids.add(m.id());
        if (ids.isEmpty()) stack.remove(ModDataComponents.MODULES.get());
        else stack.set(ModDataComponents.MODULES.get(), List.copyOf(ids));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        Infusion inf = Infusion.get(stack);
        tooltip.add((inf == null ? Component.translatable("middlemanagement.synergy.frame_only")
                : Component.translatable("middlemanagement.synergy.infused", inf.donorName())).withStyle(ChatFormatting.GOLD));
        int minutes = SuitPower.minutesLeft(stack);
        tooltip.add(Component.translatable("middlemanagement.synergy.charge", SuitPower.charge(stack) / SuitPower.UNITS,
                SuitPower.capacity(stack) / SuitPower.UNITS).withStyle(ChatFormatting.GREEN));
        if (SuitPower.hasBattery(stack)) {
            tooltip.add(Component.translatable("middlemanagement.synergy.battery", SuitPower.batteries(stack)).withStyle(ChatFormatting.DARK_AQUA));
        }
        if (minutes >= 0) {
            tooltip.add(Component.translatable("middlemanagement.synergy.runtime", minutes, SuitPower.maxDraw(stack)).withStyle(ChatFormatting.DARK_GREEN));
        }
        List<Module> modules = modules(stack);
        tooltip.add(Component.translatable("middlemanagement.synergy.modules", modules.size(), Module.PER_PIECE).withStyle(ChatFormatting.AQUA));
        for (Module m : modules) {
            tooltip.add(Component.literal(" - ").append(Component.translatable("item.middlemanagement.module_" + m.id())).withStyle(ChatFormatting.GRAY));
        }
        if (modules.isEmpty()) tooltip.add(Component.translatable("middlemanagement.synergy.hint").withStyle(ChatFormatting.DARK_GRAY));
    }
}
