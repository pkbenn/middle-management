package com.middlemanagement.gametest;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.ending.TakeoverData;
import com.middlemanagement.ending.TakeoverService;
import com.middlemanagement.npc.GuardEntity;
import com.middlemanagement.registry.ModBlocks;
import com.middlemanagement.registry.ModEntities;
import com.middlemanagement.registry.ModItems;
import com.middlemanagement.worldgen.TowerData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/** Round 12b: the Level 12 ending. Goop Grass, the creep from the towers, and guards turning on animals. */
@GameTestHolder(MiddleManagement.MODID)
@PrefixGameTestTemplate(false)
public final class EndingGameTests {
    private EndingGameTests() {}

    /**
     * A 3x3 patch of grass in the middle of the pad, walled by stone so nothing spreads past the test: the outer ring at
     * y=1 is stone and the floor under everything is stone.
     */
    private static void lawn(GameTestHelper helper) {
        for (int x = 0; x <= 4; x++) {
            for (int z = 0; z <= 4; z++) {
                boolean inner = x >= 1 && x <= 3 && z >= 1 && z <= 3;
                helper.setBlock(new BlockPos(x, 1, z), inner ? Blocks.GRASS_BLOCK : Blocks.STONE);
            }
        }
    }

    private static int goopCount(GameTestHelper helper) {
        int n = 0;
        for (int x = 1; x <= 3; x++) {
            for (int z = 1; z <= 3; z++) {
                if (helper.getBlockState(new BlockPos(x, 1, z)).is(ModBlocks.GOOP_GRASS.get())) n++;
            }
        }
        return n;
    }

    /** Like sculk: it grows from where things die, a little for small things, and Silk Touch is the only way to keep it. */
    @GameTest(template = "test_pad")
    public static void goopGrassGrowsWhenThingsDie(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        lawn(helper);
        helper.setBlock(new BlockPos(2, 1, 2), ModBlocks.GOOP_GRASS.get());
        BlockPos above = helper.absolutePos(new BlockPos(2, 2, 2));
        helper.assertTrue(TakeoverService.grow(level, above, 3, level.getRandom()) == 3, "a charge of 3 turns 3 blocks");
        helper.assertTrue(goopCount(helper) == 4, "the seed plus 3");

        Pig pig = helper.spawn(EntityType.PIG, new BlockPos(2, 2, 2));
        helper.assertTrue(TakeoverService.charge(pig) == 5, "a pig is worth 5 blocks (half its health)");
        pig.kill();
        helper.assertTrue(goopCount(helper) == 9, "a pig dying on it fills the rest of the patch");
        helper.assertTrue(helper.getBlockState(new BlockPos(0, 1, 0)).is(Blocks.STONE), "it never takes stone");

        helper.assertTrue(TakeoverService.grow(level, helper.absolutePos(new BlockPos(2, 2, 2)).offset(40, 0, 0), 10,
                level.getRandom()) == 0, "nothing happens where there's no Goop Grass nearby");

        // Drops: dirt normally, the grass itself with Silk Touch.
        BlockPos grassPos = helper.absolutePos(new BlockPos(2, 1, 2));
        var state = level.getBlockState(grassPos);
        ItemStack shovel = new ItemStack(Items.DIAMOND_SHOVEL);
        List<ItemStack> plain = Block.getDrops(state, level, grassPos, null, null, shovel);
        helper.assertTrue(plain.size() == 1 && plain.get(0).is(Items.DIRT), "without Silk Touch it drops dirt");
        ItemStack silk = new ItemStack(Items.DIAMOND_SHOVEL);
        silk.enchant(level.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(Enchantments.SILK_TOUCH), 1);
        List<ItemStack> kept = Block.getDrops(state, level, grassPos, null, null, silk);
        helper.assertTrue(kept.size() == 1 && kept.get(0).is(ModItems.GOOP_GRASS.get()), "with Silk Touch you keep the Goop Grass");
        helper.succeed();
    }

