package com.middlemanagement.registry;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.goop.PrescienceEffect;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffect;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModEffects {
    public static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, MiddleManagement.MODID);

    /** From Prescience Goop: hostiles hunting you glow, and you sometimes see a blow coming and aren't there. */
    public static final DeferredHolder<MobEffect, PrescienceEffect> PRESCIENCE = EFFECTS.register("prescience", PrescienceEffect::new);

    /** From Lifeblood Serum: goop can't hurt you, and your hits on goop land harder. */
    public static final DeferredHolder<MobEffect, com.middlemanagement.desert.LifebloodEffect> LIFEBLOOD = EFFECTS.register("lifeblood", com.middlemanagement.desert.LifebloodEffect::new);

    private ModEffects() {}

    public static void register(IEventBus modEventBus) {
        EFFECTS.register(modEventBus);
    }
}
