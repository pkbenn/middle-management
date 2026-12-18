package com.middlemanagement.goop;

import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.network.Net;
import com.middlemanagement.network.PrescienceInfoPayload;
import com.middlemanagement.tracking.JammerService;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Round 24: a Prescience Crystal. Use it to see everyone online: what dimension they're in (and which mod that
 * dimension comes from), their company level, health, armour, experience and what they're up to. Never where they are.
 * Someone inside a running Signal Jammer's field shows as jammed. Mid-game: it needs Level {@link #LEVEL}.
 */
public class PrescienceCrystalItem extends net.minecraft.world.item.BlockItem {
    public static final int LEVEL = 4, COOLDOWN = 100;

    public PrescienceCrystalItem(net.minecraft.world.level.block.Block block, Properties properties) {
        super(block, properties);
    }

    /** Gazing into it from your hand (right-click in the air); right-click a block to set it down instead. */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer sp && gaze(sp)) sp.getCooldowns().addCooldown(this, COOLDOWN);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    /** Opens the menu for {@code sp}, if their level allows it. Used by the item and the placed ball. */
    public static boolean gaze(ServerPlayer sp) {
        CareerData mine = CareerService.get(sp);
        if (!sp.getAbilities().instabuild && (!mine.hired || mine.level < LEVEL)) {
            sp.displayClientMessage(Component.translatable("middlemanagement.prescience_crystal.level", LEVEL).withStyle(ChatFormatting.RED), true);
            return false;
        }
        Net.send(sp, new PrescienceInfoPayload(snapshot(sp)));
        sp.level().playSound(null, sp.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0F, 1.2F);
        return true;
    }

    /** Everyone online, as the crystal sees them. Nothing here gives away a position. */
    public static CompoundTag snapshot(ServerPlayer viewer) {
        ListTag list = new ListTag();
        for (ServerPlayer p : viewer.server.getPlayerList().getPlayers()) {
            CompoundTag t = new CompoundTag();
            t.putString("name", p.getGameProfile().getName());
            boolean jammed = p != viewer && JammerService.isJammed(p);
            t.putBoolean("jammed", jammed);
            if (!jammed) {
                t.putString("dimension", p.level().dimension().location().toString());
                CareerData d = CareerService.get(p);
                t.putInt("level", d.hired ? d.level : 0);
                t.putFloat("health", p.getHealth());
                t.putFloat("maxHealth", p.getMaxHealth());
                t.putInt("armor", p.getArmorValue());
                t.putInt("xp", p.experienceLevel);
                t.putString("status", status(p));
            }
            list.add(t);
        }
        CompoundTag out = new CompoundTag();
        out.put("players", list);
        return out;
    }

    private static String status(ServerPlayer p) {
        if (p.isDeadOrDying()) return "down";
        if (p.isSleeping()) return "sleeping";
        if (p.isPassenger()) return "riding";
        if (p.isFallFlying() || p.getAbilities().flying) return "flying";
        if (p.isInWater()) return "swimming";
        if (p.isSpectator()) return "watching";
        return "on_foot";
    }
}
