package com.middlemanagement.gametest;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerLevels;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.career.TaskTemplate;
import com.middlemanagement.data.OfficeData;
import com.middlemanagement.economy.ItemValues;
import com.middlemanagement.registry.ModBlocks;
import com.middlemanagement.registry.ModItems;
import com.middlemanagement.worldgen.TowerLayout;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import com.middlemanagement.goop.GoopEvents;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Automated checks that run in a real (headless) Minecraft server: `./gradlew runGameTestServer`.
 * GitHub runs these on every push, so a broken data file or registry shows up before anyone plays.
 */
@GameTestHolder(MiddleManagement.MODID)
@PrefixGameTestTemplate(false)
public final class OfficeGameTests {
    private OfficeGameTests() {}

    @GameTest(template = "test_pad")
    public static void ladderNumbers(GameTestHelper helper) {
        helper.assertValueEqual(CareerLevels.pointsToReach(2), 3, "points to reach level 2");
        helper.assertValueEqual(CareerLevels.pointsToReach(4), 6, "points to reach level 4 (1.5x a level, +1)");
        helper.assertValueEqual(CareerLevels.pointsToReach(8), 24, "points to reach level 8");
        helper.assertValueEqual(CareerLevels.pointsToReach(12), 25, "points to reach level 12 (capped, +1)");
        int total = 0;
        for (int l = 2; l <= CareerLevels.MAX_LEVEL; l++) total += CareerLevels.pointsToReach(l);
        helper.assertValueEqual(total, 172, "task points from hire to Level 12");
        helper.assertValueEqual(CareerLevels.taskPay(2), 0L, "no credits before level 3");
        helper.assertValueEqual(CareerLevels.taskPay(4), 9_000L, "level 4 task pay");
        helper.assertValueEqual(CareerLevels.taskPay(12), 786_432L, "level 12 task pay is a stack and a half of diamonds");
        helper.assertValueEqual(CareerLevels.markupPercent(6, 6), 200, "double at the level it unlocks");
        helper.assertValueEqual(CareerLevels.markupPercent(7, 6), 150, "1.5x a level later");
        helper.assertValueEqual(CareerLevels.markupPercent(8, 6), 100, "base price after that");
        helper.assertValueEqual(CareerLevels.markupPercent(12, 6), 100, "and never less");
        helper.succeed();
    }

