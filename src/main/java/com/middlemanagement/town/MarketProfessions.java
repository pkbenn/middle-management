package com.middlemanagement.town;

import com.google.common.collect.ImmutableSet;
import com.middlemanagement.MiddleManagement;
import com.middlemanagement.OfficeConfig;
import com.middlemanagement.registry.ModBlocks;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.village.VillagerTradesEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;

/**
 * Round 20: the market jobs. A villager who takes a Market Counter becomes a Stallkeeper (goods from far-off places), a
 * Produce Stand makes a Grocer (cooked food in bulk), a Ledger Desk makes a Broker (metals and gems, bought and sold).
 * The master Stallkeeper and master Broker also sell one rare reactor fuel pellet when the pack has one
 * ({@code villages.masterTradeItem}; nothing is offered if that item doesn't exist).
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class MarketProfessions {
    private MarketProfessions() {}

    public static final DeferredRegister<PoiType> POI = DeferredRegister.create(Registries.POINT_OF_INTEREST_TYPE, MiddleManagement.MODID);
    public static final DeferredRegister<VillagerProfession> PROFESSIONS = DeferredRegister.create(Registries.VILLAGER_PROFESSION, MiddleManagement.MODID);

    public static final DeferredHolder<PoiType, PoiType> COUNTER_POI = POI.register("market_counter", () -> poi(ModBlocks.MARKET_COUNTER.get()));
    public static final DeferredHolder<PoiType, PoiType> PRODUCE_POI = POI.register("produce_stand", () -> poi(ModBlocks.PRODUCE_STAND.get()));
    public static final DeferredHolder<PoiType, PoiType> LEDGER_POI = POI.register("ledger_desk", () -> poi(ModBlocks.LEDGER_DESK.get()));

    public static final DeferredHolder<VillagerProfession, VillagerProfession> STALLKEEPER = PROFESSIONS.register("stallkeeper",
            () -> profession("stallkeeper", COUNTER_POI));
    public static final DeferredHolder<VillagerProfession, VillagerProfession> GROCER = PROFESSIONS.register("grocer",
            () -> profession("grocer", PRODUCE_POI));
    public static final DeferredHolder<VillagerProfession, VillagerProfession> BROKER = PROFESSIONS.register("broker",
            () -> profession("broker", LEDGER_POI));

    /** Round 20b: the pack's ore-processing mod, whose Enrichment Chamber is the Mekanism Trader's job site. */
    public static final boolean MEK = net.neoforged.fml.ModList.get().isLoaded("mekanism");
    public static final ResourceLocation CHAMBER = ResourceLocation.fromNamespaceAndPath("mekanism", "enrichment_chamber");
    /** Only registered when that mod is installed; null otherwise. */
    @Nullable
    public static final DeferredHolder<PoiType, PoiType> CHAMBER_POI = MEK ? POI.register("mekanism_trader",
            () -> poi(BuiltInRegistries.BLOCK.get(CHAMBER))) : null;
    @Nullable
    public static final DeferredHolder<VillagerProfession, VillagerProfession> MEKANISM_TRADER = MEK ? PROFESSIONS.register("mekanism_trader",
            () -> profession("mekanism_trader", CHAMBER_POI)) : null;

    /** The Enrichment Chamber block, when the pack has it. */
    @Nullable
    public static Block chamber() {
        if (MEKANISM_TRADER == null) return null;
        Block b = BuiltInRegistries.BLOCK.get(CHAMBER);
        return b == net.minecraft.world.level.block.Blocks.AIR ? null : b;
    }

    public static void register(IEventBus bus) {
        POI.register(bus);
        PROFESSIONS.register(bus);
    }

    private static PoiType poi(Block block) {
        if (block == net.minecraft.world.level.block.Blocks.AIR) return new PoiType(ImmutableSet.of(), 1, 1);
        return new PoiType(ImmutableSet.copyOf(block.getStateDefinition().getPossibleStates()), 1, 1);
    }

    private static VillagerProfession profession(String name, DeferredHolder<PoiType, PoiType> poi) {
        return new VillagerProfession(name, h -> h.is(poi.getKey()), h -> h.is(poi.getKey()), ImmutableSet.of(), ImmutableSet.of(),
                SoundEvents.VILLAGER_WORK_CARTOGRAPHER);
    }

    public static boolean isMarketJob(VillagerProfession p) {
        return p == STALLKEEPER.get() || p == GROCER.get() || p == BROKER.get() || (MEKANISM_TRADER != null && p == MEKANISM_TRADER.get());
    }

    // ------------------------------------------------------------------ trades

    /** Emeralds for goods. */
    static VillagerTrades.ItemListing sell(int emeralds, ItemLike item, int count, int uses, int xp) {
        return (trader, random) -> new MerchantOffer(new ItemCost(Items.EMERALD, emeralds), new ItemStack(item, count), uses, xp, 0.05F);
    }

    /** Goods for emeralds. */
    static VillagerTrades.ItemListing buy(ItemLike item, int count, int emeralds, int uses, int xp) {
        return (trader, random) -> new MerchantOffer(new ItemCost(item, count), new ItemStack(Items.EMERALD, emeralds), uses, xp, 0.05F);
    }

    /** The configured master trade item (the reactor fuel pellet by default), or null if this pack has no such item. */
    @Nullable
    public static Item masterItem() {
        String id = OfficeConfig.masterTradeItem();
        if (id == null || id.isBlank()) return null;
        ResourceLocation rl = ResourceLocation.tryParse(id.trim());
        if (rl == null) return null;
        Optional<Item> item = BuiltInRegistries.ITEM.getOptional(rl);
        return item.filter(i -> i != Items.AIR).orElse(null);
    }

    /** Goods from the ore-processing mod, by id; offered only if the item exists. */
    static VillagerTrades.ItemListing sellModded(int emeralds, String id, int count, int uses, int xp) {
        return (trader, random) -> {
            Item item = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(id)).orElse(Items.AIR);
            return item == Items.AIR ? null : new MerchantOffer(new ItemCost(Items.EMERALD, emeralds), new ItemStack(item, count), uses, xp, 0.05F);
        };
    }

    static VillagerTrades.ItemListing buyModded(String id, int count, int emeralds, int uses, int xp) {
        return (trader, random) -> {
            Item item = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(id)).orElse(Items.AIR);
            return item == Items.AIR ? null : new MerchantOffer(new ItemCost(item, count), new ItemStack(Items.EMERALD, emeralds), uses, xp, 0.05F);
        };
    }

    /**
     * The master-level fuel pellet: 6 emerald blocks and 16 emeralds (about half a nether star on the company's value
     * table, so it costs about what building the reactor chain does, not less). 3 a restock, like any rare trade.
     */
    static final VillagerTrades.ItemListing MASTER_PELLET = (trader, random) -> {
        Item item = masterItem();
        if (item == null) return null;
        return new MerchantOffer(new ItemCost(Items.EMERALD_BLOCK, 6), Optional.of(new ItemCost(Items.EMERALD, 16)),
                new ItemStack(item), 3, 30, 0.05F);
    };

    /** Each job's trades by villager level (1 novice .. 5 master). */
    static List<List<VillagerTrades.ItemListing>> table(String job) {
        return switch (job) {
            case "stallkeeper" -> List.of(
                    List.of(buy(Items.LEATHER, 6, 1, 16, 2), sell(1, Items.SAND, 16, 16, 1), sell(1, Items.RED_SAND, 12, 16, 1)),
                    List.of(buy(Items.HONEYCOMB, 4, 1, 12, 10), sell(1, Items.CLAY, 4, 12, 5), sell(1, Items.GLOW_BERRIES, 8, 12, 5)),
                    List.of(sell(2, Items.PACKED_ICE, 8, 12, 10), sell(1, Items.MUD, 8, 12, 10), sell(1, Items.COCOA_BEANS, 6, 12, 10),
                            sell(1, Items.CACTUS, 6, 12, 10)),
                    List.of(sell(3, Items.CHERRY_SAPLING, 2, 12, 15), sell(2, Items.MANGROVE_PROPAGULE, 4, 12, 15),
                            sell(6, Items.NAUTILUS_SHELL, 1, 6, 15)),
                    List.of(sell(10, Items.NAME_TAG, 1, 6, 30), sell(8, Items.SADDLE, 1, 6, 30)));
            case "grocer" -> List.of(
                    List.of(buy(Items.BREAD, 6, 1, 16, 2), sell(1, Items.BAKED_POTATO, 6, 16, 1), sell(1, Items.COOKED_COD, 4, 16, 1)),
                    List.of(sell(1, Items.CAKE, 1, 12, 5), sell(2, Items.HONEY_BOTTLE, 3, 12, 5), buy(Items.SUGAR_CANE, 12, 1, 16, 10)),
                    List.of(sell(2, Items.PUMPKIN_PIE, 4, 12, 10), sell(1, Items.COOKIE, 6, 12, 10), buy(Items.BEETROOT, 12, 1, 16, 20)),
                    List.of(sell(3, Items.GOLDEN_CARROT, 3, 12, 15), sell(2, Items.RABBIT_STEW, 1, 12, 15), buy(Items.SWEET_BERRIES, 16, 1, 16, 20)),
                    List.of(sell(8, Items.GOLDEN_APPLE, 2, 6, 30), sell(3, Items.COOKED_BEEF, 16, 12, 30)));
            case "broker" -> List.of(
                    List.of(buy(Items.IRON_INGOT, 4, 1, 16, 2), buy(Items.COPPER_INGOT, 16, 1, 16, 2), sell(1, Items.COAL, 16, 16, 1)),
                    List.of(buy(Items.GOLD_INGOT, 3, 1, 12, 10), sell(2, Items.IRON_INGOT, 4, 12, 5), sell(3, Items.REDSTONE, 8, 12, 5)),
                    List.of(buy(Items.LAPIS_LAZULI, 8, 1, 12, 20), sell(5, Items.IRON_BLOCK, 1, 12, 10), sell(2, Items.QUARTZ, 4, 12, 10)),
                    List.of(buy(Items.DIAMOND, 1, 6, 12, 30), sell(10, Items.DIAMOND, 1, 6, 15), sell(4, Items.AMETHYST_SHARD, 8, 12, 15)),
                    List.of(sell(18, Items.NETHERITE_SCRAP, 1, 3, 30), sell(14, Items.ANCIENT_DEBRIS, 1, 3, 30)));
            // Round 20b (the person's ask): the Mekanism Trader. Its master level has the fuel pellet and nothing else,
            // so every master Mekanism Trader sells it (a level offers up to two of its trades, picked at random).
            case "mekanism_trader" -> List.of(
                    List.of(buyModded("mekanism:ingot_osmium", 6, 1, 16, 2), buyModded("mekanism:ingot_tin", 8, 1, 16, 2),
                            sellModded(1, "mekanism:bio_fuel", 8, 16, 1)),
                    List.of(sellModded(2, "mekanism:alloy_infused", 2, 12, 5), sellModded(2, "mekanism:enriched_carbon", 6, 12, 5),
                            buyModded("mekanism:dust_osmium", 8, 1, 16, 10)),
                    List.of(sellModded(4, "mekanism:alloy_reinforced", 2, 12, 10), sellModded(3, "mekanism:substrate", 8, 12, 10)),
                    List.of(sellModded(8, "mekanism:alloy_atomic", 1, 12, 15), sellModded(4, "mekanism:hdpe_sheet", 4, 12, 15)),
                    List.of(MASTER_PELLET));
            default -> List.of();
        };
    }

    /**
     * Round 20c (the person's ask): the village smiths' master level. Every armorer, weaponsmith and toolsmith sells the
     * netherite upgrade template at master, and with the high-tier metals mod installed each one also sells one of its
     * three upgrade templates (toolsmith the first tier, weaponsmith the second, armorer the third). Those two replace
     * the smith's own master trades, so both always show (a level offers two of its trades). Without that mod the
     * smith keeps its first vanilla master trade next to the netherite template.
     */
    static final VillagerTrades.ItemListing NETHERITE_TEMPLATE = (trader, random) ->
            new MerchantOffer(new ItemCost(Items.EMERALD, 24), Optional.of(new ItemCost(Items.DIAMOND, 4)),
                    new ItemStack(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE), 3, 30, 0.05F);

    static VillagerTrades.ItemListing modTemplate(String id, int emeraldBlocks) {
        return (trader, random) -> {
            Item item = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(id)).orElse(Items.AIR);
            return item == Items.AIR ? null : new MerchantOffer(new ItemCost(Items.EMERALD_BLOCK, emeraldBlocks),
                    Optional.of(new ItemCost(Items.NETHERITE_INGOT, 1)), new ItemStack(item), 2, 30, 0.05F);
        };
    }

    /** The experimental tables' own master rows, as the game shipped them (so a reload never stacks changes). */
    static final java.util.Map<VillagerProfession, VillagerTrades.ItemListing[]> EXPERIMENTAL_MASTER = new java.util.HashMap<>();
    static {
        for (VillagerProfession p : List.of(VillagerProfession.ARMORER, VillagerProfession.WEAPONSMITH, VillagerProfession.TOOLSMITH)) {
            var t = VillagerTrades.EXPERIMENTAL_TRADES.get(p);
            if (t != null && t.get(5) != null) EXPERIMENTAL_MASTER.put(p, t.get(5).clone());
        }
    }

    /** The smith's high-tier template, or null for jobs that aren't smiths. */
    @Nullable
    public static VillagerTrades.ItemListing smithTemplate(VillagerProfession p) {
        if (p == VillagerProfession.TOOLSMITH) return modTemplate("allthemodium:allthemodium_upgrade_smithing_template", 4);
        if (p == VillagerProfession.WEAPONSMITH) return modTemplate("allthemodium:vibranium_upgrade_smithing_template", 6);
        if (p == VillagerProfession.ARMORER) return modTemplate("allthemodium:unobtainium_upgrade_smithing_template", 8);
        return null;
    }

    public static boolean highTierMetals() {
        return BuiltInRegistries.ITEM.containsKey(ResourceLocation.parse("allthemodium:allthemodium_upgrade_smithing_template"));
    }

    @SubscribeEvent
    static void onTrades(VillagerTradesEvent event) {
        VillagerTrades.ItemListing smith = smithTemplate(event.getType());
        if (smith != null && OfficeConfig.smithTemplates()) {
            List<VillagerTrades.ItemListing> master = event.getTrades().get(5);
            VillagerTrades.ItemListing keep = master == null || master.isEmpty() ? null : master.get(0);
            if (master != null) {
                master.clear();
                master.add(NETHERITE_TEMPLATE);
                if (highTierMetals()) master.add(smith);
                else if (keep != null) master.add(keep);
            }
            // Worlds with the experimental "trade rebalance" switched on read the armorer's trades from a second table
            // the loader's event doesn't cover, so the master row there gets the same treatment.
            var experimental = VillagerTrades.EXPERIMENTAL_TRADES.get(event.getType());
            if (experimental != null && EXPERIMENTAL_MASTER.containsKey(event.getType())) {
                // The second trade comes from the ordinary table: the experimental rows depend on the villager's biome.
                VillagerTrades.ItemListing second = highTierMetals() ? smith : keep;
                experimental.put(5, second == null ? new VillagerTrades.ItemListing[]{NETHERITE_TEMPLATE}
                        : new VillagerTrades.ItemListing[]{NETHERITE_TEMPLATE, second});
            }
            return;
        }
        String job = event.getType() == STALLKEEPER.get() ? "stallkeeper"
                : event.getType() == GROCER.get() ? "grocer"
                : event.getType() == BROKER.get() ? "broker"
                : MEKANISM_TRADER != null && event.getType() == MEKANISM_TRADER.get() ? "mekanism_trader" : null;
        if (job == null) return;
        List<List<VillagerTrades.ItemListing>> table = table(job);
        for (int i = 0; i < table.size(); i++) {
            List<VillagerTrades.ItemListing> list = event.getTrades().get(i + 1);
            if (list != null) list.addAll(table.get(i));
        }
    }

    /** For the game tests and the wiki: every listing a job has at a level. */
    public static List<VillagerTrades.ItemListing> listings(String job, int level) {
        List<List<VillagerTrades.ItemListing>> t = table(job);
        return level >= 1 && level <= t.size() ? t.get(level - 1) : List.of();
    }

    public static final List<String> JOBS = List.of("stallkeeper", "grocer", "broker", "mekanism_trader");
}
