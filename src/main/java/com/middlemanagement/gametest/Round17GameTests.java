package com.middlemanagement.gametest;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.ending.TakeoverData;
import com.middlemanagement.ending.TakeoverService;
import com.middlemanagement.npc.GuardEntity;
import com.middlemanagement.npc.GuardService;
import com.middlemanagement.outreach.GuardDuty;
import com.middlemanagement.outreach.TerritoryData;
import com.middlemanagement.outreach.VillageService;
import com.middlemanagement.registry.ModCreativeTabs;
import com.middlemanagement.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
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
                && items.contains(ModItems.EMPLOYEE_SPAWN_EGG.get()) && items.contains(ModItems.GOOP_THRALL_SPAWN_EGG.get()), "spawn eggs");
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
