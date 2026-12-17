package com.middlemanagement.places;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.registry.ModBlocks;
import com.middlemanagement.registry.ModEntities;
import com.middlemanagement.registry.ModItems;
import com.mojang.serialization.MapCodec;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DoubleHighBlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.storage.loot.LootTable;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Round 27: two places to go. The Unpaid Overtime is the rooms behind the office: endless, humming, the same for
 * everyone, ten kinds of wrong (an open-plan office, a pasture at dusk, pool rooms, parking, flooded break rooms, a
 * records wing, emergency stairwells, company housing, overgrowth and cubicles). Home is where the company came from:
 * a grey world under a low red sun, dead seas of spent goop, and ruined branches with their vaults still locked.
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class Places {
    public static final ResourceKey<Level> OVERTIME = ResourceKey.create(Registries.DIMENSION, id("overtime"));
    public static final ResourceKey<Level> HOME = ResourceKey.create(Registries.DIMENSION, id("home"));

    public static final DeferredRegister<MapCodec<? extends ChunkGenerator>> GENERATORS = DeferredRegister.create(Registries.CHUNK_GENERATOR, MiddleManagement.MODID);
    public static final DeferredRegister<MapCodec<? extends BiomeSource>> BIOME_SOURCES = DeferredRegister.create(Registries.BIOME_SOURCE, MiddleManagement.MODID);
    public static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, MiddleManagement.MODID);
    public static final DeferredRegister<com.mojang.serialization.MapCodec<? extends net.neoforged.neoforge.common.loot.IGlobalLootModifier>> LOOT_MODIFIERS =
            DeferredRegister.create(net.neoforged.neoforge.registries.NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, MiddleManagement.MODID);

    static {
        GENERATORS.register("overtime", () -> OvertimeChunkGenerator.CODEC);
        LOOT_MODIFIERS.register("pack_loot", () -> PackLootModifier.CODEC);
        BIOME_SOURCES.register("overtime_zones", () -> ZoneBiomeSource.CODEC);
    }

    public static final Supplier<RuinedBranchFeature> RUINED_BRANCH = FEATURES.register("ruined_branch",
            () -> new RuinedBranchFeature(NoneFeatureConfiguration.CODEC));
    public static final Supplier<HomeLandmarks> HOME_LANDMARKS = FEATURES.register("home_landmarks",
            () -> new HomeLandmarks(NoneFeatureConfiguration.CODEC));
    public static final Supplier<RecruitmentHallFeature> RECRUITMENT_HALL = FEATURES.register("recruitment_hall",
            () -> new RecruitmentHallFeature(NoneFeatureConfiguration.CODEC));
    public static final Supplier<MotherPoolFeature> MOTHER_POOL = FEATURES.register("mother_pool",
            () -> new MotherPoolFeature(NoneFeatureConfiguration.CODEC));
    public static final Supplier<GoopHamletFeature> GOOP_HAMLET = FEATURES.register("goop_hamlet",
            () -> new GoopHamletFeature(NoneFeatureConfiguration.CODEC));

    // ---- blocks you can only find in the Overtime (and take home) ------------------------------------------------------

    private static BlockBehaviour.Properties soft(MapColor color) {
        return BlockBehaviour.Properties.of().mapColor(color).strength(1.0F, 3.0F);
    }

    public static final DeferredBlock<Block> WALLPAPER = ModBlocks.BLOCKS.register("overtime_wallpaper",
            () -> new Block(soft(MapColor.COLOR_YELLOW).sound(SoundType.WOOL)));
    public static final DeferredBlock<Block> DAMP_CARPET = ModBlocks.BLOCKS.register("damp_carpet",
            () -> new Block(soft(MapColor.TERRACOTTA_YELLOW).sound(SoundType.WOOL)));
    public static final DeferredBlock<Block> CEILING_TILE = ModBlocks.BLOCKS.register("acoustic_ceiling_tile",
            () -> new Block(soft(MapColor.SAND).sound(SoundType.STONE)));
    public static final DeferredBlock<Block> FLUORESCENT_PANEL = ModBlocks.BLOCKS.register("fluorescent_panel",
            () -> new Block(soft(MapColor.SNOW).sound(SoundType.GLASS).lightLevel(s -> 15)));
    public static final DeferredBlock<ExitDoorBlock> EXIT_DOOR = ModBlocks.BLOCKS.register("exit_door",
            () -> new ExitDoorBlock(BlockSetType.IRON, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED)
                    .strength(3.0F, 6.0F).sound(SoundType.METAL).noOcclusion().lightLevel(s -> 7)));

    public static final DeferredBlock<EnlistmentTerminalBlock> ENLISTMENT_TERMINAL = ModBlocks.BLOCKS.register("enlistment_terminal",
            () -> new EnlistmentTerminalBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(-1.0F, 3600000.0F)
                    .noLootTable().sound(SoundType.METAL).lightLevel(state -> 5)));
    public static final DeferredBlock<PaleCropBlock> PALE_CROP = ModBlocks.BLOCKS.register("pale_wheat",
            () -> new PaleCropBlock(BlockBehaviour.Properties.of().mapColor(MapColor.SNOW).noCollission().randomTicks().instabreak()
                    .sound(SoundType.CROP).pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)));
    public static final DeferredItem<net.minecraft.world.item.ItemNameBlockItem> PALE_SEEDS = ModItems.ITEMS.registerItem("pale_seeds",
            p -> new net.minecraft.world.item.ItemNameBlockItem(PALE_CROP.get(), p));
    public static final DeferredItem<Item> PALE_BULB = ModItems.ITEMS.registerSimpleItem("pale_bulb",
            new Item.Properties().food(new net.minecraft.world.food.FoodProperties.Builder().nutrition(4).saturationModifier(0.1F).build()));
    public static final DeferredItem<CompanyCardItem> COMPANY_CARD = ModItems.ITEMS.registerItem("company_card",
            p -> new CompanyCardItem(p.stacksTo(1).rarity(Rarity.RARE)));
    public static final DeferredItem<BlockItem> WALLPAPER_ITEM = ModItems.ITEMS.registerSimpleBlockItem("overtime_wallpaper", WALLPAPER);
    public static final DeferredItem<BlockItem> DAMP_CARPET_ITEM = ModItems.ITEMS.registerSimpleBlockItem("damp_carpet", DAMP_CARPET);
    public static final DeferredItem<BlockItem> CEILING_TILE_ITEM = ModItems.ITEMS.registerSimpleBlockItem("acoustic_ceiling_tile", CEILING_TILE);
    public static final DeferredItem<BlockItem> FLUORESCENT_PANEL_ITEM = ModItems.ITEMS.registerSimpleBlockItem("fluorescent_panel", FLUORESCENT_PANEL);
    public static final DeferredItem<DoubleHighBlockItem> EXIT_DOOR_ITEM = ModItems.ITEMS.registerItem("exit_door",
            p -> new DoubleHighBlockItem(EXIT_DOOR.get(), new Item.Properties().rarity(Rarity.UNCOMMON)));

    // ---- items --------------------------------------------------------------------------------------------------------

    public static final DeferredItem<OvertimeSlipItem> OVERTIME_SLIP = ModItems.ITEMS.registerItem("overtime_slip",
            p -> new OvertimeSlipItem(new Item.Properties().stacksTo(16)));
    public static final DeferredItem<ExitFinderItem> CUSTODIANS_KEYRING = ModItems.ITEMS.registerItem("custodians_keyring",
            p -> new ExitFinderItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON), false));
    public static final DeferredItem<ExitFinderItem> FLOOR_PLAN = ModItems.ITEMS.registerItem("floor_plan",
            p -> new ExitFinderItem(new Item.Properties().stacksTo(16), true));
    public static final DeferredItem<HomeTransferItem> HOME_TRANSFER = ModItems.ITEMS.registerItem("home_transfer",
            p -> new HomeTransferItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));
    public static final DeferredItem<Item> HOME_OFFICE_BOND = ModItems.ITEMS.registerSimpleItem("home_office_bond",
            new Item.Properties().stacksTo(16).rarity(Rarity.RARE));
    public static final DeferredItem<HomeRecordItem> HOME_RECORD = ModItems.ITEMS.registerItem("home_record",
            p -> new HomeRecordItem(new Item.Properties().stacksTo(1)));

    // ---- who you meet ---------------------------------------------------------------------------------------------

    public static final Supplier<EntityType<NightCustodianEntity>> NIGHT_CUSTODIAN = ModEntities.ENTITIES.register("night_custodian",
            () -> EntityType.Builder.<NightCustodianEntity>of(NightCustodianEntity::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.95F).eyeHeight(1.62F).clientTrackingRange(10).build("middlemanagement:night_custodian"));
    public static final Supplier<EntityType<LastShareholderEntity>> LAST_SHAREHOLDER = ModEntities.ENTITIES.register("last_shareholder",
            () -> EntityType.Builder.<LastShareholderEntity>of(LastShareholderEntity::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.95F).eyeHeight(1.62F).clientTrackingRange(12).build("middlemanagement:last_shareholder"));
    public static final Supplier<EntityType<GoopVillagerEntity>> GOOP_VILLAGER = ModEntities.ENTITIES.register("goop_villager",
            () -> EntityType.Builder.<GoopVillagerEntity>of(GoopVillagerEntity::new, MobCategory.MISC)
                    .sized(0.6F, 1.95F).eyeHeight(1.62F).clientTrackingRange(10).build("middlemanagement:goop_villager"));

    // ---- loot -------------------------------------------------------------------------------------------------------

    public static final ResourceKey<LootTable> LOST_PROPERTY = loot("chests/overtime_lost_property");
    public static final ResourceKey<LootTable> RECORDS_LOOT = loot("chests/overtime_records");
    public static final ResourceKey<LootTable> HOUSING_LOOT = loot("chests/overtime_housing");
    public static final ResourceKey<LootTable> HOME_VAULT = loot("chests/home_vault");
    public static final ResourceKey<LootTable> HOME_ARCHIVE = loot("chests/home_archive");
    public static final ResourceKey<LootTable> HOME_HAMLET = loot("chests/home_hamlet");
    public static final ResourceKey<LootTable> HOME_CABIN = loot("chests/home_cabin");
    public static final ResourceKey<LootTable> HOME_FRONT = loot("chests/home_front");
    public static final ResourceKey<LootTable> HOME_BREACH = loot("chests/home_breach");
    public static final ResourceKey<LootTable> HOME_HALL = loot("chests/home_hall");

    private static ResourceKey<LootTable> loot(String path) {
        return ResourceKey.create(Registries.LOOT_TABLE, id(path));
    }

    static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, path);
    }

    private Places() {}

    /** Loads the fields above, so they register. */
    public static void bootstrap() {}

    public static void register(IEventBus modEventBus) {
        GENERATORS.register(modEventBus);
        BIOME_SOURCES.register(modEventBus);
        FEATURES.register(modEventBus);
        LOOT_MODIFIERS.register(modEventBus);
    }

    @SubscribeEvent
    static void onAttributes(EntityAttributeCreationEvent event) {
        event.put(NIGHT_CUSTODIAN.get(), NightCustodianEntity.createAttributes().build());
        event.put(LAST_SHAREHOLDER.get(), LastShareholderEntity.createAttributes().build());
        event.put(GOOP_VILLAGER.get(), GoopVillagerEntity.createAttributes().build());
    }

    public static boolean isPlace(ResourceKey<Level> dim) {
        return dim == OVERTIME || dim == HOME;
    }
}
