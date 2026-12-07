package com.middlemanagement.company;

import com.mojang.serialization.MapCodec;
import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerLevels;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.network.Net;
import com.middlemanagement.network.OpenScreenPayload;
import com.middlemanagement.registry.ModItems;
import com.middlemanagement.terminal.TerminalBlock;
import com.middlemanagement.util.ItemMatch;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import java.util.function.Supplier;

/**
 * Break-room vending machine. Snacks cost credits once you have them (level 4+), or one Company Goop each before that.
 */
public class VendingMachineBlock extends TerminalBlock {
    public static final MapCodec<VendingMachineBlock> CODEC = simpleCodec(VendingMachineBlock::new);

    public record Snack(String id, Supplier<? extends Item> item, int credits) {}

    public static final Snack[] SNACKS = {
            new Snack("coffee", ModItems.COFFEE, 150),
            new Snack("energy_bar", ModItems.ENERGY_BAR, 250),
            new Snack("goop_gummies", ModItems.GOOP_GUMMIES, 200),
            new Snack("mystery_meat", ModItems.MYSTERY_MEAT, 400),
            new Snack("decaf", ModItems.DECAF, 100),
    };

    public VendingMachineBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer sp) {
            CareerService.sync(sp);
            Net.send(sp, new OpenScreenPayload(OpenScreenPayload.VENDING, pos));
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    /** The screen's BUY button. */
    public static void vend(ServerPlayer player, String id) {
        Snack snack = null;
        for (Snack s : SNACKS) if (s.id.equals(id)) snack = s;
        if (snack == null) return;
        CareerData data = CareerService.get(player);
        if (data.hired && CareerLevels.hasShop(data.level)) {
            if (data.credits < snack.credits) {
                player.displayClientMessage(Component.translatable("middlemanagement.vending.poor").withStyle(ChatFormatting.RED), true);
                return;
            }
            data.credits -= snack.credits;
        } else {
            if (ItemMatch.count(player, "middlemanagement:company_goop") < 1) {
                player.displayClientMessage(Component.translatable("middlemanagement.vending.need_goop").withStyle(ChatFormatting.RED), true);
                return;
            }
            ItemMatch.remove(player, "middlemanagement:company_goop", 1);
        }
        ItemMatch.give(player, new ItemStack(snack.item.get()), 1);
        player.level().playSound(null, player.blockPosition(), com.middlemanagement.registry.ModSounds.VENDING_DISPENSE.get(), SoundSource.BLOCKS, 0.7F, 1.0F);
        CareerService.sync(player);
    }
}
