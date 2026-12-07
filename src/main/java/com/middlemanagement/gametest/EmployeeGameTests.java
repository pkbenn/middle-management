package com.middlemanagement.gametest;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.career.PromotionPerks;
import com.middlemanagement.economy.ItemValues;
import com.middlemanagement.npc.EmployeeEntity;
import com.middlemanagement.npc.EmployeeSpawner;
import com.middlemanagement.npc.EmployeeTrades;
import com.middlemanagement.registry.ModEntities;
import com.middlemanagement.registry.ModItems;
import com.middlemanagement.worldgen.TowerData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

/** Round 12: company employees out in the world, and company property kept on death. */
@GameTestHolder(MiddleManagement.MODID)
@PrefixGameTestTemplate(false)
public final class EmployeeGameTests {
    private EmployeeGameTests() {}

    private static final long GOOP = 64;

    @GameTest(template = "test_pad")
    public static void employeesBusyNineToFive(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        long before = level.getDayTime();
        ServerPlayer player = TestPlayers.mock(helper);
        player.setGameMode(GameType.SURVIVAL);
        EmployeeEntity e = helper.spawn(ModEntities.EMPLOYEE.get(), new BlockPos(1, 2, 1));
        e.hire(null, level.getRandom());
        e.setDepartment(EmployeeTrades.Department.CATERING);
        try {
            // Day ticks: 0 is 6 AM, so 9 AM is 3000 and 5 PM is 11000.
            level.setDayTime(2999);
            helper.assertFalse(EmployeeEntity.officeHours(level), "8:59 AM is before work");
            level.setDayTime(3000);
            helper.assertTrue(EmployeeEntity.officeHours(level), "9 AM is work");
            level.setDayTime(10999);
            helper.assertTrue(EmployeeEntity.officeHours(level), "4:59 PM is still work");
            level.setDayTime(24000 * 5 + 6000);
            helper.assertTrue(EmployeeEntity.officeHours(level), "noon on day 6 is work");

            player.interactOn(e, InteractionHand.MAIN_HAND);
            helper.assertFalse(player.containerMenu instanceof MerchantMenu, "no trading during office hours");
            helper.assertTrue(e.getTradingPlayer() == null, "and nobody is marked as trading");

            level.setDayTime(11000);
            helper.assertFalse(EmployeeEntity.officeHours(level), "5 PM is home time");
            player.interactOn(e, InteractionHand.MAIN_HAND);
            helper.assertTrue(player.containerMenu instanceof MerchantMenu, "after five, a trade screen opens");
            helper.assertTrue(e.getTradingPlayer() == player, "with this player");
            helper.assertTrue(!e.getOffers().isEmpty(), "and something to trade");
            helper.assertFalse(e.isInvulnerable(), "employees can be hurt now");
            player.closeContainer();
        } finally {
            level.setDayTime(before);
            e.discard();
        }
        helper.succeed();
    }

    /** No trade may turn into free Goop when the Reclamation Unit (1 Goop per 64 of value) is in the loop. */
    @GameTest(template = "test_pad")
    public static void employeeTradesNeverPrintGoop(GameTestHelper helper) {
        Item goop = ModItems.COMPANY_GOOP.get();
        for (EmployeeTrades.Department dept : EmployeeTrades.Department.values()) {
            for (EmployeeTrades.Trade t : EmployeeTrades.of(dept)) {
                MerchantOffer o = t.offer();
                ItemStack result = o.getResult();
                Item paid = o.getItemCostA().item().value();
                int paidCount = o.getItemCostA().count();
                String what = dept.id() + ": " + paidCount + " " + paid + " -> " + result.getCount() + " " + result.getItem();
                helper.assertTrue(o.getItemCostB().isEmpty(), what + " uses one cost");
                if (result.is(goop)) {
                    long value = ItemValues.get(paid) * paidCount;
                    helper.assertTrue(value > 0, what + ": they only buy things with a value");
                    helper.assertTrue(result.getCount() * GOOP * 2 <= value, what + ": pays at most half the reclaim value (" + value + ")");
                } else {
                    helper.assertTrue(paid == goop, what + ": everything else is bought with Goop");
                    long value = ItemValues.get(result.getItem()) * result.getCount();
                    helper.assertTrue(value <= paidCount * GOOP, what + ": can't be reclaimed for more Goop than it cost (" + value + ")");
                }
                helper.assertTrue(o.getMaxUses() > 0 && o.getMaxUses() <= 8, what + ": limited uses a day");
            }
        }
        helper.succeed();
    }

