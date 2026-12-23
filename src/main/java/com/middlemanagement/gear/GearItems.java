package com.middlemanagement.gear;

import com.middlemanagement.registry.ModItems;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.Unbreakable;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.EnumMap;
import java.util.Map;

/** Badges, the four armor lines and Synergy modules. Registered through {@link ModItems#ITEMS}. */
public final class GearItems {
    private GearItems() {}

    /** Touching this class registers its items; ModItems.register calls it before the registry is attached. */
    public static void bootstrap() {}

    // ---------------------------------------------------------------- badges

    public static final Map<Badge, DeferredItem<BadgeItem>> BADGES = new EnumMap<>(Badge.class);

    static {
        for (Badge b : Badge.values()) {
            BADGES.put(b, ModItems.ITEMS.registerItem(b.id(), p -> new BadgeItem(b, p),
                    new Item.Properties().stacksTo(1).rarity(b.career() ? Rarity.COMMON : Rarity.RARE)));
        }
    }

    public static Item badge(Badge b) {
        return BADGES.get(b).get();
    }

    // ---------------------------------------------------------------- armor

    public static final DeferredItem<ArmorItem> SECURITY_HELMET = armor("security_helmet", CompanyArmor.SECURITY, ArmorItem.Type.HELMET, CompanyArmor.SECURITY_DURABILITY);
    public static final DeferredItem<ArmorItem> SECURITY_CHESTPLATE = armor("security_chestplate", CompanyArmor.SECURITY, ArmorItem.Type.CHESTPLATE, CompanyArmor.SECURITY_DURABILITY);
    public static final DeferredItem<ArmorItem> SECURITY_LEGGINGS = armor("security_leggings", CompanyArmor.SECURITY, ArmorItem.Type.LEGGINGS, CompanyArmor.SECURITY_DURABILITY);
    public static final DeferredItem<ArmorItem> SECURITY_BOOTS = armor("security_boots", CompanyArmor.SECURITY, ArmorItem.Type.BOOTS, CompanyArmor.SECURITY_DURABILITY);

    public static final DeferredItem<ArmorItem> RIOT_HELMET = armor("riot_helmet", CompanyArmor.RIOT, ArmorItem.Type.HELMET, CompanyArmor.RIOT_DURABILITY);
    public static final DeferredItem<ArmorItem> RIOT_CHESTPLATE = armor("riot_chestplate", CompanyArmor.RIOT, ArmorItem.Type.CHESTPLATE, CompanyArmor.RIOT_DURABILITY);
    public static final DeferredItem<ArmorItem> RIOT_LEGGINGS = armor("riot_leggings", CompanyArmor.RIOT, ArmorItem.Type.LEGGINGS, CompanyArmor.RIOT_DURABILITY);
    public static final DeferredItem<ArmorItem> RIOT_BOOTS = armor("riot_boots", CompanyArmor.RIOT, ArmorItem.Type.BOOTS, CompanyArmor.RIOT_DURABILITY);

    public static final DeferredItem<ArmorItem> ASSET_HELMET = armor("asset_protection_helmet", CompanyArmor.ASSET, ArmorItem.Type.HELMET, CompanyArmor.ASSET_DURABILITY);
    public static final DeferredItem<ArmorItem> ASSET_CHESTPLATE = armor("asset_protection_chestplate", CompanyArmor.ASSET, ArmorItem.Type.CHESTPLATE, CompanyArmor.ASSET_DURABILITY);
    public static final DeferredItem<ArmorItem> ASSET_LEGGINGS = armor("asset_protection_leggings", CompanyArmor.ASSET, ArmorItem.Type.LEGGINGS, CompanyArmor.ASSET_DURABILITY);
    public static final DeferredItem<ArmorItem> ASSET_BOOTS = armor("asset_protection_boots", CompanyArmor.ASSET, ArmorItem.Type.BOOTS, CompanyArmor.ASSET_DURABILITY);