    /** Round 9: limits are weekly pools, timed benefits only tick while you're online, and shop Goop is rationed mid-game. */
    @GameTest(template = "test_pad")
    public static void weeklyPoolsAndGoopAllowance(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.mock(helper);
        CareerService.setLevel(player, 5);
        CareerData data = CareerService.get(player);
        data.credits = 1_000_000_000L;
        com.middlemanagement.economy.EconomyService.buy(player, "middlemanagement:company_goop", 448);
        helper.assertValueEqual(player.getInventory().countItem(com.middlemanagement.registry.ModItems.COMPANY_GOOP.get()), 448, "a week's Goop allowance");
        long before = data.credits;
        com.middlemanagement.economy.EconomyService.buy(player, "middlemanagement:goop_block", 1);
        helper.assertValueEqual(data.credits, before, "no more shop Goop this week at Level 5");
        CareerService.setLevel(player, 11);
        com.middlemanagement.economy.EconomyService.buy(player, "middlemanagement:goop_block", 64);
        helper.assertTrue(data.credits < before, "unlimited Goop from Level 11");

        helper.assertValueEqual(CareerLevels.MAX_BANKED_DIRECTIVES, 7, "a week of directives can bank");
        helper.assertValueEqual(CareerService.overtimeAllowance(new CareerData()), 21, "21 overtime boards a week");

        com.middlemanagement.company.Benefits.buy(player, "wellness");
        long until = data.extras.getLong("perk_wellness");
        long now = System.currentTimeMillis();
        helper.assertTrue(Math.abs(until - now - com.middlemanagement.company.Benefits.PLAYED_MS) < 60_000, "10 hours of Wellness");
        com.middlemanagement.company.Benefits.park(data, now);
        helper.assertTrue(!com.middlemanagement.company.Benefits.active(data, "wellness"), "paused while logged off");
        long tomorrow = now + 24L * 60 * 60 * 1000;
        com.middlemanagement.company.Benefits.resume(data, tomorrow);
        helper.assertTrue(Math.abs(data.extras.getLong("perk_wellness") - tomorrow - (until - now)) < 1_000, "the time off didn't count");
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void goopIsABakedPotato(GameTestHelper helper) {
        FoodProperties food = ModItems.COMPANY_GOOP.get().getDefaultInstance().getFoodProperties(null);
        helper.assertTrue(food != null, "Company Goop is edible");
        helper.assertValueEqual(food.nutrition(), 5, "Goop nutrition");
        helper.assertTrue(Math.abs(food.saturation() - 6.0F) < 0.01F, "Goop saturation is 6, got " + food.saturation());
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void datapacksLoaded(GameTestHelper helper) {
        helper.assertTrue(OfficeData.tasks().size() >= 40, "task templates loaded: " + OfficeData.tasks().size());
        for (int level = 2; level <= CareerLevels.MAX_LEVEL; level++) {
            helper.assertTrue(OfficeData.rewardsFor(level).size() >= 3, "rewards for level " + level);
        }
        helper.assertTrue(OfficeData.samples().size() >= 13, "samples loaded: " + OfficeData.samples().size());
        helper.assertValueEqual(ItemValues.get(Items.DIAMOND), 8192L, "diamond value");
        helper.assertValueEqual(ItemValues.get(Items.IRON_INGOT), 256L, "iron value");
        helper.assertValueEqual(ItemValues.get(ModItems.COMPANY_GOOP.get()), 64L, "Goop value");
        helper.assertTrue(ItemValues.all().size() > 900, "priced items: " + ItemValues.all().size());
        // Every level must be able to fill a board of 3 regular tasks in plain vanilla.
        for (int level = 1; level <= CareerLevels.MAX_LEVEL; level++) {
            int possible = 0;
            for (TaskTemplate t : OfficeData.tasks().values()) {
                if (!t.directive() && t.availableAt(level) && CareerService.isPossible(t)) possible++;
            }
            helper.assertTrue(possible >= com.middlemanagement.career.PromotionPerks.boardSize(level), "level " + level + " has only " + possible + " possible tasks");
        }
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void towerBlueprint(GameTestHelper helper) {
        helper.assertValueEqual(TowerLayout.desks(1).size(), 28, "desks on floor 1 (lobby and cafeteria take the rest)");
        helper.assertValueEqual(TowerLayout.desks(2).size(), 44, "desks on an office floor (meeting room takes 4)");
        BlockPos t = TowerLayout.TERMINAL;
        helper.assertTrue(TowerLayout.floorBlock(1, t.getX(), t.getY(), t.getZ()).is(ModBlocks.HIRING_TERMINAL.get()),
                "hiring terminal sits in the lobby");
        for (BlockPos desk : TowerLayout.desks(3)) {
            int dy = desk.getY() - TowerLayout.floorBaseY(3);
            helper.assertTrue(TowerLayout.floorBlock(3, desk.getX(), dy, desk.getZ()).is(ModBlocks.DESK_COMPUTER.get()),
                    "desk computer at " + desk);
        }
        BlockPos reader = new BlockPos(21, TowerLayout.floorBaseY(5) + 2, 22);
        helper.assertTrue(TowerLayout.floorBlock(5, 21, 2, 22).getValue(com.middlemanagement.keycard.KeycardReaderBlock.CLEARANCE) == 5,
                "floor 5 reader asks for clearance 5 at " + reader);
        // Sealed lobby: a clearance-1 reader by the security door, and the public side really is public.
        int sz = TowerLayout.SECURITY_Z;
        helper.assertTrue(TowerLayout.floorBlock(1, 20, 1, sz).is(net.minecraft.world.level.block.Blocks.IRON_DOOR), "security door");
        helper.assertTrue(TowerLayout.floorBlock(1, 21, 2, sz).getValue(com.middlemanagement.keycard.KeycardReaderBlock.CLEARANCE) == 1,
                "security reader takes any employee card");
        helper.assertTrue(!TowerLayout.isSecure(t.getX(), 1, t.getZ(), 5), "reception is public");
        helper.assertTrue(TowerLayout.isSecure(20, 1, sz - 1, 5), "behind the security line needs a card");
        helper.assertTrue(TowerLayout.isSecure(10, TowerLayout.floorBaseY(3) + 1, 35, 5), "upper floors need a card");
        helper.assertTrue(!TowerLayout.isSecure(10, TowerLayout.floorBaseY(7) + 1, 35, 5), "the roof isn't a floor");
        // Cafeteria Goop, the desk pads, the dockyard and fire escape are all on the site.
        int dispensers = 0;
        for (int x = 1; x < TowerLayout.SIZE - 1; x++) {
            for (int z = 1; z < sz; z++) {
                if (TowerLayout.floorBlock(1, x, 1, z).is(ModBlocks.GOOP_DISPENSER.get())) dispensers++;
            }
        }
        helper.assertValueEqual(dispensers, 3, "Goop dispensers in the cafeteria");
        BlockPos pad = TowerLayout.DESK_PAD;
        helper.assertTrue(TowerLayout.floorBlock(1, pad.getX(), pad.getY(), pad.getZ()).is(ModBlocks.DESK_PAD.get()), "lobby desk pad");
        BlockPos floorPad = TowerLayout.FLOOR_DESK_PAD;
        helper.assertTrue(TowerLayout.floorBlock(4, floorPad.getX(), floorPad.getY(), floorPad.getZ()).is(ModBlocks.DESK_PAD.get()), "floor desk pad");
        for (BlockPos landing : TowerLayout.LANDING_PADS) {
            net.minecraft.world.level.block.state.BlockState centre = TowerLayout.siteBlock(2, landing.getX(), 0, landing.getZ());
            helper.assertTrue(centre != null && centre.is(net.minecraft.world.level.block.Blocks.SEA_LANTERN), "landing pad at " + landing);
        }
        net.minecraft.world.level.block.state.BlockState escape = TowerLayout.siteBlock(3, 5, 2, -1);
        helper.assertTrue(escape != null && escape.is(net.minecraft.world.level.block.Blocks.LADDER), "fire escape ladder");
        helper.assertTrue(TowerLayout.siteBlock(3, 30, 2, -2) == null, "the site leaves the world alone outside its attachments");
        // Every desk has a chair to land on.
        for (BlockPos desk : TowerLayout.desks(2)) {
            BlockPos chair = TowerLayout.chairFor(desk);
            helper.assertTrue(TowerLayout.floorBlock(2, chair.getX(), chair.getY() - TowerLayout.floorBaseY(2), chair.getZ())
                    .is(net.minecraft.world.level.block.Blocks.SPRUCE_STAIRS), "chair for desk " + desk);
        }
        helper.succeed();
    }

    @GameTest(template = "test_pad", timeoutTicks = 40)
    public static void goopDigestsMobs(GameTestHelper helper) {
        // A 3 x 3 Goop floor fenced in so the zombie can't wander off it.
        for (int x = 0; x <= 4; x++) {
            for (int z = 0; z <= 4; z++) {
                boolean edge = x == 0 || z == 0 || x == 4 || z == 4;
                helper.setBlock(new BlockPos(x, 1, z), edge ? net.minecraft.world.level.block.Blocks.STONE : ModBlocks.GOOP_BLOCK.get());
                if (edge) helper.setBlock(new BlockPos(x, 2, z), net.minecraft.world.level.block.Blocks.OAK_FENCE);
            }
        }
        Zombie zombie = helper.spawn(EntityType.ZOMBIE, new BlockPos(2, 2, 2));
        long start = helper.getTick();
        helper.succeedWhen(() -> {
            helper.assertTrue(!zombie.isAlive(), "zombie not digested yet");
            // Two hits, plus a few ticks for it to land in the Goop and for the death to register.
            helper.assertTrue(helper.getTick() - start <= 20, "zombie took too long: " + (helper.getTick() - start) + " ticks");
            helper.assertItemEntityPresent(ModItems.GOOP_BLOB.get(), new BlockPos(2, 2, 2), 3.0);
        });
    }

    /** Whoever lands the last hit, a mob that dies on goop leaves only goop: its own loot and loot spawned by hand at its death. */
    @GameTest(template = "test_pad", timeoutTicks = 60)
    public static void anythingDyingOnGoopBecomesGoop(GameTestHelper helper) {
        BlockPos mid = new BlockPos(2, 2, 2);
        for (int x = 1; x <= 3; x++) for (int z = 1; z <= 3; z++) helper.setBlock(new BlockPos(x, 1, z), ModBlocks.GOOP_BLOCK.get());
        var level = helper.getLevel();
        var at = helper.absoluteVec(net.minecraft.world.phys.Vec3.atBottomCenterOf(mid));
        // Loose loot with no death beside it is left alone.
        level.addFreshEntity(new net.minecraft.world.entity.item.ItemEntity(level, at.x, at.y, at.z, new net.minecraft.world.item.ItemStack(Items.EMERALD)));
        helper.assertItemEntityPresent(Items.EMERALD, mid, 2.0);
        // A wither is a boss, so the goop never hurts it: it still pays goop when something else kills it there.
        var wither = helper.spawn(EntityType.WITHER, mid);
        wither.setNoAi(true);
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(GoopEvents.onGoop(wither), "wither is on the goop");
            wither.hurt(level.damageSources().genericKill(), Float.MAX_VALUE);
            helper.assertTrue(!wither.isAlive(), "wither died");
            // What another mod would do in its own death handler: drop its loot straight into the world.
            level.addFreshEntity(new net.minecraft.world.entity.item.ItemEntity(level, at.x, at.y, at.z, new net.minecraft.world.item.ItemStack(Items.DIAMOND, 4)));
        });
        helper.runAfterDelay(40, () -> {
            helper.assertItemEntityNotPresent(Items.NETHER_STAR, mid, 4.0);
            helper.assertItemEntityNotPresent(Items.DIAMOND, mid, 4.0);
            helper.assertItemEntityPresent(ModItems.COMPANY_GOOP.get(), mid, 4.0);
            helper.assertItemEntityPresent(Items.EMERALD, mid, 4.0);
            helper.succeed();
        });
    }

    @GameTest(template = "test_pad")
    public static void goopFarmsScaleWithTheMob(GameTestHelper helper) {
        net.minecraft.server.level.ServerLevel level = helper.getLevel();
        double zombie = GoopEvents.mobValue(EntityType.ZOMBIE.create(level), java.util.List.of(new net.minecraft.world.item.ItemStack(Items.ROTTEN_FLESH)));
        double warden = GoopEvents.mobValue(EntityType.WARDEN.create(level), java.util.List.of());
        double wither = GoopEvents.mobValue(EntityType.WITHER.create(level), java.util.List.of(new net.minecraft.world.item.ItemStack(Items.NETHER_STAR)));
        helper.assertTrue(zombie > 0 && warden > zombie * 50, "warden " + warden + " should be worth far more than zombie " + zombie);
        helper.assertTrue(wither > warden * 5, "wither " + wither + " should be worth far more than warden " + warden);
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void guardBoltsIgnoreArmor(GameTestHelper helper) {
        Zombie zombie = helper.spawn(EntityType.ZOMBIE, new BlockPos(2, 2, 2));
        zombie.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new net.minecraft.world.item.ItemStack(Items.NETHERITE_CHESTPLATE));
        zombie.setItemSlot(net.minecraft.world.entity.EquipmentSlot.LEGS, new net.minecraft.world.item.ItemStack(Items.NETHERITE_LEGGINGS));
        zombie.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(100.0);
        zombie.setHealth(100.0F);
        zombie.hurt(com.middlemanagement.registry.ModDamageTypes.guardBolt(helper.getLevel(), zombie, null), 17.0F);
        helper.assertTrue(Math.abs(zombie.getHealth() - 83.0F) < 0.01F, "netherite should not soften a bolt, health " + zombie.getHealth());
        // Three guards, a shot each every half second: a warden's 500 health lasts about 5 seconds.
        double seconds = 500.0 / (3 * com.middlemanagement.OfficeConfig.guardBoltDamage() * 20.0 / com.middlemanagement.OfficeConfig.guardFireTicks());
        helper.assertTrue(seconds >= 4.0 && seconds <= 6.0, "3 guards kill a warden in " + seconds + " s");
        helper.succeed();
    }

    @GameTest(template = "test_pad", timeoutTicks = 200)
    public static void guardsShootMonsters(GameTestHelper helper) {
        com.middlemanagement.npc.GuardEntity guard = helper.spawn(com.middlemanagement.registry.ModEntities.GUARD.get(), new BlockPos(0, 2, 0));
        // A husk, because it doesn't burn in daylight (burning would look like a hit).
        Zombie zombie = helper.spawn(EntityType.HUSK, new BlockPos(4, 2, 4));
        zombie.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(200.0);
        zombie.setHealth(200.0F);
        helper.succeedWhen(() -> helper.assertTrue(zombie.getHealth() < 200.0F && guard.isAlive(), "guard hasn't shot the zombie yet"));
    }

    @GameTest(template = "test_pad")
    public static void unreadMemoBlocksNewWork(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.mock(helper);
        CareerService.setLevel(player, 3);
        CareerData data = CareerService.get(player);
        data.level = 4;   // memo 4 just arrived
        int before = data.active.size();
        CareerService.accept(player, 0);
        helper.assertValueEqual(data.active.size(), before, "unread memo blocks taking a task");
        com.middlemanagement.career.Inbox.markRead(data, 4);
        CareerService.accept(player, 0);
        helper.assertValueEqual(data.active.size(), before + 1, "read it, task taken");
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void rushJobRunsOutAndSurvivesSave(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.mock(helper);
        CareerService.setLevel(player, 4);
        CareerData data = CareerService.get(player);
        data.board.removeIf(t -> t.type == com.middlemanagement.career.TaskType.PAPERWORK);
        helper.assertTrue(!data.board.isEmpty(), "board has a task");
        data.board.get(0).rushMinutes = 10;
        CareerService.accept(player, 0);
        com.middlemanagement.career.ActiveTask rush = data.active.get(data.active.size() - 1);
        long left = rush.rushLeft();
        helper.assertTrue(left > 9 * 60_000 && left <= 10 * 60_000, "ten minute clock started");
        com.middlemanagement.career.ActiveTask copy = com.middlemanagement.career.ActiveTask.load(rush.save());
        helper.assertTrue(Math.abs(copy.rushLeft() - left) < 5_000, "clock survives a save");
        rush.deadline = System.currentTimeMillis() - 1;
        CareerService.tick(player, data);
        helper.assertTrue(data.findActive(rush.id).isPresent(), "late rush job stays on the desk");
        int points = data.points, level = data.level;
        long credits = data.credits;
        CareerService.complete(player, data, rush);
        helper.assertTrue(data.credits > credits, "late rush job still pays credits");
        helper.assertTrue(data.points == points && data.level == level, "late rush job earns no task credit");
        helper.succeed();
    }

    /** 0.9.5: the second task of a day pays the same as the first at the same grade, and a directive pays ten. */
    @GameTest(template = "test_pad")
    public static void everyTaskOfTheDayPaysTheSame(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.mock(helper);
        CareerService.setLevel(player, 4);
        CareerData data = CareerService.get(player);
        for (int i = 1; i <= 3; i++) {
            com.middlemanagement.career.ActiveTask task = data.board.get(0);
            task.directive = i == 3;
            task.templateId = "test"; // no pay of its own: the level's rate, whatever the board happened to roll
            long before = data.credits;
            CareerService.complete(player, data, task);
            helper.assertValueEqual(data.credits - before, CareerLevels.taskPay(4) * (i == 3 ? 10 : 1), "pay for task " + i);
        }
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void undoLastPurchase(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.mock(helper);
        CareerService.setLevel(player, 4);
        CareerData data = CareerService.get(player);
        data.credits = 1_000_000;
        com.middlemanagement.economy.EconomyService.buy(player, "minecraft:torch", 64);
        helper.assertTrue(data.credits < 1_000_000, "torches cost something");
        helper.assertValueEqual(com.middlemanagement.util.ItemMatch.count(player, "minecraft:torch"), 64, "got 64 torches");
        com.middlemanagement.economy.UndoService.undo(player);
        helper.assertValueEqual(data.credits, 1_000_000L, "credits refunded");
        helper.assertValueEqual(com.middlemanagement.util.ItemMatch.count(player, "minecraft:torch"), 0, "torches returned");
        helper.assertTrue(data.lastTransaction == null, "undo is one-shot");
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void fortifiedTowerIgnoresExplosions(GameTestHelper helper) {
        net.minecraft.server.level.ServerLevel level = helper.getLevel();
        com.middlemanagement.worldgen.TowerData towers = com.middlemanagement.worldgen.TowerData.get(level);
        // A pretend tower whose corner is this test's pad (the 41 x 41 footprint covers it).
        BlockPos origin = helper.absolutePos(new BlockPos(0, 1, 0)).offset(-2, 0, -2);
        com.middlemanagement.worldgen.TowerData.Tower tower = towers.register(origin, 1);
        tower.fortified = true;
        BlockPos block = new BlockPos(2, 2, 2);
        helper.setBlock(block, net.minecraft.world.level.block.Blocks.STONE);
        BlockPos abs = helper.absolutePos(block);
        level.explode(null, abs.getX() + 0.5, abs.getY() + 1.5, abs.getZ() + 0.5, 4.0F, net.minecraft.world.level.Level.ExplosionInteraction.TNT);
        towers.towers().remove(origin);
        helper.assertBlockPresent(net.minecraft.world.level.block.Blocks.STONE, block);
        helper.succeed();
    }

    /** The floors a branch adds after it was hardened (6 to 12) are as hard as the first five. */
    @GameTest(template = "test_pad")
    public static void fortifiedTowerCoversFloorsAddedLater(GameTestHelper helper) {
        var level = helper.getLevel();
        var towers = com.middlemanagement.worldgen.TowerData.get(level);
        int fh = com.middlemanagement.worldgen.TowerLayout.FLOOR_HEIGHT;
        // A pretend tower far below, so this pad sits inside what would be its twelfth floor.
        BlockPos origin = helper.absolutePos(new BlockPos(0, 1, 0)).offset(-2, -11 * fh, -2);
        var tower = towers.register(origin, 5);
        tower.fortified = true;
        BlockPos block = new BlockPos(2, 2, 2);
        helper.setBlock(block, net.minecraft.world.level.block.Blocks.STONE);
        BlockPos abs = helper.absolutePos(block);
        boolean before = tower.contains(abs);
        tower.targetFloors = 12;   // promoted: the building is on its way up
        boolean growing = tower.contains(abs);
        tower.builtFloors = 12;
        level.explode(null, abs.getX() + 0.5, abs.getY() + 1.5, abs.getZ() + 0.5, 4.0F, net.minecraft.world.level.Level.ExplosionInteraction.TNT);
        // Armor on a wall of the twelfth floor, well above the other tests.
        BlockPos high = new BlockPos(origin.getX(), 150, origin.getZ());
        var tall = towers.register(high, 12);
        int dy = 11 * fh + 2;
        BlockPos wall = high.offset(0, dy, 5);
        level.setBlock(wall, com.middlemanagement.worldgen.TowerLayout.shellBlock(0, dy, 5, 12), 2);
        com.middlemanagement.fortify.FortificationService.armorLayer(level, tall, dy);
        boolean armored = level.getBlockState(wall).is(net.minecraft.world.level.block.Blocks.POLISHED_DEEPSLATE);
        level.setBlock(wall, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
        towers.towers().remove(origin);
        towers.towers().remove(high);
        helper.assertFalse(before, "a five-floor branch doesn't reach this high");
        helper.assertTrue(growing, "floors still being built are already covered");
        helper.assertBlockPresent(net.minecraft.world.level.block.Blocks.STONE, block);
        helper.assertTrue(armored, "and the twelfth floor gets its armor");
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void fortifiedTowersGetTheirArmor(GameTestHelper helper) {
        var level = helper.getLevel();
        // Far above the other tests, where nothing else is built.
        BlockPos origin = new BlockPos(helper.absolutePos(BlockPos.ZERO).getX(), 200, helper.absolutePos(BlockPos.ZERO).getZ());
        BlockPos rib = new BlockPos(0, 2, 5), window = new BlockPos(0, 2, 6), changed = new BlockPos(0, 2, 7);
        for (BlockPos p : new BlockPos[]{rib, window}) {
            level.setBlock(origin.offset(p), com.middlemanagement.worldgen.TowerLayout.shellBlock(p.getX(), p.getY(), p.getZ(), 1), 2);
        }
        level.setBlock(origin.offset(changed), net.minecraft.world.level.block.Blocks.GOLD_BLOCK.defaultBlockState(), 2);
        var towers = com.middlemanagement.worldgen.TowerData.get(level);
        var tower = towers.register(origin, 1);
        com.middlemanagement.fortify.FortificationService.armorLayer(level, tower, 2);
        towers.towers().remove(origin);
        boolean ok = level.getBlockState(origin.offset(rib)).is(net.minecraft.world.level.block.Blocks.POLISHED_DEEPSLATE)
                && level.getBlockState(origin.offset(window)).is(net.minecraft.world.level.block.Blocks.GRAY_STAINED_GLASS)
                && level.getBlockState(origin.offset(changed)).is(net.minecraft.world.level.block.Blocks.GOLD_BLOCK);
        for (BlockPos p : new BlockPos[]{rib, window, changed}) level.setBlock(origin.offset(p), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
        helper.assertTrue(ok, "ribs and windows armored, a player's block left alone");
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void recipesPriceUnlistedItems(GameTestHelper helper) {
        // The filing cabinet has no hand-set value: 8 iron ingots + a chest.
        long cabinet = ItemValues.get(ModItems.FILING_CABINET.get());
        long expected = 8 * ItemValues.get(Items.IRON_INGOT) + ItemValues.get(Items.CHEST);
        helper.assertValueEqual(cabinet, expected, "filing cabinet value from its recipe");
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void synthesisFollowsTheStore(GameTestHelper helper) {
        var none = java.util.Set.<String>of();
        for (Item item : new Item[]{Items.IRON_INGOT, Items.DIAMOND, Items.NETHERITE_INGOT}) {
            for (int level = 7; level <= 12; level++) {
                double store = com.middlemanagement.economy.ShopRules.unitPrice(item, level);
                long blobs = com.middlemanagement.machine.SynthesisService.blobCost(item, level, 1, 0);
                helper.assertTrue(blobs >= store * 0.85 * 9 / 64 && blobs < store * 0.85 * 9 / 64 + 1, item + " at " + level + " costs 15% under the store: " + blobs);
            }
        }
        helper.assertValueEqual(com.middlemanagement.machine.SynthesisService.blobCost(Items.DIAMOND, 7, 1, 0), 1_469L, "a diamond at Level 7");
        helper.assertTrue(com.middlemanagement.machine.SynthesisService.canMake(Items.DIAMOND, 7, none), "whatever the store has unlocked");
        helper.assertTrue(!com.middlemanagement.machine.SynthesisService.canMake(Items.IRON_INGOT, 6, none), "not before Level 7");
        helper.assertTrue(!com.middlemanagement.machine.SynthesisService.canMake(Items.ELYTRA, 7, none), "nor what the store hasn't");
        helper.assertTrue(!com.middlemanagement.machine.SynthesisService.canMake(ModItems.COMPANY_GOOP.get(), 12, none), "goop isn't made of goop");
        // Goop bought with credits must never beat the store, or the discount is free money.
        for (int level = 7; level <= 12; level++) {
            double creditsPerBlob = com.middlemanagement.economy.ShopRules.unitPrice(ModItems.COMPANY_GOOP.get(), level) / 9.0;
            double enriched = com.middlemanagement.economy.ShopRules.unitPrice(ModItems.ENRICHED_GOOP.get(), level) / 36.0;
            long blobs = com.middlemanagement.machine.SynthesisService.blobCost(Items.DIAMOND, level, 1, 0);
            helper.assertTrue(blobs * Math.min(creditsPerBlob, enriched) > com.middlemanagement.economy.ShopRules.unitPrice(Items.DIAMOND, level), "bought goop costs more at " + level);
        }
        // Any goop pays, change included.
        ServerPlayer player = TestPlayers.mock(helper);
        player.getInventory().clearContent();
        player.getInventory().add(new net.minecraft.world.item.ItemStack(ModItems.GOOP_BLOB.get(), 5));
        player.getInventory().add(new net.minecraft.world.item.ItemStack(ModItems.ENRICHED_GOOP_BLOCK.get(), 1));
        helper.assertValueEqual(com.middlemanagement.economy.GoopWallet.heldBlobs(player), 329L, "5 blobs + a block of 324");
        helper.assertTrue(com.middlemanagement.economy.GoopWallet.takeBlobs(player, 100), "paid");
        helper.assertValueEqual(com.middlemanagement.economy.GoopWallet.heldBlobs(player), 229L, "change to the blob");
        helper.assertTrue(!com.middlemanagement.economy.GoopWallet.takeBlobs(player, 230), "can't overspend");
        helper.succeed();
    }

    /** Goop put into the Synthesizer by hand or pipe is processed with power, saved, spent first and refunded. */
    @GameTest(template = "test_pad")
    public static void goopAccount(GameTestHelper helper) {
        ServerPlayer owner = TestPlayers.mock(helper);
        ServerPlayer friend = TestPlayers.mock(helper);
        CareerService.setLevel(owner, 7);
        CareerService.setLevel(friend, 7);
        var accounts = com.middlemanagement.economy.GoopAccounts.get(helper.getLevel().getServer());
        BlockPos at = new BlockPos(1, 2, 1);
        helper.setBlock(at, com.middlemanagement.registry.ModBlocks.SYNTHESIZER.get());
        var synth = (com.middlemanagement.machine.SynthesizerBlockEntity) helper.getBlockEntity(at);
        var blocks = new net.minecraft.world.item.ItemStack(ModItems.GOOP_BLOCK.get(), 64);
        helper.assertValueEqual(synth.input.insertItem(0, blocks, false).getCount(), 64, "no owner yet, pipes wait");
        synth.claim(owner);
        synth.claim(friend);
        helper.assertValueEqual(synth.input.insertItem(0, blocks, true).getCount(), 0, "a stack fits");
        helper.assertValueEqual(synth.queued(), 0L, "simulating takes nothing");
        synth.input.insertItem(0, blocks, false);
        var fluid = net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE;
        helper.assertValueEqual(synth.liquid.fill(com.middlemanagement.goop.GoopFluids.goop(8), fluid), 1_000, "a bucket of Liquid Goop");
        helper.assertValueEqual(synth.input.insertItem(0, new net.minecraft.world.item.ItemStack(Items.DIRT), false).getCount(), 1, "goop only");
        helper.assertValueEqual(synth.input.insertItem(0, new net.minecraft.world.item.ItemStack(ModItems.ENRICHED_GOOP_BLOCK.get(), 64), false).getCount(), 17, "pipes wait at the limit");
        friend.getInventory().clearContent();
        friend.getInventory().add(new net.minecraft.world.item.ItemStack(ModItems.GOOP_BLOB.get(), 50));
        friend.getInventory().add(new net.minecraft.world.item.ItemStack(ModItems.GOOP_BLOCK.get(), 2));
        synth.depositAll(friend);
        helper.assertValueEqual(com.middlemanagement.economy.GoopWallet.heldBlobs(friend), 0L, "hands always fit");
        synth.serverTick();
        helper.assertValueEqual(accounts.balance(owner.getUUID()), 0L, "nothing without power");
        while (synth.stored() < 3_000_000) synth.energy.receiveEnergy(40_000, false);
        for (int i = 0; i < 300 && synth.queued() > 0; i++) synth.serverTick();
        long piped = 64 * 81 + 8 * 9 + 47 * 324;
        helper.assertValueEqual(accounts.balance(owner.getUUID()), piped, "pipes pay the owner");
        helper.assertValueEqual(accounts.balance(friend.getUUID()), 212L, "hands pay whoever dropped it in");
        helper.assertTrue(synth.getBlockState().getValue(com.middlemanagement.machine.SynthesizerBlock.LIT), "running");

        // Spent from the account before the inventory, and undo puts it back.
        friend.getInventory().add(new net.minecraft.world.item.ItemStack(ModItems.COMPANY_GOOP.get(), 64));
        long cost = com.middlemanagement.machine.SynthesisService.blobCost(Items.IRON_INGOT, 12, 9, 0); // mock players are creative: Level 12
        helper.assertTrue(cost > 212 && cost < 212 + 576, "test needs a price between the two, got " + cost);
        com.middlemanagement.machine.SynthesisService.synthesize(friend, synth, "minecraft:iron_ingot", 9);
        helper.assertValueEqual(friend.getInventory().countItem(Items.IRON_INGOT), 9, "made");
        helper.assertValueEqual(accounts.balance(friend.getUUID()), 0L, "account first");
        helper.assertValueEqual(com.middlemanagement.economy.GoopWallet.heldBlobs(friend), 212 + 576 - cost, "the rest from the inventory");
        com.middlemanagement.economy.UndoService.undo(friend);
        helper.assertValueEqual(accounts.balance(friend.getUUID()), cost, "undo refunds the account");

        // Breaking it mid-job loses nothing.
        synth.input.insertItem(0, new net.minecraft.world.item.ItemStack(ModItems.COMPANY_GOOP.get(), 10), false);
        helper.setBlock(at, net.minecraft.world.level.block.Blocks.AIR);
        helper.assertValueEqual(accounts.balance(owner.getUUID()), piped + 90, "still paid");
        helper.succeed();
    }

    /** The one-time 0.9.5 store reset: scans go once, new ones stay. */
    @GameTest(template = "test_pad")
    public static void storeResetsOnce(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.mock(helper);
        CareerData data = CareerService.get(player);
        data.scanned.add("othermod:thing");
        data.credits = 500;
        var login = new net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent(player);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(login);
        helper.assertTrue(data.scanned.contains("othermod:thing"), "already reset, scans stay");
        data.extras.remove("storeReset");
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(login);
        helper.assertTrue(data.scanned.isEmpty() && data.credits == 500, "scans cleared, credits kept");
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void speederTakesFuel(GameTestHelper helper) {
        com.middlemanagement.vehicle.SpeederEntity speeder = helper.spawn(com.middlemanagement.registry.ModEntities.SPEEDER.get(), new BlockPos(2, 3, 2));
        ServerPlayer player = TestPlayers.mock(helper);
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL); // mock players start in creative, which pours for free
        player.getInventory().add(new net.minecraft.world.item.ItemStack(ModItems.COMPANY_GOOP.get(), 20));
        player.getInventory().add(new net.minecraft.world.item.ItemStack(ModItems.ENRICHED_GOOP.get(), 1));
        helper.assertValueEqual(speeder.refuel(player, "goop", false), 1, "+1 pours one Goop");
        helper.assertValueEqual(speeder.fuel(), com.middlemanagement.vehicle.SpeederEntity.GOOP_FUEL, "one Goop = 90 seconds of flight");
        speeder.refuel(player, "enriched", false);
        speeder.refuel(player, "goop", true);
        helper.assertValueEqual(speeder.fuel(), com.middlemanagement.vehicle.SpeederEntity.MAX_FUEL, "FILL tops the tank up to 15 minutes");
        helper.assertValueEqual(player.getInventory().countItem(ModItems.COMPANY_GOOP.get()), 15, "1:30 + Enriched 7:30 + 4 Goop 6:00 = 15:00, so 5 Goop used");
        helper.assertValueEqual(com.middlemanagement.vehicle.SpeederEntity.MAX_FUEL, 20 * 60 * 15, "one tank = 15 minutes");
        helper.assertTrue(!speeder.hurt(helper.getLevel().damageSources().generic(), 1000F), "speeders can't be damaged");
        helper.succeed();
    }

    /** Company items the store never sells: story items, cash, quest rewards, building blocks of the towers, loose goop. */
    private static final java.util.Set<String> NOT_SOLD = java.util.Set.of(
            "after_hours_terminal", "branch_charter", "community_liaison_pin", "company_card", "company_parcel",
            "desk_computer", "desk_pad", "dosimeter_badge", "enlistment_terminal", "enriched_goop_bucket", "eotm_plaque",
            "exit_door", "falsified_expense_report", "field_drone", "forging_permit_axe", "forging_permit_pickaxe",
            "forging_permit_shovel", "forging_permit_sword", "frequent_flyer_card", "goop_blob", "goop_bucket",
            "goop_dispenser", "goop_grass", "goop_husk", "goop_nest", "goop_portal", "goop_residue", "goop_shard",
            "guard_bolt", "guard_contract", "hazmat_badge", "hiring_terminal", "home_office_bond", "home_record",
            "interoffice_package", "key_to_the_village", "keycard", "lifeblood_serum", "lifeblood_vial", "module_career_ladder", "module_executive_flight",
            "module_fast_track", "module_golden_parachute", "module_hazard_pay", "module_liability_shield",
            "module_night_shift", "module_rebreather", "module_risk_assessment", "module_upward_mobility",
            "noise_cancelling_headphones", "observation_log", "pale_wheat", "partial_lifeblood_vial", "partnership_charter", "pink_slip",
            "staff_directory", "tenure_goop",
            "union_card", "uplink", "world_seed");

    @GameTest(template = "test_pad")
    public static void storeLevels(GameTestHelper helper) {
        var none = java.util.Set.<String>of();
        var ok = com.middlemanagement.economy.ShopRules.Verdict.OK;
        var gated = com.middlemanagement.economy.ShopRules.Verdict.GATED;
        java.util.Map<Item, Integer> anchors = java.util.Map.of(Items.IRON_INGOT, 3, Items.DIAMOND, 6, Items.GOLD_INGOT, 7,
                Items.NETHERITE_INGOT, 7, Items.ELYTRA, 8, Items.SHULKER_SHELL, 8, Items.TOTEM_OF_UNDYING, 9, Items.NETHER_STAR, 10, Items.DRAGON_EGG, 12);
        java.util.Map<Item, Integer> food = java.util.Map.of(Items.POTATO, 3, Items.BEEF, 3, Items.APPLE, 5, Items.MELON, 5,
                Items.BREAD, 5, Items.BAKED_POTATO, 7, Items.COOKED_BEEF, 7, Items.DRIED_KELP_BLOCK, 7);
        food.forEach((item, level) -> helper.assertValueEqual(com.middlemanagement.economy.ShopTable.get(item).level(), level, item + "'s level"));
        for (Item block : java.util.List.of(Items.STONE, Items.DIRT, Items.OAK_PLANKS, Items.GLASS, Items.CYAN_STAINED_GLASS)) {
            helper.assertValueEqual(com.middlemanagement.economy.ShopTable.get(block).base(), 10 * ItemValues.get(block), block + " costs ten times its value");
        }
        helper.assertValueEqual(com.middlemanagement.economy.ShopTable.get(Items.QUARTZ_BLOCK).base(), ItemValues.get(Items.QUARTZ_BLOCK), "quartz doesn't");
        helper.assertValueEqual(com.middlemanagement.economy.ShopTable.get(Items.EMERALD_ORE).base(), 16_384L, "emerald ore costs an emerald");
        anchors.forEach((item, level) -> {
            helper.assertValueEqual(com.middlemanagement.economy.ShopRules.check(item, level, none), ok, item + " at " + level);
            var before = com.middlemanagement.economy.ShopRules.check(item, level - 1, none);
            helper.assertTrue(before == (level == 3 ? com.middlemanagement.economy.ShopRules.Verdict.NO_SHOP : gated), item + " not at " + (level - 1) + ": " + before);
        });
        helper.assertValueEqual(com.middlemanagement.economy.ShopRules.unitPrice(Items.DIAMOND, 6), 16_384L, "a new diamond is 2x");
        helper.assertValueEqual(com.middlemanagement.economy.ShopRules.unitPrice(Items.DIAMOND, 8), 8_192L, "and 1x two levels on");
        long star = com.middlemanagement.economy.ShopTable.get(Items.NETHER_STAR).base();
        helper.assertValueEqual(com.middlemanagement.economy.ShopRules.unitPrice(Items.NETHER_STAR, 10), 4 * star, "ultra-rares start at 4x");
        helper.assertValueEqual(com.middlemanagement.economy.ShopRules.unitPrice(Items.NETHER_STAR, 12), 2 * star, "and stop at 2x");
        // Every item is placed on purpose: a new one fails here until it has a shop_level tag or is listed as not sold.
        java.util.List<String> wrong = new java.util.ArrayList<>();
        for (Item item : net.minecraft.core.registries.BuiltInRegistries.ITEM) {
            var id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item);
            int tags = 0;
            for (var tag : com.middlemanagement.registry.ModTags.SHOP_LEVELS) if (item.builtInRegistryHolder().is(tag)) tags++;
            if (tags > 1) wrong.add(id + " is in " + tags + " levels");
            if (tags == 1 && com.middlemanagement.economy.ShopTable.get(item) == null) wrong.add(id + " has a level but no price");
            if (id.getNamespace().equals("middlemanagement") && !id.getPath().endsWith("_spawn_egg")
                    && (tags == 1) == NOT_SOLD.contains(id.getPath())) wrong.add(id + " needs a level or a place on NOT_SOLD");
        }
        helper.assertTrue(wrong.isEmpty(), "store lists: " + wrong);
        helper.succeed();
    }

    /** Mob drops pay goop, never credits, and never enough to buy the same drops back. */
    @GameTest(template = "test_pad")
    public static void mobDropsPayGoop(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.mock(helper);
        CareerService.setLevel(player, 12);
        CareerData data = CareerService.get(player);
        long credits = data.credits;
        var samples = com.middlemanagement.economy.EconomyService.sampleMap();
        for (var entry : samples.values()) {
            Item item = com.middlemanagement.util.ItemMatch.displayStack(entry.item()).getItem();
            long pay = com.middlemanagement.economy.EconomyService.lotBlobs(entry, ItemValues.get(item));
            for (int level = 7; level <= 12; level++) {
                long back = com.middlemanagement.machine.SynthesisService.blobCost(item, level, entry.lot(), 0);
                helper.assertTrue(pay < back, entry.item() + " pays " + pay + " blobs and costs " + back + " at " + level);
            }
        }
        player.getInventory().clearContent();
        player.getInventory().add(new net.minecraft.world.item.ItemStack(Items.ENDER_PEARL, 16));
        player.getInventory().add(new net.minecraft.world.item.ItemStack(Items.ENDER_PEARL, 16));
        com.middlemanagement.economy.EconomyService.sellSample(player, "minecraft:ender_pearl");
        com.middlemanagement.economy.EconomyService.sellSample(player, "minecraft:ender_pearl");
        long lot = com.middlemanagement.economy.EconomyService.lotBlobs(samples.get("minecraft:ender_pearl"), ItemValues.get(Items.ENDER_PEARL));
        helper.assertValueEqual(com.middlemanagement.economy.GoopWallet.heldBlobs(player), 3 * lot, "the first lot pays double");
        // Gunpowder comes out of a crusher as easily as out of a creeper: only a kill pays.
        player.getInventory().add(new net.minecraft.world.item.ItemStack(Items.GUNPOWDER, 16));
        com.middlemanagement.economy.EconomyService.sellSample(player, "minecraft:gunpowder");
        helper.assertValueEqual(player.getInventory().countItem(Items.GUNPOWDER), 16, "loose gunpowder is refused");
        helper.assertTrue(!com.middlemanagement.upkeep.DropBoxBlockEntity.accepts(new net.minecraft.world.item.ItemStack(Items.GUNPOWDER)), "by the Drop Box too");
        helper.assertTrue(com.middlemanagement.economy.EconomyService.deposit(player, samples.get("minecraft:gunpowder"), 16), "Direct Deposit takes it");
        helper.assertValueEqual(data.credits, credits, "no credits for any of it");
        helper.succeed();
    }

    /**
     * Round 13 bug: a promotion moves your desk up a floor while the old desk's reward screen is still open, and the
     * "Choose" click from that old desk was thrown away. The pick must work from there, and the item must arrive.
     */
    @GameTest(template = "test_pad")
    public static void rewardPickWorksFromAMovedDesk(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.mock(helper);
        CareerService.setLevel(player, 1);
        CareerData data = CareerService.get(player);
        CareerService.addPoints(player, data, data.pointsForNextLevel());
        helper.assertValueEqual(data.level, 2, "promoted");
        helper.assertTrue(!data.pendingRewards.isEmpty(), "a reward to choose");
        var choice = data.pendingRewards.get(0).get(0);
        // The desk the player was sitting at, which is no longer theirs.
        helper.setBlock(new BlockPos(2, 1, 3), ModBlocks.DESK_COMPUTER.get());
        BlockPos oldDesk = helper.absolutePos(new BlockPos(2, 1, 3));
        BlockPos stand = helper.absolutePos(new BlockPos(2, 1, 2));
        player.moveTo(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5);
        player.getInventory().clearContent();
        com.middlemanagement.career.TerminalActions.handle(player,
                new com.middlemanagement.network.TerminalActionPayload(oldDesk, com.middlemanagement.career.TerminalActions.PICK_REWARD, "", 0));
        helper.assertTrue(data.pendingRewards.isEmpty(), "the pick went through from the old desk");
        if (choice.isCredits()) {
            helper.assertTrue(data.credits > 0, "credits paid");
        } else {
            var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse(choice.item()));
            helper.assertTrue(player.getInventory().countItem(item) >= Math.min(choice.count(), item.getDefaultMaxStackSize() * 36),
                    "the chosen reward is in the inventory: " + choice.count() + " " + choice.item());
        }
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void hireAndPromote(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.mock(helper);
        CareerService.setLevel(player, 1);
        CareerData data = CareerService.get(player);
        helper.assertTrue(data.hired, "hired");
        helper.assertValueEqual(data.board.size(), CareerLevels.BOARD_SIZE, "board filled");
        CareerService.addPoints(player, data, 4);
        helper.assertValueEqual(data.level, 2, "promoted to level 2 after 4 points");
        helper.assertTrue(!data.pendingRewards.isEmpty(), "promotion reward waiting");
        CareerService.pickReward(player, 0);
        helper.assertTrue(data.pendingRewards.isEmpty(), "reward taken");
        // Keycard: printed at level 1, behind the career level after a promotion until the terminal raises it.
        helper.assertValueEqual(com.middlemanagement.keycard.KeycardService.clearance(player), 1, "new hire's card is level 1");
        helper.assertValueEqual(data.shopLevel(), 1, "shop follows the card");
        com.middlemanagement.keycard.KeycardService.serviceAtTerminal(player);
        helper.assertValueEqual(com.middlemanagement.keycard.KeycardService.clearance(player), 2, "terminal raised the card");
        // A reprint voids the old card.
        int oldSerial = data.keycardSerial;
        com.middlemanagement.keycard.KeycardService.issue(player, data);
        helper.assertTrue(data.keycardSerial == oldSerial + 1, "reprint bumps the serial");
        helper.succeed();
    }

    @GameTest(template = "test_pad", timeoutTicks = 400)
    public static void cargoShipLandsAndTransitSwitches(GameTestHelper helper) {
        net.minecraft.server.level.ServerLevel level = helper.getLevel();
        net.minecraft.world.phys.Vec3 pad = net.minecraft.world.phys.Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(1, 2, 1)));
        com.middlemanagement.transit.CargoShipEntity ship = com.middlemanagement.registry.ModEntities.CARGO_SHIP.get().create(level);
        ship.setRoute(pad, new net.minecraft.world.phys.Vec3(1, 0, 0), pad.y + 4);
        ship.moveTo(pad.x + 6, pad.y + 4, pad.z, 0, 0);
        // The ship starts 6 blocks out, which can be the next chunk over, outside the chunks the test server keeps
        // ticking. Then it never moves and the test times out (it failed that way once, on the v0.6.0 release run).
        net.minecraft.world.level.ChunkPos shipChunk = new net.minecraft.world.level.ChunkPos(ship.blockPosition());
        boolean wasForced = level.getForcedChunks().contains(shipChunk.toLong());
        level.setChunkForced(shipChunk.x, shipChunk.z, true);
        level.addFreshEntity(ship);
        helper.assertTrue(!ship.hurt(level.damageSources().generic(), 1000F), "ships can't be hurt");
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(ship.phase() == com.middlemanagement.transit.CargoShipEntity.Phase.DOCKED
                        && ship.position().distanceTo(pad) < 0.2, "ship docked: " + ship.phase() + " at " + ship.position()))
                .thenExecute(() -> com.middlemanagement.transit.TransitService.setEnabled(level.getServer(), false))
                .thenWaitUntil(() -> helper.assertTrue(ship.isRemoved(), "transit off sends ships away"))
                .thenExecute(() -> com.middlemanagement.transit.TransitService.setEnabled(level.getServer(), true))
                .thenExecute(() -> {
                    if (!wasForced) level.setChunkForced(shipChunk.x, shipChunk.z, false);
                })
                .thenSucceed();
    }

    @GameTest(template = "test_pad")
    public static void locatorAndJammer(GameTestHelper helper) {
        net.minecraft.server.level.ServerLevel level = helper.getLevel();
        ServerPlayer viewer = TestPlayers.mock(helper);
        ServerPlayer target = TestPlayers.mock(helper);
        BlockPos home = helper.absolutePos(new BlockPos(0, 2, 0));
        BlockPos away = helper.absolutePos(new BlockPos(2, 2, 2));
        viewer.teleportTo(level, home.getX() + 0.5, home.getY(), home.getZ() + 0.5, 0, 0);
        target.teleportTo(level, away.getX() + 0.5, away.getY(), away.getZ() + 0.5, 90, 0);
        net.minecraft.world.level.GameType mode = viewer.gameMode.getGameModeForPlayer();

        CareerService.setLevel(viewer, 8);
        CareerData data = CareerService.get(viewer);
        data.credits = 1_000_000;
        helper.assertTrue(com.middlemanagement.tracking.LocatorService.locate(viewer, target) == null, "locator is locked below level 9");
        CareerService.setLevel(viewer, 9);
        long credits = data.credits;
        var found = com.middlemanagement.tracking.LocatorService.locate(viewer, target);
        helper.assertTrue(found != null && !found.jammed() && found.x() == away.getX() && found.y() == away.getY() && found.z() == away.getZ(),
                "locate finds the target");
        helper.assertValueEqual(credits - data.credits, (long) com.middlemanagement.OfficeConfig.locateCost(), "locate is charged");
        helper.assertValueEqual(found.map().length, com.middlemanagement.network.LocateResultPayload.MAP_SIZE
                * com.middlemanagement.network.LocateResultPayload.MAP_SIZE, "locate sends a map");
        helper.assertTrue(com.middlemanagement.tracking.LocatorService.locate(viewer, viewer) == null, "can't locate yourself");

        // A powered jammer next to the target: 1, 1, 1 and no view.
        BlockPos jam = helper.absolutePos(new BlockPos(1, 2, 1));
        level.setBlock(jam, ModBlocks.SIGNAL_JAMMER.get().defaultBlockState(), net.minecraft.world.level.block.Block.UPDATE_ALL);
        var jammer = (com.middlemanagement.tracking.SignalJammerBlockEntity) level.getBlockEntity(jam);
        helper.assertTrue(jammer != null, "jammer has a block entity");
        helper.assertTrue(!com.middlemanagement.tracking.JammerService.isJammed(target), "an empty jammer does nothing");
        jammer.serverTick();
        helper.assertTrue(!jammer.running(), "no power, not running");
        jammer.addGoop(1);
        helper.assertTrue(jammer.fuel() == com.middlemanagement.OfficeConfig.jammerTicksPerGoop(), "one Goop fuels the jammer");
        helper.assertTrue(jammer.input.insertItem(0, new net.minecraft.world.item.ItemStack(Items.DIAMOND), true).getCount() == 1,
                "jammer takes nothing but Goop");
        jammer.serverTick();
        helper.assertTrue(jammer.running(), "powered jammer runs");
        helper.assertTrue(com.middlemanagement.tracking.JammerService.isJammed(target), "target is jammed");
        var spoofed = com.middlemanagement.tracking.LocatorService.locate(viewer, target);
        helper.assertTrue(spoofed != null && spoofed.jammed() && spoofed.x() == 1 && spoofed.y() == 1 && spoofed.z() == 1
                && spoofed.map().length == 0, "jammed locate shows 1, 1, 1");
        credits = data.credits;
        helper.assertTrue(!com.middlemanagement.tracking.LocatorService.startView(viewer, target), "view refused while jammed");
        helper.assertValueEqual(data.credits, credits, "a refused view is free");
        // Out of range: a jammer 121+ blocks away doesn't cover the target.
        BlockPos far = away.offset(com.middlemanagement.OfficeConfig.jammerRadius() + 1, 0, 0);
        helper.assertTrue(!com.middlemanagement.tracking.JammerService.isJammed(level, far), "jammer reach ends at its radius");

        // Jammer gone: the view connects, and ending it puts the viewer back.
        level.removeBlock(jam, false);
        helper.assertTrue(!com.middlemanagement.tracking.JammerService.isJammed(target), "jammer removed");
        helper.assertTrue(com.middlemanagement.tracking.LocatorService.startView(viewer, target), "view starts");
        helper.assertValueEqual(credits - data.credits, (long) com.middlemanagement.OfficeConfig.viewCost(), "view is charged");
        helper.assertTrue(viewer.gameMode.getGameModeForPlayer() == net.minecraft.world.level.GameType.SPECTATOR, "viewer is a spectator");
        helper.assertTrue(viewer.position().distanceTo(target.position()) < 0.5, "viewer moved to the target");
        com.middlemanagement.tracking.LocatorService.endView(viewer, null);
        helper.assertTrue(!com.middlemanagement.tracking.LocatorService.viewing(viewer), "view over");
        helper.assertTrue(viewer.gameMode.getGameModeForPlayer() == mode, "game mode restored");
        helper.assertTrue(viewer.position().distanceTo(net.minecraft.world.phys.Vec3.atBottomCenterOf(home)) < 0.01, "viewer is back home");
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void upkeepRepairTenureDropBoxAndLastDeath(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.mock(helper);
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL); // creative repairs for free
        CareerService.setLevel(player, 9);
        CareerData data = CareerService.get(player);
        helper.assertValueEqual(data.board.size(), 4, "the Level 8 board of 4 starts on promotion day");
        var goop = com.middlemanagement.registry.ModItems.GOOP_BLOCK.get();

        // Maintenance Desk: a worn-out netherite pickaxe is ~128 Goop, paid from Goop Blocks with change back.
        net.minecraft.world.item.ItemStack pick = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.NETHERITE_PICKAXE);
        pick.setDamageValue(pick.getMaxDamage() - 1);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, pick);
        player.getInventory().add(new net.minecraft.world.item.ItemStack(goop, 15));
        int cost = com.middlemanagement.upkeep.MaintenanceDeskBlock.cost(player.getMainHandItem());
        helper.assertTrue(cost >= 120 && cost <= 130, "netherite pickaxe repair costs ~128 Goop, got " + cost);
        helper.assertTrue(com.middlemanagement.upkeep.MaintenanceDeskBlock.repair(player, player.getMainHandItem(), BlockPos.ZERO), "repaired");
        helper.assertValueEqual(player.getMainHandItem().getDamageValue(), 0, "good as new");
        helper.assertValueEqual(com.middlemanagement.economy.GoopWallet.held(player), 135L - cost, "paid with Goop Blocks, change returned");

        // Tenure Goop: Synthesizer from Level 9 at 4,096 Goop; the anvil result is unbreakable.
        var tenure = com.middlemanagement.registry.ModItems.TENURE_GOOP.get();
        helper.assertTrue(com.middlemanagement.machine.SynthesisService.canMake(tenure, 9, java.util.Set.of()), "Tenure Goop at Level 9");
        helper.assertTrue(!com.middlemanagement.machine.SynthesisService.canMake(tenure, 8, java.util.Set.of()), "not at Level 8");
        helper.assertValueEqual(com.middlemanagement.machine.SynthesisService.blobCost(tenure, 9, 1, com.middlemanagement.economy.ItemValues.get(tenure)), 4096L * 9, "4,096 Goop");
        net.minecraft.world.item.ItemStack sword = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_SWORD);
        sword.setDamageValue(100);
        net.minecraft.world.item.ItemStack forever = com.middlemanagement.upkeep.TenureGoop.tenured(sword);
        helper.assertTrue(forever.has(net.minecraft.core.component.DataComponents.UNBREAKABLE) && forever.getDamageValue() == 0, "tenured");
        helper.assertTrue(com.middlemanagement.upkeep.TenureGoop.tenured(forever).isEmpty(), "can't tenure twice");

        // Drop box: takes only drops the company buys and sells them to its owner.
        java.util.Map.Entry<String, com.middlemanagement.economy.SampleEntry> sample =
                com.middlemanagement.economy.EconomyService.sampleMap().entrySet().iterator().next();
        net.minecraft.world.item.Item drop = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse(sample.getKey()));
        BlockPos at = new BlockPos(1, 2, 1);
        helper.setBlock(at, com.middlemanagement.registry.ModBlocks.DROP_BOX.get());
        var box = (com.middlemanagement.upkeep.DropBoxBlockEntity) helper.getBlockEntity(at);
        box.setOwner(player);
        helper.assertValueEqual(box.insert(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIRT, 8), false).getCount(), 8, "refuses dirt");
        helper.assertValueEqual(box.insert(new net.minecraft.world.item.ItemStack(drop, sample.getValue().lot()), false).getCount(), 0, "takes a lot of " + sample.getKey());
        long before = com.middlemanagement.economy.GoopWallet.heldBlobs(player);
        box.sellTo(player);
        helper.assertTrue(com.middlemanagement.economy.GoopWallet.heldBlobs(player) > before, "the lot paid goop");
        helper.assertValueEqual(box.total(), 0, "box emptied");

        // Last Known Position: first trip each day is free.
        player.setLastDeathLocation(java.util.Optional.of(net.minecraft.core.GlobalPos.of(player.level().dimension(), helper.absolutePos(new BlockPos(1, 2, 3)))));
        var view = com.middlemanagement.reassembler.ReassemblerService.view(player).getCompound("death");
        helper.assertTrue(view.getBoolean("free") && view.getLong("cost") == 0, "free trip to where you died");
        data.extras.putLong("deathTripDay", com.middlemanagement.util.Days.realDay() + 1);
        view = com.middlemanagement.reassembler.ReassemblerService.view(player).getCompound("death");
        helper.assertTrue(!view.getBoolean("free") && view.getLong("cost") > 0, "second trip costs credits");
        helper.succeed();
    }
}
