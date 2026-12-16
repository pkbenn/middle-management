package com.middlemanagement.gametest;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.ending.TakeoverData;
import com.middlemanagement.ending.TakeoverService;
import com.middlemanagement.npc.GuardEntity;
import com.middlemanagement.npc.GuardService;
import com.middlemanagement.outreach.GuardDuty;
import com.middlemanagement.outreach.TerritoryData;
import com.middlemanagement.outreach.VillageService;
import com.middlemanagement.ending.LivingGoopEntity;
import com.middlemanagement.registry.ModBlocks;
import com.middlemanagement.registry.ModCreativeTabs;
import com.middlemanagement.registry.ModEntities;
import com.middlemanagement.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Round 17: the creative tab, goop grass stages and village sources, and the village guards' changing manners. */
@GameTestHolder(MiddleManagement.MODID)
@PrefixGameTestTemplate(false)
public final class Round17GameTests {
    private Round17GameTests() {}

    // ---- creative tab ----------------------------------------------------------------------------------------------

    @GameTest(template = "test_pad", batch = "round17")
    public static void creativeTabHoldsEveryItem(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        CreativeModeTab tab = ModCreativeTabs.MAIN.get();
        tab.buildContents(new CreativeModeTab.ItemDisplayParameters(level.enabledFeatures(), true, level.registryAccess()));
        List<ItemStack> shown = new ArrayList<>(tab.getDisplayItems());
        helper.assertTrue(!shown.isEmpty() && shown.get(0).is(ModItems.COMPANY_GOOP.get()), "goop comes first");
        Set<Item> items = new HashSet<>();
        for (ItemStack s : shown) items.add(s.getItem());
        for (var entry : ModItems.ITEMS.getEntries()) {
            helper.assertTrue(items.contains(entry.get()), "the tab shows " + entry.getId());
        }
        helper.assertTrue(items.contains(ModItems.LIVING_GOOP_SPAWN_EGG.get()) && items.contains(ModItems.GUARD_SPAWN_EGG.get())
                && items.contains(ModItems.EMPLOYEE_SPAWN_EGG.get()) && items.contains(ModItems.GOOPIFIED_ZOMBIE_SPAWN_EGG.get()), "spawn eggs");
        helper.succeed();
    }

    // ---- goop stages ----------------------------------------------------------------------------------------------

    /** The takeover fields a test changes, put back afterwards (all in one tick, so nothing else sees them). */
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

    private static void fresh(TakeoverData d, int peak) {
        d.active = d.begun = d.stalemate = d.reverting = d.halted = false;
        d.peakLevel = peak;
        d.ticks = 0;
        d.expansionTicks = 0;
    }

    @GameTest(template = "test_pad", batch = "round17")
    public static void goopStagesFollowTheHighestLevel(GameTestHelper helper) {
        TakeoverData d = TakeoverData.get(helper.getLevel().getServer());
        Saved saved = Saved.of(d);
        try {
            fresh(d, 3);
            helper.assertTrue(TakeoverService.stage(d) == TakeoverService.NONE, "nothing below Level 4");
            fresh(d, 4);
            helper.assertTrue(TakeoverService.stage(d) == TakeoverService.LANDSCAPING, "Level 4: landscaping");
            fresh(d, 8);
            helper.assertTrue(TakeoverService.stage(d) == TakeoverService.EXPANSION, "Level 8: expansion");
            d.active = true;
            helper.assertTrue(TakeoverService.stage(d) == TakeoverService.TAKEOVER, "the takeover");
            d.active = false;
            d.halted = true;
            helper.assertTrue(TakeoverService.stage(d) == TakeoverService.NONE, "a stopped takeover stays stopped");
            fresh(d, 12);
            d.stalemate = true;
            helper.assertTrue(TakeoverService.stage(d) == TakeoverService.NONE, "beating Herobrine ends every stage");
        } finally {
            saved.restore(d);
        }
        helper.succeed();
    }