    /**
     * The creep: bare ground inside a tower's front turns, plants on it die, and covered ground, farmland and far ground
     * don't. Needs the sky open: by default a test is roofed with barriers, which would count as "something built on top".
     */
    @GameTest(template = "test_pad", skyAccess = true)
    public static void takeoverCreepsOverBareGround(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        lawn(helper);
        helper.setBlock(new BlockPos(1, 2, 1), Blocks.SHORT_GRASS);
        helper.setBlock(new BlockPos(3, 1, 1), Blocks.FARMLAND);
        helper.setBlock(new BlockPos(3, 2, 3), Blocks.STONE);          // something built on top
        BlockPos center = helper.absolutePos(new BlockPos(2, 1, 2));

        List<BlockPos> farTower = List.of(center.offset(2000, 0, 0));
        for (int x = 1; x <= 3; x++) {
            for (int z = 1; z <= 3; z++) {
                BlockPos p = helper.absolutePos(new BlockPos(x, 1, z));
                helper.assertFalse(TakeoverService.creepColumn(level, p.getX(), p.getZ(), 100, farTower, level.getRandom(), false),
                        "2,000 blocks from the tower, the front hasn't arrived");
            }
        }
        helper.assertTrue(goopCount(helper) == 0, "nothing turned yet");

        List<BlockPos> tower = List.of(center);
        for (int x = 1; x <= 3; x++) {
            for (int z = 1; z <= 3; z++) {
                BlockPos p = helper.absolutePos(new BlockPos(x, 1, z));
                TakeoverService.creepColumn(level, p.getX(), p.getZ(), 200, tower, level.getRandom(), false);
            }
        }
        helper.assertTrue(goopCount(helper) == 7, "every bare block turned (7 of 9)");
        helper.assertTrue(helper.getBlockState(new BlockPos(1, 2, 1)).isAir(), "the plant on it died");
        helper.assertTrue(helper.getBlockState(new BlockPos(3, 1, 1)).is(Blocks.FARMLAND), "farmland is spared");
        helper.assertTrue(helper.getBlockState(new BlockPos(3, 1, 3)).is(Blocks.GRASS_BLOCK), "ground under a build is spared");

        // The edge is ragged but bounded: veins run at most LEAD blocks ahead, patches hold out at most LAG behind.
        for (int i = 0; i < 400; i++) {
            double angle = i * 0.37;
            int near = 100 - TakeoverService.LAG - 2;
            int far = 100 + TakeoverService.LEAD + 2;
            helper.assertTrue(TakeoverService.insideFront((int) Math.round(Math.cos(angle) * near), (int) Math.round(Math.sin(angle) * near),
                    100, List.of(BlockPos.ZERO)), "well inside the front always turns");
            helper.assertFalse(TakeoverService.insideFront((int) Math.round(Math.cos(angle) * far), (int) Math.round(Math.sin(angle) * far),
                    100, List.of(BlockPos.ZERO)), "well outside it never does");
        }
        helper.succeed();
    }