    public static final DeferredItem<SynergyArmorItem> SYNERGY_HELMET = synergy("synergy_helmet", ArmorItem.Type.HELMET);
    public static final DeferredItem<SynergyArmorItem> SYNERGY_CHESTPLATE = synergy("synergy_chestplate", ArmorItem.Type.CHESTPLATE);
    public static final DeferredItem<SynergyArmorItem> SYNERGY_LEGGINGS = synergy("synergy_leggings", ArmorItem.Type.LEGGINGS);
    public static final DeferredItem<SynergyArmorItem> SYNERGY_BOOTS = synergy("synergy_boots", ArmorItem.Type.BOOTS);

    // ---------------------------------------------------------------- Company Alloy (round 15)

    public static final DeferredItem<ArmorItem> ALLOY_HELMET = armor("company_alloy_helmet", CompanyArmor.ALLOY, ArmorItem.Type.HELMET, CompanyArmor.ALLOY_DURABILITY);
    public static final DeferredItem<ArmorItem> ALLOY_CHESTPLATE = armor("company_alloy_chestplate", CompanyArmor.ALLOY, ArmorItem.Type.CHESTPLATE, CompanyArmor.ALLOY_DURABILITY);
    public static final DeferredItem<ArmorItem> ALLOY_LEGGINGS = armor("company_alloy_leggings", CompanyArmor.ALLOY, ArmorItem.Type.LEGGINGS, CompanyArmor.ALLOY_DURABILITY);
    public static final DeferredItem<ArmorItem> ALLOY_BOOTS = armor("company_alloy_boots", CompanyArmor.ALLOY, ArmorItem.Type.BOOTS, CompanyArmor.ALLOY_DURABILITY);
    public static final DeferredItem<AlloyShieldItem> ALLOY_SHIELD = ModItems.ITEMS.registerItem("company_alloy_shield",
            p -> new AlloyShieldItem(new Item.Properties().durability(AlloyShieldItem.DURABILITY).rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<AlloyRifleItem> ALLOY_RIFLE = ModItems.ITEMS.registerItem("company_alloy_rifle",
            p -> new AlloyRifleItem(new Item.Properties().durability(AlloyRifleItem.DURABILITY).rarity(Rarity.UNCOMMON)));

    // ---------------------------------------------------------------- Goop-Forged tools, the Siphon (round 23)

    public static final DeferredItem<net.minecraft.world.item.PickaxeItem> GOOP_PICKAXE = ModItems.ITEMS.registerItem("goop_forged_pickaxe",
            p -> new net.minecraft.world.item.PickaxeItem(GoopTools.TIER, tool().attributes(
                    net.minecraft.world.item.PickaxeItem.createAttributes(GoopTools.TIER, 1.0F, -2.8F))) {
                @Override
                public void onCraftedBy(net.minecraft.world.item.ItemStack stack, net.minecraft.world.level.Level level, net.minecraft.world.entity.player.Player player) {
                    returnPermit(this, level, player);
                }
            });
    public static final DeferredItem<net.minecraft.world.item.AxeItem> GOOP_AXE = ModItems.ITEMS.registerItem("goop_forged_axe",
            p -> new net.minecraft.world.item.AxeItem(GoopTools.TIER, tool().attributes(
                    net.minecraft.world.item.AxeItem.createAttributes(GoopTools.TIER, 5.0F, -3.0F))) {
                @Override
                public void onCraftedBy(net.minecraft.world.item.ItemStack stack, net.minecraft.world.level.Level level, net.minecraft.world.entity.player.Player player) {
                    returnPermit(this, level, player);
                }
            });
    public static final DeferredItem<net.minecraft.world.item.ShovelItem> GOOP_SHOVEL = ModItems.ITEMS.registerItem("goop_forged_shovel",
            p -> new net.minecraft.world.item.ShovelItem(GoopTools.TIER, tool().attributes(
                    net.minecraft.world.item.ShovelItem.createAttributes(GoopTools.TIER, 1.5F, -3.0F))) {
                @Override
                public void onCraftedBy(net.minecraft.world.item.ItemStack stack, net.minecraft.world.level.Level level, net.minecraft.world.entity.player.Player player) {
                    returnPermit(this, level, player);
                }
            });
    public static final DeferredItem<net.minecraft.world.item.SwordItem> GOOP_SWORD = ModItems.ITEMS.registerItem("goop_forged_sword",
            p -> new net.minecraft.world.item.SwordItem(GoopTools.TIER, tool().attributes(
                    net.minecraft.world.item.SwordItem.createAttributes(GoopTools.TIER, 3, -2.4F))) {
                @Override
                public void onCraftedBy(net.minecraft.world.item.ItemStack stack, net.minecraft.world.level.Level level, net.minecraft.world.entity.player.Player player) {
                    returnPermit(this, level, player);
                }
            });
    public static final DeferredItem<HostileTakeover> HOSTILE_TAKEOVER = ModItems.ITEMS.registerItem("hostile_takeover",
            p -> new HostileTakeover(tool()));
    public static final DeferredItem<EnergySiphonItem> ENERGY_SIPHON = ModItems.ITEMS.registerItem("energy_siphon",
            p -> new EnergySiphonItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));

    public static final DeferredItem<DeflectorBelt> DEFLECTOR_BELT = ModItems.ITEMS.registerItem("deflector_belt",
            p -> new DeflectorBelt(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));

    /** Forging Permits, one per Goop-Forged tool in test order (shovel, axe, pickaxe, sword): the smithing template for it. */
    public static final java.util.List<DeferredItem<Item>> FORGING_PERMITS = java.util.stream.Stream.of("shovel", "axe", "pickaxe", "sword")
            .map(n -> ModItems.ITEMS.registerSimpleItem("forging_permit_" + n, new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.RARE))).toList();