    /** Employees turn up only within the radius (1,000 blocks) of a tower, never inside one. */
    @GameTest(template = "test_pad")
    public static void employeesOnlyNearTowers(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TowerData towers = TowerData.get(level);
        BlockPos pad = helper.absolutePos(new BlockPos(1, 1, 1));
        // A pretend tower 600 blocks east, so the test pad is inside its radius.
        BlockPos origin = pad.offset(600, 0, 0);
        boolean existed = towers.at(origin) != null;
        if (!existed) towers.register(origin, 1);
        BlockPos center = towers.at(origin).center();
        try {
            helper.assertTrue(EmployeeSpawner.branchNear(level, pad) != null, "600 blocks from a tower is close enough");
            BlockPos far = center.offset(0, 0, 1001);
            helper.assertTrue(EmployeeSpawner.branchNear(level, far) == null
                    || !EmployeeSpawner.branchNear(level, far).origin.equals(origin), "1,001 blocks from it is not");

            EmployeeEntity e = null;
            if (towers.containing(pad.above()) == null) {
                e = EmployeeSpawner.spawnAt(level, pad.getX(), pad.getZ(), level.getRandom());
                helper.assertTrue(e != null, "an employee can turn up on open ground near a tower");
                helper.assertTrue(e.branch() != null, "and knows which branch they work for");
                helper.assertTrue(e.hasCustomName(), "and has a name and a department");
                helper.assertTrue(e.getOffers().stream().noneMatch(o -> o.getResult().is(Items.FILLED_MAP)),
                        "no paper map trade: directions are a button on the trade screen now");
                e.discard();
            }
        } finally {
            if (!existed) towers.towers().remove(origin);
            towers.setDirty();
        }
        helper.succeed();
    }

    /**
     * Employees can be hurt, about as tough as a Level 1 guard. They hold a grudge against whoever hit them (no trades),
     * hit back at whoever hurt them, call in coworkers, and ignore a stray guard bolt.
     */
    @GameTest(template = "test_pad", timeoutTicks = 100)
    public static void employeesHitBackOnlyWhenHit(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        long before = level.getDayTime();
        ServerPlayer rude = TestPlayers.mock(helper);
        rude.setGameMode(GameType.SURVIVAL);
        ServerPlayer polite = TestPlayers.mock(helper);
        polite.setGameMode(GameType.SURVIVAL);
        EmployeeEntity e = helper.spawn(ModEntities.EMPLOYEE.get(), new BlockPos(1, 1, 1));
        e.hire(helper.absolutePos(new BlockPos(1, 1, 1)).offset(300, 0, -400), level.getRandom());
        helper.assertTrue(e.getMaxHealth() == com.middlemanagement.npc.GuardEntity.TIER_HEALTH[0], "as tough as a Level 1 guard");
        helper.assertFalse(e.isInvulnerable(), "can be hurt");
        try {
            level.setDayTime(12000);
            helper.assertTrue(e.hurt(rude.damageSources().playerAttack(rude), 4.0F), "a punch lands");
            helper.assertTrue(e.getHealth() < e.getMaxHealth(), "and hurts");
            helper.assertTrue(e.isAlive(), "but doesn't kill");
            helper.assertTrue(e.holdsGrudge(rude), "they remember who did it");
            helper.assertFalse(e.holdsGrudge(polite), "and only who did it");
            rude.interactOn(e, InteractionHand.MAIN_HAND);
            helper.assertFalse(rude.containerMenu instanceof MerchantMenu, "no trades for someone who hit them");
            polite.interactOn(e, InteractionHand.MAIN_HAND);
            helper.assertTrue(polite.containerMenu instanceof MerchantMenu, "everyone else can still trade");
            EmployeeEntity.tellOffice(polite);
            polite.closeContainer();
        } finally {
            level.setDayTime(before);
        }
        helper.assertTrue("north".equals(EmployeeEntity.compass(0, -10)), "north is -Z");
        helper.assertTrue("east".equals(EmployeeEntity.compass(10, 0)), "east is +X");
        helper.assertTrue("southwest".equals(EmployeeEntity.compass(-10, 10)), "southwest");
        helper.assertTrue("northeast".equals(EmployeeEntity.compass(7, -7)), "northeast");

        // Retaliation, on fresh employees nobody has upset yet.
        EmployeeEntity worker = helper.spawn(ModEntities.EMPLOYEE.get(), new BlockPos(1, 1, 3));
        EmployeeEntity coworker = helper.spawn(ModEntities.EMPLOYEE.get(), new BlockPos(3, 1, 3));
        worker.hire(null, level.getRandom());
        coworker.hire(null, level.getRandom());
        com.middlemanagement.npc.GuardEntity guard = helper.spawn(ModEntities.GUARD.get(), new BlockPos(3, 1, 1));
        guard.setNoAi(true);
        net.minecraft.world.entity.animal.Pig pig = helper.spawn(net.minecraft.world.entity.EntityType.PIG, new BlockPos(4, 1, 4));
        pig.setNoAi(true);
        var health = pig.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
        if (health != null) health.setBaseValue(200.0);
        pig.setHealth(200.0F);
        worker.invulnerableTime = 0;
        worker.hurt(level.damageSources().mobAttack(guard), 1.0F);
        helper.runAfterDelay(6, () -> {
            helper.assertTrue(worker.getTarget() == null, "a stray guard bolt is not a reason to fight");
            worker.invulnerableTime = 0;
            worker.hurt(level.damageSources().mobAttack(pig), 1.0F);
        });
        helper.runAfterDelay(14, () -> {
            helper.assertTrue(worker.getTarget() == pig, "they hit back at whoever hurt them");
            helper.assertTrue(coworker.getTarget() == pig, "and the coworker joins in");
            e.discard();
            worker.discard();
            coworker.discard();
            guard.discard();
            pig.discard();
            helper.succeed();
        });
    }

