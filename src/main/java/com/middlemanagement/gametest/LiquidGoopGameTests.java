package com.middlemanagement.gametest;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.goop.GoopFluids;
import com.middlemanagement.machine.GoopCanisterBlockEntity;
import com.middlemanagement.machine.GoopEnricherBlockEntity;
import com.middlemanagement.registry.ModBlocks;
import com.middlemanagement.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Round 13: Goop as a liquid (buckets, canister and enricher pipes) and the Mekanism hookups. */
@GameTestHolder(MiddleManagement.MODID)
@PrefixGameTestTemplate(false)
public final class LiquidGoopGameTests {
    private LiquidGoopGameTests() {}

    private static final IFluidHandler.FluidAction SIM = IFluidHandler.FluidAction.SIMULATE;
    private static final IFluidHandler.FluidAction GO = IFluidHandler.FluidAction.EXECUTE;

    private static boolean recipe(GameTestHelper helper, String id) {
        return helper.getLevel().getRecipeManager().byKey(ResourceLocation.parse(id)).isPresent();
    }

    @GameTest(template = "test_pad")
    public static void bucketsHoldEightGoopAndCraftBack(GameTestHelper helper) {
        helper.assertTrue(GoopFluids.GOOP.get().getFluidType() == GoopFluids.GOOP_TYPE.get(), "Liquid Goop has its own fluid type");
        helper.assertTrue(ModItems.GOOP_BUCKET.get().getDefaultInstance().getCraftingRemainingItem().is(Items.BUCKET),
                "crafting Goop out of a bucket gives the bucket back");
        IFluidHandlerItem bucket = new ItemStack(ModItems.GOOP_BUCKET.get()).getCapability(Capabilities.FluidHandler.ITEM);
        helper.assertTrue(bucket != null, "a Bucket of Goop works with any mod's tanks");
        FluidStack in = bucket.getFluidInTank(0);
        helper.assertTrue(in.is(GoopFluids.GOOP.get()) && in.getAmount() == 8 * GoopFluids.MB_PER_ITEM,
                "a bucket is 8 Goop (" + in.getAmount() + " mB)");
        IFluidHandlerItem enriched = new ItemStack(ModItems.ENRICHED_GOOP_BUCKET.get()).getCapability(Capabilities.FluidHandler.ITEM);
        helper.assertTrue(enriched != null && enriched.getFluidInTank(0).is(GoopFluids.ENRICHED.get()), "Enriched Goop bucket holds the enriched liquid");
        for (String id : new String[]{"goop_bucket", "company_goop_from_bucket", "enriched_goop_bucket", "enriched_goop_from_bucket",
                "enriched_goop_block", "enriched_goop_from_block"}) {
            helper.assertTrue(recipe(helper, MiddleManagement.MODID + ":" + id), "recipe " + id + " loads");
        }
        // Poured out, it's a real liquid that stays put (no infinite sources).
        BlockPos at = new BlockPos(2, 1, 2);
        helper.setBlock(at, ModBlocks.LIQUID_GOOP.get());
        helper.assertTrue(helper.getLevel().getFluidState(helper.absolutePos(at)).is(GoopFluids.GOOP.get()), "a placed Liquid Goop block is Liquid Goop");
        helper.assertFalse(GoopFluids.GOOP_TYPE.get().canConvertToSource(GoopFluids.GOOP.get().defaultFluidState(), helper.getLevel(), helper.absolutePos(at)),
                "Liquid Goop never makes new sources");
        helper.setBlock(new BlockPos(2, 1, 2), net.minecraft.world.level.block.Blocks.AIR);
        helper.assertTrue(ModBlocks.ENRICHED_GOOP_BLOCK.get().defaultBlockState().isStickyBlock(), "Enriched Goop Block is sticky like a Goop Block");
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void canisterTakesAndGivesLiquidGoop(GameTestHelper helper) {
        BlockPos at = new BlockPos(2, 1, 2);
        helper.setBlock(at, ModBlocks.GOOP_CANISTER.get());
        GoopCanisterBlockEntity canister = (GoopCanisterBlockEntity) helper.getBlockEntity(at);
        IFluidHandler pipe = helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, helper.absolutePos(at), Direction.NORTH);
        helper.assertTrue(pipe != null, "pipes can connect to a canister");
        helper.assertTrue(pipe.fill(new FluidStack(Fluids.WATER, 1000), GO) == 0, "water stays out");
        helper.assertTrue(pipe.fill(GoopFluids.goop(8), SIM) == 1000 && canister.goop() == 0, "simulating changes nothing");
        helper.assertTrue(pipe.fill(GoopFluids.goop(8), GO) == 1000 && canister.goop() == 8, "a bucket's worth is 8 Goop (" + canister.goop() + ")");
        helper.assertTrue(pipe.fill(new FluidStack(GoopFluids.GOOP.get(), 100), GO) == 0, "less than one Goop waits in the pipe");
        helper.assertTrue(pipe.fill(new FluidStack(GoopFluids.GOOP.get(), 300), GO) == 250 && canister.goop() == 10, "only whole Goop go in");
        FluidStack out = pipe.drain(300, GO);
        helper.assertTrue(out.is(GoopFluids.GOOP.get()) && out.getAmount() == 250 && canister.goop() == 8, "draining hands out whole Goop");
        helper.assertTrue(pipe.drain(new FluidStack(GoopFluids.ENRICHED.get(), 1000), GO).isEmpty(), "asking for the wrong liquid gets nothing");
        canister.setGoop(GoopCanisterBlockEntity.CAPACITY - 1);
        helper.assertTrue(pipe.fill(GoopFluids.goop(8), GO) == GoopFluids.MB_PER_ITEM, "a nearly full canister takes only what fits");

        // An empty bucket used on it scoops 8 Goop; a full one pours them back.
        canister.setGoop(20);
        ServerPlayer player = TestPlayers.mock(helper);
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL); // creative keeps the empty bucket, like vanilla
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BUCKET));
        FluidUtil.interactWithFluidHandler(player, InteractionHand.MAIN_HAND, helper.getLevel(), helper.absolutePos(at), Direction.UP);
        helper.assertTrue(player.getMainHandItem().is(ModItems.GOOP_BUCKET.get()) && canister.goop() == 12,
                "an empty bucket scoops 8 Goop (hand: " + player.getMainHandItem() + ", canister " + canister.goop() + ")");
        FluidUtil.interactWithFluidHandler(player, InteractionHand.MAIN_HAND, helper.getLevel(), helper.absolutePos(at), Direction.UP);
        helper.assertTrue(player.getMainHandItem().is(Items.BUCKET) && canister.goop() == 20, "a Goop bucket pours its 8 back");
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void enricherPipesOutEnrichedGoop(GameTestHelper helper) {
        BlockPos at = new BlockPos(2, 1, 2);
        helper.setBlock(at, ModBlocks.GOOP_ENRICHER.get());
        GoopEnricherBlockEntity be = (GoopEnricherBlockEntity) helper.getBlockEntity(at);
        be.setEnriched(10);
        IFluidHandler pipe = helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, helper.absolutePos(at), Direction.DOWN);
        helper.assertTrue(pipe != null, "pipes can connect to the enricher");
        helper.assertTrue(pipe.fill(GoopFluids.goop(8), GO) == 0, "the enricher doesn't take liquid in");
        FluidStack out = pipe.drain(1000, GO);
        helper.assertTrue(out.is(GoopFluids.ENRICHED.get()) && out.getAmount() == 1000 && be.enriched() == 2,
                "1,000 mB out is 8 Enriched Goop (" + out.getAmount() + ", left " + be.enriched() + ")");
        helper.succeed();
    }

    /**
     * Only does anything when Mekanism is in the game (it is in the test server; it isn't a dependency of the jar).
     * Our recipes load into Mekanism's machines and its Fluid Tank holds both liquids and hands them to a canister.
     */
    @GameTest(template = "test_pad")
    public static void mekanismTanksAndMachinesTakeGoop(GameTestHelper helper) {
        if (!ModList.get().isLoaded("mekanism")) {
            MiddleManagement.LOGGER.warn("Mekanism isn't loaded: skipping the Mekanism checks.");
            helper.succeed();
            return;
        }
        for (String id : new String[]{"compat/mekanism/metallurgic_infusing/enriched_goop", "compat/mekanism/crushing/goop_to_bio_fuel",
                "compat/mekanism/crushing/goop_block_to_bio_fuel"}) {
            var holder = helper.getLevel().getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, id));
            helper.assertTrue(holder.isPresent(), "Mekanism accepts our recipe " + id);
        }
        var infusing = helper.getLevel().getRecipeManager().byKey(
                ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "compat/mekanism/metallurgic_infusing/enriched_goop")).orElseThrow();
        ResourceLocation type = BuiltInRegistries.RECIPE_TYPE.getKey(infusing.value().getType());
        helper.assertTrue(type != null && type.toString().equals("mekanism:metallurgic_infusing"), "the Goop recipe is a Metallurgic Infuser recipe (" + type + ")");

        Block tankBlock = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mekanism", "basic_fluid_tank"));
        helper.assertTrue(tankBlock != net.minecraft.world.level.block.Blocks.AIR, "Mekanism's Basic Fluid Tank exists");
        BlockPos tankAt = new BlockPos(1, 1, 2);
        BlockPos canAt = new BlockPos(3, 1, 2);
        helper.setBlock(tankAt, tankBlock);
        helper.setBlock(canAt, ModBlocks.GOOP_CANISTER.get());
        helper.runAfterDelay(2, () -> {
            IFluidHandler tank = null;
            for (Direction d : new Direction[]{Direction.UP, Direction.DOWN, Direction.EAST, null}) {
                tank = helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, helper.absolutePos(tankAt), d);
                if (tank != null) break;
            }
            helper.assertTrue(tank != null, "Mekanism's tank offers a liquid handler");
            int took = tank.fill(GoopFluids.goop(64), GO);
            helper.assertTrue(took == 64 * GoopFluids.MB_PER_ITEM, "a Mekanism tank holds Liquid Goop (" + took + " mB)");
            IFluidHandler canister = helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, helper.absolutePos(canAt), Direction.WEST);
            FluidStack moved = FluidUtil.tryFluidTransfer(canister, tank, 4000, true);
            GoopCanisterBlockEntity can = (GoopCanisterBlockEntity) helper.getBlockEntity(canAt);
            helper.assertTrue(moved.getAmount() == 4000 && can.goop() == 32, "the tank feeds a canister: 4,000 mB = 32 Goop (" + can.goop() + ")");

            // Enriched in a second tank.
            helper.setBlock(tankAt, net.minecraft.world.level.block.Blocks.AIR);
            helper.setBlock(tankAt, tankBlock);
            helper.runAfterDelay(2, () -> {
                IFluidHandler tank2 = null;
                for (Direction d : new Direction[]{Direction.UP, Direction.DOWN, Direction.EAST, null}) {
                    tank2 = helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, helper.absolutePos(tankAt), d);
                    if (tank2 != null) break;
                }
                int e = tank2 == null ? -1 : tank2.fill(GoopFluids.enriched(16), GO);
                helper.assertTrue(e == 16 * GoopFluids.MB_PER_ITEM, "a Mekanism tank holds Liquid Enriched Goop (" + e + " mB)");
                helper.succeed();
            });
        });
    }
}
