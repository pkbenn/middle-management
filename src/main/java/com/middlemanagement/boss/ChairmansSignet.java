package com.middlemanagement.boss;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.gear.Wearables;
import com.middlemanagement.npc.GuardEntity;
import com.middlemanagement.registry.ModItems;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * The Chairman's Signet (ring): company guards within {@link #RANGE} blocks of the wearer fight like the board is
 * watching: their hits land {@link #GUARD_HIT} times as hard and they take {@link #GUARD_TAKE} of the damage.
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class ChairmansSignet {
    public static final double RANGE = 32;
    public static final float GUARD_HIT = 1.5F, GUARD_TAKE = 0.6F;

    private ChairmansSignet() {}

    static boolean near(Entity e) {
        return !e.level().getEntitiesOfClass(Player.class, e.getBoundingBox().inflate(RANGE),
                p -> Wearables.wearing(p, ModItems.CHAIRMANS_SIGNET.get())).isEmpty();
    }

    @SubscribeEvent
    static void onHurt(LivingIncomingDamageEvent event) {
        if (event.getEntity().level().isClientSide()) return;
        if (event.getSource().getEntity() instanceof GuardEntity guard && near(guard)) event.setAmount(event.getAmount() * GUARD_HIT);
        else if (event.getEntity() instanceof GuardEntity guard && near(guard)) event.setAmount(event.getAmount() * GUARD_TAKE);
    }
}
