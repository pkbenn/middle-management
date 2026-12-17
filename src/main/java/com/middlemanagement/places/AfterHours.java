package com.middlemanagement.places;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.registry.ModBlocks;
import com.middlemanagement.registry.ModEntities;
import com.middlemanagement.registry.ModItems;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.storage.loot.LootTable;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Round 29: more to the Overtime and the end of the Hostile Takeover's story. Three things that live in the dark
 * rooms, food and break rooms so nobody starves, an old lab where the goop was first watched being made, Mother Goop
 * from the Mother Pool, and the Cracked Ender Pearl.
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class AfterHours {
    private AfterHours() {}

    /** Loads the fields below, so they register. */
    static void bootstrap() {}

    // ---- blocks -----------------------------------------------------------------------------------------------------

    public static final DeferredBlock<AfterHoursTerminalBlock> AFTER_HOURS_TERMINAL = ModBlocks.BLOCKS.register("after_hours_terminal",
            () -> new AfterHoursTerminalBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(-1.0F, 3600000.0F)
                    .noLootTable().sound(SoundType.METAL).lightLevel(state -> 6)));

    // ---- items ------------------------------------------------------------------------------------------------------

    /** Filled at the Mother Pool. Crafted into Mother Goop, which hands the bucket back. */
    public static final DeferredItem<Item> MOTHER_GOOP_BUCKET = ModItems.ITEMS.registerSimpleItem("mother_goop_bucket",
            new Item.Properties().stacksTo(1).craftRemainder(Items.BUCKET).rarity(Rarity.EPIC));
    public static final DeferredItem<Item> MOTHER_GOOP = ModItems.ITEMS.registerSimpleItem("mother_goop",
            new Item.Properties().stacksTo(16).rarity(Rarity.EPIC));
    public static final DeferredItem<CrackedPearlItem> CRACKED_PEARL = ModItems.ITEMS.registerItem("cracked_ender_pearl",
            p -> new CrackedPearlItem(p.stacksTo(16)));
    public static final DeferredItem<AlmondWaterItem> ALMOND_WATER = ModItems.ITEMS.registerItem("almond_water",
            p -> new AlmondWaterItem(p.stacksTo(16).food(new FoodProperties.Builder().nutrition(4).saturationModifier(0.6F).alwaysEdible().build())));
    public static final DeferredItem<ObservationLogItem> OBSERVATION_LOG = ModItems.ITEMS.registerItem("observation_log",
            p -> new ObservationLogItem(p.stacksTo(1)));

    // ---- who lives in the dark rooms ----------------------------------------------------------------------------------

    public static final Supplier<EntityType<GrinnerEntity>> GRINNER = ModEntities.ENTITIES.register("grinner",
            () -> EntityType.Builder.<GrinnerEntity>of(GrinnerEntity::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.95F).eyeHeight(1.7F).clientTrackingRange(10).build("middlemanagement:grinner"));
    public static final Supplier<EntityType<StrayEntity>> STRAY = ModEntities.ENTITIES.register("stray",
            () -> EntityType.Builder.<StrayEntity>of(StrayEntity::new, MobCategory.MONSTER)
                    .sized(0.6F, 0.7F).eyeHeight(0.5F).clientTrackingRange(10).build("middlemanagement:stray"));
    public static final Supplier<EntityType<TeamBuilderEntity>> TEAM_BUILDER = ModEntities.ENTITIES.register("team_builder",
            () -> EntityType.Builder.<TeamBuilderEntity>of(TeamBuilderEntity::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.95F).eyeHeight(1.62F).clientTrackingRange(10).build("middlemanagement:team_builder"));

    // ---- loot -------------------------------------------------------------------------------------------------------

    public static final ResourceKey<LootTable> LAB_LOOT = ResourceKey.create(Registries.LOOT_TABLE, Places.id("chests/overtime_lab"));

    @SubscribeEvent
    static void onAttributes(EntityAttributeCreationEvent event) {
        event.put(GRINNER.get(), GrinnerEntity.createAttributes().build());
        event.put(STRAY.get(), StrayEntity.createAttributes().build());
        event.put(TEAM_BUILDER.get(), TeamBuilderEntity.createAttributes().build());
    }
}
