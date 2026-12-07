package com.middlemanagement.gametest;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.ending.TakeoverData;
import com.middlemanagement.ending.TakeoverService;
import com.middlemanagement.registry.ModBlocks;
import com.middlemanagement.registry.ModEntities;
import com.middlemanagement.wildlife.Assimilated;
import com.middlemanagement.wildlife.GoopChickenEntity;
import com.middlemanagement.wildlife.GoopCowEntity;
import com.middlemanagement.wildlife.GoopDrifterEntity;
import com.middlemanagement.wildlife.GoopNestBlock;
import com.middlemanagement.wildlife.GoopSheepEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/** Round 18: goop wildlife, Create recipes, office incidents, coworkers, departments and the R&amp;D Annex. */
@GameTestHolder(MiddleManagement.MODID)
@PrefixGameTestTemplate(false)
public final class Round18GameTests {
    private Round18GameTests() {}

    private record Saved(boolean active, boolean begun, boolean stalemate, boolean reverting, boolean halted, int peak, long ticks, long expansion) {
        static Saved of(TakeoverData d) {
            return new Saved(d.active, d.begun, d.stalemate, d.reverting, d.halted, d.peakLevel, d.ticks, d.expansionTicks);
        }

        void restore(TakeoverData d) {
            d.active = active;
            d.begun = begun;
            d.stalemate = stalemate;
            d.reverting = reverting;
            d.halted = halted;
            d.peakLevel = peak;
            d.ticks = ticks;
            d.expansionTicks = expansion;
        }
    }

    /** The takeover running (stage TAKEOVER), nothing else set. */
    private static void takeover(TakeoverData d) {
        d.begun = d.stalemate = d.reverting = d.halted = false;
        d.active = true;
        d.peakLevel = 12;
        d.ticks = 0;
    }

    // ---- wildlife --------------------------------------------------------------------------------------------------

    @GameTest(template = "test_pad", batch = "round18")
    public static void farmAnimalsRiseAsGoopAnimals(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        helper.assertTrue(Assimilated.goopVersion(EntityType.COW) == ModEntities.GOOP_COW.get(), "cows rise as goop cows");
        helper.assertTrue(Assimilated.goopVersion(EntityType.CHICKEN) == ModEntities.GOOP_CHICKEN.get(), "chickens too");
        helper.assertTrue(Assimilated.goopVersion(EntityType.VILLAGER) == null && Assimilated.goopVersion(EntityType.WOLF) == null,
                "villagers and wolves never do");
        Cow cow = helper.spawn(EntityType.COW, new BlockPos(1, 2, 1));
        Animal risen = Assimilated.rise(level, cow);
        try {
            helper.assertTrue(risen instanceof GoopCowEntity, "the cow is back, as goop");
            helper.assertTrue(risen.distanceTo(cow) < 0.01, "standing where it fell");
            helper.assertFalse(TakeoverService.isPrey(risen), "the lawn doesn't eat its own");
            helper.assertFalse(TakeoverService.isQuarry(risen), "guards leave goop animals alone");
            helper.assertTrue(TakeoverService.isPrey(cow), "but a plain cow is still prey");
        } finally {
            cow.discard();
            if (risen != null) risen.discard();
        }
        helper.succeed();
    }

    @GameTest(template = "test_pad", batch = "round18")
    public static void goopAnimalsAreNoUseAsLivestock(GameTestHelper helper) {
        GoopCowEntity cow = helper.spawn(ModEntities.GOOP_COW.get(), new BlockPos(1, 2, 1));
        GoopSheepEntity sheep = helper.spawn(ModEntities.GOOP_SHEEP.get(), new BlockPos(3, 2, 1));
        GoopChickenEntity chicken = helper.spawn(ModEntities.GOOP_CHICKEN.get(), new BlockPos(1, 2, 3));
        try {
            helper.assertFalse(cow.isFood(new ItemStack(Items.WHEAT)), "wheat does nothing");
            helper.assertFalse(cow.canFallInLove(), "no breeding");
            helper.assertTrue(cow.getBreedOffspring(helper.getLevel(), cow) == null, "no calves");
            helper.assertTrue(sheep.isSheared() && !sheep.readyForShearing(), "no wool");
            sheep.ate();
            helper.assertTrue(sheep.isSheared(), "and grazing doesn't grow it back");
            chicken.aiStep();
            helper.assertTrue(chicken.eggTime > 1_000_000, "no eggs");
            helper.assertTrue(Assimilated.is(cow) && Assimilated.is(sheep) && Assimilated.is(chicken), "all marked as goop");
        } finally {
            cow.discard();
            sheep.discard();
            chicken.discard();
        }
        helper.succeed();
    }

