package com.middlemanagement.gametest;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.economy.Requisitions;
import com.middlemanagement.gear.ArmorStationBlockEntity;
import com.middlemanagement.gear.ArmorStationMenu;
import com.middlemanagement.gear.GearItems;
import com.middlemanagement.gear.GearService;
import com.middlemanagement.gear.Infusion;
import com.middlemanagement.gear.Module;
import com.middlemanagement.gear.SuitPower;
import com.middlemanagement.gear.SynergyArmorItem;
import com.middlemanagement.registry.ModBlocks;
import com.middlemanagement.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Round 11: the Armor Station (infusion, modules, fuel), suit billing, requisitions. */
@GameTestHolder(MiddleManagement.MODID)
@PrefixGameTestTemplate(false)
public final class StationGameTests {
    private StationGameTests() {}

    private static ArmorStationBlockEntity station(GameTestHelper helper) {
        BlockPos rel = new BlockPos(1, 1, 1);
        helper.setBlock(rel, ModBlocks.ARMOR_STATION.get());
        return (ArmorStationBlockEntity) helper.getBlockEntity(rel);
    }

    private static float armor(ItemStack stack, EquipmentSlot slot) {
        return Infusion.of(stack, slot).armor();
    }

    @GameTest(template = "test_pad")
    public static void infusionReplacesNeverStacks(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.mock(helper);
        player.setGameMode(GameType.SURVIVAL);
        ArmorStationBlockEntity be = station(helper);
        ArmorStationMenu menu = new ArmorStationMenu(1, player.getInventory(), be);

        ItemStack suit = new ItemStack(GearItems.SYNERGY_CHESTPLATE.get());
        float frame = armor(suit, EquipmentSlot.CHEST);
        float diamond = armor(new ItemStack(Items.DIAMOND_CHESTPLATE), EquipmentSlot.CHEST);
        float netherite = armor(new ItemStack(Items.NETHERITE_CHESTPLATE), EquipmentSlot.CHEST);
        helper.assertTrue(frame > 0 && frame < diamond, "the bare frame is light, got " + frame);
        be.items.setStackInSlot(ArmorStationBlockEntity.SUIT, suit);

        // Wrong slot: boots won't go into a chestplate.
        be.items.setStackInSlot(ArmorStationBlockEntity.DONOR, new ItemStack(Items.DIAMOND_BOOTS));
        menu.clickMenuButton(player, ArmorStationMenu.BUTTON_INFUSE);
        helper.assertTrue(Infusion.get(be.items.getStackInSlot(ArmorStationBlockEntity.SUIT)) == null, "boots refused");
        helper.assertTrue(!be.items.getStackInSlot(ArmorStationBlockEntity.DONOR).isEmpty(), "and handed back untouched");

        // Diamond, twice: still diamond.
        be.items.setStackInSlot(ArmorStationBlockEntity.DONOR, new ItemStack(Items.DIAMOND_CHESTPLATE, 2));
        menu.clickMenuButton(player, ArmorStationMenu.BUTTON_INFUSE);
        float once = armor(be.items.getStackInSlot(ArmorStationBlockEntity.SUIT), EquipmentSlot.CHEST);
        helper.assertValueEqual(once, frame + diamond, "frame + diamond");
        helper.assertValueEqual(be.items.getStackInSlot(ArmorStationBlockEntity.DONOR).getCount(), 1, "one donor used up");
        menu.clickMenuButton(player, ArmorStationMenu.BUTTON_INFUSE);
        float twice = armor(be.items.getStackInSlot(ArmorStationBlockEntity.SUIT), EquipmentSlot.CHEST);
        helper.assertValueEqual(twice, once, "a second diamond doesn't stack");

        // Swap to netherite: replaces diamond, and beats plain netherite.
        be.items.setStackInSlot(ArmorStationBlockEntity.DONOR, new ItemStack(Items.NETHERITE_CHESTPLATE));
        menu.clickMenuButton(player, ArmorStationMenu.BUTTON_INFUSE);
        ItemStack done = be.items.getStackInSlot(ArmorStationBlockEntity.SUIT);
        helper.assertValueEqual(armor(done, EquipmentSlot.CHEST), frame + netherite, "frame + netherite");
        helper.assertTrue(armor(done, EquipmentSlot.CHEST) > netherite, "infused Synergy beats netherite");
        helper.assertTrue(Infusion.of(done, EquipmentSlot.CHEST).toughness() > Infusion.of(new ItemStack(Items.NETHERITE_CHESTPLATE), EquipmentSlot.CHEST).toughness(),
                "and on toughness");
        helper.assertValueEqual(Infusion.get(done).item(), "minecraft:netherite_chestplate", "remembers its donor");

        // Something with no protection at all is refused.
        be.items.setStackInSlot(ArmorStationBlockEntity.DONOR, new ItemStack(Items.ELYTRA));
        menu.clickMenuButton(player, ArmorStationMenu.BUTTON_INFUSE);
        helper.assertValueEqual(Infusion.get(be.items.getStackInSlot(ArmorStationBlockEntity.SUIT)).item(), "minecraft:netherite_chestplate",
                "an elytra adds nothing, so it's refused");
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void stationModulesMaxTwo(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.mock(helper);
        player.setGameMode(GameType.SURVIVAL);
        ArmorStationBlockEntity be = station(helper);
        ArmorStationMenu menu = new ArmorStationMenu(1, player.getInventory(), be);
        be.items.setStackInSlot(ArmorStationBlockEntity.SUIT, new ItemStack(GearItems.SYNERGY_BOOTS.get()));

        be.items.setStackInSlot(ArmorStationBlockEntity.MODULE, new ItemStack(GearItems.module(Module.FAST_TRACK)));
        menu.clickMenuButton(player, ArmorStationMenu.BUTTON_INSTALL);
        helper.assertTrue(SynergyArmorItem.modules(be.items.getStackInSlot(ArmorStationBlockEntity.SUIT)).isEmpty(), "leggings module refused by boots");

        be.items.setStackInSlot(ArmorStationBlockEntity.MODULE, new ItemStack(GearItems.module(Module.GOLDEN_PARACHUTE)));
        menu.clickMenuButton(player, ArmorStationMenu.BUTTON_INSTALL);
        be.items.setStackInSlot(ArmorStationBlockEntity.MODULE, new ItemStack(GearItems.module(Module.UPWARD_MOBILITY)));
        menu.clickMenuButton(player, ArmorStationMenu.BUTTON_INSTALL);
        ItemStack boots = be.items.getStackInSlot(ArmorStationBlockEntity.SUIT);
        helper.assertValueEqual(SynergyArmorItem.modules(boots).size(), 2, "two installed");
        helper.assertTrue(be.items.getStackInSlot(ArmorStationBlockEntity.MODULE).isEmpty(), "chips went in");
        helper.assertValueEqual(SuitPower.maxDraw(boots), 2 * SuitPower.MODULE_DRAW, "two modules draw 2 a minute");

        menu.clickMenuButton(player, ArmorStationMenu.BUTTON_REMOVE_FIRST);
        helper.assertValueEqual(SynergyArmorItem.modules(be.items.getStackInSlot(ArmorStationBlockEntity.SUIT)).size(), 1, "one left");
        helper.assertTrue(be.items.getStackInSlot(ArmorStationBlockEntity.MODULE).is(GearItems.module(Module.GOLDEN_PARACHUTE)),
                "removed chip lands in the module slot");
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void fuelRankingAndCharging(GameTestHelper helper) {
        int enriched = SuitPower.fuelUnits(new ItemStack(ModItems.ENRICHED_GOOP.get()));
        int goop = SuitPower.fuelUnits(new ItemStack(ModItems.COMPANY_GOOP.get()));
        int block = SuitPower.fuelUnits(new ItemStack(ModItems.GOOP_BLOCK.get()));
        helper.assertTrue(enriched > goop, "Enriched Goop beats Goop");
        helper.assertTrue(block == 9 * goop, "a Goop Block is nine Goop");
        // Crushing one Goop gives six bio fuel: burning those must be worse than burning the Goop.
        helper.assertTrue(6 * SuitPower.BIO_UNITS < goop, "bio fuel is worse than the Goop it came from");
        helper.assertTrue(SuitPower.BIO_UNITS > 0, "but it still burns");
        helper.assertValueEqual(SuitPower.fuelUnits(new ItemStack(Items.COAL)), 0, "coal isn't fuel");
        helper.assertTrue(SuitPower.creditsPerCharge() * 1.0 / SuitPower.UNITS > 0, "credits cost something");

        ArmorStationBlockEntity be = station(helper);
        be.items.setStackInSlot(ArmorStationBlockEntity.FUEL, new ItemStack(ModItems.ENRICHED_GOOP.get(), 8));
        ItemStack suit = new ItemStack(GearItems.SYNERGY_HELMET.get());
        be.items.setStackInSlot(ArmorStationBlockEntity.SUIT, suit);
        for (int i = 0; i < 200; i++) be.serverTick();
        helper.assertTrue(be.items.getStackInSlot(ArmorStationBlockEntity.FUEL).isEmpty(), "all eight burned");
        ItemStack charged = be.items.getStackInSlot(ArmorStationBlockEntity.SUIT);
        helper.assertValueEqual(SuitPower.charge(charged), SuitPower.PIECE_CAPACITY, "piece filled to 240 charge");
        helper.assertValueEqual(be.tank(), 8 * enriched - SuitPower.PIECE_CAPACITY, "the rest waits in the tank");
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void creditBillingAndOffline(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.mock(helper);
        player.setGameMode(GameType.SURVIVAL);
        CareerService.setLevel(player, 10);
        CareerData d = CareerService.get(player);
        ItemStack boots = new ItemStack(GearItems.SYNERGY_BOOTS.get());
        SynergyArmorItem.setModules(boots, java.util.List.of(Module.UPWARD_MOBILITY));
        player.setItemSlot(EquipmentSlot.FEET, boots);
        long price = SuitPower.creditsPerCharge();
        d.credits = price * 2;

        // Dry piece, billing on: one whole charge is bought and the module keeps running.
        helper.assertTrue(SuitPower.canRun(player, boots), "credits can carry it");
        SuitPower.bill(player);
        int perBill = SuitPower.BILL_TICKS / 20;
        helper.assertValueEqual(d.credits, price, "one charge billed");
        helper.assertValueEqual(SuitPower.charge(player.getItemBySlot(EquipmentSlot.FEET)), SuitPower.UNITS - perBill, "the rest of that charge stays on the piece");

        // Own charge comes first.
        SuitPower.setCharge(player.getItemBySlot(EquipmentSlot.FEET), SuitPower.UNITS * 10);
        SuitPower.bill(player);
        helper.assertValueEqual(d.credits, price, "no credits while the piece has charge");

        // Billing off and dry: the module goes offline.
        SuitPower.setBilling(d, false);
        SuitPower.setCharge(player.getItemBySlot(EquipmentSlot.FEET), 0);
        SuitPower.bill(player);
        helper.assertTrue(!SuitPower.canRun(player, player.getItemBySlot(EquipmentSlot.FEET)), "can't run");
        GearService.refresh(player);
        helper.assertTrue(!GearService.modules(player).contains(Module.UPWARD_MOBILITY), "module offline");
        helper.assertValueEqual(d.credits, price, "nothing billed with billing off");

        // Refuel and it's back.
        SuitPower.setCharge(player.getItemBySlot(EquipmentSlot.FEET), SuitPower.UNITS);
        GearService.refresh(player);
        helper.assertTrue(GearService.modules(player).contains(Module.UPWARD_MOBILITY), "back online with charge");
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void requisitionsCoverUncraftables(GameTestHelper helper) {
        if (net.neoforged.fml.ModList.get().isLoaded("mekanism")) {
            // Mekanism's Combiner makes ores (diamonds + cobblestone), so in a pack with it they come from a recipe instead.
            helper.assertTrue(!Requisitions.contains(Items.DIAMOND_ORE), "diamond ore: Mekanism makes it, so it isn't a requisition");
        } else {
            helper.assertTrue(Requisitions.contains(Items.DIAMOND_ORE), "diamond ore: nothing makes it, so it's a requisition");
        }
        helper.assertTrue(!Requisitions.contains(Items.DIAMOND), "diamonds come out of a recipe (the block), so they aren't");
        helper.assertTrue(!Requisitions.contains(GearItems.SYNERGY_CHESTPLATE.get()), "company property is never a requisition");
        helper.assertValueEqual(Requisitions.buyValue(Items.DIAMOND_ORE, 8192), 8192L, "a real value wins over a stand-in");
        helper.assertValueEqual(Requisitions.standIn(Items.DIAMOND_ORE), 4_096L, "ores never get the cheap block price");
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void formerEmployeeNotes(GameTestHelper helper) {
        BlockPos origin = helper.absolutePos(new BlockPos(1, 0, 1)).offset(-8, 0, -28);
        java.util.Set<String> seen = new java.util.HashSet<>();
        int spots = 0;
        for (int floor = 1; floor <= 12; floor++) {
            for (int i = 0; i < com.middlemanagement.worldgen.EmployeeNotes.spots(floor).size(); i++) {
                seen.add(com.middlemanagement.worldgen.EmployeeNotes.noteFor(origin, floor, i).id());
                spots++;
            }
        }
        helper.assertValueEqual(seen.size(), spots, "no note repeats within a 12-floor tower");
        helper.assertTrue(com.middlemanagement.worldgen.EmployeeNotes.lecternAt(1, 8, 28) != null, "cafeteria lectern");
        helper.assertTrue(com.middlemanagement.worldgen.EmployeeNotes.lecternAt(3, 39, 2) == null, "meeting room lectern only on even floors");

        helper.setBlock(new BlockPos(1, 1, 1), com.middlemanagement.worldgen.EmployeeNotes.lecternAt(1, 8, 28));
        com.middlemanagement.worldgen.EmployeeNotes.fill(helper.getLevel(), origin, 1, null);
        var lectern = (net.minecraft.world.level.block.entity.LecternBlockEntity) helper.getBlockEntity(new BlockPos(1, 1, 1));
        helper.assertTrue(lectern.hasBook(), "the lectern got its note");
        var content = lectern.getBook().get(net.minecraft.core.component.DataComponents.WRITTEN_BOOK_CONTENT);
        helper.assertTrue(content != null && !content.pages().isEmpty(), "a written book with pages");
        helper.succeed();
    }
}
