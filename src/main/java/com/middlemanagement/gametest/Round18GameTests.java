package com.middlemanagement.gametest;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerLevels;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.ending.LivingGoopEntity;
import com.middlemanagement.department.AnnexLayout;
import com.middlemanagement.department.AnnexService;
import com.middlemanagement.department.Department;
import com.middlemanagement.department.DepartmentService;
import com.middlemanagement.office.CoworkerData;
import com.middlemanagement.office.CoworkerEntity;
import com.middlemanagement.office.CoworkerService;
import com.middlemanagement.office.IncidentService;
import com.middlemanagement.office.InterofficePackageItem;
import com.middlemanagement.registry.ModItems;
import com.middlemanagement.worldgen.TowerData;
import com.middlemanagement.worldgen.TowerLayout;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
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
import java.util.UUID;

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

    // ---- office incidents ------------------------------------------------------------------------------------------

    /** A stand-in tower beside the test pad, on file only for the length of one test. */
    private static BlockPos fakeTower(GameTestHelper helper) {
        BlockPos origin = helper.absolutePos(BlockPos.ZERO).offset(-20, -1, -20);
        TowerData.get(helper.getLevel()).register(origin, 3);
        return origin;
    }

    private static void dropTower(GameTestHelper helper, BlockPos origin) {
        IncidentService.stop(helper.getLevel(), origin);
        TowerData.get(helper.getLevel()).towers().remove(origin);
    }

    private static ServerPlayer employee(GameTestHelper helper, int level) {
        ServerPlayer p = TestPlayers.mock(helper);
        CareerData d = CareerService.get(p);
        d.hired = true;
        d.level = level;
        return p;
    }

    @GameTest(template = "test_pad", batch = "round18")
    public static void incidentsPayAShareOfAnAssignment(GameTestHelper helper) {
        ServerPlayer p = employee(helper, 6);
        CareerData d = CareerService.get(p);
        long before = d.credits;
        long paid = IncidentService.reward(p, IncidentService.REWARD, "breach");
        helper.assertTrue(paid > 0 && paid == Math.round(CareerLevels.taskPay(6) * IncidentService.REWARD), "a quarter of a Level 6 assignment: " + paid);
        helper.assertTrue(d.credits == before + paid, "into the account");
        d.level = 1;
        helper.assertTrue(IncidentService.reward(p, IncidentService.REWARD, "drill") == 0, "no credits before Level 3");
        helper.assertTrue(p.getInventory().countItem(ModItems.COMPANY_GOOP.get()) >= 2, "goop instead");
        helper.succeed();
    }

    @GameTest(template = "test_pad", batch = "round18")
    public static void breachCountsWhoHelpedAndKnowsWhenItsOver(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = fakeTower(helper);
        try {
            IncidentService.Active a = IncidentService.fileForTests(level, origin, IncidentService.Kind.BREACH, 2000);
            List<UUID> ids = IncidentService.spawnBreach(level, List.of(helper.absolutePos(new BlockPos(1, 2, 1)), helper.absolutePos(new BlockPos(3, 2, 3))));
            a.goop.addAll(ids);
            helper.assertTrue(IncidentService.breachLeft(level, a) == 2, "two loose");
            LivingGoopEntity g = (LivingGoopEntity) level.getEntity(ids.get(0));
            helper.assertTrue(g != null && g.getTags().contains(IncidentService.BREACH_TAG) && g.getSize() == 1, "small, and marked");
            ServerPlayer p = employee(helper, 5);
            g.hurt(level.damageSources().playerAttack(p), 0.5F);
            helper.assertTrue(a.helpers.contains(p.getUUID()), "a hit counts as helping");
            for (UUID id : ids) {
                var e = level.getEntity(id);
                if (e != null) e.discard();
            }
            helper.assertTrue(IncidentService.breachLeft(level, a) == 0, "all gone");
            BlockPos floor = helper.absolutePos(new BlockPos(2, 2, 2));
            helper.assertTrue(IncidentService.stain(level, floor), "residue on an empty floor");
            helper.assertTrue(level.getBlockState(floor).is(ModBlocks.GOOP_RESIDUE.get()), "Goop Residue");
            helper.assertFalse(IncidentService.stain(level, floor.below()), "never over a block");
            level.setBlock(floor, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        } finally {
            dropTower(helper, origin);
        }
        helper.succeed();
    }

    @GameTest(template = "test_pad", batch = "round18")
    public static void fireDrillMeetsOnTheFrontSteps(GameTestHelper helper) {
        BlockPos origin = fakeTower(helper);
        try {
            TowerData.Tower tower = TowerData.get(helper.getLevel()).towers().get(origin);
            BlockPos steps = origin.offset(TowerLayout.FRONT_STEPS);
            helper.assertTrue(IncidentService.atAssembly(tower, Vec3.atBottomCenterOf(steps)), "on the steps");
            helper.assertTrue(IncidentService.atAssembly(tower, Vec3.atBottomCenterOf(steps.east(3))), "near enough");
            helper.assertFalse(IncidentService.atAssembly(tower, Vec3.atBottomCenterOf(tower.center())), "not from inside");
            helper.assertFalse(IncidentService.atAssembly(tower, Vec3.atBottomCenterOf(steps.above(10))), "not from upstairs");
        } finally {
            dropTower(helper, origin);
        }
        helper.succeed();
    }

    @GameTest(template = "test_pad", batch = "round18")
    public static void auditPaysForThreeRightAnswers(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = fakeTower(helper);
        try {
            for (int i = 0; i < 30; i++) {
                for (IncidentService.Question q : IncidentService.questionsFor(1, level.random)) {
                    helper.assertTrue(q.minLevel() <= 1, "a new hire only gets questions they could know: " + q.id());
                }
            }
            helper.assertTrue(IncidentService.questionsFor(9, level.random).size() == 3, "three questions");
            IncidentService.Active a = IncidentService.fileForTests(level, origin, IncidentService.Kind.AUDIT, 2000);
            List<IncidentService.Question> qs = IncidentService.QUESTIONS.subList(0, 3);
            ServerPlayer good = employee(helper, 5), bad = employee(helper, 5);
            long before = CareerService.get(good).credits;
            IncidentService.auditForTests(good, a, qs);
            for (IncidentService.Question q : qs) helper.assertTrue(IncidentService.answer(good, q.answer()) == 1, "right: " + q.id());
            helper.assertTrue(CareerService.get(good).credits > before, "three right pays");
            helper.assertTrue(a.helpers.contains(good.getUUID()), "and you're marked as reviewed");
            long badBefore = CareerService.get(bad).credits;
            IncidentService.auditForTests(bad, a, qs);
            for (IncidentService.Question q : qs) IncidentService.answer(bad, q.answer() % 3 + 1);
            helper.assertTrue(CareerService.get(bad).credits == badBefore, "wrong answers pay nothing");
            helper.assertTrue(IncidentService.answer(bad, 1) == -1, "and the audit is over for them");
        } finally {
            dropTower(helper, origin);
        }
        helper.succeed();
    }

    @GameTest(template = "test_pad", batch = "round18")
    public static void packagesGoOnlyToWhoTheyreFor(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer courier = employee(helper, 5), them = employee(helper, 5);
        Cow cow = helper.spawn(EntityType.COW, new BlockPos(1, 2, 1));
        try {
            ItemStack pkg = InterofficePackageItem.addressed(them.getUUID(), "them", level.getGameTime() + 1000);
            helper.assertFalse(IncidentService.deliver(courier, pkg, cow), "not for the cow");
            helper.assertTrue(pkg.getCount() == 1, "still in hand");
            long before = CareerService.get(courier).credits;
            helper.assertTrue(IncidentService.deliver(courier, pkg, them), "handed over");
            helper.assertTrue(pkg.isEmpty(), "gone from your hand");
            helper.assertTrue(CareerService.get(courier).credits > before, "a tip");
            ItemStack late = InterofficePackageItem.addressed(them.getUUID(), "them", level.getGameTime() - 1);
            helper.assertTrue(InterofficePackageItem.expire(late, level, courier) && late.isEmpty(), "overdue packages go back");
        } finally {
            cow.discard();
        }
        helper.succeed();
    }

    // ---- coworkers -------------------------------------------------------------------------------------------------

    private static void dropRoster(GameTestHelper helper, BlockPos origin) {
        TowerData.Tower tower = TowerData.get(helper.getLevel()).towers().get(origin);
        if (tower != null) tower.deskOwners.clear();
        CoworkerData.get(helper.getLevel()).remove(origin);
        dropTower(helper, origin);
    }

    @GameTest(template = "test_pad", batch = "round18")
    public static void rosterSitsAtSpareFloorOneDesks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = fakeTower(helper);
        try {
            TowerData.Tower tower = TowerData.get(level).towers().get(origin);
            List<BlockPos> floor1 = TowerLayout.desks(1);
            BlockPos claimed = origin.offset(floor1.get(floor1.size() - 1));
            tower.deskOwners.put(claimed, UUID.randomUUID());
            CoworkerData.Roster r = CoworkerService.rosterFor(level, tower);
            helper.assertTrue(r.staff.size() == 8, "eight on the roster: " + r.staff.size());
            java.util.Set<String> firsts = new java.util.HashSet<>();
            java.util.Set<BlockPos> desks = new java.util.HashSet<>();
            for (CoworkerData.Coworker c : r.staff) {
                firsts.add(c.first);
                helper.assertTrue(c.desk != null && desks.add(c.desk), "a desk each: " + c.fullName());
                helper.assertFalse(c.desk.equals(claimed), "not a desk a player has");
                helper.assertTrue(c.desk.getY() == origin.getY() + TowerLayout.floorBaseY(1) + 2, "on floor 1");
                helper.assertTrue(CoworkerService.deskSpot(c.desk).approach().equals(TowerLayout.chairFor(c.desk).south()), "stands behind the desk's chair");
            }
            helper.assertTrue(firsts.size() == 8, "nobody shares a first name");
            CoworkerData.Coworker first = r.staff.get(0);
            BlockPos taken = first.desk;
            tower.deskOwners.put(taken, UUID.randomUUID());
            CoworkerService.rosterFor(level, tower);
            helper.assertFalse(taken.equals(first.desk), "a player took their desk, so they moved");
            java.util.Set<BlockPos> seats = new java.util.HashSet<>();
            for (int i = 0; i < 8; i++) seats.add(CoworkerService.lunchSpot(origin, i).chair());
            helper.assertTrue(seats.size() == 8, "a cafeteria seat each");
        } finally {
            dropRoster(helper, origin);
        }
        helper.succeed();
    }

    @GameTest(template = "test_pad", batch = "round18")
    public static void coworkersStopComingInAsTheGoopSpreads(GameTestHelper helper) {
        helper.assertTrue(CoworkerService.wantedGone(TakeoverService.NONE, 8, 0) == 0, "nobody before it starts");
        helper.assertTrue(CoworkerService.wantedGone(TakeoverService.LANDSCAPING, 8, 0) == 1, "one once it's landscaping");
        helper.assertTrue(CoworkerService.wantedGone(TakeoverService.EXPANSION, 8, 0) == 3
                && CoworkerService.wantedGone(TakeoverService.EXPANSION, 8, 1) == 4, "three or four once it's spreading");
        helper.assertTrue(CoworkerService.wantedGone(TakeoverService.TAKEOVER, 8, 0) == 6, "all but two at the takeover");
        helper.assertTrue(CoworkerService.wantedGone(TakeoverService.TAKEOVER, 2, 0) == 0, "never the last two");
        ServerLevel level = helper.getLevel();
        BlockPos origin = fakeTower(helper);
        try {
            TowerData.Tower tower = TowerData.get(level).towers().get(origin);
            CoworkerData.Roster r = CoworkerService.rosterFor(level, tower);
            for (CoworkerData.Coworker c : r.staff) c.desk = null;          // keep the others' residue out of the world
            // The test pad is two blocks tall inside, so one desk shows the residue and another the mug.
            CoworkerData.Coworker gone = r.staff.get(0);
            gone.desk = helper.absolutePos(new BlockPos(2, 3, 2));
            CoworkerService.vanish(level, tower, r, gone, 5);
            helper.assertTrue(gone.status == CoworkerData.GONE, "gone");
            helper.assertBlockPresent(ModBlocks.GOOP_RESIDUE.get(), new BlockPos(1, 2, 3));
            CoworkerData.Coworker mugOwner = r.staff.get(1);
            mugOwner.desk = helper.absolutePos(new BlockPos(3, 2, 1));
            helper.setBlock(new BlockPos(2, 2, 1), Blocks.STONE);
            CoworkerService.vanish(level, tower, r, mugOwner, 5);
            helper.assertBlockPresent(ModBlocks.COMPANY_MUG.get(), new BlockPos(2, 3, 1));
            mugOwner.desk = null;
            List<net.minecraft.network.chat.Component> board = CoworkerService.directory(r);
            helper.assertTrue(board.get(1).getStyle().isStrikethrough(), "crossed off the directory");
            helper.assertFalse(board.get(3).getStyle().isStrikethrough(), "the others aren't");
            for (int i = 2; i < 6; i++) CoworkerService.vanish(level, tower, r, r.staff.get(i), 6);
            helper.assertTrue(r.count(CoworkerData.GONE) == 6 && r.vanishedThatDay == 4, "six gone, four of them today");
            int back = CoworkerService.homecoming(level, r);
            helper.assertTrue(back == 3 && r.count(CoworkerData.RETURNED) == 3 && r.count(CoworkerData.GONE) == 3, "half come back: " + back);
            helper.assertTrue(r.returnsDone && r.everGone() == 6, "and nobody goes twice");
        } finally {
            dropRoster(helper, origin);
        }
        helper.succeed();
    }

    @GameTest(template = "test_pad", batch = "round18")
    public static void coworkersRememberWhoTheyveMet(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = fakeTower(helper);
        CoworkerEntity e = null;
        try {
            TowerData.Tower tower = TowerData.get(level).towers().get(origin);
            CoworkerData.Roster r = CoworkerService.rosterFor(level, tower);
            CoworkerData.Coworker c = r.staff.get(0);
            e = CoworkerService.spawn(level, r, c, helper.absolutePos(new BlockPos(2, 2, 2)));
            helper.assertTrue(e != null && e.getUUID().equals(c.id), "in to work, as themselves");
            helper.assertTrue(CoworkerService.spawn(level, r, c, helper.absolutePos(new BlockPos(2, 2, 2))) == null, "only one of them");
            ServerPlayer p = employee(helper, 3);
            String hello = CoworkerService.talk(p, e);
            helper.assertTrue(hello.startsWith("middlemanagement.coworker.intro."), "introduces themselves: " + hello);
            CareerService.get(p).level = 4;
            String again = CoworkerService.talk(p, e);
            helper.assertTrue(again.equals("middlemanagement.coworker.promoted"), "notices the promotion: " + again);
            CoworkerData.Memory m = c.memory.get(p.getUUID());
            helper.assertTrue(m != null && m.met == 2 && m.lastLevel == 4, "remembers");
            helper.assertFalse(e.hurt(level.damageSources().playerAttack(p), 5.0F), "can't be hurt");
            helper.assertTrue(e.getHealth() == e.getMaxHealth() && m.hits == 1, "but remembers being hit");
        } finally {
            if (e != null) e.discard();
            dropRoster(helper, origin);
        }
        helper.succeed();
    }

    @GameTest(template = "test_pad", batch = "round18")
    public static void packagesCanBeForACoworker(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = fakeTower(helper);
        CoworkerEntity e = null;
        try {
            TowerData.Tower tower = TowerData.get(level).towers().get(origin);
            CoworkerData.Roster r = CoworkerService.rosterFor(level, tower);
            CoworkerData.Coworker c = r.staff.get(1);
            e = CoworkerService.spawn(level, r, c, helper.absolutePos(new BlockPos(2, 2, 2)));
            IncidentService.Recipient to = IncidentService.packageRecipient(level, tower, null, level.random);
            helper.assertTrue(to != null && to.id().equals(c.id) && to.name().equals(c.fullName()), "for whoever's in");
            ServerPlayer courier = employee(helper, 5);
            ItemStack pkg = InterofficePackageItem.addressed(to.id(), to.name(), level.getGameTime() + 1000);
            helper.assertTrue(IncidentService.deliver(courier, pkg, e), "handed over");
            helper.assertTrue(c.memory.get(courier.getUUID()).packages == 1, "and they remember who brought it");
        } finally {
            if (e != null) e.discard();
            dropRoster(helper, origin);
        }
        helper.succeed();
    }

    // ---- departments and the R&D Annex -----------------------------------------------------------------------------

    @GameTest(template = "test_pad", batch = "round18")
    public static void departmentsStartAtLevelFour(GameTestHelper helper) {
        ServerPlayer p = employee(helper, 2);
        CareerData d = CareerService.get(p);
        helper.assertTrue(DepartmentService.pick(p, "rd") == 0 && DepartmentService.of(d) == null, "not before Level 3");
        d.level = 4;
        helper.assertTrue(DepartmentService.pick(p, "rd") == 1 && DepartmentService.of(d) == Department.RD, "joined R&D");
        helper.assertTrue(DepartmentService.daysUntilSwitch(helper.getLevel(), d) == DepartmentService.SWITCH_DAYS, "a week before the next transfer");
        helper.assertTrue(d.board.stream().filter(DepartmentService::isDepartmentTask).count() == 1, "one department task on the board");
        DepartmentService.addBoardTask(p, d);
        helper.assertTrue(d.board.stream().filter(DepartmentService::isDepartmentTask).count() == 1, "never two");
        helper.assertTrue(DepartmentService.pick(p, "security") == 1, "creative skips the wait");
        helper.assertTrue(d.board.stream().filter(DepartmentService::isDepartmentTask).count() == 1, "the task swaps with the department");
        helper.assertTrue(DepartmentService.pick(p, "accounting") == 0, "no such department");
        helper.succeed();
    }

    @GameTest(template = "test_pad", batch = "round18")
    public static void departmentPerksChangeTheRightPrices(GameTestHelper helper) {
        ServerPlayer p = employee(helper, 6);
        CareerData d = CareerService.get(p);
        helper.assertTrue(DepartmentService.modulePrice(d, 1000) == 1000 && DepartmentService.contractPrice(d, 1000) == 1000, "no department, no perk");
        DepartmentService.pick(p, "rd");
        helper.assertTrue(DepartmentService.modulePrice(d, 1000) == 800 && DepartmentService.contractPrice(d, 1000) == 1000, "R&D: cheaper modules");
        long before = d.credits;
        helper.assertTrue(DepartmentService.onScan(p) > 0 && d.credits > before, "R&D: scan bounty");
        for (int i = 1; i < DepartmentService.RD_BOUNTIES_PER_DAY; i++) helper.assertTrue(DepartmentService.onScan(p) > 0, "R&D: bounty " + (i + 1));
        helper.assertTrue(DepartmentService.onScan(p) == 0, "R&D: the day's bounties run out");
        DepartmentService.pick(p, "security");
        helper.assertTrue(DepartmentService.modulePrice(d, 1000) == 1000 && DepartmentService.contractPrice(d, 1000) == 850, "Security: cheaper contracts");
        helper.assertTrue(DepartmentService.onScan(p) == 0, "no scan bounty outside R&D");
        DepartmentService.pick(p, "logistics");
        helper.assertTrue(DepartmentService.freePads(p) && DepartmentService.freeFuelTick(p, 8) && !DepartmentService.freeFuelTick(p, 9), "Logistics: free pads, a quarter less fuel");
        DepartmentService.pick(p, "facilities");
        helper.assertFalse(DepartmentService.freePads(p), "only Logistics rides free");
        helper.succeed();
    }

    @GameTest(template = "test_pad", batch = "round18")
    public static void securityBountyIsForHostilesOnCompanyGrounds(GameTestHelper helper) {
        BlockPos origin = fakeTower(helper);
        net.minecraft.world.entity.monster.Zombie zombie = helper.spawn(EntityType.ZOMBIE, new BlockPos(1, 2, 1));
        Cow cow = helper.spawn(EntityType.COW, new BlockPos(3, 2, 3));
        try {
            ServerPlayer guard = employee(helper, 6), clerk = employee(helper, 6);
            DepartmentService.pick(guard, "security");
            DepartmentService.pick(clerk, "rd");
            helper.assertTrue(DepartmentService.securityBounty(guard, zombie) > 0, "a hostile on the grounds pays");
            helper.assertTrue(DepartmentService.securityBounty(guard, cow) == 0, "a cow doesn't");
            helper.assertTrue(DepartmentService.securityBounty(clerk, zombie) == 0, "only Security");
            for (int i = 1; i < DepartmentService.SECURITY_BOUNTIES_PER_DAY; i++) DepartmentService.securityBounty(guard, zombie);
            helper.assertTrue(DepartmentService.securityBounty(guard, zombie) == 0, "25 a day");
        } finally {
            zombie.discard();
            cow.discard();
            dropTower(helper, origin);
        }
        helper.succeed();
    }

    @GameTest(template = "test_pad", batch = "round18")
    public static void annexSitsWestAndMeetsFloorThree(GameTestHelper helper) {
        java.util.Map<BlockPos, net.minecraft.world.level.block.state.BlockState> blocks = new java.util.HashMap<>();
        AnnexLayout.forEachBlock(blocks::put);
        int bridgeY = TowerLayout.floorBaseY(AnnexLayout.BRIDGE_FLOOR);
        for (BlockPos rel : blocks.keySet()) {
            if (rel.getX() < 0) continue;
            helper.assertTrue(rel.getX() == 0 && rel.getY() > bridgeY && rel.getY() < bridgeY + TowerLayout.FLOOR_HEIGHT
                    && Math.abs(rel.getZ() - AnnexLayout.BRIDGE_DOOR_Z) <= 1, "only the doorway touches the tower: " + rel);
        }
        helper.assertTrue(blocks.get(new BlockPos(0, bridgeY + 1, AnnexLayout.BRIDGE_DOOR_Z)).is(Blocks.IRON_DOOR), "a door into floor 3");
        helper.assertTrue(blocks.get(new BlockPos(AnnexLayout.MAX_X, bridgeY + 1, AnnexLayout.BRIDGE_DOOR_Z)).is(Blocks.IRON_DOOR), "and into the annex");
        for (int x = AnnexLayout.BRIDGE_MIN_X; x <= AnnexLayout.BRIDGE_MAX_X; x++) {
            BlockPos floor = new BlockPos(x, bridgeY, AnnexLayout.BRIDGE_DOOR_Z), head = floor.above(2);
            helper.assertTrue(blocks.get(floor).isSolid() && blocks.get(floor.above()).isAir() && blocks.get(head).isAir(), "a clear walk over the bridge at x " + x);
        }
        BlockPos post = AnnexLayout.PIKE_POST;
        helper.assertTrue(blocks.get(post).isAir() && blocks.get(post.above()).isAir() && blocks.get(post.below()).isSolid(), "room for Dr. Pike");
        helper.assertTrue(blocks.get(new BlockPos(AnnexLayout.ENTRANCE_X, 1, AnnexLayout.MAX_Z)).is(Blocks.IRON_DOOR), "a ground entrance");
        helper.assertTrue(blocks.get(new BlockPos(AnnexLayout.ENTRANCE_X, 1, AnnexLayout.MAX_Z + 1)).isAir(), "with a path out");
        BlockPos origin = fakeTower(helper);
        try {
            TowerData.Tower tower = TowerData.get(helper.getLevel()).towers().get(origin);
            helper.assertTrue(AnnexService.pikePost(tower).equals(com.middlemanagement.research.ResearchService.POST), "Pike in the cafeteria first");
            tower.annexState = AnnexService.DONE;
            helper.assertTrue(AnnexService.pikePost(tower).equals(AnnexLayout.PIKE_POST), "then in his lab");
        } finally {
            dropTower(helper, origin);
        }
        helper.succeed();
    }

    @GameTest(template = "test_pad", batch = "round18")
    public static void annexOnlyBuildsOverNaturalGround(GameTestHelper helper) {
        for (Block b : List.of(Blocks.GRASS_BLOCK, Blocks.STONE, Blocks.DEEPSLATE, Blocks.OAK_LOG, Blocks.OAK_LEAVES, Blocks.WATER,
                Blocks.SHORT_GRASS, Blocks.SAND, Blocks.GRAVEL, Blocks.IRON_ORE, ModBlocks.GOOP_GRASS.get(), ModBlocks.GOOP_HUSK.get())) {
            helper.assertTrue(AnnexService.isNatural(b.defaultBlockState()), "natural: " + b);
        }
        for (Block b : List.of(Blocks.STONE_BRICKS, Blocks.CHEST, Blocks.CRAFTING_TABLE, Blocks.WHITE_CONCRETE, Blocks.GLASS,
                Blocks.OAK_PLANKS, Blocks.TORCH, Blocks.FURNACE, ModBlocks.GOOP_BLOCK.get())) {
            helper.assertFalse(AnnexService.isNatural(b.defaultBlockState()), "built: " + b);
        }
        List<BlockPos> area = new java.util.ArrayList<>();
        for (int x = 1; x <= 3; x++) for (int z = 1; z <= 3; z++) area.add(helper.absolutePos(new BlockPos(x, 2, z)));
        helper.assertTrue(AnnexService.firstObstruction(helper.getLevel(), area) == null, "clear");
        helper.setBlock(new BlockPos(2, 2, 2), Blocks.CHEST);
        helper.assertTrue(helper.absolutePos(new BlockPos(2, 2, 2)).equals(AnnexService.firstObstruction(helper.getLevel(), area)), "the chest stops it");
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
