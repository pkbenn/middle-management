package com.middlemanagement.desert;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

/** Lifeblood, from the serum: goop can't hurt you and your hits on goop land harder (see {@link Lifeblood#onHurt}). */
public class LifebloodEffect extends MobEffect {
    public LifebloodEffect() {
        super(MobEffectCategory.BENEFICIAL, 0xC82824);
    }
}
