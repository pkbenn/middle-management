package com.middlemanagement.gametest;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.ending.LivingGoopEntity;
import com.middlemanagement.ending.TakeoverService;
import com.middlemanagement.goop.GoopBlock;
import com.middlemanagement.goopified.Goopified;
import com.middlemanagement.registry.ModBlocks;
import com.middlemanagement.registry.ModEntities;
import com.middlemanagement.registry.ModItems;
import com.middlemanagement.wildlife.Assimilated;
import com.middlemanagement.wildlife.GoopDrifterEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * The person's 0.7.2 ask: a pass over everything added since 0.6.0 and how it gets along with the rest. The broad
 * sweeps (every item, block and entity places, uses, ticks and saves) are in QaGameTests and cover these too; this walks
 * the new creatures and blocks together on one pad.
 */
@GameTestHolder(MiddleManagement.MODID)
@PrefixGameTestTemplate(false)
public final class Since060TourGameTests {
    private Since060TourGameTests() {}

    private static void openPad(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (int x = 0; x <= 4; x++) {
            for (int z = 0; z <= 4; z++) {
                for (int y = 2; y <= 6; y++) level.setBlock(helper.absolutePos(new BlockPos(x, y, z)), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
    }

    /**
     * Every spawn egg added since 0.6.0 hatches what it says, and three seconds later all of them are still alive and
     * peaceable: no goopified mob goes for the villager standing among them, goop animals can't breed, drifters float.
     */
    @GameTest(template = "test_pad", batch = "tour060", timeoutTicks = 120)
    public static void newEggsHatchPeaceableCreatures(GameTestHelper helper) {
        openPad(helper);
        ServerLevel level = helper.getLevel();
        Map<Item, Supplier<? extends EntityType<?>>> eggs = new LinkedHashMap<>();
        eggs.put(ModItems.GOOPIFIED_ZOMBIE_SPAWN_EGG.get(), ModEntities.GOOPIFIED_ZOMBIE);
        eggs.put(ModItems.GOOPIFIED_SKELETON_SPAWN_EGG.get(), ModEntities.GOOPIFIED_SKELETON);
        eggs.put(ModItems.GOOPIFIED_SPIDER_SPAWN_EGG.get(), ModEntities.GOOPIFIED_SPIDER);
        eggs.put(ModItems.GOOPIFIED_CREEPER_SPAWN_EGG.get(), ModEntities.GOOPIFIED_CREEPER);
        eggs.put(ModItems.GOOPIFIED_ENDERMAN_SPAWN_EGG.get(), ModEntities.GOOPIFIED_ENDERMAN);
        eggs.put(ModItems.GOOP_COW_SPAWN_EGG.get(), ModEntities.GOOP_COW);
        eggs.put(ModItems.GOOP_PIG_SPAWN_EGG.get(), ModEntities.GOOP_PIG);
        eggs.put(ModItems.GOOP_SHEEP_SPAWN_EGG.get(), ModEntities.GOOP_SHEEP);
        eggs.put(ModItems.GOOP_CHICKEN_SPAWN_EGG.get(), ModEntities.GOOP_CHICKEN);
        eggs.put(ModItems.GOOP_DRIFTER_SPAWN_EGG.get(), ModEntities.GOOP_DRIFTER);

        List<Mob> hatched = new ArrayList<>();
        int i = 0;
        for (var e : eggs.entrySet()) {
            Item item = e.getKey();
            helper.assertTrue(item instanceof SpawnEggItem, item + " is a spawn egg");
            EntityType<?> type = ((SpawnEggItem) item).getType(new ItemStack(item));
            helper.assertTrue(type == e.getValue().get(), item + " hatches " + e.getValue().get().getDescriptionId() + ", not " + type.getDescriptionId());
            Entity made = helper.spawn(type, new BlockPos(i % 5, 2, i / 5 * 3 + 1));
            helper.assertTrue(made instanceof Mob, type.getDescriptionId() + " is a mob");
            hatched.add((Mob) made);
            i++;
        }
        Villager villager = helper.spawn(EntityType.VILLAGER, new BlockPos(2, 2, 2));
        float villagerHp = villager.getHealth();
        helper.runAfterDelay(60, () -> {
            for (Mob m : hatched) {
                String name = m.getType().getDescriptionId();
                helper.assertTrue(m.isAlive(), name + " is still alive after three seconds");
                if (Goopified.is(m)) helper.assertTrue(m.getTarget() == null, name + " leaves everyone alone, the villager included");
                if (m instanceof Animal a) helper.assertTrue(a instanceof Assimilated.GoopAnimal && !a.canFallInLove(), name + " can't breed");
                if (m instanceof GoopDrifterEntity d) helper.assertTrue(d.isNoGravity(), "drifters float");
                helper.assertFalse(TakeoverService.isPrey(m), name + " isn't food for its own lawn");
                helper.assertFalse(LivingGoopEntity.hunts(m), name + " isn't hunted by living goop");
            }
            helper.assertTrue(villager.isAlive() && villager.getHealth() >= villagerHp, "the villager is unhurt");
            hatched.forEach(Entity::discard);
            villager.discard();
            helper.succeed();
        });
    }

    /** A goopified creeper's burst next to the office and goop blocks from 0.6.0 leaves every one of them standing. */
    @GameTest(template = "test_pad", batch = "tour060")
    public static void goopifiedBurstSparesTheNewBlocks(GameTestHelper helper) {
        openPad(helper);
        ServerLevel level = helper.getLevel();
        Map<BlockPos, BlockState> placed = new LinkedHashMap<>();
        placed.put(new BlockPos(1, 2, 2), ModBlocks.COMPANY_MUG.get().defaultBlockState());
        placed.put(new BlockPos(3, 2, 2), ModBlocks.STAFF_DIRECTORY.get().defaultBlockState());
        placed.put(new BlockPos(2, 2, 1), ModBlocks.GOOP_NEST.get().defaultBlockState());
        placed.put(new BlockPos(2, 2, 3), ModBlocks.GOOP_RESIDUE.get().defaultBlockState());
        placed.put(new BlockPos(1, 2, 1), ModBlocks.GOOP_HUSK.get().defaultBlockState());
        for (var e : placed.entrySet()) level.setBlock(helper.absolutePos(e.getKey()), e.getValue(), Block.UPDATE_ALL);
        Mob creeper = helper.spawn(ModEntities.GOOPIFIED_CREEPER.get(), new BlockPos(2, 2, 2));
        level.explode(creeper, creeper.getX(), creeper.getY(), creeper.getZ(), 3.0F, Level.ExplosionInteraction.MOB);
        for (var e : placed.entrySet()) {
            helper.assertTrue(level.getBlockState(helper.absolutePos(e.getKey())).is(e.getValue().getBlock()),
                    e.getValue().getBlock().getDescriptionId() + " is still there");
        }
        creeper.discard();
        helper.succeed();
    }

    /** How the new creatures sit with the older systems: goop blocks, the lawn's bite, living goop. */
    @GameTest(template = "test_pad", batch = "tour060")
    public static void newCreaturesFitTheOldRules(GameTestHelper helper) {
        openPad(helper);
        Mob goopified = helper.spawn(ModEntities.GOOPIFIED_SKELETON.get(), new BlockPos(1, 2, 1));
        Mob cow = helper.spawn(ModEntities.GOOP_COW.get(), new BlockPos(3, 2, 1));
        Mob drifter = helper.spawn(ModEntities.GOOP_DRIFTER.get(), new BlockPos(2, 3, 3));
        Mob coworker = helper.spawn(ModEntities.COWORKER.get(), new BlockPos(1, 2, 3));
        helper.assertFalse(GoopBlock.canDigest(goopified), "goop blocks leave goopified mobs alone");
        helper.assertTrue(GoopBlock.canDigest(cow), "goop animals still go into a goop block farm");
        helper.assertFalse(TakeoverService.isPrey(coworker), "the lawn never bites a coworker");
        helper.assertFalse(TakeoverService.isQuarry(cow), "tower guards don't shoot goop animals");
        helper.assertTrue(Assimilated.is(drifter) && !TakeoverService.isPrey(drifter), "drifters are the goop's own");
        for (Mob m : List.of(goopified, cow, drifter, coworker)) m.discard();
        helper.succeed();
    }
}
