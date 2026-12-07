package com.middlemanagement.gear;

import com.middlemanagement.npc.GuardEntity;
import com.middlemanagement.npc.GuardService;
import com.middlemanagement.registry.ModDamageTypes;
import com.middlemanagement.registry.ModEntities;
import com.middlemanagement.registry.ModItems;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * A white laser from a Company Alloy Rifle. Flies straight and fast, never sticks in anything, and is gone after three
 * seconds. Fired by a player it does {@link AlloyRifleItem#DAMAGE} plus a quarter of the rifle's damage enchantments;
 * fired by a guard it does the guard's fixed damage and ignores armor, like the old guard bolts.
 * <p>It's an arrow as far as the game is concerned (in {@code #minecraft:arrows}), so Power, Punch, Flame and
 * Piercing, shields and arrow-proof mobs all treat it as one.
 */
public class LaserBolt extends AbstractArrow {
    public static final int LIFETIME = 60;
    /** Share of the rifle's damage enchantments (Power and the like) a laser gets. */
    public static final float ENCHANT_SHARE = 0.25F;

    private float damage = AlloyRifleItem.DAMAGE;
    private float scale = 1.0F;
    private boolean guardShot;
    private IntOpenHashSet pierced;

    public LaserBolt(EntityType<? extends LaserBolt> type, Level level) {
        super(type, level);
        setNoGravity(true);
        pickup = Pickup.DISALLOWED;
    }

    private LaserBolt(Level level, LivingEntity shooter, ItemStack rifle) {
        super(ModEntities.LASER_BOLT.get(), shooter, level, new ItemStack(ModItems.GOOP_BLOB.get()), rifle.copy());
        setNoGravity(true);
        pickup = Pickup.DISALLOWED;
    }

    /** A shot from a rifle someone is holding. {@code scale} 0.5 for Multishot's outer lasers. */
    public static LaserBolt fired(Level level, LivingEntity shooter, ItemStack rifle, float scale) {
        LaserBolt laser = new LaserBolt(level, shooter, rifle);
        laser.scale = scale;
        return laser;
    }

    /** A guard's shot: fixed damage, armor-piercing, passes through guards, villagers and protected employees. */
    public static LaserBolt guard(Level level, GuardEntity guard, float damage) {
        LaserBolt laser = new LaserBolt(ModEntities.LASER_BOLT.get(), level);
        laser.setOwner(guard);
        laser.setPos(guard.getX(), guard.getEyeY() - 0.15, guard.getZ());
        laser.guardShot = true;
        laser.damage = damage;
        return laser;
    }

    public boolean isGuardShot() {
        return guardShot;
    }

    public float baseDamage() {
        return damage * scale;
    }

    @Override
    protected ItemStack getDefaultPickupItem() {
        return new ItemStack(ModItems.GOOP_BLOB.get());
    }

    @Override
    protected double getDefaultGravity() {
        return 0.0;
    }

    @Override
    protected float getWaterInertia() {
        return 0.99F;
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide() && tickCount > LIFETIME) discard();
    }

    @Override
    protected boolean canHitEntity(Entity target) {
        if (!super.canHitEntity(target)) return false;
        if (pierced != null && pierced.contains(target.getId())) return false;
        if (guardShot && getOwner() instanceof GuardEntity guard) return GuardService.boltMayHit(guard, target);
        return true;
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        Entity target = result.getEntity();
        Entity owner = getOwner();
        DamageSource source = guardShot
                ? ModDamageTypes.guardBolt(level(), this, owner)
                : damageSources().arrow(this, owner != null ? owner : this);
        float amount = baseDamage();
        ItemStack weapon = getWeaponItem();
        if (!guardShot && weapon != null && level() instanceof ServerLevel server) {
            float full = EnchantmentHelper.modifyDamage(server, weapon, target, source, amount);
            amount += (full - amount) * ENCHANT_SHARE;
        }
        if (getPierceLevel() > 0) {
            if (pierced == null) pierced = new IntOpenHashSet(5);
            if (pierced.size() >= getPierceLevel() + 1) {
                discard();
                return;
            }
            pierced.add(target.getId());
        }
        if (isOnFire() && target.getType() != EntityType.ENDERMAN) target.igniteForSeconds(5.0F);
        if (target.hurt(source, amount)) {
            if (target instanceof LivingEntity living) {
                // Three a second: skip the half-second of hit protection, or every other laser would do nothing.
                living.invulnerableTime = 0;
                if (!guardShot && weapon != null && level() instanceof ServerLevel server) {
                    float push = EnchantmentHelper.modifyKnockback(server, weapon, living, source, 0.0F);
                    if (push > 0) {
                        double resist = Math.max(0.0, 1.0 - living.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
                        Vec3 v = getDeltaMovement().multiply(1.0, 0.0, 1.0).normalize().scale(push * 0.6 * resist);
                        if (v.lengthSqr() > 0.0) living.push(v.x, 0.1, v.z);
                    }
                    EnchantmentHelper.doPostAttackEffectsWithItemSource(server, living, source, weapon);
                }
            }
            spark();
            if (getPierceLevel() <= 0) discard();
        } else {
            spark();
            discard();
        }
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        spark();
        discard();
    }

    private void spark() {
        if (level() instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.END_ROD, getX(), getY(), getZ(), 3, 0.05, 0.05, 0.05, 0.02);
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putFloat("laserDamage", damage);
        tag.putFloat("laserScale", scale);
        tag.putBoolean("guardShot", guardShot);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("laserDamage")) damage = tag.getFloat("laserDamage");
        if (tag.contains("laserScale")) scale = tag.getFloat("laserScale");
        guardShot = tag.getBoolean("guardShot");
    }
}