    @GameTest(template = "test_pad", batch = "round17")
    public static void earlyFrontsStayStillThenCreep(GameTestHelper helper) {
        TakeoverData d = TakeoverData.get(helper.getLevel().getServer());
        Saved saved = Saved.of(d);
        try {
            fresh(d, 2);
            helper.assertTrue(TakeoverService.villageFront(d) == 0, "no goop before Level 4");
            fresh(d, 5);
            d.expansionTicks = 999_999;
            helper.assertTrue(TakeoverService.villageFront(d) == TakeoverService.VILLAGE_START,
                    "landscaping doesn't move: " + TakeoverService.villageFront(d));
            fresh(d, 9);
            d.expansionTicks = 12_000 * 10;   // ten blocks' worth
            helper.assertTrue(Math.abs(TakeoverService.villageFront(d) - (TakeoverService.VILLAGE_START + 10)) < 0.01,
                    "a block per ten minutes around villages: " + TakeoverService.villageFront(d));
            d.expansionTicks = Long.MAX_VALUE / 4;
            helper.assertTrue(TakeoverService.villageFront(d) == TakeoverService.EXPANSION_VILLAGE_MAX,
                    "villages stop at " + TakeoverService.EXPANSION_VILLAGE_MAX + ": " + TakeoverService.villageFront(d));
            d.active = true;
            d.ticks = 0;
            helper.assertTrue(TakeoverService.villageFront(d) == TakeoverService.EXPANSION_VILLAGE_MAX,
                    "the takeover never pulls the goop back: " + TakeoverService.villageFront(d));
        } finally {
            saved.restore(d);
        }
        helper.succeed();
    }

    @GameTest(template = "test_pad", batch = "round17")
    public static void villageSourcesSkipFreedVillages(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TerritoryData territory = TerritoryData.get(level.getServer());
        TerritoryData.Village v = village(helper, territory, new BlockPos(2, 2, 2));
        try {
            helper.assertTrue(TakeoverService.villageSources(level).contains(v.bell), "a company village grows goop");
            v.liberated = true;
            helper.assertFalse(TakeoverService.villageSources(level).contains(v.bell), "a freed one doesn't");
        } finally {
            territory.villages.remove(v);
        }
        helper.succeed();
    }

    // ---- goop grass rules ------------------------------------------------------------------------------------------

    @GameTest(template = "test_pad", batch = "round17")
    public static void livingGoopIsNeutralUntilHit(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer hitter = TestPlayers.survivor(helper);
        ServerPlayer bystander = TestPlayers.survivor(helper);
        BlockPos base = helper.absolutePos(new BlockPos(2, 2, 2));
        List<LivingGoopEntity> goop = new ArrayList<>();
        try {
            for (int dx : new int[] {0, 6, 22}) {
                LivingGoopEntity g = ModEntities.LIVING_GOOP.get().create(level);
                g.setSize(2, true);
                g.moveTo(base.getX() + dx + 0.5, base.getY(), base.getZ() + 0.5, 0, 0);
                g.setNoAi(true);
                level.addFreshEntity(g);
                goop.add(g);
            }
            for (LivingGoopEntity g : goop) {
                helper.assertFalse(g.angryAt(hitter) || g.angryAt(bystander), "nobody is a target until they hit one");
            }
            goop.get(0).invulnerableTime = 0;   // a neighbouring pad's hazard may have just hit it, which would swallow this hit
            goop.get(0).hurt(level.damageSources().playerAttack(hitter), 1.0F);
            helper.assertTrue(goop.get(0).angryAt(hitter) && goop.get(1).angryAt(hitter), "the one hit and its neighbours turn on the hitter");
            helper.assertFalse(goop.get(2).angryAt(hitter), "goop farther than 16 blocks away doesn't hear about it");
            helper.assertFalse(goop.get(0).angryAt(bystander), "and nobody else is a target");
        } finally {
            goop.forEach(net.minecraft.world.entity.Entity::discard);
            level.getServer().getPlayerList().remove(hitter);
            level.getServer().getPlayerList().remove(bystander);
        }
        helper.succeed();
    }

