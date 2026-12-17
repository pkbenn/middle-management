package com.middlemanagement.registry;

import com.middlemanagement.MiddleManagement;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;

import java.util.Map;

/**
 * The company's own enchantments. They're data files (data/middlemanagement/enchantment), sold only through the
 * Enchantment Catalog from the listed level, and their effects live in code ({@code career.CompanyEnchantments},
 * {@code career.PromotionPerks}).
 */
public final class ModEnchantments {
    /** Weapons: mob drops the Biodiversity Program buys go straight to your account. */
    public static final ResourceKey<Enchantment> DIRECT_DEPOSIT = key("direct_deposit");
    /** Tools: junk you mine turns into Goop Blobs instead of dropping. */
    public static final ResourceKey<Enchantment> RECLAMATION = key("reclamation");
    /** Tools: mining speed grows with your career level. */
    public static final ResourceKey<Enchantment> SENIORITY = key("seniority");
    /** Any gear: stays with you when you die. */
    public static final ResourceKey<Enchantment> PAID_LEAVE = key("paid_leave");

    /** Weapons: kills drop Goop Blobs on top of their loot (I-III). */
    public static final ResourceKey<Enchantment> GOOP_DROPS = key("goop_drops");

    /** Catalog level each one is sold from. */
    public static final Map<ResourceKey<Enchantment>, Integer> CATALOG_LEVEL = Map.of(
            DIRECT_DEPOSIT, 4, GOOP_DROPS, 4, RECLAMATION, 5, SENIORITY, 6, PAID_LEAVE, 8);

    private ModEnchantments() {}

    private static ResourceKey<Enchantment> key(String name) {
        return ResourceKey.create(Registries.ENCHANTMENT, ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, name));
    }

    /** This enchantment's level on {@code stack}, 0 if absent (or if a datapack removed it). */
    public static int level(Level level, ResourceKey<Enchantment> key, ItemStack stack) {
        if (stack.isEmpty()) return 0;
        return level.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolder(key)
                .map(h -> EnchantmentHelper.getItemEnchantmentLevel(h, stack)).orElse(0);
    }

    /** Level needed to buy {@code e} from the catalog: 0 for vanilla books. */
    public static int catalogLevel(Holder<Enchantment> e) {
        return e.unwrapKey().map(k -> CATALOG_LEVEL.getOrDefault(k, 0)).orElse(0);
    }
}
