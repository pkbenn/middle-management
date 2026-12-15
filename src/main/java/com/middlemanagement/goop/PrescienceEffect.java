package com.middlemanagement.goop;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.registry.ModEffects;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * Prescience: every creature hunting you glows (through walls) while it lasts, and each hit from something or
 * someone has a {@link #DODGE} chance of simply missing, because you saw it coming. Falls, fire and the like still land.
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public class PrescienceEffect extends MobEffect {
    public static final float DODGE = 0.25F;
    public static final int RANGE = 32;

    public PrescienceEffect() {
        super(MobEffectCategory.BENEFICIAL, 0x46DCD2);
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        return duration % 10 == 0;
    }

    @Override
    public boolean applyEffectTick(LivingEntity entity, int amplifier) {
        if (entity.level().isClientSide()) return true;
        for (Mob mob : entity.level().getEntitiesOfClass(Mob.class, entity.getBoundingBox().inflate(RANGE), m -> m.getTarget() == entity)) {
            mob.addEffect(new MobEffectInstance(MobEffects.GLOWING, 30, 0, false, false));
        }
        return true;
    }

    @SubscribeEvent
    static void onIncoming(LivingIncomingDamageEvent event) {
        LivingEntity target = event.getEntity();
        if (event.getSource().getEntity() == null || !target.hasEffect(ModEffects.PRESCIENCE)) return;
        if (target.getRandom().nextFloat() >= DODGE) return;
        event.setCanceled(true);
        target.level().playSound(null, target.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.4F, 1.8F);
    }
}
