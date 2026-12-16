package com.middlemanagement.desert;

import com.middlemanagement.gear.Wearables;
import com.middlemanagement.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The Elder Worm's second trophy: a charm (curio, or just carried) cut from the worm's gullet. Sandbiters ignore
 * whoever wears it, and on sand they move quickly.
 */
@EventBusSubscriber(modid = com.middlemanagement.MiddleManagement.MODID)
public class SandwalkerCharm extends Item {
    public SandwalkerCharm(Properties properties) {
        super(properties);
    }

    public static boolean worn(Player player) {
        return Wearables.wearing(player, ModItems.SANDWALKER_CHARM.get());
    }

    @SubscribeEvent
    static void onTick(PlayerTickEvent.Post event) {
        Player p = event.getEntity();
        if (p.level().isClientSide() || p.tickCount % 20 != 0) return;
        BlockPos under = p.getOnPos();
        if (p.level().getBlockState(under).is(BlockTags.SAND) && worn(p)) {
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 40, 1, true, false, true));
        }
    }
}