    /** Level 11: company property stays with you when you die (anywhere in the inventory); nothing else does. */
    @GameTest(template = "test_pad")
    public static void companyPropertyKeptOnDeath(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.mock(helper);
        player.setGameMode(GameType.SURVIVAL);
        CareerService.setLevel(player, 11);
        CareerData data = CareerService.get(player);
        helper.assertTrue(PromotionPerks.keepsCompanyProperty(player), "Level 11 has the perk");
        player.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 5));                    // hotbar, not company
        player.getInventory().setItem(20, new ItemStack(ModItems.COMPANY_GOOP.get(), 12));      // backpack, company
        player.getInventory().setItem(38, new ItemStack(com.middlemanagement.gear.GearItems.SECURITY_CHESTPLATE.get())); // worn
        // Every mock player joins at world spawn; die on this test's own pad so other tests' drops aren't counted.
        player.moveTo(helper.absoluteVec(new net.minecraft.world.phys.Vec3(2.5, 1, 2.5)));
        player.hurt(helper.getLevel().damageSources().genericKill(), Float.MAX_VALUE);
        helper.assertTrue(player.isDeadOrDying(), "the player died");
        helper.assertTrue(data.extras.contains("keptItems"), "company property set aside");
        helper.assertTrue(helper.getLevel().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(8)).stream()
                .anyMatch(i -> i.getItem().is(Items.DIAMOND)), "the hotbar diamonds dropped: the hotbar is no longer kept");
        helper.assertTrue(helper.getLevel().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(8)).stream()
                .noneMatch(i -> i.getItem().is(ModItems.COMPANY_GOOP.get())), "no Goop on the floor");
        PromotionPerks.restoreHotbar(player);
        helper.assertTrue(player.getInventory().getItem(20).is(ModItems.COMPANY_GOOP.get())
                && player.getInventory().getItem(20).getCount() == 12, "Goop back in the same slot");
        helper.assertTrue(player.getInventory().getItem(38).is(com.middlemanagement.gear.GearItems.SECURITY_CHESTPLATE.get()),
                "company armor back on");
        helper.assertTrue(player.getInventory().getItem(0).isEmpty(), "no diamonds came back");
        helper.assertTrue(PromotionPerks.companyProperty(new ItemStack(ModItems.EMPLOYEE_HANDBOOK.get())), "the handbook counts");
        helper.assertFalse(PromotionPerks.companyProperty(new ItemStack(Items.NETHERITE_SWORD)), "a netherite sword doesn't");
        helper.succeed();
    }
}
