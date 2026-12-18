package com.middlemanagement.gametest;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerLevels;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.company.Benefits;
import com.middlemanagement.machine.GoopEnricherBlockEntity;
import com.middlemanagement.npc.GuardEntity;
import com.middlemanagement.outreach.CameraData;
import com.middlemanagement.outreach.VillageService;
import com.middlemanagement.registry.ModBlocks;
import com.middlemanagement.registry.ModEntities;
import com.middlemanagement.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

/** Round 6 checks: company villages, power, benefits, cameras. Same runner as OfficeGameTests. */
@GameTestHolder(MiddleManagement.MODID)
@PrefixGameTestTemplate(false)
public final class CompanyGameTests {
    private CompanyGameTests() {}

    @GameTest(template = "test_pad")
    public static void villagersTradeGoop(GameTestHelper helper) {
        Villager villager = helper.spawn(EntityType.VILLAGER, new BlockPos(1, 2, 1));
        villager.getOffers().clear();
        villager.getOffers().add(new MerchantOffer(new ItemCost(Items.EMERALD, 3), new ItemStack(Items.BREAD, 6), 12, 1, 0.05F));
        villager.getOffers().add(new MerchantOffer(new ItemCost(Items.WHEAT, 20), new ItemStack(Items.EMERALD), 16, 2, 0.05F));
        villager.getOffers().add(new MerchantOffer(new ItemCost(Items.PAPER, 24), new ItemStack(Items.BOOK), 16, 2, 0.05F));
        villager.getOffers().add(new MerchantOffer(new ItemCost(Items.EMERALD, 21), new ItemStack(Items.DIAMOND_CHESTPLATE), 3, 30, 0.2F));
        VillageService.goopTrades(villager);
        MerchantOffer buy = villager.getOffers().get(0);
        int rate = com.middlemanagement.OfficeConfig.goopPerEmerald();
        helper.assertTrue(buy.getItemCostA().item().value() == ModItems.COMPANY_GOOP.get() && buy.getItemCostA().count() == 3 * rate,
                "3 emeralds became " + 3 * rate + " Goop");
        helper.assertTrue(buy.getResult().is(Items.BREAD) && buy.getResult().getCount() == 6, "what you buy stays the same");
        MerchantOffer sell = villager.getOffers().get(1);
        helper.assertTrue(sell.getResult().is(ModItems.COMPANY_GOOP.get()), "villagers pay in Goop");
        helper.assertTrue(villager.getOffers().get(2).getItemCostA().item().value() == Items.PAPER, "trades without emeralds are left alone");
        ItemCost big = villager.getOffers().get(3).getItemCostA();
        if (21 * rate > 64) {
            helper.assertTrue(big.item().value() == ModItems.GOOP_BLOCK.get() && big.count() >= (21 * rate + 8) / 9,
                    "costs over a stack are charged in Goop Blocks");
            double back = com.middlemanagement.economy.ItemValues.get(Items.DIAMOND_CHESTPLATE)
                    * com.middlemanagement.machine.ReclamationBlockEntity.RATE / 64.0;
            helper.assertTrue(big.count() * 9 * 0.45 > back, "even with the best Hero discount, buying to reclaim loses Goop");
            helper.assertValueEqual(villager.getOffers().get(3).getPriceMultiplier(), 0F, "no curing discount on Goop prices");
        }
        // No money printer: the chestplate must cost more Goop than the Reclamation Unit pays for it.
        long paid = big.item().value() == ModItems.GOOP_BLOCK.get() ? big.count() * 9L : big.count();
        long reclaimed = com.middlemanagement.economy.ItemValues.get(Items.DIAMOND_CHESTPLATE) / 10 / 64;
        helper.assertTrue(paid > reclaimed, "buying diamond gear for Goop and reclaiming it loses Goop: paid " + paid + ", back " + reclaimed);
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void guardsSpareVillagers(GameTestHelper helper) {
        GuardEntity guard = helper.spawn(ModEntities.GUARD.get(), new BlockPos(0, 2, 0));
        Villager villager = helper.spawn(EntityType.VILLAGER, new BlockPos(2, 2, 2));
        Zombie zombie = helper.spawn(EntityType.ZOMBIE, new BlockPos(2, 2, 0));
        helper.assertTrue(!guard.canAttack(villager), "guards never attack villagers");
        helper.assertTrue(!guard.canAttack(helper.spawn(EntityType.IRON_GOLEM, new BlockPos(0, 2, 2))), "or iron golems");
        helper.assertTrue(guard.canAttack(zombie), "but still attack monsters");
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void enricherPressesGoop(GameTestHelper helper) {
        BlockPos pos = helper.absolutePos(new BlockPos(1, 2, 1));
        helper.getLevel().setBlock(pos, ModBlocks.GOOP_ENRICHER.get().defaultBlockState(), Block.UPDATE_ALL);
        GoopEnricherBlockEntity enricher = (GoopEnricherBlockEntity) helper.getLevel().getBlockEntity(pos);
        helper.assertTrue(enricher != null, "enricher has a block entity");
        helper.assertTrue(enricher.insertGoop(new ItemStack(Items.DIAMOND), false).getCount() == 1, "only Goop goes in");
        helper.assertTrue(enricher.insertGoop(new ItemStack(ModItems.COMPANY_GOOP.get(), 8), false).isEmpty(), "8 Goop go in");
        int ticks = GoopEnricherBlockEntity.TICKS_PER_ITEM * 2;
        enricher.serverTick();
        helper.assertValueEqual(enricher.enriched(), 0, "no power, no work");
        for (int i = 0; i * GoopEnricherBlockEntity.MAX_INPUT < ticks * GoopEnricherBlockEntity.FE_PER_TICK; i++) {
            enricher.energy.receiveEnergy(GoopEnricherBlockEntity.MAX_INPUT, false);
        }
        for (int i = 0; i < ticks; i++) enricher.serverTick();
        helper.assertValueEqual(enricher.enriched(), 2, "8 Goop make 2 Enriched Goop");
        helper.assertValueEqual(enricher.goop(), 0, "all the Goop was used");
        helper.assertValueEqual(enricher.takeEnriched(), 2, "output can be taken");
        // Fuel values come from a data file, so this also checks that file loaded.
        int goop = new ItemStack(ModItems.COMPANY_GOOP.get()).getBurnTime(RecipeType.SMELTING);
        int enriched = new ItemStack(ModItems.ENRICHED_GOOP.get()).getBurnTime(RecipeType.SMELTING);
        helper.assertTrue(goop > 0, "Goop burns as furnace fuel");
        helper.assertValueEqual(enriched, goop * 6, "Enriched Goop burns 6 times as long");
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void benefitsPackage(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.mock(helper);
        CareerService.setLevel(player, 3);
        CareerData data = CareerService.get(player);
        data.credits = 1_000_000_000L;
        long credits = data.credits;
        Benefits.buy(player, "commuter");
        helper.assertValueEqual(data.credits, credits, "benefits start at level 4");
        CareerService.setLevel(player, 5);
        credits = data.credits;
        Benefits.buy(player, "commuter");
        helper.assertValueEqual(credits - data.credits, CareerLevels.taskPay(5) * 170 / 100, "Commuter Pass costs 1.7 tasks' pay (15% off)");
        helper.assertValueEqual(Benefits.travelPercent(data), Benefits.COMMUTER_PERCENT, "commuters pay half for Reassembler trips");
        helper.assertValueEqual(Benefits.travelPercent(new CareerData()), 100, "everyone else pays full price");
        Benefits.buy(player, "branch");
        helper.assertTrue(player.getInventory().countItem(ModItems.BRANCH_CHARTER.get()) == 1, "branch office charter handed over");
        credits = data.credits;
        Benefits.buy(player, "branch");
        helper.assertValueEqual(data.credits, credits, "one branch office per employee");
        Benefits.buy(player, "drone");
        helper.assertValueEqual(credits - data.credits, CareerLevels.taskPay(5) * 170 / 100, "the drone costs 1.7 tasks' pay");
        // Life Insurance stacks up to three policies, each six tasks' pay.
        for (int i = 0; i < Benefits.MAX_POLICIES; i++) {
            credits = data.credits;
            Benefits.buy(player, "life");
            helper.assertValueEqual(credits - data.credits, CareerLevels.taskPay(5) * 510 / 100, "each policy costs 5.1 tasks' pay");
        }
        helper.assertValueEqual(Benefits.policies(data), Benefits.MAX_POLICIES, "three policies held");
        // Guards from Level 2 for Goop, and their price climbs with level once credits arrive.
        ServerPlayer rookie = TestPlayers.mock(helper);
        rookie.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        CareerService.setLevel(rookie, 2);
        rookie.getInventory().add(new ItemStack(ModItems.GOOP_BLOCK.get(), 11));
        Benefits.buy(rookie, "guard_contract");
        helper.assertValueEqual(rookie.getInventory().countItem(ModItems.GUARD_CONTRACT.get()), 1, "a Level 2 guard contract for 96 Goop");
        helper.assertValueEqual(com.middlemanagement.economy.GoopWallet.held(rookie), 99L - 96, "paid in Goop");
        Benefits.Offer guard = java.util.Arrays.stream(Benefits.OFFERS).filter(o -> o.id().equals("guard_contract")).findFirst().orElseThrow();
        helper.assertTrue(guard.price(12) * 1.0 / CareerLevels.taskPay(12) > guard.price(4) * 1.0 / CareerLevels.taskPay(4), "guards cost more tasks' pay later");
        credits = data.credits;
        Benefits.buy(player, "life");
        helper.assertValueEqual(data.credits, credits, "a fourth policy is refused");
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void camerasNumberPerOwner(GameTestHelper helper) {
        CameraData cams = CameraData.get(helper.getLevel().getServer());
        UUID owner = UUID.randomUUID();
        var dim = helper.getLevel().dimension();
        BlockPos a = helper.absolutePos(new BlockPos(0, 2, 0));
        BlockPos b = helper.absolutePos(new BlockPos(2, 2, 2));
        CameraData.Cam first = cams.add(owner, "Tester", dim, a, Direction.NORTH, false);
        CameraData.Cam second = cams.add(owner, "Tester", dim, b, Direction.EAST, true);
        helper.assertValueEqual(first.number(), 1, "first camera is number 1");
        helper.assertValueEqual(second.label(), "CAM-02", "labels count up");
        helper.assertTrue(cams.find(owner, 2) != null && cams.at(dim, a) != null, "cameras can be found by number and spot");
        helper.assertValueEqual(cams.owned(owner).size(), 2, "owner has two cameras");
        cams.remove(dim, a);
        cams.remove(dim, b);
        helper.assertValueEqual(cams.owned(owner).size(), 0, "removed");
        helper.succeed();
    }
}
