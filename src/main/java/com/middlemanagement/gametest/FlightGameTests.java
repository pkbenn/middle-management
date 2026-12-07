package com.middlemanagement.gametest;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.gear.CompanyArmor;
import com.middlemanagement.gear.GearService;
import com.middlemanagement.gear.Module;
import com.middlemanagement.gear.SuitPower;
import com.middlemanagement.gear.SynergyArmorItem;
import com.middlemanagement.worldgen.TowerData;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Round 13 QA: personal flight on the server side. The server takes flight away from anyone who is flying without
 * {@code mayFly()}, so these prove the suit and the Level 12 perk really grant it (and take it back).
 */
@GameTestHolder(MiddleManagement.MODID)
@PrefixGameTestTemplate(false)
public final class FlightGameTests {
    private FlightGameTests() {}

    private static void tick(ServerPlayer player, int ticks) {
        for (int i = 0; i < ticks; i++) player.doTick();
    }

    private static String state(ServerPlayer player) {
        return "mayFly=" + player.mayFly() + " attr=" + player.getAttributeValue(NeoForgeMod.CREATIVE_FLIGHT)
                + " flying=" + player.getAbilities().flying + " modules=" + GearService.modules(player);
    }

    @GameTest(template = "test_pad", batch = "flight")
    public static void executiveFlightSuitLetsYouFly(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.mock(helper);
        player.setGameMode(GameType.SURVIVAL);
        for (EquipmentSlot slot : CompanyArmor.ARMOR_SLOTS) {
            ItemStack piece = CompanyArmor.piece(CompanyArmor.Line.SYNERGY, slot);
            if (slot == EquipmentSlot.CHEST) SynergyArmorItem.setModules(piece, List.of(Module.EXECUTIVE_FLIGHT));
            SuitPower.setCharge(piece, SuitPower.PIECE_CAPACITY);
            player.setItemSlot(slot, piece);
        }
        tick(player, 21);
        helper.assertTrue(player.mayFly(), "a charged Executive Flight suit lets you fly: " + state(player));

        player.getAbilities().flying = true;
        tick(player, 25);
        helper.assertTrue(player.getAbilities().flying, "the server lets you keep flying: " + state(player));

        SuitPower.setCharge(player.getItemBySlot(EquipmentSlot.CHEST), 0);
        tick(player, 21);
        helper.assertTrue(!player.mayFly(), "a dry suit stops flight: " + state(player));
        helper.assertTrue(!player.getAbilities().flying, "and the server grounds you: " + state(player));
        helper.succeed();
    }

    @GameTest(template = "test_pad", batch = "flight")
    public static void levelTwelveFliesOnCompanyGroundsOnly(GameTestHelper helper) {
        TowerData towers = TowerData.get(helper.getLevel());
        // A stand-in tower whose center is the test pad, so the player stays in loaded, solid ground.
        BlockPos pad = helper.absolutePos(new BlockPos(1, 1, 1));
        BlockPos origin = pad.offset(-20, -1, -20);
        boolean existed = towers.at(origin) != null;
        if (!existed) towers.register(origin, 1);
        try {
            ServerPlayer player = TestPlayers.mock(helper);
            player.setGameMode(GameType.SURVIVAL);
            // Straight to Level 12 without promote(): a real promotion to 12 would start the ending for the test world.
            CareerData data = CareerService.get(player);
            data.hired = true;
            data.level = 12;
            BlockPos center = towers.at(origin).center();
            player.teleportTo(pad.getX() + 0.5, pad.getY(), pad.getZ() + 0.5);
            tick(player, 41);
            helper.assertTrue(player.mayFly(), "Level 12 flies beside the tower: " + state(player));

            player.getAbilities().flying = true;
            tick(player, 25);
            helper.assertTrue(player.getAbilities().flying, "the server lets you keep flying: " + state(player));

            player.teleportTo(center.getX() + 400.5, center.getY() + 20, center.getZ() + 0.5);
            tick(player, 41);
            helper.assertTrue(!player.mayFly(), "no flight 400 blocks from any tower: " + state(player));
            helper.assertTrue(!player.getAbilities().flying, "and the server grounds you: " + state(player));
            helper.succeed();
        } finally {
            if (!existed) {
                towers.towers().remove(origin);
                towers.setDirty();
            }
        }
    }
}
