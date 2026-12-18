package com.middlemanagement.places;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.goop.GoopFluids;
import com.middlemanagement.registry.ModEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Taking from a Mother Pool. A bucket now and then is fine. A third within ten minutes and the pool notices: the
 * goop around it gets up, and something big comes up out of the middle.
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class MotherPool {
    public static final int GRACE = 2, WINDOW = 12000, SWARM = 4;
    public static final float BIG = 3.0F;
    private static final String KEY = "middlemanagement_pool";

    private MotherPool() {}

    @SubscribeEvent
    static void onBucket(PlayerInteractEvent.RightClickItem event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !event.getItemStack().is(Items.BUCKET)) return;
        if (player.level().dimension() != Places.HOME) return;
        HitResult hit = player.pick(player.blockInteractionRange(), 0, true);
        if (!(hit instanceof BlockHitResult bh) || hit.getType() != HitResult.Type.BLOCK) return;
        BlockPos at = bh.getBlockPos();
        if (!player.level().getFluidState(at).is(GoopFluids.ENRICHED.get())) return;
        if (HomeLandmarks.nearBreach(player.serverLevel().getSeed(), at)) {
            // The Mother Pool itself: a bucket comes up as Mother Goop, and the pool never goes down.
            event.setCanceled(true);
            event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
            ItemStack bucket = event.getItemStack();
            ItemStack filled = new ItemStack(AfterHours.MOTHER_GOOP_BUCKET.get());
            if (!player.getAbilities().instabuild) bucket.shrink(1);
            if (bucket.isEmpty()) player.setItemInHand(event.getHand(), filled);
            else if (!player.getInventory().add(filled)) player.drop(filled, false);
            player.level().playSound(null, at, SoundEvents.BUCKET_FILL, SoundSource.PLAYERS, 1.0F, 0.6F);
        }
        took(player, at);
    }

    /** Counts a bucket taken at {@code at}; returns true if the pool rose up. */
    public static boolean took(ServerPlayer player, BlockPos at) {
        ServerLevel level = player.serverLevel();
        CompoundTag tag = player.getPersistentData().getCompound(KEY);
        long now = level.getGameTime();
        int count = now - tag.getLong("since") > WINDOW ? 0 : tag.getInt("count");
        if (count == 0) tag.putLong("since", now);
        tag.putInt("count", ++count);
        player.getPersistentData().put(KEY, tag);
        if (count <= GRACE) {
            if (count == GRACE) player.displayClientMessage(Component.translatable("middlemanagement.mother_pool.warning").withStyle(ChatFormatting.AQUA), true);
            return false;
        }
        tag.putInt("count", 0);
        player.getPersistentData().put(KEY, tag);
        player.sendSystemMessage(Component.translatable("middlemanagement.mother_pool.wakes").withStyle(ChatFormatting.DARK_AQUA, ChatFormatting.ITALIC));
        level.playSound(null, at, SoundEvents.SLIME_SQUISH, SoundSource.HOSTILE, 2.0F, 0.3F);
        for (int i = 0; i <= SWARM; i++) {
            com.middlemanagement.ending.LivingGoopEntity m = ModEntities.LIVING_GOOP.get().create(level);
            if (m == null) continue;
            double a = i * Math.PI * 2 / SWARM;
            boolean big = i == SWARM;
            double r = big ? 0 : 4;
            m.moveTo(at.getX() + 0.5 + Math.cos(a) * r, at.getY() + 1, at.getZ() + 0.5 + Math.sin(a) * r, 0, 0);
            if (big) {
                m.getAttribute(Attributes.SCALE).setBaseValue(BIG);
                m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(m.getMaxHealth() * 4);
                m.setHealth(m.getMaxHealth());
                m.setCustomName(Component.translatable("middlemanagement.mother_pool.big"));
            }
            level.addFreshEntity(m);
            m.provoke(player);
        }
        return true;
    }
}
