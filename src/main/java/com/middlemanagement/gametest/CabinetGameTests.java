package com.middlemanagement.gametest;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.economy.StandingOrders;
import com.middlemanagement.keycard.FilingCabinetData;
import com.middlemanagement.keycard.KeycardService;
import com.middlemanagement.registry.ModAttachments;
import com.middlemanagement.research.BottomDrawer;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Dr. Pike's filing cabinet project (without a backpack mod) and standing orders. */
@GameTestHolder(MiddleManagement.MODID)
@PrefixGameTestTemplate(false)
public final class CabinetGameTests {
    private CabinetGameTests() {}

    @GameTest(template = "test_pad")
    public static void pikeDoublesTheDrawer(GameTestHelper helper) {
        ServerPlayer p = TestPlayers.survivor(helper);
        try {
            CareerData d = CareerService.get(p);
            d.hired = true;
            d.level = 3;
            p.getInventory().add(new ItemStack(Items.BOOK, BottomDrawer.BOOKS));
            p.getInventory().add(new ItemStack(Items.ENDER_PEARL, BottomDrawer.PEARLS));
            helper.assertFalse(BottomDrawer.ready(d, p), "not before Level 4");
            FilingCabinetData drawer = p.getData(ModAttachments.FILING_CABINET.get());
            for (int i = 0; i < FilingCabinetData.SIZE; i++) drawer.items.setItem(i, new ItemStack(Items.DIRT, 64));
            helper.assertValueEqual(KeycardService.fileAway(p, new ItemStack(Items.STONE), 10), 10, "a full drawer takes nothing");
            d.level = 4;
            BottomDrawer.claim(p);
            helper.assertValueEqual(BottomDrawer.done(d), 1, "first step done");
            helper.assertFalse(p.getInventory().contains(new ItemStack(Items.BOOK)), "the books are filed");
            helper.assertValueEqual(KeycardService.fileAway(p, new ItemStack(Items.STONE), 27 * 64 + 5), 5, "27 more slots, and the rest comes back");
            var copy = new FilingCabinetData();
            copy.deserializeNBT(p.registryAccess(), drawer.serializeNBT(p.registryAccess()));
            helper.assertTrue(copy.items.getItem(26).is(Items.DIRT) && copy.lower.getItem(26).is(Items.STONE), "both halves are saved");
        } finally {
            helper.getLevel().getServer().getPlayerList().remove(p);
        }
        helper.succeed();
    }

    /** Taking the backpack mod out and saving must not lose the pointer to what's in the hidden backpack. */
    @GameTest(template = "test_pad")
    public static void aMissingBackpackModKeepsItsDrawer(GameTestHelper helper) {
        var saved = new net.minecraft.nbt.CompoundTag();
        var pack = new net.minecraft.nbt.CompoundTag();
        pack.putString("id", "not_installed:backpack");
        pack.putInt("count", 1);
        saved.put("backpack", pack);
        var registries = helper.getLevel().registryAccess();
        var drawer = new FilingCabinetData();
        drawer.deserializeNBT(registries, saved);
        helper.assertTrue(drawer.backpack.isEmpty(), "nothing to open");
        helper.assertTrue(pack.equals(drawer.serializeNBT(registries).get("backpack")), "saved as it was");
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void standingOrdersComeOnceADay(GameTestHelper helper) {
        ServerPlayer p = TestPlayers.survivor(helper);
        try {
            CareerData d = CareerService.get(p);
            d.hired = true;
            d.level = d.keycardLevel = 5;
            d.credits = 1_000_000;
            StandingOrders.add(p, "minecraft:torch", 64);
            StandingOrders.add(p, "middlemanagement:company_goop", 1);
            helper.assertValueEqual(StandingOrders.orders(d).size(), 1, "torches yes, goop no");
            StandingOrders.deliver(p);
            helper.assertValueEqual(d.credits, 1_000_000L, "nothing on the day it's placed");
            d.extras.putLong("ordersDay", -1);
            StandingOrders.deliver(p);
            StandingOrders.deliver(p);
            var drawer = p.getData(ModAttachments.FILING_CABINET.get());
            helper.assertValueEqual(drawer.items.countItem(Items.TORCH), 64, "one stack in the cabinet, not two");
            helper.assertValueEqual(d.credits, 1_000_000L - StandingOrders.price(Items.TORCH, 64, d.shopLevel()), "charged once");
            helper.assertTrue(StandingOrders.price(Items.TORCH, 64, 5) > 64 * com.middlemanagement.economy.ShopRules.unitPrice(Items.TORCH, 5), "at a premium");
            d.credits = 0;
            d.extras.putLong("ordersDay", -1);
            StandingOrders.deliver(p);
            helper.assertValueEqual(drawer.items.countItem(Items.TORCH), 64, "no credits, no torches");
            StandingOrders.remove(p, "minecraft:torch");
            helper.assertTrue(StandingOrders.orders(d).isEmpty(), "stopped");
        } finally {
            helper.getLevel().getServer().getPlayerList().remove(p);
        }
        helper.succeed();
    }
}