    @GameTest(template = "test_pad", batch = "round17")
    public static void goopGrassFeedsOnAnimalsAndMonstersOnly(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(2, 2, 2));
        List<net.minecraft.world.entity.Entity> made = new ArrayList<>();
        try {
            net.minecraft.world.entity.animal.Cow cow = spawn(helper, EntityType.COW, at, made);
            net.minecraft.world.entity.monster.Zombie zombie = spawn(helper, EntityType.ZOMBIE, at, made);
            net.minecraft.world.entity.animal.Cow named = spawn(helper, EntityType.COW, at, made);
            named.setCustomName(net.minecraft.network.chat.Component.literal("Bessie"));
            net.minecraft.world.entity.animal.Wolf pet = spawn(helper, EntityType.WOLF, at, made);
            pet.setOwnerUUID(java.util.UUID.randomUUID());
            pet.setTame(true, false);
            Villager villager = spawn(helper, EntityType.VILLAGER, at, made);
            GuardEntity guard = GuardService.spawnPostGuard(level, at, at, 8, null);
            made.add(guard);
            helper.assertTrue(TakeoverService.isPrey(cow) && TakeoverService.isPrey(zombie), "livestock and monsters are prey");
            helper.assertFalse(TakeoverService.isPrey(named) || TakeoverService.isPrey(pet) || TakeoverService.isPrey(villager)
                    || TakeoverService.isPrey(guard), "named animals, pets, villagers and guards are not");
            float hp = cow.getHealth();
            TakeoverService.bite(level, cow);
            helper.assertTrue(cow.getHealth() == hp - TakeoverService.HARM, "a bite takes " + TakeoverService.HARM + ": " + cow.getHealth());
        } finally {
            made.forEach(net.minecraft.world.entity.Entity::discard);
        }
        helper.succeed();
    }

    @SuppressWarnings("unchecked")
    private static <T extends net.minecraft.world.entity.Mob> T spawn(GameTestHelper helper, EntityType<T> type, BlockPos at,
                                                                      List<net.minecraft.world.entity.Entity> made) {
        T mob = type.create(helper.getLevel());
        mob.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
        mob.setNoAi(true);
        helper.getLevel().addFreshEntity(mob);
        made.add(mob);
        return mob;
    }

    @GameTest(template = "test_pad", batch = "round17")
    public static void naturalTreesRotButLogCabinsStay(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos tree = helper.absolutePos(new BlockPos(1, 2, 1));
        for (int y = 0; y < 4; y++) level.setBlock(tree.above(y), Blocks.OAK_LOG.defaultBlockState(), Block.UPDATE_ALL);
        for (net.minecraft.core.Direction d : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            level.setBlock(tree.above(3).relative(d), Blocks.OAK_LEAVES.defaultBlockState(), Block.UPDATE_ALL);
        }
        level.setBlock(tree.above(4), Blocks.OAK_LEAVES.defaultBlockState(), Block.UPDATE_ALL);
        BlockPos cabin = helper.absolutePos(new BlockPos(3, 2, 3));
        for (int y = 0; y < 3; y++) level.setBlock(cabin.above(y), Blocks.SPRUCE_LOG.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(cabin.above(3), Blocks.OAK_LEAVES.defaultBlockState().setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true),
                Block.UPDATE_ALL);

        helper.assertTrue(TakeoverService.rotTree(level, tree.above(1)) == 4, "a natural tree rots from any log");
        for (int y = 0; y < 4; y++) {
            helper.assertTrue(level.getBlockState(tree.above(y)).is(ModBlocks.GOOP_HUSK.get()), "its logs are husks now");
        }
        helper.assertTrue(TakeoverService.rotTree(level, cabin) == 0, "logs with only placed leaves are a build");
        helper.assertTrue(level.getBlockState(cabin).is(Blocks.SPRUCE_LOG), "and stay logs");
        helper.succeed();
    }

    @GameTest(template = "test_pad", batch = "round17")
    public static void goopGrassKnowsWhichSidesJoinTheLawn(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var grass = ModBlocks.GOOP_GRASS.get();
        helper.assertTrue(grass.defaultBlockState().getValue(com.middlemanagement.ending.GoopGrassBlock.NORTH),
                "old lawns load joined on every side, so they show no seams");
        BlockPos a = helper.absolutePos(new BlockPos(1, 1, 1));
        BlockPos b = a.east();
        level.setBlock(a, grass.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(b, grass.defaultBlockState(), Block.UPDATE_ALL);
        var sa = level.getBlockState(a);
        helper.assertTrue(sa.getValue(com.middlemanagement.ending.GoopGrassBlock.EAST), "joined toward more goop grass");
        helper.assertFalse(sa.getValue(com.middlemanagement.ending.GoopGrassBlock.NORTH)
                || sa.getValue(com.middlemanagement.ending.GoopGrassBlock.WEST), "open toward anything else: a frayed edge there");
        helper.assertTrue(level.getBlockState(b).getValue(com.middlemanagement.ending.GoopGrassBlock.WEST), "both ways");
        level.setBlock(b, Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
        helper.assertFalse(level.getBlockState(a).getValue(com.middlemanagement.ending.GoopGrassBlock.EAST),
                "when the neighbour turns back into grass, that side frays");
        helper.succeed();
    }

    @GameTest(template = "test_pad", batch = "round17")
    public static void goopTakesGravelClayAndSnowButNotFarmland(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Block[] takes = {Blocks.GRAVEL, Blocks.CLAY, Blocks.SNOW_BLOCK, Blocks.GRASS_BLOCK};
        Block[] keeps = {Blocks.FARMLAND, Blocks.DIRT_PATH, Blocks.STONE, Blocks.IRON_ORE};
        for (int i = 0; i < 4; i++) {
            BlockPos a = helper.absolutePos(new BlockPos(i, 1, 0));
            BlockPos b = helper.absolutePos(new BlockPos(i, 1, 2));
            level.setBlock(a, takes[i].defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(b, keeps[i].defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(a.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(b.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            helper.assertTrue(TakeoverService.canTake(level, a), "goop takes " + takes[i]);
            helper.assertFalse(TakeoverService.canTake(level, b), "goop leaves " + keeps[i] + " alone");
        }
        helper.succeed();
    }

    @GameTest(template = "test_pad", batch = "round17")
    public static void expansionDeathsStayInsideTheSlowFront(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TakeoverData d = TakeoverData.get(level.getServer());
        TerritoryData territory = TerritoryData.get(level.getServer());
        TerritoryData.Village v = village(helper, territory, new BlockPos(2, 2, 2));
        Saved saved = Saved.of(d);
        try {
            fresh(d, 8);
            var limit = TakeoverService.earlyLimitForTests(level, d);
            helper.assertTrue(limit.test(v.bell.offset(5, 0, 0)), "deaths can feed the lawn near a company village");
            helper.assertFalse(limit.test(v.bell.offset(200, 0, 0)), "but not push it past the slow front");
        } finally {
            saved.restore(d);
            territory.villages.remove(v);
        }
        helper.succeed();
    }

    // ---- guards and villagers ---------------------------------------------------------------------------------------

    @GameTest(template = "test_pad", batch = "round17")
    public static void guardMannersDriftWithTheCompany(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        TakeoverData d = TakeoverData.get(server);
        Saved saved = Saved.of(d);
        try {
            fresh(d, 5);
            helper.assertTrue(GuardDuty.mood(server) == GuardDuty.FRIENDLY, "friendly early on");
            fresh(d, 8);
            helper.assertTrue(GuardDuty.mood(server) == GuardDuty.WATCHFUL, "watchful from Level 8");
            d.active = true;
            helper.assertTrue(GuardDuty.mood(server) == GuardDuty.PEACEKEEPERS, "assemblies once the takeover starts");
            d.stalemate = true;
            helper.assertTrue(GuardDuty.mood(server) == GuardDuty.FRIENDLY, "friendly again after Herobrine");
        } finally {
            saved.restore(d);
        }
        helper.succeed();
    }

    private static TerritoryData.Village village(GameTestHelper helper, TerritoryData territory, BlockPos relBell) {
        TerritoryData.Village v = new TerritoryData.Village();
        v.name = "Testvale";
        v.dim = helper.getLevel().dimension();
        v.bell = helper.absolutePos(relBell);
        v.pad = v.bell.offset(3, 0, 0);
        return territory.addVillage(v);
    }

    private static Villager villager(GameTestHelper helper, BlockPos abs) {
        Villager v = EntityType.VILLAGER.create(helper.getLevel());
        v.moveTo(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5, 0, 0);
        v.setNoAi(true);
        helper.getLevel().addFreshEntity(v);
        return v;
    }

    private static GuardEntity guard(GameTestHelper helper, BlockPos abs, BlockPos bell) {
        GuardEntity g = GuardService.spawnPostGuard(helper.getLevel(), abs, bell, VillageService.GUARD_RADIUS, null);
        g.setNoAi(true);
        return g;
    }

    private static boolean walkingTo(Villager v, BlockPos to) {
        return v.getBrain().getMemory(MemoryModuleType.WALK_TARGET)
                .map(w -> w.getTarget().currentBlockPosition().equals(to)).orElse(false);
    }

    @GameTest(template = "test_pad", batch = "round17", timeoutTicks = 100)
    public static void noonAssemblyHoldsTheVillageAndPicksAVolunteer(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TerritoryData territory = TerritoryData.get(level.getServer());
        TerritoryData.Village v = village(helper, territory, new BlockPos(2, 2, 2));
        List<net.minecraft.world.entity.Entity> made = new ArrayList<>();
        try {
            BlockPos bell = v.bell;
            Villager mayor = villager(helper, bell.offset(1, 0, 1));
            mayor.addTag(VillageService.MAYOR_TAG);
            Villager near = villager(helper, bell.offset(-1, 0, 1));
            Villager across = villager(helper, bell.offset(0, 0, 13));
            Villager stray = villager(helper, bell.offset(-17, 0, 0));
            GuardEntity g1 = guard(helper, bell.offset(2, 0, -1), bell);
            GuardEntity g2 = guard(helper, bell.offset(-2, 0, -1), bell);
            made.addAll(List.of(mayor, near, across, stray, g1, g2));
            GuardDuty.State s = new GuardDuty.State();
            long day = 7;

            GuardDuty.run(level, v, s, GuardDuty.PEACEKEEPERS, GuardDuty.NOON + 100, day);
            helper.assertTrue(walkingTo(across, bell), "the bell calls everyone in");
            helper.assertTrue((g1.dutyVillager() == stray && g1.dutyKind() == GuardEntity.DUTY_SHOVE)
                    || (g2.dutyVillager() == stray && g2.dutyKind() == GuardEntity.DUTY_SHOVE), "a guard goes to fetch the straggler");
            helper.assertFalse(GuardDuty.held(near), "nobody is held before the pick");

            GuardDuty.run(level, v, s, GuardDuty.PEACEKEEPERS, GuardDuty.DRAW + 50, day);
            helper.assertTrue(s.volunteer != null, "a volunteer is picked");
            helper.assertFalse(s.volunteer.equals(mayor.getUUID()) || s.volunteer.equals(stray.getUUID()),
                    "never the mayor, and someone at the assembly");
            helper.assertTrue(GuardDuty.held(mayor), "the crowd at the bell stands still");
            Villager volunteer = s.volunteer.equals(near.getUUID()) ? near : across;
            BlockPos spot = GuardDuty.kioskSpot(v);
            helper.assertTrue(walkingTo(volunteer, spot), "the volunteer walks to the kiosk");

            GuardDuty.run(level, v, s, GuardDuty.PEACEKEEPERS, GuardDuty.DISMISS + 600, day);
            helper.assertFalse(GuardDuty.held(mayor), "the crowd goes home after the assembly");
            volunteer.moveTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
            GuardDuty.run(level, v, s, GuardDuty.PEACEKEEPERS, GuardDuty.DISMISS + 620, day);
            helper.assertTrue(GuardDuty.held(volunteer), "the volunteer stands at the kiosk");
            helper.assertTrue((g1.dutyVillager() == volunteer && g1.dutyKind() == GuardEntity.DUTY_ESCORT)
                    || (g2.dutyVillager() == volunteer && g2.dutyKind() == GuardEntity.DUTY_ESCORT), "with a guard beside them");

            GuardDuty.run(level, v, s, GuardDuty.PEACEKEEPERS, GuardDuty.NIGHTFALL + 100, day);
            helper.assertTrue(s.volunteer == null && !GuardDuty.held(volunteer), "free to go at nightfall");
            helper.assertFalse(g1.dutyKind() == GuardEntity.DUTY_ESCORT || g2.dutyKind() == GuardEntity.DUTY_ESCORT, "and the guard steps away");

            GuardDuty.run(level, v, s, GuardDuty.PEACEKEEPERS, GuardDuty.DRAW + 50, day + 1);
            GuardDuty.run(level, v, s, GuardDuty.FRIENDLY, GuardDuty.DRAW + 70, day + 1);
            for (var e : made) {
                if (e instanceof Villager x) helper.assertFalse(GuardDuty.held(x), "friendly guards hold nobody");
            }
            for (var e : made) {
                if (e instanceof Villager x) helper.assertTrue(x.getHealth() == x.getMaxHealth(), "not a scratch on anyone");
            }
        } finally {
            for (var e : made) e.discard();
            territory.villages.remove(v);
        }
        helper.succeed();
    }

    @GameTest(template = "test_pad", batch = "round17")
    public static void guardsHandOutGoopAndPushWithoutHarm(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos bell = helper.absolutePos(new BlockPos(2, 2, 2));
        Villager a = villager(helper, bell.offset(1, 0, 0));
        Villager b = villager(helper, bell.offset(-1, 0, 0));
        Villager c = villager(helper, bell.offset(0, 0, 1));
        GuardEntity g = guard(helper, bell.offset(0, 0, -1), bell);
        try {
            GuardDuty.handGoop(g, a);
            helper.assertTrue(a.getInventory().countItem(ModItems.COMPANY_GOOP.get()) == 1, "goop at noon");

            GuardDuty.spotCheck(g, a);
            helper.assertTrue(GuardDuty.held(a), "a spot check stops them");
            GuardDuty.hold(a, GuardDuty.CHECK_HOLD, false);
            helper.assertFalse(GuardDuty.held(a), "and lets them go");

            b.setNoAi(false);
            GuardDuty.shove(g, b, bell.offset(-12, 0, 0));
            helper.assertTrue(b.getDeltaMovement().x < 0, "pushed toward the bell side: " + b.getDeltaMovement());
            helper.assertTrue(b.getHealth() == b.getMaxHealth() && GuardDuty.wasShoved(b), "a push does no damage");
            b.causeFallDamage(12.0F, 1.0F, level.damageSources().fall());
            helper.assertTrue(b.getHealth() == b.getMaxHealth(), "nor the fall after it: " + b.getHealth());
            c.causeFallDamage(12.0F, 1.0F, level.damageSources().fall());
            helper.assertTrue(c.getHealth() < c.getMaxHealth(), "an ordinary fall still hurts (control)");

            helper.assertFalse(g.canAttack(a), "guards never pick a fight with villagers");
        } finally {
            a.discard();
            b.discard();
            c.discard();
            g.discard();
        }
        helper.succeed();
    }
}
