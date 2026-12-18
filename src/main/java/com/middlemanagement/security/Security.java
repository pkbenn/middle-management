package com.middlemanagement.security;

import com.middlemanagement.registry.ModBlockEntities;
import com.middlemanagement.registry.ModBlocks;
import com.middlemanagement.registry.ModItems;
import java.util.function.Supplier;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DoubleHighBlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Base security (round 26). Company Alloy blocks take obsidian's time to mine with a diamond pickaxe and shrug off
 * any explosion; Enriched ones take twice as long. Glass versions match. A Company Door opens only for an Access Card
 * linked to it. The Harmony Projector stops deaths and explosions round it while it has power. Getting in: the
 * Override Tablet (hacks a door open), Alloy Solvent (eats company blocks), the Demolition Charge (levels everything),
 * and the Energy Siphon and Severance Pulse, which starve a projector.
 */
public final class Security {
    /** Obsidian's hardness: about 9.4 s with a diamond pickaxe. */
    public static final float ALLOY_HARDNESS = 50F, ENRICHED_HARDNESS = 100F;
    /** Bedrock-class blast resistance: no explosion in the game moves it. */
    public static final float BLAST = 3_600_000F;

    private static BlockBehaviour.Properties alloy(float hardness, boolean glass) {
        BlockBehaviour.Properties p = BlockBehaviour.Properties.of().mapColor(MapColor.QUARTZ).strength(hardness, BLAST)
                .requiresCorrectToolForDrops().sound(glass ? SoundType.GLASS : SoundType.METAL).pushReaction(PushReaction.BLOCK);
        return glass ? p.noOcclusion().isViewBlocking((s, l, pos) -> false).isSuffocating((s, l, pos) -> false)
                .isRedstoneConductor((s, l, pos) -> false).isValidSpawn((s, l, pos, t) -> false) : p;
    }

    public static final DeferredBlock<Block> ENRICHED_ALLOY_BLOCK = ModBlocks.BLOCKS.register("enriched_company_alloy_block",
            () -> new Block(alloy(ENRICHED_HARDNESS, false).mapColor(MapColor.COLOR_LIGHT_BLUE)));
    public static final DeferredBlock<TransparentBlock> ALLOY_GLASS = ModBlocks.BLOCKS.register("company_alloy_glass",
            () -> new TransparentBlock(alloy(ALLOY_HARDNESS, true)));
    public static final DeferredBlock<TransparentBlock> ENRICHED_ALLOY_GLASS = ModBlocks.BLOCKS.register("enriched_company_alloy_glass",
            () -> new TransparentBlock(alloy(ENRICHED_HARDNESS, true).mapColor(MapColor.COLOR_LIGHT_BLUE)));
    public static final DeferredBlock<CompanyDoorBlock> COMPANY_DOOR = ModBlocks.BLOCKS.register("company_door",
            () -> new CompanyDoorBlock(alloy(ALLOY_HARDNESS, false).noOcclusion().pushReaction(PushReaction.BLOCK)));
    public static final DeferredBlock<HarmonyProjectorBlock> HARMONY_PROJECTOR = ModBlocks.BLOCKS.register("harmony_projector",
            () -> new HarmonyProjectorBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE).strength(ALLOY_HARDNESS, BLAST)
                    .requiresCorrectToolForDrops().sound(SoundType.METAL).noOcclusion()
                    .lightLevel(s -> s.getValue(HarmonyProjectorBlock.ACTIVE) ? 12 : 2)));
    public static final DeferredBlock<DemolitionChargeBlock> DEMOLITION_CHARGE = ModBlocks.BLOCKS.register("demolition_charge",
            () -> new DemolitionChargeBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED).strength(2F, 6F)
                    .sound(SoundType.METAL).lightLevel(s -> s.getValue(DemolitionChargeBlock.COUNT) > 0 ? 10 : 0)));

    public static final DeferredItem<BlockItem> ENRICHED_ALLOY_BLOCK_ITEM = ModItems.ITEMS.registerSimpleBlockItem("enriched_company_alloy_block", ENRICHED_ALLOY_BLOCK);
    public static final DeferredItem<BlockItem> ALLOY_GLASS_ITEM = ModItems.ITEMS.registerSimpleBlockItem("company_alloy_glass", ALLOY_GLASS);
    public static final DeferredItem<BlockItem> ENRICHED_ALLOY_GLASS_ITEM = ModItems.ITEMS.registerSimpleBlockItem("enriched_company_alloy_glass", ENRICHED_ALLOY_GLASS);
    public static final DeferredItem<DoubleHighBlockItem> COMPANY_DOOR_ITEM = ModItems.ITEMS.registerItem("company_door",
            p -> new DoubleHighBlockItem(COMPANY_DOOR.get(), new Item.Properties()));
    public static final DeferredItem<BlockItem> HARMONY_PROJECTOR_ITEM = ModItems.ITEMS.registerSimpleBlockItem("harmony_projector", HARMONY_PROJECTOR,
            new Item.Properties().rarity(Rarity.RARE));
    public static final DeferredItem<BlockItem> DEMOLITION_CHARGE_ITEM = ModItems.ITEMS.registerSimpleBlockItem("demolition_charge", DEMOLITION_CHARGE,
            new Item.Properties().rarity(Rarity.RARE));
    public static final DeferredItem<AccessCardItem> ACCESS_CARD = ModItems.ITEMS.registerItem("access_card",
            p -> new AccessCardItem(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<OverrideTabletItem> OVERRIDE_TABLET = ModItems.ITEMS.registerItem("override_tablet",
            p -> new OverrideTabletItem(new Item.Properties().durability(OverrideTabletItem.USES).rarity(Rarity.RARE)));
    public static final DeferredItem<AlloySolventItem> ALLOY_SOLVENT = ModItems.ITEMS.registerItem("alloy_solvent",
            p -> new AlloySolventItem(new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON)));

    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<CompanyDoorBlockEntity>> DOOR_BE = ModBlockEntities.BLOCK_ENTITIES.register("company_door",
            () -> BlockEntityType.Builder.of(CompanyDoorBlockEntity::new, COMPANY_DOOR.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<HarmonyProjectorBlockEntity>> PROJECTOR_BE = ModBlockEntities.BLOCK_ENTITIES.register("harmony_projector",
            () -> BlockEntityType.Builder.of(HarmonyProjectorBlockEntity::new, HARMONY_PROJECTOR.get()).build(null));

    private Security() {}

    /** Loads the fields above, so they register. */
    public static void bootstrap() {}
}
