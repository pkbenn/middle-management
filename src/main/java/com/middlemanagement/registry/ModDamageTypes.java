package com.middlemanagement.registry;

import com.middlemanagement.MiddleManagement;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.level.Level;

/** Damage types are data-driven; the JSON lives in data/middlemanagement/damage_type/. */
public final class ModDamageTypes {
    public static final ResourceKey<DamageType> DIGESTED = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "digested"));

    public static final ResourceKey<DamageType> GUARD_BOLT = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "guard_bolt"));

    /** Herobrine's second-phase goop: ignores armor and protection, still stopped by blocks and shields. */
    public static final ResourceKey<DamageType> GOOP_RUIN = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "goop_ruin"));

    /** Round 17: goop grass slowly taking an animal or monster that stands on it. Ignores armor; no knockback. */
    public static final ResourceKey<DamageType> ABSORBED = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "absorbed"));

    /** Round 24: two seconds in the Elder Worm's gullet. Ignores armor and protection. */
    public static final ResourceKey<DamageType> WORM_DIGEST = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "worm_digest"));

    private ModDamageTypes() {}

    public static DamageSource wormDigest(Level level, net.minecraft.world.entity.Entity worm) {
        return new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(WORM_DIGEST), worm, worm);
    }

    public static DamageSource absorbed(Level level) {
        return new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(ABSORBED));
    }

    public static DamageSource goopRuin(Level level, @org.jetbrains.annotations.Nullable net.minecraft.world.entity.Entity direct,
                                        @org.jetbrains.annotations.Nullable net.minecraft.world.entity.Entity causing) {
        return new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(GOOP_RUIN),
                direct, causing);
    }

    public static DamageSource guardBolt(Level level, net.minecraft.world.entity.Entity bolt,
                                         @org.jetbrains.annotations.Nullable net.minecraft.world.entity.Entity shooter) {
        return new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(GUARD_BOLT),
                bolt, shooter);
    }

    public static DamageSource digested(Level level) {
        return new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(DIGESTED));
    }
}