    @GameTest(template = "test_pad", batch = "round18")
    public static void grazingOnlyTurnsGrassNextToGoop(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TakeoverData d = TakeoverData.get(level.getServer());
        Saved saved = Saved.of(d);
        BlockPos a = helper.absolutePos(new BlockPos(2, 1, 2));
        BlockPos next = a.east();
        BlockPos apart = a.south(2);
        level.setBlock(a, ModBlocks.GOOP_GRASS.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(next, Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(apart, Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
        try {
            takeover(d);
            for (int i = 0; i < 200 && !level.getBlockState(next).is(ModBlocks.GOOP_GRASS.get()); i++) {
                TakeoverService.graze(level, a, level.random);
            }
            helper.assertTrue(level.getBlockState(next).is(ModBlocks.GOOP_GRASS.get()), "grass touching the goop gets grazed");
            for (int i = 0; i < 100; i++) TakeoverService.graze(level, a, level.random);
            helper.assertTrue(level.getBlockState(apart).is(Blocks.GRASS_BLOCK), "grass that doesn't touch goop is left alone");
            d.active = false;
            d.peakLevel = 3;
            level.setBlock(next, Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
            for (int i = 0; i < 100; i++) TakeoverService.graze(level, a, level.random);
            helper.assertTrue(level.getBlockState(next).is(Blocks.GRASS_BLOCK), "before the goop spreads, nothing grazes");
        } finally {
            saved.restore(d);
        }
        helper.succeed();
    }

    @GameTest(template = "test_pad", batch = "round18")
    public static void rottedTreesGrowNestsThatLetDriftersOut(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos trunk = helper.absolutePos(new BlockPos(2, 2, 2));
        for (int y = 0; y < 3; y++) level.setBlock(trunk.above(y), ModBlocks.GOOP_HUSK.get().defaultBlockState(), Block.UPDATE_ALL);
        BlockPos nest = TakeoverService.growNest(level, trunk);
        helper.assertTrue(trunk.above(3).equals(nest), "the nest grows where the crown was: " + nest);
        helper.assertTrue(level.getBlockState(trunk.above(3)).is(ModBlocks.GOOP_NEST.get()), "a Goop Nest");
        helper.assertTrue(TakeoverService.growNest(level, trunk.above(3)) == null, "only on husk");
        GoopDrifterEntity drifter = GoopNestBlock.release(level, nest);
        try {
            helper.assertTrue(drifter != null, "a drifter comes out");
            helper.assertTrue(drifter.isNoGravity(), "and floats");
            helper.assertTrue(Assimilated.is(drifter) && !TakeoverService.isPrey(drifter), "nothing on the lawn hunts it");
        } finally {
            if (drifter != null) drifter.discard();
            for (GoopDrifterEntity d : level.getEntitiesOfClass(GoopDrifterEntity.class, new AABB(nest).inflate(4))) d.discard();
        }
        helper.succeed();
    }

    // ---- Create ----------------------------------------------------------------------------------------------------

    private static final List<String> CREATE_RECIPES = List.of("mixing/enriched_goop", "mixing/liquid_goop",
            "compacting/company_goop_from_blobs", "compacting/company_goop_from_liquid_goop", "compacting/enriched_goop_from_liquid",
            "splashing/goop_grass", "splashing/goop_husk", "crushing/goop_husk", "milling/goop_grass");

    @GameTest(template = "test_pad", batch = "round18")
    public static void createRecipesOnlyLoadWithCreate(GameTestHelper helper) {
        var recipes = helper.getLevel().getServer().getRecipeManager();
        boolean create = ModList.get().isLoaded("create");
        for (String id : CREATE_RECIPES) {
            boolean loaded = recipes.byKey(ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "compat/create/" + id)).isPresent();
            helper.assertTrue(loaded == create, (create ? "loads with Create: " : "stays out without Create: ") + id);
        }
        helper.succeed();
    }
}
