package com.middlemanagement.gear;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.registry.ModItems;
import net.minecraft.Util;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.EnumMap;
import java.util.List;
import java.util.function.Supplier;

/**
 * The company's armor lines. Guards wear the first three as their branch rises; the Synergy Suit is Research &amp;
 * Development's prototype, earned through their program and better than netherite.
 * <pre>
 *   line               defense (boots/legs/chest/helm)  toughness  knockback  like
 *   Security Uniform   2 / 5 / 6 / 2                    0          0          iron       (issued at Level 3)
 *   Riot Gear          3 / 6 / 8 / 3                    2          0          diamond    (shop from Level 5)
 *   Asset Protection   3 / 6 / 8 / 3                    3          0.1        netherite  (shop from Level 8)
 *   Synergy Suit       4 / 7 / 9 / 4                    5          0.5        beyond     (R&amp;D program only), plus infusion
 * </pre>
 */
public final class CompanyArmor {
    public static final DeferredRegister<ArmorMaterial> MATERIALS = DeferredRegister.create(Registries.ARMOR_MATERIAL, MiddleManagement.MODID);

    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> SECURITY = material("security", 2, 5, 6, 2, 9,
            SoundEvents.ARMOR_EQUIP_IRON, () -> Ingredient.of(Items.IRON_INGOT), 0.0F, 0.0F);
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> RIOT = material("riot_gear", 3, 6, 8, 3, 10,
            SoundEvents.ARMOR_EQUIP_DIAMOND, () -> Ingredient.of(Items.DIAMOND), 2.0F, 0.0F);
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> ASSET = material("asset_protection", 3, 6, 8, 3, 15,
            SoundEvents.ARMOR_EQUIP_NETHERITE, () -> Ingredient.of(Items.NETHERITE_INGOT), 3.0F, 0.1F);
    /**
     * The Synergy frame matches the pack's Allthemodium armor piece for piece (defense 4/7/9/4, toughness 5, knockback
     * 0.5), since each piece is made from one. Armor infused at an Armor Station adds on top, with no ceiling.
     */
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> SYNERGY = material("synergy", 4, 7, 9, 4, 20,
            SoundEvents.ARMOR_EQUIP_NETHERITE, () -> Ingredient.of(ModItems.ENRICHED_GOOP.get()), 5.0F, 0.5F);

    /**
     * Company Alloy (round 15): not company issue, the player's own tier between diamond and netherite, made by
     * upgrading diamond armor at a smithing table. Diamond's defense, more toughness, a little knockback resistance,
     * and the best enchantability of any metal armor.
     */
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> ALLOY = material("company_alloy", 3, 6, 8, 3, 18,
            SoundEvents.ARMOR_EQUIP_DIAMOND, () -> Ingredient.of(ModItems.COMPANY_ALLOY.get()), 2.5F, 0.05F);

    /** Durability multipliers, as vanilla's: iron 15, diamond 33, netherite 37. */
    public static final int SECURITY_DURABILITY = 15, RIOT_DURABILITY = 33, ASSET_DURABILITY = 37, SYNERGY_DURABILITY = 45,
            ALLOY_DURABILITY = 35;

    /** The company line a guard wears at each tier (tier 0 wears none). */
    public enum Line { NONE, SECURITY, RIOT, ASSET, SYNERGY }

    private CompanyArmor() {}

    private static DeferredHolder<ArmorMaterial, ArmorMaterial> material(String name, int boots, int legs, int chest, int helm,
                                                                         int enchant, Holder<SoundEvent> sound,
                                                                         Supplier<Ingredient> repair, float toughness, float knockback) {
        return MATERIALS.register(name, () -> new ArmorMaterial(
                Util.make(new EnumMap<>(ArmorItem.Type.class), m -> {
                    m.put(ArmorItem.Type.BOOTS, boots);
                    m.put(ArmorItem.Type.LEGGINGS, legs);
                    m.put(ArmorItem.Type.CHESTPLATE, chest);
                    m.put(ArmorItem.Type.HELMET, helm);
                    m.put(ArmorItem.Type.BODY, chest);
                }),
                enchant, sound, repair,
                List.of(new ArmorMaterial.Layer(ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, name))),
                toughness, knockback));
    }

    public static void register(IEventBus modEventBus) {
        MATERIALS.register(modEventBus);
    }

    /** The piece of {@code line} for {@code slot}, or empty. */
    public static ItemStack piece(Line line, EquipmentSlot slot) {
        Item item = switch (line) {
            case SECURITY -> pick(slot, GearItems.SECURITY_HELMET.get(), GearItems.SECURITY_CHESTPLATE.get(), GearItems.SECURITY_LEGGINGS.get(), GearItems.SECURITY_BOOTS.get());
            case RIOT -> pick(slot, GearItems.RIOT_HELMET.get(), GearItems.RIOT_CHESTPLATE.get(), GearItems.RIOT_LEGGINGS.get(), GearItems.RIOT_BOOTS.get());
            case ASSET -> pick(slot, GearItems.ASSET_HELMET.get(), GearItems.ASSET_CHESTPLATE.get(), GearItems.ASSET_LEGGINGS.get(), GearItems.ASSET_BOOTS.get());
            case SYNERGY -> pick(slot, GearItems.SYNERGY_HELMET.get(), GearItems.SYNERGY_CHESTPLATE.get(), GearItems.SYNERGY_LEGGINGS.get(), GearItems.SYNERGY_BOOTS.get());
            case NONE -> null;
        };
        return item == null ? ItemStack.EMPTY : new ItemStack(item);
    }

    private static Item pick(EquipmentSlot slot, Item helm, Item chest, Item legs, Item boots) {
        return switch (slot) {
            case HEAD -> helm;
            case CHEST -> chest;
            case LEGS -> legs;
            case FEET -> boots;
            default -> null;
        };
    }

    public static final EquipmentSlot[] ARMOR_SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    /** Any company line counts (Security, Riot, Asset Protection, Synergy). */
    public static boolean isCompany(ItemStack stack) {
        return stack.getItem() instanceof ArmorItem armor
                && (armor.getMaterial().is(SECURITY.getKey()) || armor.getMaterial().is(RIOT.getKey())
                || armor.getMaterial().is(ASSET.getKey()) || armor.getMaterial().is(SYNERGY.getKey()));
    }

    public static boolean isSynergy(ItemStack stack) {
        return stack.getItem() instanceof SynergyArmorItem;
    }

    /** How many worn pieces are company armor. */
    public static int companyPiecesWorn(LivingEntity entity) {
        int n = 0;
        for (EquipmentSlot slot : ARMOR_SLOTS) if (isCompany(entity.getItemBySlot(slot))) n++;
        return n;
    }

    public static int synergyPiecesWorn(LivingEntity entity) {
        int n = 0;
        for (EquipmentSlot slot : ARMOR_SLOTS) if (isSynergy(entity.getItemBySlot(slot))) n++;
        return n;
    }
}
