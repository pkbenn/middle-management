package com.middlemanagement.registry;

import com.middlemanagement.MiddleManagement;
import net.minecraft.world.food.FoodProperties;
import com.middlemanagement.item.PagerItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Every item the mod adds is declared here. */
public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MiddleManagement.MODID);

    /** Same food values as vanilla's baked potato: 5 hunger (2.5 drumsticks), 0.6 saturation modifier. */
    public static final FoodProperties COMPANY_GOOP_FOOD = new FoodProperties.Builder()
            .nutrition(5)
            .saturationModifier(0.6F)
            .build();

    public static final DeferredItem<Item> COMPANY_GOOP = ITEMS.registerSimpleItem(
            "company_goop", new Item.Properties().food(COMPANY_GOOP_FOOD));

    /** What a guard's shot looks like in flight. Not obtainable. */
    public static final DeferredItem<Item> GUARD_BOLT = ITEMS.registerSimpleItem("guard_bolt", new Item.Properties());
    /** What a Goop block leaves behind when it digests a mob. 9 craft into 1 Company Goop. */
    public static final DeferredItem<Item> GOOP_BLOB = ITEMS.registerSimpleItem("goop_blob", new Item.Properties());

    public static final DeferredItem<BlockItem> GOOP_BLOCK = ITEMS.registerSimpleBlockItem("goop_block", ModBlocks.GOOP_BLOCK);
    public static final DeferredItem<BlockItem> GOOP_GRASS = ITEMS.registerSimpleBlockItem("goop_grass", ModBlocks.GOOP_GRASS);
    public static final DeferredItem<BlockItem> GOOP_HUSK = ITEMS.registerSimpleBlockItem("goop_husk", ModBlocks.GOOP_HUSK);
    public static final DeferredItem<BlockItem> GOOP_NEST = ITEMS.registerSimpleBlockItem("goop_nest", ModBlocks.GOOP_NEST);
    /** Round 18: from a Goop Nest. R&amp;D wants these. */
    public static final DeferredItem<Item> GOOP_SPECIMEN = ITEMS.registerSimpleItem("goop_specimen", new Item.Properties());
    public static final DeferredItem<BlockItem> GOOP_RESIDUE = ITEMS.registerSimpleBlockItem("goop_residue", ModBlocks.GOOP_RESIDUE);
    public static final DeferredItem<BlockItem> STAFF_DIRECTORY = ITEMS.registerSimpleBlockItem("staff_directory", ModBlocks.STAFF_DIRECTORY);
    public static final DeferredItem<BlockItem> COMPANY_MUG = ITEMS.registerSimpleBlockItem("company_mug", ModBlocks.COMPANY_MUG);
    /** Round 18: an incident's package, addressed to someone at the tower. */
    public static final DeferredItem<com.middlemanagement.office.InterofficePackageItem> INTEROFFICE_PACKAGE = ITEMS.registerItem("interoffice_package",
            com.middlemanagement.office.InterofficePackageItem::new, new Item.Properties().stacksTo(1));
    public static final DeferredItem<BlockItem> ENRICHED_GOOP_BLOCK = ITEMS.registerSimpleBlockItem("enriched_goop_block", ModBlocks.ENRICHED_GOOP_BLOCK);
    public static final DeferredItem<BlockItem> COMPANY_ALLOY_BLOCK = ITEMS.registerSimpleBlockItem("company_alloy_block", ModBlocks.COMPANY_ALLOY_BLOCK);
    public static final DeferredItem<BlockItem> UPLINK = ITEMS.registerSimpleBlockItem("uplink", ModBlocks.UPLINK);
    /** Round 15: the Union. */
    public static final DeferredItem<com.middlemanagement.union.UnionCardItem> UNION_CARD = ITEMS.registerItem("union_card",
            com.middlemanagement.union.UnionCardItem::new, new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.UNCOMMON));
    public static final DeferredItem<com.middlemanagement.union.PinkSlipItem> PINK_SLIP = ITEMS.registerItem("pink_slip",
            com.middlemanagement.union.PinkSlipItem::new, new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.RARE));
    public static final DeferredItem<com.middlemanagement.union.WorldSeedItem> WORLD_SEED = ITEMS.registerItem("world_seed",
            com.middlemanagement.union.WorldSeedItem::new, new Item.Properties().stacksTo(1).fireResistant().rarity(net.minecraft.world.item.Rarity.EPIC));
    /** Eight Goop (or Enriched Goop) to a bucket. The bucket comes back when you craft the Goop out again. */
    public static final DeferredItem<net.minecraft.world.item.BucketItem> GOOP_BUCKET = ITEMS.register("goop_bucket",
            () -> new net.minecraft.world.item.BucketItem(com.middlemanagement.goop.GoopFluids.GOOP.get(), com.middlemanagement.goop.GoopFluids.bucketProperties()));
    public static final DeferredItem<net.minecraft.world.item.BucketItem> ENRICHED_GOOP_BUCKET = ITEMS.register("enriched_goop_bucket",
            () -> new net.minecraft.world.item.BucketItem(com.middlemanagement.goop.GoopFluids.ENRICHED.get(), com.middlemanagement.goop.GoopFluids.bucketProperties()));
    public static final DeferredItem<BlockItem> HIRING_TERMINAL = ITEMS.registerSimpleBlockItem("hiring_terminal", ModBlocks.HIRING_TERMINAL);
    public static final DeferredItem<BlockItem> DESK_COMPUTER = ITEMS.registerSimpleBlockItem("desk_computer", ModBlocks.DESK_COMPUTER);
    public static final DeferredItem<BlockItem> GOOP_DISPENSER = ITEMS.registerSimpleBlockItem("goop_dispenser", ModBlocks.GOOP_DISPENSER);

    /** Handheld desk: see, accept and track tasks from anywhere. Issued at hiring. */
    public static final DeferredItem<PagerItem> COMPANY_PAGER = ITEMS.register("company_pager",
            () -> new PagerItem(new Item.Properties().stacksTo(1)));

    public static final DeferredItem<BlockItem> FILING_CABINET = ITEMS.registerSimpleBlockItem("filing_cabinet", ModBlocks.FILING_CABINET);
    public static final DeferredItem<BlockItem> KEYCARD_READER = ITEMS.registerSimpleBlockItem("keycard_reader", ModBlocks.KEYCARD_READER);

    public static final DeferredItem<BlockItem> ELEVATOR = ITEMS.registerSimpleBlockItem("elevator", ModBlocks.ELEVATOR);
    public static final DeferredItem<BlockItem> DESK_PAD = ITEMS.registerSimpleBlockItem("desk_pad", ModBlocks.DESK_PAD);
    public static final DeferredItem<BlockItem> TRANSIT_PAD = ITEMS.registerSimpleBlockItem("transit_pad", ModBlocks.TRANSIT_PAD);
    public static final DeferredItem<BlockItem> INBOX_CHUTE = ITEMS.registerSimpleBlockItem("inbox_chute", ModBlocks.INBOX_CHUTE);

    public static final DeferredItem<BlockItem> RECLAMATION_UNIT = ITEMS.registerSimpleBlockItem("reclamation_unit", ModBlocks.RECLAMATION_UNIT);
    public static final DeferredItem<BlockItem> SYNTHESIZER = ITEMS.registerSimpleBlockItem("synthesizer", ModBlocks.SYNTHESIZER);

    /** One-seat hover bike. Given at Level 3, sold in the shop. */
    public static final DeferredItem<com.middlemanagement.vehicle.SpeederItem> SPEEDER = ITEMS.register("speeder",
            () -> new com.middlemanagement.vehicle.SpeederItem(new Item.Properties().stacksTo(1)));

    /** Six-seat people mover. Given at Level 5, sold in the shop. */
    public static final DeferredItem<com.middlemanagement.vehicle.SpeederItem> CARRIER = ITEMS.register("carrier",
            () -> new com.middlemanagement.vehicle.SpeederItem(new Item.Properties().stacksTo(1), com.middlemanagement.registry.ModEntities.CARRIER));
    /** Two seats, flapping wings, a door gun the company's patrols use. Crafted (no access card). */
    public static final DeferredItem<com.middlemanagement.vehicle.SpeederItem> ORNITHOPTER = ITEMS.register("ornithopter",
            () -> new com.middlemanagement.vehicle.SpeederItem(new Item.Properties().stacksTo(1), com.middlemanagement.registry.ModEntities.ORNITHOPTER));
    /** Two seats and a 54-slot cargo hold. Given at Level 6, sold in the shop. */
    public static final DeferredItem<com.middlemanagement.vehicle.SpeederItem> FREIGHTER = ITEMS.register("freighter",
            () -> new com.middlemanagement.vehicle.SpeederItem(new Item.Properties().stacksTo(1), com.middlemanagement.registry.ModEntities.FREIGHTER));

    public static final DeferredItem<BlockItem> SIGNAL_JAMMER = ITEMS.registerSimpleBlockItem("signal_jammer", ModBlocks.SIGNAL_JAMMER);
    /** Jammer upgrade: lists and announces everyone in the jammer's area. */
    public static final DeferredItem<Item> DETECTOR_MODULE = ITEMS.registerSimpleItem("detector_module", new Item.Properties().stacksTo(16));
    /** Four Goop pressed into one, holding six Goop's worth of fuel. Made in the Goop Enricher. */
    public static final DeferredItem<Item> ENRICHED_GOOP = ITEMS.registerSimpleItem("enriched_goop", new Item.Properties());

    public static final DeferredItem<BlockItem> COMPANY_CAMERA = ITEMS.registerSimpleBlockItem("company_camera", ModBlocks.COMPANY_CAMERA);
    public static final DeferredItem<BlockItem> COMPANY_BOOKSHELF = ITEMS.registerSimpleBlockItem("company_bookshelf", ModBlocks.COMPANY_BOOKSHELF);
    public static final DeferredItem<BlockItem> GOOP_ENRICHER = ITEMS.registerSimpleBlockItem("goop_enricher", ModBlocks.GOOP_ENRICHER);
    public static final DeferredItem<com.middlemanagement.outreach.PartnershipCharterItem> PARTNERSHIP_CHARTER = ITEMS.registerItem("partnership_charter",
            com.middlemanagement.outreach.PartnershipCharterItem::new, new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.UNCOMMON));
    public static final DeferredItem<Item> KEY_TO_THE_VILLAGE = ITEMS.registerSimpleItem("key_to_the_village",
            new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.RARE)
                    .component(net.minecraft.core.component.DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true));
    public static final DeferredItem<BlockItem> GOOP_CANISTER = ITEMS.registerSimpleBlockItem("goop_canister", ModBlocks.GOOP_CANISTER);
    /** Round 16: Herobrine's shards and what they build. */
    public static final DeferredItem<com.middlemanagement.ending.GoopShardItem> GOOP_SHARD = ITEMS.registerItem("goop_shard",
            com.middlemanagement.ending.GoopShardItem::new, new Item.Properties().fireResistant().rarity(net.minecraft.world.item.Rarity.EPIC));
    public static final DeferredItem<BlockItem> GOOP_PORTAL = ITEMS.registerItem("goop_portal",
            p -> new BlockItem(ModBlocks.GOOP_PORTAL.get(), p), new Item.Properties().fireResistant().rarity(net.minecraft.world.item.Rarity.EPIC));
    public static final DeferredItem<BlockItem> ARMOR_STATION = ITEMS.registerSimpleBlockItem("armor_station", ModBlocks.ARMOR_STATION);
    /** Fits a Transit Pad you placed: the pad only lists, and only lets on, people who type its code. */
    public static final DeferredItem<Item> PRIVACY_MODULE = ITEMS.registerSimpleItem("privacy_module", new Item.Properties().stacksTo(16));
    /** Pocket teleporter priced in credits by distance. Sold in the company shop. */
    public static final DeferredItem<com.middlemanagement.reassembler.TemporalReassemblerItem> TEMPORAL_REASSEMBLER = ITEMS.registerItem("temporal_reassembler",
            com.middlemanagement.reassembler.TemporalReassemblerItem::new, new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.UNCOMMON));
    /** One section per level, released as you're promoted. Issued at hire; a book and one Goop make another. */
    public static final DeferredItem<com.middlemanagement.item.EmployeeHandbookItem> EMPLOYEE_HANDBOOK = ITEMS.registerItem("employee_handbook",
            com.middlemanagement.item.EmployeeHandbookItem::new, new Item.Properties().stacksTo(1));
    public static final DeferredItem<BlockItem> TERRITORY_TERMINAL = ITEMS.registerSimpleBlockItem("territory_terminal", ModBlocks.TERRITORY_TERMINAL);
    public static final DeferredItem<BlockItem> ACCESS_TERMINAL = ITEMS.registerSimpleBlockItem("access_terminal", ModBlocks.ACCESS_TERMINAL);
    private static net.minecraft.world.food.FoodProperties.Builder food(int nutrition, float saturation) {
        return new net.minecraft.world.food.FoodProperties.Builder().nutrition(nutrition).saturationModifier(saturation);
    }

    private static net.minecraft.world.effect.MobEffectInstance effect(net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> effect, int seconds, int amp) {
        return new net.minecraft.world.effect.MobEffectInstance(effect, seconds * 20, amp);
    }

    public static final DeferredItem<Item> GUARD_CONTRACT = ITEMS.registerSimpleItem("guard_contract", new Item.Properties().stacksTo(16));
    public static final DeferredItem<com.middlemanagement.company.BranchCharterItem> BRANCH_CHARTER = ITEMS.registerItem("branch_charter",
            com.middlemanagement.company.BranchCharterItem::new, new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.UNCOMMON));
    public static final DeferredItem<com.middlemanagement.company.DroneItem> FIELD_DRONE = ITEMS.registerItem("field_drone",
            com.middlemanagement.company.DroneItem::new, new Item.Properties().stacksTo(1));
    public static final DeferredItem<Item> EOTM_PLAQUE = ITEMS.registerSimpleItem("eotm_plaque",
            new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.EPIC));
    public static final DeferredItem<BlockItem> GUARD_POST = ITEMS.registerSimpleBlockItem("guard_post", ModBlocks.GUARD_POST);
    public static final DeferredItem<BlockItem> SEVERANCE_PULSE = ITEMS.registerSimpleBlockItem("severance_pulse", ModBlocks.SEVERANCE_PULSE);

    public static final DeferredItem<com.middlemanagement.goop.PrescienceCrystalItem> PRESCIENCE_CRYSTAL = ITEMS.registerItem("prescience_crystal",
            p -> new com.middlemanagement.goop.PrescienceCrystalItem(ModBlocks.PRESCIENCE_CRYSTAL.get(), p.stacksTo(1).rarity(net.minecraft.world.item.Rarity.RARE)));

    // Round 24: the desert.
    public static final DeferredItem<BlockItem> THUMPER = ITEMS.registerSimpleBlockItem("thumper", ModBlocks.THUMPER);
    public static final DeferredItem<Item> ELDER_WORM_TOOTH = ITEMS.registerItem("elder_worm_tooth",
            p -> new Item(p.rarity(net.minecraft.world.item.Rarity.RARE)));
    public static final DeferredItem<net.minecraft.world.item.SwordItem> WORMTOOTH_BLADE = ITEMS.registerItem("wormtooth_blade",
            p -> new net.minecraft.world.item.SwordItem(net.minecraft.world.item.Tiers.NETHERITE, p.fireResistant().rarity(net.minecraft.world.item.Rarity.EPIC)
                    .attributes(net.minecraft.world.item.SwordItem.createAttributes(net.minecraft.world.item.Tiers.NETHERITE, 5, -2.0F))));
    public static final DeferredItem<com.middlemanagement.desert.SandwalkerCharm> SANDWALKER_CHARM = ITEMS.registerItem("sandwalker_charm",
            p -> new com.middlemanagement.desert.SandwalkerCharm(p.stacksTo(1).rarity(net.minecraft.world.item.Rarity.EPIC)));
    // Lifeblood: Veinworms drop partial vials (nine make one), the Elder Worm drops full ones.
    public static final DeferredItem<Item> LIFEBLOOD_VIAL = ITEMS.registerItem("lifeblood_vial",
            p -> new Item(p.rarity(net.minecraft.world.item.Rarity.EPIC)));
    public static final DeferredItem<Item> PARTIAL_LIFEBLOOD_VIAL = ITEMS.registerItem("partial_lifeblood_vial",
            p -> new Item(p.rarity(net.minecraft.world.item.Rarity.RARE)));
    public static final DeferredItem<com.middlemanagement.desert.LifebloodSerumItem> LIFEBLOOD_SERUM = ITEMS.registerItem("lifeblood_serum",
            p -> new com.middlemanagement.desert.LifebloodSerumItem(p.stacksTo(16).rarity(net.minecraft.world.item.Rarity.EPIC)));
    public static final DeferredItem<BlockItem> LIFEBLOOD_PURIFIER = ITEMS.registerSimpleBlockItem("lifeblood_purifier", ModBlocks.LIFEBLOOD_PURIFIER);
    public static final DeferredItem<com.middlemanagement.life.CompanyParcelItem> COMPANY_PARCEL = ITEMS.registerItem("company_parcel",
            p -> new com.middlemanagement.life.CompanyParcelItem(p.stacksTo(16)));
    // The Nest Queen: bait to call her, jelly she drops, the Hive Heart charm made from it.
    public static final DeferredItem<com.middlemanagement.boss.NestBaitItem> NEST_BAIT = ITEMS.registerItem("nest_bait",
            p -> new com.middlemanagement.boss.NestBaitItem(p.stacksTo(16).rarity(net.minecraft.world.item.Rarity.UNCOMMON)));
    public static final DeferredItem<Item> QUEENS_JELLY = ITEMS.registerItem("queens_jelly",
            p -> new Item(p.rarity(net.minecraft.world.item.Rarity.RARE)));
    public static final DeferredItem<Item> HIVE_HEART = ITEMS.registerItem("hive_heart",
            p -> new Item(p.stacksTo(1).rarity(net.minecraft.world.item.Rarity.EPIC)));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> NEST_QUEEN_SPAWN_EGG = ITEMS.register("nest_queen_spawn_egg",
            () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(ModEntities.NEST_QUEEN, 0xEDEAE0, 0xC8A8D8, new Item.Properties()));
    public static final DeferredItem<Item> CHAIRMANS_SIGNET = ITEMS.registerItem("chairmans_signet",
            p -> new Item(p.stacksTo(1).fireResistant().rarity(net.minecraft.world.item.Rarity.EPIC)));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> CHAIRMAN_SPAWN_EGG = ITEMS.register("chairman_spawn_egg",
            () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(ModEntities.CHAIRMAN, 0x1E2640, 0xD4AF37, new Item.Properties()));
    public static final DeferredItem<Item> FALSIFIED_EXPENSE_REPORT = ITEMS.registerItem("falsified_expense_report",
            p -> new Item(p.stacksTo(16).rarity(net.minecraft.world.item.Rarity.UNCOMMON)));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> AUDITOR_GENERAL_SPAWN_EGG = ITEMS.register("auditor_general_spawn_egg",
            () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(ModEntities.AUDITOR_GENERAL, 0x3A3A3A, 0xC82020, new Item.Properties()));
    public static final DeferredItem<BlockItem> MARKET_COUNTER = ITEMS.registerSimpleBlockItem("market_counter", ModBlocks.MARKET_COUNTER);
    public static final DeferredItem<BlockItem> PRODUCE_STAND = ITEMS.registerSimpleBlockItem("produce_stand", ModBlocks.PRODUCE_STAND);
    public static final DeferredItem<BlockItem> LEDGER_DESK = ITEMS.registerSimpleBlockItem("ledger_desk", ModBlocks.LEDGER_DESK);
    public static final DeferredItem<BlockItem> NOTICE_BOARD = ITEMS.registerSimpleBlockItem("notice_board", ModBlocks.NOTICE_BOARD);
    public static final DeferredItem<BlockItem> VENDING_MACHINE = ITEMS.registerSimpleBlockItem("vending_machine", ModBlocks.VENDING_MACHINE);
    public static final DeferredItem<BlockItem> MAINTENANCE_DESK = ITEMS.registerSimpleBlockItem("maintenance_desk", ModBlocks.MAINTENANCE_DESK);
    public static final DeferredItem<BlockItem> DROP_BOX = ITEMS.registerSimpleBlockItem("drop_box", ModBlocks.DROP_BOX);
    /** Anvil it onto a tool or armor piece and it never breaks. The Synthesizer makes it from Level 9. */
    /** Iron infused with Goop (in an infuser that takes Goop, or crafted the slow way). Makes Synergy Battery Packs. */
    public static final DeferredItem<Item> COMPANY_ALLOY = ITEMS.registerSimpleItem("company_alloy", new Item.Properties());
    /** Installed at an Armor Station: doubles one Synergy piece's charge. One per piece, permanent. */
    public static final DeferredItem<Item> SYNERGY_BATTERY = ITEMS.registerSimpleItem("synergy_battery",
            new Item.Properties().stacksTo(16).rarity(net.minecraft.world.item.Rarity.UNCOMMON));

    public static final DeferredItem<Item> TENURE_GOOP = ITEMS.registerSimpleItem("tenure_goop",
            new Item.Properties().stacksTo(16).rarity(net.minecraft.world.item.Rarity.EPIC));

    public static final DeferredItem<com.middlemanagement.company.SnackItem> COFFEE = ITEMS.registerItem("coffee",
            p -> new com.middlemanagement.company.SnackItem(p, true, false), new Item.Properties().food(food(1, 0.2F).alwaysEdible()
                    .effect(() -> effect(net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED, 90, 0), 1.0F)
                    .effect(() -> effect(net.minecraft.world.effect.MobEffects.DIG_SPEED, 90, 0), 1.0F).build()));
    public static final DeferredItem<com.middlemanagement.company.SnackItem> ENERGY_BAR = ITEMS.registerItem("energy_bar",
            p -> new com.middlemanagement.company.SnackItem(p, false, false), new Item.Properties().food(food(6, 0.8F).fast().build()));
    public static final DeferredItem<com.middlemanagement.company.SnackItem> GOOP_GUMMIES = ITEMS.registerItem("goop_gummies",
            p -> new com.middlemanagement.company.SnackItem(p, false, false), new Item.Properties().food(food(2, 0.3F).fast().alwaysEdible()
                    .effect(() -> effect(net.minecraft.world.effect.MobEffects.ABSORPTION, 60, 0), 1.0F).build()));
    /** Concentrated goop: Prescience for 90 seconds. */
    public static final DeferredItem<Item> PRESCIENCE_GOOP = ITEMS.registerItem("prescience_goop",
            p -> new Item(p), new Item.Properties().rarity(net.minecraft.world.item.Rarity.UNCOMMON).food(food(2, 0.4F).alwaysEdible()
                    .effect(() -> effect(com.middlemanagement.registry.ModEffects.PRESCIENCE, 90, 0), 1.0F).build()));
    public static final DeferredItem<com.middlemanagement.company.SnackItem> MYSTERY_MEAT = ITEMS.registerItem("mystery_meat",
            p -> new com.middlemanagement.company.SnackItem(p, false, false), new Item.Properties().food(food(8, 0.8F)
                    .effect(() -> effect(net.minecraft.world.effect.MobEffects.DAMAGE_BOOST, 60, 0), 0.4F)
                    .effect(() -> effect(net.minecraft.world.effect.MobEffects.CONFUSION, 8, 0), 0.3F).build()));
    public static final DeferredItem<com.middlemanagement.company.SnackItem> DECAF = ITEMS.registerItem("decaf",
            p -> new com.middlemanagement.company.SnackItem(p, true, true), new Item.Properties().food(food(1, 0.1F).alwaysEdible().build()));
    public static final DeferredItem<com.middlemanagement.company.SnackItem> GOOP_SUSHI = ITEMS.registerItem("goop_sushi",
            p -> new com.middlemanagement.company.SnackItem(p, false, false), new Item.Properties().food(food(7, 0.7F).build()));
    public static final DeferredItem<com.middlemanagement.company.SnackItem> GOOP_SMOOTHIE = ITEMS.registerItem("goop_smoothie",
            p -> new com.middlemanagement.company.SnackItem(p, true, false), new Item.Properties().stacksTo(16).food(food(6, 0.6F)
                    .effect(() -> effect(net.minecraft.world.effect.MobEffects.REGENERATION, 6, 0), 1.0F).build()));
    public static final DeferredItem<com.middlemanagement.company.SnackItem> GOOP_PIE = ITEMS.registerItem("goop_pie",
            p -> new com.middlemanagement.company.SnackItem(p, false, false), new Item.Properties().food(food(9, 0.6F).build()));
    public static final DeferredItem<BlockItem> COMPANY_SCANNER = ITEMS.registerSimpleBlockItem("company_scanner", ModBlocks.COMPANY_SCANNER);
    public static final DeferredItem<com.middlemanagement.scanner.PocketScannerItem> POCKET_SCANNER = ITEMS.register("pocket_scanner",
            () -> new com.middlemanagement.scanner.PocketScannerItem(new Item.Properties().stacksTo(1)));
    /** Level 4 upgrade of the pager: also does the shop and mob drop sales. */
    public static final DeferredItem<PagerItem> POCKET_COMPUTER = ITEMS.register("pocket_computer",
            () -> new PagerItem(new Item.Properties().stacksTo(1), true));

    /** One per employee, printed at the lobby terminal. Kept on death. */
    public static final DeferredItem<com.middlemanagement.keycard.KeycardItem> KEYCARD = ITEMS.register("keycard",
            () -> new com.middlemanagement.keycard.KeycardItem(new Item.Properties().stacksTo(1).fireResistant()));

    // Spawn eggs, for testing in creative.
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> LIVING_GOOP_SPAWN_EGG = ITEMS.register("living_goop_spawn_egg",
            () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(ModEntities.LIVING_GOOP, 0xF4F1EA, 0xB9D3EC, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> GUARD_SPAWN_EGG = ITEMS.register("guard_spawn_egg",
            () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(ModEntities.GUARD, 0x23272F, 0x2350C6, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> EMPLOYEE_SPAWN_EGG = ITEMS.register("company_employee_spawn_egg",
            () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(ModEntities.EMPLOYEE, 0x3B4252, 0xE8E2D4, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> GOOPIFIED_ZOMBIE_SPAWN_EGG = ITEMS.register("goopified_zombie_spawn_egg",
            () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(ModEntities.GOOPIFIED_ZOMBIE, 0xE9E4D8, 0x4E7A46, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> GOOPIFIED_SKELETON_SPAWN_EGG = ITEMS.register("goopified_skeleton_spawn_egg",
            () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(ModEntities.GOOPIFIED_SKELETON, 0xE9E4D8, 0x8E8C84, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> GOOPIFIED_SPIDER_SPAWN_EGG = ITEMS.register("goopified_spider_spawn_egg",
            () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(ModEntities.GOOPIFIED_SPIDER, 0xE9E4D8, 0x3A302C, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> GOOPIFIED_CREEPER_SPAWN_EGG = ITEMS.register("goopified_creeper_spawn_egg",
            () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(ModEntities.GOOPIFIED_CREEPER, 0xE9E4D8, 0x4F8A3C, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> GOOPIFIED_ENDERMAN_SPAWN_EGG = ITEMS.register("goopified_enderman_spawn_egg",
            () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(ModEntities.GOOPIFIED_ENDERMAN, 0xE9E4D8, 0x161219, new Item.Properties()));

    static {
        ITEMS.addAlias(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "goop_thrall_spawn_egg"),
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "goopified_zombie_spawn_egg"));
    }

    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> GOOP_COW_SPAWN_EGG = ITEMS.register("goop_cow_spawn_egg",
            () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(ModEntities.GOOP_COW, 0xEDEAE0, 0x5B4636, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> GOOP_PIG_SPAWN_EGG = ITEMS.register("goop_pig_spawn_egg",
            () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(ModEntities.GOOP_PIG, 0xEDEAE0, 0xE6A0A0, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> GOOP_SHEEP_SPAWN_EGG = ITEMS.register("goop_sheep_spawn_egg",
            () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(ModEntities.GOOP_SHEEP, 0xEDEAE0, 0xD8D2C0, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> GOOP_CHICKEN_SPAWN_EGG = ITEMS.register("goop_chicken_spawn_egg",
            () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(ModEntities.GOOP_CHICKEN, 0xEDEAE0, 0xD24A3A, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> SANDBITER_SPAWN_EGG = ITEMS.register("sandbiter_spawn_egg",
            () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(ModEntities.SANDBITER, 0xD9C08A, 0x8A5A3C, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> DUNE_STRIDER_SPAWN_EGG = ITEMS.register("dune_strider_spawn_egg",
            () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(ModEntities.DUNE_STRIDER, 0xD8B878, 0x7A5A3A, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> GOOP_MOTH_SPAWN_EGG = ITEMS.register("goop_moth_spawn_egg",
            () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(ModEntities.GOOP_MOTH, 0xF4F1EA, 0xB8E0F0, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> VEINWORM_SPAWN_EGG = ITEMS.register("veinworm_spawn_egg",
            () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(ModEntities.VEINWORM, 0x96583E, 0xC82824, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> ELDER_WORM_SPAWN_EGG = ITEMS.register("elder_worm_spawn_egg",
            () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(ModEntities.ELDER_WORM, 0xC9A66B, 0x5A2E22, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> GOOP_DRIFTER_SPAWN_EGG = ITEMS.register("goop_drifter_spawn_egg",
            () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(ModEntities.GOOP_DRIFTER, 0xF4F1EA, 0x8FB6DC, new Item.Properties()));

    private ModItems() {}

    public static void register(IEventBus modEventBus) {
        com.middlemanagement.gear.GearItems.bootstrap();
        com.middlemanagement.security.Security.bootstrap();
        com.middlemanagement.places.Places.bootstrap();
        com.middlemanagement.gear.CompanyArmor.register(modEventBus);
        ITEMS.register(modEventBus);
    }
}
