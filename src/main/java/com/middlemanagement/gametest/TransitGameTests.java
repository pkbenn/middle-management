package com.middlemanagement.gametest;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerLevels;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.company.Benefits;
import com.middlemanagement.machine.GoopCanisterBlockEntity;
import com.middlemanagement.outreach.TerritoryData;
import com.middlemanagement.reassembler.ReassemblerService;
import com.middlemanagement.registry.ModBlocks;
import com.middlemanagement.registry.ModItems;
import com.middlemanagement.transit.PadService;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

/** Phase 7 checks: Goop-fuelled pads, private codes, the Temporal Reassembler, stacked Life Insurance. */
@GameTestHolder(MiddleManagement.MODID)
@PrefixGameTestTemplate(false)
public final class TransitGameTests {
    private TransitGameTests() {}

    private static BlockPos pad(GameTestHelper helper, BlockPos rel, TerritoryData.Pad template) {
        BlockPos abs = helper.absolutePos(rel);
        helper.setBlock(rel, ModBlocks.TRANSIT_PAD.get());
        ServerLevel level = helper.getLevel();
        TerritoryData.get(level.getServer()).addPad(new TerritoryData.Pad(template.owner(), template.label(), level.dimension(), abs,
                template.free(), template.code()));
        return abs;
    }

    private static TerritoryData.Pad kind(UUID owner, boolean free, String code) {
        return new TerritoryData.Pad(owner, "test", Level.OVERWORLD, BlockPos.ZERO, free, code);
    }

    private static boolean lists(List<PadService.Dest> dests, ResourceKey<Level> dim, BlockPos pos) {
        String id = PadService.id(dim, pos);
        return dests.stream().anyMatch(d -> d.id().equals(id));
    }

