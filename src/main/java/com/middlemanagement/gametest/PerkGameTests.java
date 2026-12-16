package com.middlemanagement.gametest;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.career.Perks;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Performance Points: earned per promotion, spent on ranks, attributes follow, weekly respec. */
@GameTestHolder(MiddleManagement.MODID)
@PrefixGameTestTemplate(false)
public final class PerkGameTests {
    private PerkGameTests() {}

    @GameTest(template = "test_pad")
    public static void pointsBuyRanksAndRespecOncePerWeek(GameTestHelper helper) {
        ServerPlayer p = TestPlayers.survivor(helper);
        CareerData d = CareerService.get(p);
        d.hired = true;
        d.level = 3;
        helper.assertValueEqual(Perks.earned(p, d), 2, "one point per promotion");
        Perks.buy(p, "vitality");
        Perks.buy(p, "vitality");
        helper.assertValueEqual(p.getMaxHealth(), 28.0F, "two ranks of Vitality: +4 hearts");
        Perks.buy(p, "bruiser");
        helper.assertValueEqual(Perks.rank(d, Perks.Perk.BRUISER), 0, "no points left");
        helper.assertValueEqual(Perks.respec(p), 1, "first respec this week");
        helper.assertValueEqual(p.getMaxHealth(), 20.0F, "ranks taken back");
        helper.assertValueEqual(Perks.free(p, d), 2, "points back to spend");
        helper.assertValueEqual(Perks.respec(p), 0, "only once a week");
        p.discard();
        helper.succeed();
    }
}
