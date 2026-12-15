package com.middlemanagement.gametest;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.boss.EggSacEntity;
import com.middlemanagement.boss.NestQueenEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Round 25 bosses. */
@GameTestHolder(MiddleManagement.MODID)
@PrefixGameTestTemplate(false)
public final class BossGameTests {
    private BossGameTests() {}

    @GameTest(template = "test_pad", timeoutTicks = 60)
    public static void popTheEggSacsBeforeTheQueenCanBeHurt(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        NestQueenEntity queen = NestQueenEntity.summon(level, helper.absolutePos(new BlockPos(4, 1, 4)));
        helper.assertTrue(queen != null, "a queen");
        helper.runAfterDelay(2, () -> {
            var sacs = level.getEntitiesOfClass(EggSacEntity.class, queen.getBoundingBox().inflate(32));
            helper.assertTrue(sacs.size() >= NestQueenEntity.SACS, "she lays her sacs");
            helper.assertFalse(queen.hurt(level.damageSources().generic(), 10), "the sacs shield her");
            sacs.forEach(s -> s.discard());
            helper.assertTrue(queen.hurt(level.damageSources().generic(), 10), "sacs popped: she can be hurt");
            queen.setHealth(NestQueenEntity.MAX_HEALTH * 0.6F);
            helper.runAfterDelay(2, () -> {
                var more = level.getEntitiesOfClass(EggSacEntity.class, queen.getBoundingBox().inflate(32));
                helper.assertTrue(!more.isEmpty(), "she lays again at two thirds");
                more.forEach(s -> s.discard());
                queen.discard();
                helper.succeed();
            });
        });
    }

    @GameTest(template = "test_pad", timeoutTicks = 40)
    public static void theChairmanBringsSecurityAndMoreAtHalfHealth(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var chairman = com.middlemanagement.boss.ChairmanEntity.arrive(level, helper.absolutePos(new BlockPos(4, 1, 4)));
        helper.assertTrue(chairman != null, "the Chairman");
        helper.runAfterDelay(2, () -> {
            var box = chairman.getBoundingBox().inflate(16);
            int detail = level.getEntitiesOfClass(net.minecraft.world.entity.monster.Vindicator.class, box).size();
            helper.assertTrue(detail >= com.middlemanagement.boss.ChairmanEntity.DETAIL, "his security detail: " + detail);
            chairman.setHealth(com.middlemanagement.boss.ChairmanEntity.MAX_HEALTH * 0.4F);
            helper.runAfterDelay(2, () -> {
                int more = level.getEntitiesOfClass(net.minecraft.world.entity.monster.Vindicator.class, box).size();
                helper.assertTrue(more >= 2 * com.middlemanagement.boss.ChairmanEntity.DETAIL, "reinforcements at half health");
                level.getEntitiesOfClass(net.minecraft.world.entity.monster.Vindicator.class, box).forEach(v -> v.discard());
                chairman.discard();
                helper.succeed();
            });
        });
    }

    /** Floor 13 goes up above the desk and comes down when he falls; a frozen slot can't be held; clearance is 5% off. */
    @GameTest(template = "test_pad", timeoutTicks = 100)
    public static void theAuditorGeneralFreezesASlotAndClearanceTakesFivePercent(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos desk = helper.absolutePos(new BlockPos(2, 1, 2));
        var auditor = com.middlemanagement.boss.AuditorGeneralEntity.summon(level, desk);
        helper.assertTrue(auditor != null, "the Auditor General");
        BlockPos wall = new BlockPos(desk.getX() + com.middlemanagement.boss.AuditorGeneralEntity.R, com.middlemanagement.boss.AuditorGeneralEntity.floor13(level) + 1, desk.getZ());
        helper.assertTrue(level.getBlockState(wall).is(net.minecraft.world.level.block.Blocks.YELLOW_TERRACOTTA), "Floor 13's walls");

        net.minecraft.server.level.ServerPlayer player = TestPlayers.mock(helper);
        player.getInventory().selected = 0;
        com.middlemanagement.boss.AuditorGeneralEntity.freeze(player, level.getGameTime());
        helper.assertValueEqual(player.getInventory().selected, 1, "moved off the frozen slot");
        player.getInventory().selected = 0;
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.tick.PlayerTickEvent.Post(player));
        helper.assertValueEqual(player.getInventory().selected, 1, "can't pick the frozen slot back up");
        player.getPersistentData().remove(com.middlemanagement.boss.AuditorGeneralEntity.FROZEN_UNTIL);

        var data = com.middlemanagement.career.CareerService.get(player);
        helper.assertValueEqual(com.middlemanagement.boss.AuditorGeneralEntity.cleared(data, 1000), 1000L, "no discount before the audit");
        data.extras.putBoolean(com.middlemanagement.boss.AuditorGeneralEntity.CLEARANCE, true);
        helper.assertValueEqual(com.middlemanagement.boss.AuditorGeneralEntity.cleared(data, 1000), 950L, "5% off after");

        auditor.die(level.damageSources().generic());
        auditor.discard();
        helper.assertTrue(level.getBlockState(wall).isAir(), "Floor 13 is taken down");
        helper.succeed();
    }
}
