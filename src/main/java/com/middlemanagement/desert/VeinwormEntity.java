package com.middlemanagement.desert;

import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * A Veinworm: a Sandbiter grown to two blocks and fifty health, armoured, carrying Lifeblood. It ambushes from the
 * sand the same way, but a Sandwalker Charm doesn't fool it, and its bite drags you down (Slowness). Drops Partial
 * Lifeblood Vials. Spawned by {@link DesertSpawner}, never in lit ground.
 */
public class VeinwormEntity extends SandbiterEntity {
    public VeinwormEntity(EntityType<? extends VeinwormEntity> type, Level level) {
        super(type, level);
        xpReward = 20;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return SandbiterEntity.createAttributes()
                .add(Attributes.MAX_HEALTH, 50.0)
                .add(Attributes.ATTACK_DAMAGE, 10.0)
                .add(Attributes.ARMOR, 10.0)
                .add(Attributes.ARMOR_TOUGHNESS, 4.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.6)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.FOLLOW_RANGE, 32.0);
    }

    @Override
    public void tick() {
        super.tick();
        if (tickCount % 40 == 0 && !buried()) WormAlarm.sound(this);   // villagers run indoors
    }

    @Override
    protected boolean packs() {
        return false;
    }

    @Override
    protected boolean spares(Player player) {
        return false;
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit && target instanceof LivingEntity living) living.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1), this);
        return hit;
    }
}
