package com.middlemanagement.gear;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;

/** A Synergy module. Use it while wearing the matching Synergy piece to install it. */
public class ModuleItem extends Item {
    private final Module module;

    public ModuleItem(Module module, Properties properties) {
        super(properties);
        this.module = module;
    }

    public Module module() {
        return module;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer sp) {
            Result result = install(sp, module);
            sp.displayClientMessage(result.message(), true);
            if (result.ok()) stack.shrink(1);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    public record Result(boolean ok, Component message) {}

    /** Fits {@code module} into the worn Synergy piece. A full piece gives back its oldest module to make room. */
    public static Result install(ServerPlayer player, Module module) {
        ItemStack piece = player.getItemBySlot(module.slot);
        Component slotName = Component.translatable("middlemanagement.synergy.slot." + module.slot.getName());
        if (!(piece.getItem() instanceof SynergyArmorItem)) {
            return new Result(false, Component.translatable("middlemanagement.synergy.need_piece", slotName).withStyle(ChatFormatting.RED));
        }
        List<Module> modules = new ArrayList<>(SynergyArmorItem.modules(piece));
        if (modules.contains(module)) {
            return new Result(false, Component.translatable("middlemanagement.synergy.already").withStyle(ChatFormatting.RED));
        }
        if (modules.size() >= Module.PER_PIECE) {
            Module out = modules.remove(0);
            com.middlemanagement.util.ItemMatch.give(player, new ItemStack(GearItems.module(out)), 1);
        }
        modules.add(module);
        SynergyArmorItem.setModules(piece, modules);
        player.level().playSound(null, player.blockPosition(), SoundEvents.ARMOR_EQUIP_NETHERITE.value(), SoundSource.PLAYERS, 0.8F, 1.3F);
        return new Result(true, Component.translatable("middlemanagement.synergy.installed", Component.translatable("item.middlemanagement.module_" + module.id()))
                .withStyle(ChatFormatting.GREEN));
    }

    /** Takes every module out of the worn Synergy pieces. Returns how many came out. */
    public static int ejectAll(ServerPlayer player) {
        int n = 0;
        for (var slot : CompanyArmor.ARMOR_SLOTS) {
            ItemStack piece = player.getItemBySlot(slot);
            if (!(piece.getItem() instanceof SynergyArmorItem)) continue;
            for (Module m : SynergyArmorItem.modules(piece)) {
                com.middlemanagement.util.ItemMatch.give(player, new ItemStack(GearItems.module(m)), 1);
                n++;
            }
            SynergyArmorItem.setModules(piece, List.of());
        }
        return n;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("middlemanagement.synergy.fits", Component.translatable("middlemanagement.synergy.slot." + module.slot.getName()))
                .withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.translatable("middlemanagement.module." + module.id() + ".effect").withStyle(ChatFormatting.GRAY));
    }
}
