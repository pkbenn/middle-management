package com.middlemanagement.gametest;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.life.DuneStriderEntity;
import com.middlemanagement.life.LostInternEntity;
import com.middlemanagement.registry.ModEntities;
import com.middlemanagement.worldgen.TowerData;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Round 25: the Dune Strider herd, the Lost Intern. */
@GameTestHolder(MiddleManagement.MODID)
@PrefixGameTestTemplate(false)
public final class LifeGameTests {
    private LifeGameTests() {}

    @GameTest(template = "test_pad")
    public static void hurtOneStriderAndTheHerdBolts(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer p = TestPlayers.survivor(helper);
        DuneStriderEntity a = ModEntities.DUNE_STRIDER.get().create(level);
        DuneStriderEntity b = ModEntities.DUNE_STRIDER.get().create(level);
        helper.assertTrue(a != null && b != null, "two striders");
        a.moveTo(helper.absoluteVec(new Vec3(2.5, 2, 2.5)));
        b.moveTo(helper.absoluteVec(new Vec3(5.5, 2, 5.5)));
        level.addFreshEntity(a);
        level.addFreshEntity(b);
        a.hurt(level.damageSources().playerAttack(p), 1);
        helper.assertTrue(b.getLastHurtByMob() == p, "the whole herd knows who did it");
        helper.assertTrue(a.isFood(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.CACTUS)), "they eat cactus");
        a.discard();
        b.discard();
        p.discard();
        helper.succeed();
    }

    @GameTest(template = "test_pad", timeoutTicks = 100)
    public static void walkALostInternHomeForAPaycheque(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer p = TestPlayers.survivor(helper);
        CareerData d = CareerService.get(p);
        d.hired = true;
        d.level = 2;
        long before = d.credits;
        BlockPos origin = helper.absolutePos(new BlockPos(0, 1, 0));
        TowerData.Tower tower = TowerData.get(level).register(origin, 1);
        LostInternEntity intern = ModEntities.LOST_INTERN.get().create(level);
        helper.assertTrue(intern != null, "an intern");
        Vec3 c = Vec3.atBottomCenterOf(tower.center());
        intern.moveTo(c.x, c.y, c.z);
        p.moveTo(c.x + 1, c.y, c.z);
        level.addFreshEntity(intern);
        helper.assertTrue(intern.hurt(level.damageSources().generic(), 5) == false, "nothing hurts an intern");
        intern.interact(p, InteractionHand.MAIN_HAND);
        helper.succeedWhen(() -> {
            helper.assertTrue(intern.isRemoved(), "they head inside");
            helper.assertTrue(d.credits > before, "and HR pays you");
            TowerData.get(level).towers().remove(origin);
            p.discard();
        });
    }

    @GameTest(template = "test_pad")
    public static void shootDownACourierForItsParcel(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer p = TestPlayers.survivor(helper);
        CareerData d = CareerService.get(p);
        d.hired = true;
        d.level = 4;
        d.credits = 1_000_000;
        BlockPos origin = helper.absolutePos(new BlockPos(0, 1, 0));
        TowerData.Tower tower = TowerData.get(level).register(origin, 1);
        var drone = com.middlemanagement.life.CourierDroneEntity.launch(level, tower, java.util.List.of(tower));
        helper.assertTrue(drone != null && drone.isAlive(), "a courier takes off");
        drone.hurt(level.damageSources().playerAttack(p), 100);
        helper.assertTrue(d.credits < 1_000_000, "the mailroom docks your pay");
        var parcel = new net.minecraft.world.item.ItemStack(com.middlemanagement.registry.ModItems.COMPANY_PARCEL.get());
        p.setItemInHand(InteractionHand.MAIN_HAND, parcel);
        int before = p.getInventory().items.stream().mapToInt(net.minecraft.world.item.ItemStack::getCount).sum();
        parcel.use(level, p, InteractionHand.MAIN_HAND);
        int after = p.getInventory().items.stream().mapToInt(net.minecraft.world.item.ItemStack::getCount).sum();
        helper.assertTrue(after > before - 1, "the parcel had something in it");
        TowerData.get(level).towers().remove(origin);
        p.discard();
        helper.succeed();
    }
}
