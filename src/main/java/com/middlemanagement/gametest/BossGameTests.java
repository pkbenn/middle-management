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
}
