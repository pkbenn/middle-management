package com.middlemanagement.places;

import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * A Cracked Ender Pearl: one trip, one way, back to where you last died. No clearance needed. It won't open in the
 * Overtime (the only way out of there is an exit door), and it won't drop you somewhere you'd die again straight away.
 */
public class CrackedPearlItem extends Item {
    public static final int COOLDOWN = 40;

    public CrackedPearlItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(player instanceof ServerPlayer sp)) return InteractionResultHolder.success(stack);
        String refusal = travel(sp);
        if (refusal != null) {
            sp.displayClientMessage(Component.translatable(refusal).withStyle(ChatFormatting.RED), true);
            return InteractionResultHolder.fail(stack);
        }
        if (!sp.getAbilities().instabuild) stack.shrink(1);
        sp.getCooldowns().addCooldown(this, COOLDOWN);
        return InteractionResultHolder.consume(stack);
    }

    /** Sends {@code player} to their last death; returns why not (a lang key), or null when they went. */
    @Nullable
    public static String travel(ServerPlayer player) {
        if (player.level().dimension() == Places.OVERTIME) return "middlemanagement.cracked_pearl.overtime";
        Optional<GlobalPos> death = player.getLastDeathLocation();
        if (death.isEmpty()) return "middlemanagement.cracked_pearl.nowhere";
        ServerLevel to = player.server.getLevel(death.get().dimension());
        if (to == null) return "middlemanagement.cracked_pearl.nowhere";
        BlockPos at = safeSpot(to, death.get().pos());
        if (at == null) return "middlemanagement.cracked_pearl.unsafe";
        player.level().playSound(null, player.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.0F, 0.6F);
        player.teleportTo(to, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, player.getYRot(), player.getXRot());
        player.resetFallDistance();
        player.setLastDeathLocation(Optional.empty());   // one way: the pearl is spent and so is the trail
        to.playSound(null, at, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1.0F, 0.6F);
        return null;
    }

    /** Somewhere to stand near {@code p}: up to 3 blocks round and 8 up (out of lava or a hole), or null. */
    @Nullable
    static BlockPos safeSpot(ServerLevel level, BlockPos p) {
        if (p.getY() < level.getMinBuildHeight()) return null;   // fell out of the world: nothing to go back to
        level.getChunk(p);
        for (int dy = 0; dy <= 8; dy++) {
            for (int r = 0; r <= 3; r++) {
                for (int dx = -r; dx <= r; dx++) {
                    for (int dz = -r; dz <= r; dz++) {
                        if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                        BlockPos q = p.offset(dx, dy, dz);
                        if (Travel.standable(level, q) && level.getFluidState(q).isEmpty() && level.getFluidState(q.below()).isEmpty()) return q;
                    }
                }
            }
        }
        return null;
    }
}