    /** The smithing table uses up its template, and a permit is for life: hand a fresh one back as the tool is taken. */
    private static void returnPermit(Item tool, net.minecraft.world.level.Level level, net.minecraft.world.entity.player.Player player) {
        int step = com.middlemanagement.research.Tooling.stepOf(tool);
        if (!level.isClientSide && step >= 0) com.middlemanagement.util.ItemMatch.give(player, new net.minecraft.world.item.ItemStack(FORGING_PERMITS.get(step).get()), 1);
    }

    private static Item.Properties tool() {
        return new Item.Properties().fireResistant().rarity(Rarity.EPIC);
    }

    private static DeferredItem<ArmorItem> armor(String name, Holder<ArmorMaterial> material, ArmorItem.Type type, int durability) {
        Item.Properties props = new Item.Properties().durability(type.getDurability(durability));
        if (material == CompanyArmor.ASSET) props = props.fireResistant();
        Item.Properties finalProps = props;
        return ModItems.ITEMS.registerItem(name, p -> new ArmorItem(material, type, finalProps));
    }

    private static DeferredItem<SynergyArmorItem> synergy(String name, ArmorItem.Type type) {
        return ModItems.ITEMS.registerItem(name, p -> new SynergyArmorItem(CompanyArmor.SYNERGY, type,
                new Item.Properties().durability(type.getDurability(CompanyArmor.SYNERGY_DURABILITY)).fireResistant()
                        .rarity(Rarity.EPIC).component(DataComponents.UNBREAKABLE, new Unbreakable(true))));
    }

    // ---------------------------------------------------------------- modules

    public static final Map<Module, DeferredItem<ModuleItem>> MODULES = new EnumMap<>(Module.class);

    static {
        for (Module m : Module.values()) {
            MODULES.put(m, ModItems.ITEMS.registerItem("module_" + m.id(), p -> new ModuleItem(m, p),
                    new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));
        }
    }

    public static Item module(Module m) {
        return MODULES.get(m).get();
    }
}