    @GameTest(template = "test_pad")
    public static void publicPadBurnsOneGoop(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        UUID owner = UUID.randomUUID();
        BlockPos a = pad(helper, new BlockPos(1, 2, 1), kind(owner, false, null));
        BlockPos b = pad(helper, new BlockPos(3, 2, 3), kind(owner, false, null));
        ServerPlayer player = TestPlayers.mock(helper);
        player.setGameMode(GameType.SURVIVAL);
        player.teleportTo(a.getX() + 0.5, a.getY() + 0.2, a.getZ() + 0.5);

        // No canister: no trip.
        PadService.go(player, a, PadService.id(level.dimension(), b));
        helper.assertTrue(player.blockPosition().distManhattan(a) <= 1, "a public pad without Goop goes nowhere");

        helper.setBlock(new BlockPos(2, 2, 1), ModBlocks.GOOP_CANISTER.get());
        GoopCanisterBlockEntity canister = (GoopCanisterBlockEntity) level.getBlockEntity(helper.absolutePos(new BlockPos(2, 2, 1)));
        ItemStack rest = canister.insertGoop(new ItemStack(ModItems.COMPANY_GOOP.get(), 3), false);
        helper.assertTrue(rest.isEmpty() && canister.goop() == 3, "the canister takes Goop");
        helper.assertTrue(canister.insertGoop(new ItemStack(Items.DIRT), false).getCount() == 1, "and nothing else");
        helper.assertValueEqual(GoopCanisterBlockEntity.around(level, a), 3, "the pad sees the canister next to it");

        PadService.go(player, a, PadService.id(level.dimension(), b));
        helper.assertTrue(player.blockPosition().distManhattan(b) <= 1, "the trip happened, even for a non-employee");
        helper.assertValueEqual(canister.goop(), 2, "one trip, one Goop");
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void companyPadsAreFreeForEmployeesOnly(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos kiosk = pad(helper, new BlockPos(1, 2, 1), kind(null, true, null));
        BlockPos pub = pad(helper, new BlockPos(3, 2, 3), kind(UUID.randomUUID(), false, null));
        ServerPlayer outsider = TestPlayers.mock(helper);
        outsider.setGameMode(GameType.SURVIVAL);
        outsider.teleportTo(kiosk.getX() + 0.5, kiosk.getY() + 0.2, kiosk.getZ() + 0.5);
        helper.assertTrue(PadService.destinations(outsider, level, kiosk).isEmpty(), "outsiders can't use a company pad");
        PadService.go(outsider, kiosk, PadService.id(level.dimension(), pub));
        helper.assertTrue(outsider.blockPosition().distManhattan(kiosk) <= 1, "and can't leave from one");

        ServerPlayer employee = TestPlayers.mock(helper);
        employee.setGameMode(GameType.SURVIVAL);
        CareerService.setLevel(employee, 1);
        employee.teleportTo(kiosk.getX() + 0.5, kiosk.getY() + 0.2, kiosk.getZ() + 0.5);
        helper.assertTrue(lists(PadService.destinations(employee, level, kiosk), level.dimension(), pub), "employees see public pads");
        PadService.go(employee, kiosk, PadService.id(level.dimension(), pub));
        helper.assertTrue(employee.blockPosition().distManhattan(pub) <= 1, "company pads need no Goop");
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void privatePadsNeedTheirCode(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        UUID owner = UUID.randomUUID();
        String code = "QA" + String.format("%06d", Math.abs(owner.hashCode() % 1_000_000));
        BlockPos a = pad(helper, new BlockPos(1, 2, 1), kind(owner, false, code));
        BlockPos b = pad(helper, new BlockPos(3, 2, 3), kind(owner, false, code));
        BlockPos pub = pad(helper, new BlockPos(1, 2, 3), kind(owner, false, null));
        ServerPlayer player = TestPlayers.mock(helper);
        player.teleportTo(a.getX() + 0.5, a.getY() + 0.2, a.getZ() + 0.5);

        helper.assertTrue(PadService.destinations(player, level, a).isEmpty(), "a private pad is locked until you type its code");
        helper.assertFalse(lists(PadService.destinations(player, level, pub), level.dimension(), b), "private pads aren't on the public list");
        PadService.enterCode(player, a, "WRONG99");
        helper.assertTrue(PadService.destinations(player, level, a).isEmpty(), "a wrong code opens nothing");
        PadService.enterCode(player, a, code.toLowerCase());
        List<PadService.Dest> open = PadService.destinations(player, level, a);
        helper.assertTrue(lists(open, level.dimension(), b), "the right code (any case) shows the network");
        helper.assertFalse(lists(open, level.dimension(), pub), "and only the network");
        ServerPlayer owner2 = TestPlayers.mock(helper);
        TerritoryData territory = TerritoryData.get(level.getServer());
        TerritoryData.Pad mine = territory.padAt(level.dimension(), a);
        territory.replacePad(mine, new TerritoryData.Pad(owner2.getUUID(), mine.label(), mine.dim(), mine.pos(), false, code));
        helper.assertTrue(lists(PadService.destinations(owner2, level, a), level.dimension(), b), "the owner never needs to type their own code");
        helper.assertTrue(PadService.clean("abc") == null && PadService.clean("abc-123") == null, "codes are 6-12 letters or digits");
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void reassemblerPricesByDistance(GameTestHelper helper) {
        BlockPos home = BlockPos.ZERO;
        long pay = CareerLevels.taskPay(4);
        long hop = ReassemblerService.price(4, 100, Level.OVERWORLD, home, Level.OVERWORLD, new BlockPos(500, 64, 0));
        helper.assertValueEqual(hop, pay * 1400 / 10000, "500 blocks at L4 = 14% of a task");
        long far = ReassemblerService.price(4, 100, Level.OVERWORLD, home, Level.OVERWORLD, new BlockPos(5000, 64, 0));
        helper.assertTrue(far > hop, "farther costs more");
        long huge = ReassemblerService.price(4, 100, Level.OVERWORLD, home, Level.OVERWORLD, new BlockPos(1_000_000, 64, 0));
        helper.assertValueEqual(huge, pay * 3, "capped at three tasks' pay");
        long nether = ReassemblerService.price(4, 100, Level.OVERWORLD, home, Level.NETHER, new BlockPos(125, 64, 0));
        helper.assertValueEqual(nether, pay * (400 + 2000 + 2500) / 10000, "125 Nether blocks count as 1,000, plus the dimension fee");
        long commuter = ReassemblerService.price(4, Benefits.COMMUTER_PERCENT, Level.OVERWORLD, home, Level.OVERWORLD, new BlockPos(500, 64, 0));
        helper.assertValueEqual(commuter, hop / 2, "Commuter Pass halves it");
        long l12 = ReassemblerService.price(12, 100, Level.OVERWORLD, home, Level.OVERWORLD, new BlockPos(500, 64, 0));
        helper.assertTrue(l12 > hop * 50, "prices follow your pay");

        ServerPlayer player = TestPlayers.mock(helper);
        player.setGameMode(GameType.SURVIVAL);
        CareerService.setLevel(player, 2);
        player.getInventory().add(new ItemStack(ModItems.TEMPORAL_REASSEMBLER.get()));
        ReassemblerService.save(player, "Base");
        CareerData data = CareerService.get(player);
        helper.assertValueEqual(ReassemblerService.spots(data).size(), 0, "licensed from Level 3");
        CareerService.setLevel(player, 4);
        for (int i = 0; i < ReassemblerService.MAX_SPOTS + 2; i++) ReassemblerService.save(player, "Spot " + i);
        helper.assertValueEqual(ReassemblerService.spots(data).size(), ReassemblerService.MAX_SPOTS, "8 saved locations at most");
        helper.assertTrue(ReassemblerService.safeSpot(helper.getLevel(), helper.absolutePos(new BlockPos(2, 2, 2))) != null,
                "an open floor has room to land");
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void lifeInsuranceKeepsEverythingOnce(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.mock(helper);
        player.setGameMode(GameType.SURVIVAL);
        CareerService.setLevel(player, 5);
        CareerData data = CareerService.get(player);
        data.credits = 1_000_000_000L;
        Benefits.buy(player, "life");
        Benefits.buy(player, "life");
        helper.assertValueEqual(Benefits.policies(data), 2, "two policies bought");
        player.getInventory().setItem(5, new ItemStack(Items.DIAMOND, 7));
        player.getInventory().setItem(39, new ItemStack(Items.IRON_HELMET));
        long credits = data.credits;
        // Every mock player joins at world spawn; die on this test's own pad so other tests' drops aren't counted.
        player.moveTo(helper.absoluteVec(new net.minecraft.world.phys.Vec3(2.5, 1, 2.5)));
        player.hurt(helper.getLevel().damageSources().genericKill(), Float.MAX_VALUE);
        helper.assertTrue(player.isDeadOrDying(), "the player died");
        helper.assertTrue(player.getInventory().isEmpty(), "nothing left on the body for graves or the floor");
        helper.assertValueEqual(Benefits.policies(data), 1, "one policy used");
        helper.assertValueEqual(data.credits, credits, "credits are never lost on death");
        helper.assertTrue(helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                player.getBoundingBox().inflate(8)).stream().noneMatch(e -> e.getItem().is(Items.DIAMOND)), "no diamonds dropped");
        Benefits.restore(player, data);
        helper.assertTrue(player.getInventory().getItem(5).is(Items.DIAMOND) && player.getInventory().getItem(5).getCount() == 7,
                "diamonds back in the same slot");
        helper.assertTrue(player.getInventory().getItem(39).is(Items.IRON_HELMET), "armor back on");
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void tasksStayInTheirLevelBand(GameTestHelper helper) {
        java.util.Map<String, com.middlemanagement.career.TaskTemplate> tasks = com.middlemanagement.data.OfficeData.tasks();
        java.util.Set<String> bosses = java.util.Set.of("minecraft:wither", "minecraft:warden", "minecraft:ender_dragon", "minecraft:elder_guardian");
        for (int level = 1; level <= 12; level++) {
            int regular = 0;
            int directives = 0;
            for (var e : tasks.entrySet()) {
                var t = e.getValue();
                if (!t.availableAt(level) || !CareerService.isPossible(t)) continue;
                if (t.directive()) directives++;
                else regular++;
                if (level >= 10) helper.assertTrue(t.minLevel() >= 4, e.getKey() + " is a starter task still offered at Level " + level);
                if (level <= 6) helper.assertFalse(bosses.contains(t.target()), e.getKey() + " sends a Level " + level + " after a boss");
                if (level <= 3) helper.assertFalse(t.type() == com.middlemanagement.career.TaskType.RAID, "no raids at Level " + level);
            }
            helper.assertTrue(regular >= 6, "Level " + level + " has only " + regular + " tasks");
            if (level >= 2) helper.assertTrue(directives >= 2, "Level " + level + " has only " + directives + " directives");
        }
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void countsGrowInsideABand(GameTestHelper helper) {
        var zombies = new com.middlemanagement.career.TaskTemplate(com.middlemanagement.career.TaskType.SPECIMEN, 4, 6, "minecraft:zombie",
                "", "", 8, "minecraft:rotten_flesh", 8, false, 10, "");
        helper.assertValueEqual(com.middlemanagement.career.ActiveTask.fromTemplate("z", zombies, "", 4).count, 8, "base count at the band's first level");
        helper.assertValueEqual(com.middlemanagement.career.ActiveTask.fromTemplate("z", zombies, "", 6).count, 12, "grows 25% a level");
        helper.assertValueEqual(com.middlemanagement.career.ActiveTask.fromTemplate("z", zombies, "", 6).deliverCount, 12, "and so does the delivery");
        var boss = new com.middlemanagement.career.TaskTemplate(com.middlemanagement.career.TaskType.SPECIMEN, 1, 12, "minecraft:wither",
                "", "", 1, "", 0, false, 10, "");
        helper.assertValueEqual(com.middlemanagement.career.ActiveTask.fromTemplate("w", boss, "", 12).count, 1, "one boss stays one boss");
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void endgameItemsCostMoreEarly(GameTestHelper helper) {
        var samples = java.util.Map.<String, com.middlemanagement.economy.SampleEntry>of();
        long elytra = com.middlemanagement.economy.ItemValues.get(Items.ELYTRA);
        long l4 = com.middlemanagement.economy.ShopRules.unitPrice(Items.ELYTRA, 4, elytra, samples);
        long l8 = com.middlemanagement.economy.ShopRules.unitPrice(Items.ELYTRA, 8, elytra, samples);
        long l12 = com.middlemanagement.economy.ShopRules.unitPrice(Items.ELYTRA, 12, elytra, samples);
        double extra = com.middlemanagement.OfficeConfig.premium();
        helper.assertValueEqual(l12, CareerLevels.price(12, elytra, true), "no premium at Level 12");
        helper.assertValueEqual(CareerLevels.price(4, 100_000, true), 175_000L, "valuables carry ProjectE's 1.75x");
        helper.assertValueEqual(CareerLevels.price(4, 100_000, false), 110_000L, "everything else ProjectE's 1.1x");
        helper.assertTrue(Math.abs(l4 - CareerLevels.price(4, elytra, true) * (1 + extra)) <= 1, "Level 4 pays " + (1 + extra) + "x for an elytra: " + l4);
        helper.assertTrue(l4 > l8 && l8 > l12, "the premium shrinks as you rise");
        long diamond = com.middlemanagement.economy.ItemValues.get(Items.DIAMOND);
        helper.assertValueEqual(com.middlemanagement.economy.ShopRules.unitPrice(Items.DIAMOND, 4, diamond, samples), diamond,
                "diamonds stay at value, so one Level 4 task still buys more than one");
        helper.assertTrue(CareerLevels.taskPay(4) > diamond, "a Level 4 task pays more than a diamond");
        helper.assertTrue(com.middlemanagement.economy.ItemValues.get(Items.EMERALD) <= 2048,
                "emeralds are cheap to get from villagers, so they aren't worth a diamond's Goop");
        helper.succeed();
    }
}