    /** During the takeover, tower guards hunt animals near the tower. Never pets, never villagers. Before it, never at all. */
    @GameTest(template = "test_pad")
    public static void guardsHuntAnimalsOnlyDuringTakeover(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Cow cow = helper.spawn(EntityType.COW, new BlockPos(1, 1, 1));
        Cow bessie = helper.spawn(EntityType.COW, new BlockPos(2, 1, 1));
        bessie.setCustomName(Component.literal("Bessie"));
        Wolf dog = helper.spawn(EntityType.WOLF, new BlockPos(3, 1, 1));
        dog.setTame(true, false);
        Villager villager = helper.spawn(EntityType.VILLAGER, new BlockPos(1, 1, 3));
        Zombie zombie = helper.spawn(EntityType.ZOMBIE, new BlockPos(2, 1, 3));
        helper.assertTrue(TakeoverService.isQuarry(cow), "a wild cow is fair game");
        helper.assertFalse(TakeoverService.isQuarry(bessie), "a named cow is someone's");
        helper.assertFalse(TakeoverService.isQuarry(dog), "nobody's dog gets shot");
        helper.assertFalse(TakeoverService.isQuarry(villager), "villagers are company property");
        helper.assertFalse(TakeoverService.isQuarry(zombie), "zombies were always targets; this rule is about animals");

        GuardEntity guard = helper.spawn(ModEntities.GUARD.get(), new BlockPos(3, 1, 3));
        guard.setNoAi(true);
        TowerData towers = TowerData.get(level);
        BlockPos origin = helper.absolutePos(BlockPos.ZERO).offset(-3000, 0, 0);
        boolean existed = towers.at(origin) != null;
        TakeoverData data = TakeoverData.get(level.getServer());
        boolean wasActive = data.active;
        boolean wasBegun = data.begun;
        try {
            helper.assertFalse(guard.huntsAnimals(), "a guard with no tower doesn't hunt");
            guard.assignTower(towers.register(origin, 1), 48);
            data.active = false;
            helper.assertFalse(guard.huntsAnimals(), "a tower guard leaves animals alone before the takeover");
            data.active = true;
            helper.assertTrue(guard.huntsAnimals(), "and hunts them during it");
            data.active = false;
            helper.assertFalse(guard.huntsAnimals(), "pausing the takeover calls them off");
        } finally {
            data.active = wasActive;
            data.begun = wasBegun;
            data.setDirty();
            if (!existed) towers.towers().remove(origin);
            towers.setDirty();
            for (var e : List.of(cow, bessie, dog, villager, zombie, guard)) e.discard();
        }
        helper.succeed();
    }

    /** Half the active employees at Level 8 start it too, but nobody is half a crew alone. */
    @GameTest(template = "test_pad")
    public static void halfASeniorCrewIsEnough(GameTestHelper helper) {
        helper.assertFalse(TakeoverService.crewReady(java.util.List.of(11)), "alone, it's Level 12");
        helper.assertTrue(TakeoverService.crewReady(java.util.List.of(8, 3)), "one of two");
        helper.assertFalse(TakeoverService.crewReady(java.util.List.of(8, 3, 5)), "one of three isn't half");
        helper.assertTrue(TakeoverService.crewReady(java.util.List.of(8, 9, 5, 1)), "two of four");
        helper.assertFalse(TakeoverService.crewReady(java.util.List.of(8, 0, 0)), "people who never took the job still count");
        helper.assertFalse(TakeoverService.crewReady(helper.getLevel().getServer()), "an empty server isn't a crew");
        helper.succeed();
    }

    /** Reaching Level 12 starts it, once. */
    @GameTest(template = "test_pad")
    public static void levelTwelveStartsTheTakeover(GameTestHelper helper) {
        TakeoverData data = TakeoverData.get(helper.getLevel().getServer());
        boolean wasActive = data.active;
        boolean wasBegun = data.begun;
        java.util.UUID wasBy = data.by;
        String wasName = data.byName;
        long wasTicks = data.ticks;
        try {
            data.active = false;
            data.begun = false;
            data.by = null;
            data.ticks = 0;
            var player = TestPlayers.mock(helper);
            TakeoverService.begin(player);
            helper.assertTrue(data.active && data.begun, "the first Level 12 starts the takeover");
            helper.assertTrue(player.getUUID().equals(data.by), "and is remembered for it");
            helper.assertTrue(TakeoverService.frontRadius(data) == TakeoverService.START_RADIUS, "the front starts at the tower grounds");
            data.active = false;
            TakeoverService.begin(player);
            helper.assertFalse(data.active, "a second Level 12 doesn't restart a paused takeover");
        } finally {
            data.active = wasActive;
            data.begun = wasBegun;
            data.by = wasBy;
            data.byName = wasName;
            data.ticks = wasTicks;
            data.setDirty();
        }
        helper.succeed();
    }
}
