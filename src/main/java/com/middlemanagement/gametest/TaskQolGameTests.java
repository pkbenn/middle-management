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
        var supply = new TaskTemplate(TaskType.SUPPLY, 1, 12, "", "", "", 0, "minecraft:oak_log", 4, false, 10, "");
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
