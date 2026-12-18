package com.middlemanagement.security;

import com.middlemanagement.MiddleManagement;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;

/** What a running Harmony Projector does: no deaths, no explosion damage, inside its field. */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class Harmony {
    private static final String SAVED_UNTIL = "middlemanagement_harmony_saved";

    private Harmony() {}

    @SubscribeEvent
    static void onDetonate(ExplosionEvent.Detonate event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        event.getAffectedBlocks().removeIf(p -> HarmonyProjectorBlockEntity.covering(level, Vec3.atCenterOf(p)) != null);
        event.getAffectedEntities().removeIf(e -> HarmonyProjectorBlockEntity.covering(level, e.position()) != null);
    }

    @SubscribeEvent
    static void onDeath(LivingDeathEvent event) {
        LivingEntity e = event.getEntity();
        if (!(e.level() instanceof ServerLevel level) || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        long now = level.getGameTime();
        if (e.getPersistentData().getLong(SAVED_UNTIL) > now) return;
        HarmonyProjectorBlockEntity field = HarmonyProjectorBlockEntity.covering(level, e.position());
        if (field == null || !field.paySave()) return;
        event.setCanceled(true);
        e.setHealth(1.0F);
        e.getPersistentData().putLong(SAVED_UNTIL, now + HarmonyProjectorBlockEntity.SAVE_COOLDOWN);
        level.sendParticles(ParticleTypes.END_ROD, e.getX(), e.getY() + e.getBbHeight() / 2, e.getZ(), 20, 0.3, 0.5, 0.3, 0.05);
    }
}
