package com.middlemanagement.boss;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.gear.Wearables;
import com.middlemanagement.registry.ModBlocks;
import com.middlemanagement.registry.ModItems;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The Hive Heart (charm, made from Queen's Jelly): goop feeds you. Standing on goop grass or a goop block gives
 * Regeneration, and every Company Goop you eat heals {@link #GOOP_HEAL} more.
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class HiveHeart {
    public static final float GOOP_HEAL = 6.0F;

    private HiveHeart() {}

    public static boolean worn(Player player) {
        return Wearables.wearing(player, ModItems.HIVE_HEART.get());
    }

    @SubscribeEvent
    static void onTick(PlayerTickEvent.Post event) {
        Player p = event.getEntity();
        if (p.level().isClientSide() || p.tickCount % 20 != 0) return;
        BlockState under = p.level().getBlockState(p.getOnPos());
        if ((under.is(ModBlocks.GOOP_GRASS.get()) || under.getBlock() instanceof com.middlemanagement.goop.GoopBlock) && worn(p)) {
            p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 60, 1, true, false, true));
        }
    }

    @SubscribeEvent
    static void onEat(LivingEntityUseItemEvent.Finish event) {
        if (event.getEntity() instanceof Player p && !p.level().isClientSide() && event.getItem().is(ModItems.COMPANY_GOOP.get()) && worn(p)) {
            p.heal(GOOP_HEAL);
        }
    }
}
