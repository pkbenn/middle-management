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

    public static void register(IEventBus bus) {
        POI.register(bus);
        PROFESSIONS.register(bus);
    }

    private static PoiType poi(Block block) {
        return new PoiType(ImmutableSet.copyOf(block.getStateDefinition().getPossibleStates()), 1, 1);
    }

    private static VillagerProfession profession(String name, DeferredHolder<PoiType, PoiType> poi) {
        return new VillagerProfession(name, h -> h.is(poi.getKey()), h -> h.is(poi.getKey()), ImmutableSet.of(), ImmutableSet.of(),
                SoundEvents.VILLAGER_WORK_CARTOGRAPHER);
    }

    public static boolean isMarketJob(VillagerProfession p) {
        return p == STALLKEEPER.get() || p == GROCER.get() || p == BROKER.get();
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
                    List.of(MASTER_PELLET, sell(10, Items.NAME_TAG, 1, 6, 30), sell(8, Items.SADDLE, 1, 6, 30)));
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
                    List.of(MASTER_PELLET, sell(18, Items.NETHERITE_SCRAP, 1, 3, 30)));
            default -> List.of();
        };
    }

    @SubscribeEvent
    static void onTrades(VillagerTradesEvent event) {
        String job = event.getType() == STALLKEEPER.get() ? "stallkeeper"
                : event.getType() == GROCER.get() ? "grocer"
                : event.getType() == BROKER.get() ? "broker" : null;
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

    public static final List<String> JOBS = List.of("stallkeeper", "grocer", "broker");
}
