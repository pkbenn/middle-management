package com.middlemanagement.gametest;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.career.ActiveTask;
import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.career.TaskTemplate;
import com.middlemanagement.career.TaskType;
import com.middlemanagement.career.TerminalActions;
import com.middlemanagement.data.OfficeData;
import com.middlemanagement.network.TerminalActionPayload;
import com.middlemanagement.registry.ModItems;
import com.middlemanagement.util.EnglishPlural;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Round 14: task wording and hand-ins, shared kills, Pocket Computer hand-ins. */
@GameTestHolder(MiddleManagement.MODID)
@PrefixGameTestTemplate(false)
public final class TaskQolGameTests {
    private TaskQolGameTests() {}

    @GameTest(template = "test_pad")
    public static void pluralsReadRight(GameTestHelper helper) {
        String[][] mobs = {{"Skeleton", "Skeletons"}, {"Enderman", "Endermen"}, {"Witch", "Witches"}, {"Drowned", "Drowned"},
                {"Wither Skeleton", "Wither Skeletons"}, {"Chicken", "Chickens"}, {"Allay", "Allays"}, {"Silverfish", "Silverfish"},
                {"Wolf", "Wolves"}, {"Magma Cube", "Magma Cubes"}, {"Slime", "Slimes"}};
        String[][] items = {{"Bone", "Bones"}, {"Rotten Flesh", "Rotten Flesh"}, {"Eye of Ender", "Eyes of Ender"},
                {"Totem of Undying", "Totems of Undying"}, {"Compass", "Compasses"}, {"Bookshelf", "Bookshelves"},
                {"Cobblestone", "Cobblestone"}, {"Glass Bottle", "Glass Bottles"}, {"String", "String"}, {"Raw Chicken", "Raw Chicken"},
                {"End Stone Bricks", "End Stone Bricks"}, {"Ancient Debris", "Ancient Debris"}, {"Blaze Rod", "Blaze Rods"},
                {"Glowstone", "Glowstone"}, {"Golden Apple", "Golden Apples"}, {"Sweet Berry", "Sweet Berries"}};
        List<String> wrong = new ArrayList<>();
        for (String[] m : mobs) if (!EnglishPlural.plural(m[0], true).equals(m[1])) wrong.add(m[0] + " -> " + EnglishPlural.plural(m[0], true));
        for (String[] i : items) if (!EnglishPlural.plural(i[0], false).equals(i[1])) wrong.add(i[0] + " -> " + EnglishPlural.plural(i[0], false));
        helper.assertTrue(wrong.isEmpty(), "plurals: " + wrong);
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void killTasksNeverAskForMoreThanTheKillsDrop(GameTestHelper helper) {
        List<String> problems = new ArrayList<>();
        for (Map.Entry<String, TaskTemplate> e : OfficeData.tasks().entrySet()) {
            TaskTemplate t = e.getValue();
            if (t.type() != TaskType.SPECIMEN) continue;
            if (t.target().equals("minecraft:piglin_brute") && !t.deliver().isEmpty()) problems.add(e.getKey() + ": Brutes drop no " + t.deliver());
            // Iron golems drop 3 to 5 ingots each, so theirs may match the kill count; nothing else should ask for more
            // than half a drop per kill.
            boolean golem = t.target().equals("minecraft:iron_golem");
            if (!t.deliver().isEmpty() && t.deliverCount() * (golem ? 1 : 2) > Math.max(2, t.count())) {
                problems.add(e.getKey() + ": kill " + t.count() + " but hand in " + t.deliverCount() + " " + t.deliver());
            }
        }
        helper.assertTrue(problems.isEmpty(), "hand-ins: " + problems);
        helper.succeed();
    }

    /** A kill with a place on it only counts where it says: the test pad is not in the Nether. */
    @GameTest(template = "test_pad", batch = "placed_kills")
    public static void killsWithAPlaceOnlyCountThere(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.mock(helper);
        CareerService.setLevel(player, 2);
        CareerData data = CareerService.get(player);
        ActiveTask anywhere = zombieTask(data);
        String here = "dim:" + helper.getLevel().dimension().location();
        ActiveTask[] placed = new ActiveTask[2];
        String[] where = {here, "dim:minecraft:the_nether"};
        for (int i = 0; i < 2; i++) {
            var t = new TaskTemplate(TaskType.SPECIMEN, 1, 12, "minecraft:zombie", where[i], "", 3, "", 0, false, 10, "");
            placed[i] = ActiveTask.fromTemplate("test_placed" + i, t, "", data.level);
            data.active.add(placed[i]);
        }
        BlockPos spot = helper.absolutePos(new BlockPos(2, 1, 2));
        player.teleportTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
        Zombie zombie = helper.spawn(EntityType.ZOMBIE, new BlockPos(2, 1, 3));
        zombie.hurt(player.damageSources().playerAttack(player), 1000F);
        helper.assertValueEqual(anywhere.progress, 1, "a kill with no place counts anywhere");
        helper.assertValueEqual(placed[0].progress, 1, "a kill in the right place counts");
        helper.assertValueEqual(placed[1].progress, 0, "a kill outside the Nether doesn't count for a Nether task");
        helper.succeed();
    }

    /** A typo in a task file silently drops the task, so every base-game and company id, and every place, has to exist. */
    @GameTest(template = "test_pad")
    public static void everyTaskPointsAtRealThings(GameTestHelper helper) {
        List<String> problems = new ArrayList<>();
        var access = helper.getLevel().registryAccess();
        for (Map.Entry<String, TaskTemplate> e : OfficeData.tasks().entrySet()) {
            TaskTemplate t = e.getValue();
            boolean ours = t.target().startsWith("minecraft:") || t.target().startsWith("middlemanagement:");
            boolean oursToo = t.deliver().isEmpty() || t.deliver().startsWith("minecraft:") || t.deliver().startsWith("middlemanagement:");
            if (ours && oursToo && !CareerService.isPossible(t)) problems.add(e.getKey() + ": " + t.target() + " / " + t.deliver());
            if (!t.title().isEmpty() && t.title().startsWith("middlemanagement.task.q.") && t.type() != TaskType.PAPERWORK
                    && t.type() != TaskType.SPECIMEN && t.type() != TaskType.SURVEY && t.type() != TaskType.SCAN
                    && t.type() != TaskType.OUTREACH && t.type() != TaskType.RAID && t.type() != TaskType.ACQUIRE) {
                problems.add(e.getKey() + ": a " + t.type() + " task can be done without leaving the office");
            }
            String loc = t.location();
            boolean real = true;
            if (loc.startsWith("structure:#")) {
                real = access.registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).getTag(net.minecraft.tags.TagKey.create(
                        net.minecraft.core.registries.Registries.STRUCTURE, net.minecraft.resources.ResourceLocation.parse(loc.substring(11)))).isPresent();
            } else if (loc.startsWith("structure:")) {
                real = access.registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).containsKey(net.minecraft.resources.ResourceLocation.parse(loc.substring(10)));
            } else if (loc.startsWith("#")) {
                real = access.registryOrThrow(net.minecraft.core.registries.Registries.BIOME).getTag(net.minecraft.tags.TagKey.create(
                        net.minecraft.core.registries.Registries.BIOME, net.minecraft.resources.ResourceLocation.parse(loc.substring(1)))).isPresent();
            } else if (loc.startsWith("dim:middlemanagement:")) {
                // The test server doesn't load the company's own dimensions, so check against the two it ships.
                real = loc.equals("dim:middlemanagement:home") || loc.equals("dim:middlemanagement:overtime");
            } else if (loc.startsWith("dim:")) {
                real = helper.getLevel().getServer().getLevel(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,
                        net.minecraft.resources.ResourceLocation.parse(loc.substring(4)))) != null;
            } else if (!loc.isEmpty() && !loc.equals("village") && !loc.startsWith("below:")) {
                real = access.registryOrThrow(net.minecraft.core.registries.Registries.BIOME).containsKey(net.minecraft.resources.ResourceLocation.parse(loc));
            }
            if (!real) problems.add(e.getKey() + ": no such place " + loc);
        }
        helper.assertTrue(problems.isEmpty(), "tasks: " + problems);
        helper.succeed();
    }

    /** A task pays its own amount for the level, a task without one pays the level's rate, and only routine work is timed. */
    @GameTest(template = "test_pad")
    public static void tasksPayTheirOwnAmount(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.mock(helper);
        CareerService.setLevel(player, 5);
        CareerData data = CareerService.get(player);
        List<String> problems = new ArrayList<>();
        for (Map.Entry<String, TaskTemplate> e : OfficeData.tasks().entrySet()) {
            TaskTemplate t = e.getValue();
            if (t.pay().size() != t.maxLevel() - t.minLevel() + 1) problems.add(e.getKey() + ": one pay amount per level, got " + t.pay());
            for (int level = Math.max(3, t.minLevel()); level <= t.maxLevel(); level++) {
                long standard = com.middlemanagement.career.CareerLevels.taskPay(level) * (t.directive() ? 10 : 1);
                // Nothing pays under a third of the level's rate or over four times it.
                if (t.payAt(level) * 3 < standard || t.payAt(level) > standard * 4) problems.add(e.getKey() + " at Level " + level + ": " + t.payAt(level));
            }
        }
        helper.assertTrue(problems.isEmpty(), "pay: " + problems);
        Map.Entry<String, TaskTemplate> priced = OfficeData.tasks().entrySet().stream().filter(e -> !e.getValue().directive() && e.getValue().availableAt(5)).findFirst().orElseThrow();
        ActiveTask a = ActiveTask.fromTemplate(priced.getKey(), priced.getValue(), "", 5);
        helper.assertValueEqual(ActiveTask.load(a.save()).bonus, a.bonus, "the bonus mark survives a save");
        data.active.add(a);
        long before = data.credits;
        CareerService.complete(player, data, a);
        helper.assertValueEqual(data.credits - before, priced.getValue().payAt(5), "a task pays its own amount for Level 5");
        ActiveTask plain = zombieTask(data);
        before = data.credits;
        CareerService.complete(player, data, plain);
        helper.assertValueEqual(data.credits - before, com.middlemanagement.career.CareerLevels.taskPay(5), "a task with no amount pays the level's rate");
        for (int i = 0; i < 40; i++) {
            data.board.clear();
            var hard = new TaskTemplate(TaskType.SPECIMEN, 1, 12, "minecraft:zombie", "", "", 3, "", 0, false, 10, "", "", 2);
            data.board.add(ActiveTask.fromTemplate("test_hard", hard, "", data.level));
            CareerService.markRush(player, data);
            helper.assertValueEqual(data.board.get(0).rushMinutes, 0, "a graded job is never a rush job");
        }
        data.board.clear();
        helper.succeed();
    }

    /** Pike's tooling program: kills and hand-ins earn the tool and its permit, the store opens, and forging returns the permit. */
    @GameTest(template = "test_pad", batch = "tooling")
    public static void toolingProgramEarnsToolAndPermit(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.mock(helper);
        CareerService.setLevel(player, 6);
        CareerData d = CareerService.get(player);
        d.extras.remove(com.middlemanagement.research.Tooling.STEP);
        var shovel = com.middlemanagement.gear.GearItems.GOOP_SHOVEL.get();
        var permit = com.middlemanagement.research.Tooling.permit(0);
        String shovelId = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(shovel).toString();
        d.scanned.remove(shovelId);
        helper.assertTrue(com.middlemanagement.economy.ShopRules.check(shovel, 12, d.scanned) == com.middlemanagement.economy.ShopRules.Verdict.UNEARNED,
                "the store doesn't sell the shovel before its test");
        player.getInventory().clearContent();
        player.getInventory().add(new ItemStack(Items.NETHERITE_SHOVEL));
        player.getInventory().add(new ItemStack(com.middlemanagement.registry.ModItems.COMPANY_ALLOY_BLOCK.get(), 2));
        helper.assertTrue(!com.middlemanagement.research.Tooling.ready(d, player), "hand-ins alone don't pass the test");
        d.extras.putInt(com.middlemanagement.research.Tooling.NAMED + 0, 25);
        com.middlemanagement.research.Tooling.claim(player);
        helper.assertValueEqual(com.middlemanagement.research.Tooling.done(d), 1, "tests passed");
        helper.assertValueEqual(com.middlemanagement.util.ItemMatch.count(player, shovel), 1, "Goop-Forged Shovels");
        helper.assertValueEqual(com.middlemanagement.util.ItemMatch.count(player, permit), 1, "permits");
        helper.assertValueEqual(com.middlemanagement.util.ItemMatch.count(player, Items.NETHERITE_SHOVEL), 0, "the netherite shovel is handed in");
        helper.assertTrue(com.middlemanagement.economy.ShopRules.check(shovel, 12, d.scanned) == com.middlemanagement.economy.ShopRules.Verdict.OK, "and the store sells it now");
        // The smithing table eats its template; the tool hands a fresh permit back.
        shovel.onCraftedBy(new ItemStack(shovel), helper.getLevel(), player);
        helper.assertValueEqual(com.middlemanagement.util.ItemMatch.count(player, permit), 2, "permits after forging one");
        for (String tool : List.of("shovel", "axe", "pickaxe", "sword")) {
            helper.assertTrue(helper.getLevel().getRecipeManager().byKey(net.minecraft.resources.ResourceLocation.parse("middlemanagement:goop_forged_" + tool + "_smithing")).isPresent(),
                    "the " + tool + " recipe loads with its permit");
        }
        // The axe test: a Ravager killed nearby counts.
        var ravager = helper.spawn(EntityType.RAVAGER, new BlockPos(2, 1, 3));
        BlockPos spot = helper.absolutePos(new BlockPos(2, 1, 2));
        player.teleportTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
        ravager.hurt(player.damageSources().playerAttack(player), 1000F);
        helper.assertValueEqual(d.extras.getInt(com.middlemanagement.research.Tooling.NAMED + 0), 1, "Ravagers counted");
        d.extras.remove(com.middlemanagement.research.Tooling.STEP);
        d.extras.remove(com.middlemanagement.research.Tooling.NAMED + 0);
        d.scanned.remove(shovelId);
        helper.succeed();
    }

    private static ActiveTask zombieTask(CareerData data) {
        var t = new TaskTemplate(TaskType.SPECIMEN, 1, 12, "minecraft:zombie", "", "", 3, "minecraft:rotten_flesh", 1, false, 10, "");
        ActiveTask a = ActiveTask.fromTemplate("test_zombies", t, "", data.level);
        data.active.add(a);
        return a;
    }

    @GameTest(template = "test_pad", batch = "shared_kills")
    public static void teammatesNearbyShareKills(GameTestHelper helper) {
        ServerPlayer killer = TestPlayers.mock(helper);
        ServerPlayer mate = TestPlayers.mock(helper);
        ServerPlayer far = TestPlayers.mock(helper);
        for (ServerPlayer p : List.of(killer, mate, far)) CareerService.setLevel(p, 2);
        ActiveTask mine = zombieTask(CareerService.get(killer));
        ActiveTask theirs = zombieTask(CareerService.get(mate));
        ActiveTask distant = zombieTask(CareerService.get(far));
        BlockPos spot = helper.absolutePos(new BlockPos(2, 1, 2));
        killer.teleportTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
        mate.teleportTo(spot.getX() + 10.5, spot.getY(), spot.getZ() + 0.5);
        far.teleportTo(spot.getX() + 300.5, spot.getY(), spot.getZ() + 0.5);
        Zombie zombie = helper.spawn(EntityType.ZOMBIE, new BlockPos(2, 1, 3));
        zombie.hurt(killer.damageSources().playerAttack(killer), 1000F);
        helper.assertTrue(!zombie.isAlive(), "the zombie died");
        helper.assertValueEqual(mine.progress, 1, "the killer's progress");
        helper.assertValueEqual(theirs.progress, 1, "a teammate 10 blocks away shares the kill");
        helper.assertValueEqual(distant.progress, 0, "someone 300 blocks away doesn't");
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void pocketComputerTakesHandIns(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.mock(helper);
        CareerService.setLevel(player, 3);
        CareerData data = CareerService.get(player);
        var supply = new TaskTemplate(TaskType.SUPPLY, 3, 12, "", "", "", 0, "minecraft:oak_log", 4, false, 10, "");
        ActiveTask task = ActiveTask.fromTemplate("test_logs", supply, "", data.level);
        data.active.add(task);
        player.getInventory().clearContent();
        // In a backpack slot, not the hand: the hand gets the pager and then the Pocket Computer below.
        player.getInventory().setItem(20, new ItemStack(Items.OAK_LOG, 4));
        // Empty-handed and away from any desk: nothing happens.
        TerminalActions.handle(player, new TerminalActionPayload(BlockPos.ZERO, TerminalActions.FILE, task.id, 0));
        helper.assertTrue(data.findActive(task.id).isPresent(), "no hand-in without a desk or a Pocket Computer");
        // The plain pager still can't take deliveries.
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.COMPANY_PAGER.get()));
        TerminalActions.handle(player, new TerminalActionPayload(BlockPos.ZERO, TerminalActions.FILE, task.id, 0));
        helper.assertTrue(data.findActive(task.id).isPresent(), "the pager can't take deliveries");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.POCKET_COMPUTER.get()));
        TerminalActions.handle(player, new TerminalActionPayload(BlockPos.ZERO, TerminalActions.FILE, task.id, 0));
        helper.assertTrue(data.findActive(task.id).isEmpty(), "the Pocket Computer files it");
        helper.assertValueEqual(player.getInventory().countItem(Items.OAK_LOG), 0, "and takes the logs");
        helper.succeed();
    }
}
