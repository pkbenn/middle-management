package com.middlemanagement.npc;

import com.middlemanagement.OfficeConfig;
import com.middlemanagement.registry.ModDamageTypes;
import com.middlemanagement.registry.ModEntities;
import com.middlemanagement.registry.ModItems;
import com.middlemanagement.worldgen.TowerService;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * A guard's shot: flies straight (no gravity), ignores armor, and passes through guards and employees.
 * It also ignores the target's half-second of hit protection, so three guards firing together all land their damage.
 */
public class GuardBolt extends ThrowableItemProjectile {
    /** Bolts that miss vanish after this many ticks. */
    private static final int LIFETIME = 60;

    public GuardBolt(EntityType<? extends GuardBolt> type, Level level) {
        super(type, level);
    }

    public GuardBolt(Level level, LivingEntity shooter) {
        super(ModEntities.GUARD_BOLT.get(), shooter, level);
    }

    @Override
    protected Item getDefaultItem() {
        return ModItems.GUARD_BOLT.get();
    }

    @Override
    protected double getDefaultGravity() {
        return 0.0;
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide() && tickCount > LIFETIME) {
            discard();
        }
    }

    @Override
    protected boolean canHitEntity(Entity target) {
        // Bolts fly straight past guards, villagers, iron golems and the employees the guard protects.
        if (getOwner() instanceof GuardEntity guard && !GuardService.boltMayHit(guard, target)) return false;
        if (!(getOwner() instanceof GuardEntity) && (target instanceof GuardEntity
                || (target instanceof Player player && TowerService.isEmployee(player)))) return false;
        return super.canHitEntity(target);
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        Entity target = result.getEntity();
        if (target instanceof LivingEntity living) {
            living.invulnerableTime = 0;
        }
        double factor = getOwner() instanceof GuardEntity guard ? guard.boltFactor() : 1.0;
        target.hurt(ModDamageTypes.guardBolt(level(), this, getOwner()), (float) (OfficeConfig.guardBoltDamage() * factor));
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (level() instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY(), getZ(), 6, 0.1, 0.1, 0.1, 0.05);
            discard();
        }
    }
}
