package com.middlemanagement.gametest;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.goop.GoopFluids;
import com.middlemanagement.machine.GoopCanisterBlockEntity;
import com.middlemanagement.registry.ModBlocks;
import com.middlemanagement.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

import java.util.ArrayList;
import java.util.List;

/**
 * The person's 0.7.2 ask: a spin through the interactions. Checks the wiki's "Machines and how they work together"
 * table against the machines themselves: every ✓ or ★ cell connects (a hopper or pipe can put that thing in, a cable can
 * power it), and every ✗ cell refuses.
 */
@GameTestHolder(MiddleManagement.MODID)
@PrefixGameTestTemplate(false)
public final class MachineInteractionGameTests {
    private MachineInteractionGameTests() {}

    private static boolean takesItem(ServerLevel level, BlockPos at, ItemStack stack) {
        IItemHandler h = level.getCapability(Capabilities.ItemHandler.BLOCK, at, Direction.UP);
        return h != null && ItemHandlerHelper.insertItem(h, stack.copy(), true).getCount() < stack.getCount();
    }

    private static boolean takesFluid(ServerLevel level, BlockPos at, FluidStack fluid) {
        IFluidHandler h = level.getCapability(Capabilities.FluidHandler.BLOCK, at, Direction.UP);
        return h != null && h.fill(fluid.copy(), IFluidHandler.FluidAction.SIMULATE) > 0;
    }

    private static boolean takesPower(ServerLevel level, BlockPos at) {
        IEnergyStorage e = level.getCapability(Capabilities.EnergyStorage.BLOCK, at, Direction.UP);
        return e != null && e.canReceive() && e.receiveEnergy(1000, true) > 0;
    }

    @GameTest(template = "test_pad", batch = "machines_tour")
    public static void theMachinesTableHoldsUp(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (int x = 0; x <= 4; x++) {
            for (int z = 0; z <= 4; z++) {
                for (int y = 2; y <= 5; y++) level.setBlock(helper.absolutePos(new BlockPos(x, y, z)), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        BlockPos enricher = helper.absolutePos(new BlockPos(0, 2, 0));
        BlockPos canister = helper.absolutePos(new BlockPos(2, 2, 0));
        BlockPos station = helper.absolutePos(new BlockPos(4, 2, 0));
        BlockPos jammer = helper.absolutePos(new BlockPos(0, 2, 2));
        BlockPos post = helper.absolutePos(new BlockPos(2, 2, 2));
        BlockPos synth = helper.absolutePos(new BlockPos(4, 2, 2));
        BlockPos dropBox = helper.absolutePos(new BlockPos(0, 2, 4));
        BlockPos reclaim = helper.absolutePos(new BlockPos(2, 2, 4));
        level.setBlock(enricher, ModBlocks.GOOP_ENRICHER.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(canister, ModBlocks.GOOP_CANISTER.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(station, ModBlocks.ARMOR_STATION.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(jammer, ModBlocks.SIGNAL_JAMMER.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(post, ModBlocks.GUARD_POST.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(synth, ModBlocks.SYNTHESIZER.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(dropBox, ModBlocks.DROP_BOX.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(reclaim, ModBlocks.RECLAMATION_UNIT.get().defaultBlockState(), Block.UPDATE_ALL);

        ItemStack goop = new ItemStack(ModItems.COMPANY_GOOP.get(), 4);
        ItemStack enriched = new ItemStack(ModItems.ENRICHED_GOOP.get(), 4);
        FluidStack liquid = new FluidStack(GoopFluids.GOOP.get(), GoopFluids.MB_PER_ITEM);
        FluidStack liquidEnriched = new FluidStack(GoopFluids.ENRICHED.get(), GoopFluids.MB_PER_ITEM);
        List<String> wrong = new ArrayList<>();
        expect(wrong, "Reclamation Unit (Goop) into Goop Enricher", true, takesItem(level, enricher, goop));
        expect(wrong, "Reclamation Unit (Goop) into Goop Canister", true, takesItem(level, canister, goop));
        expect(wrong, "Reclamation Unit (Goop) into Armor Station", true, takesItem(level, station, goop));
        expect(wrong, "Reclamation Unit (Goop) into Signal Jammer", true, takesItem(level, jammer, goop));
        expect(wrong, "Reclamation Unit (Goop) into Guard Post", true, takesItem(level, post, goop));
        expect(wrong, "Reclamation Unit (Goop) into Drop Box", false, takesItem(level, dropBox, goop));
        expect(wrong, "Goop Enricher (Enriched Goop) into Armor Station", true, takesItem(level, station, enriched));
        expect(wrong, "Goop Enricher (Enriched Goop) into Signal Jammer", true, takesItem(level, jammer, enriched));
        expect(wrong, "Goop Enricher (Enriched Goop) into Guard Post", true, takesItem(level, post, enriched));
        expect(wrong, "Goop Enricher (Enriched Goop) into Goop Canister", false, takesItem(level, canister, enriched));
        expect(wrong, "Goop Enricher (Enriched Goop) into Drop Box", false, takesItem(level, dropBox, enriched));
        expect(wrong, "Goop Enricher (Liquid Enriched Goop) into Armor Station", true, takesFluid(level, station, liquidEnriched));
        expect(wrong, "Goop Canister (Liquid Goop) into Armor Station", true, takesFluid(level, station, liquid));
        expect(wrong, "Liquid Goop into Goop Canister", true, takesFluid(level, canister, liquid));
        expect(wrong, "Goop Canister (Liquid Goop) into Goop Enricher", false, takesFluid(level, enricher, liquid));
        expect(wrong, "Liquid Enriched Goop into Goop Canister", false, takesFluid(level, canister, liquidEnriched));
        expect(wrong, "A mob farm (rotten flesh) into Drop Box", true, takesItem(level, dropBox, new ItemStack(Items.ROTTEN_FLESH, 4)));
        expect(wrong, "Power into Goop Enricher", true, takesPower(level, enricher));
        expect(wrong, "Power into Synthesizer", true, takesPower(level, synth));
        expect(wrong, "Power into Signal Jammer", true, takesPower(level, jammer));
        if (level.getBlockEntity(jammer) instanceof com.middlemanagement.tracking.SignalJammerBlockEntity j) {
            int before = j.fuel();
            j.energy.receiveEnergy(2_000, false);
            expect(wrong, "2,000 FE gives the jammer 100 ticks", true, j.fuel() - before == 100);
            expect(wrong, "Signal Jammer never gives power back", false, j.energy.extractEnergy(100, false) > 0);
        }
        expect(wrong, "Armor Station needs no power", false, level.getCapability(Capabilities.EnergyStorage.BLOCK, station, Direction.UP) != null);
        expect(wrong, "Reclamation Unit won't take Goop itself", false, takesItem(level, reclaim, goop));
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " cell(s) of the machines table don't match: " + String.join(" | ", wrong));
        helper.succeed();
    }

    private static void expect(List<String> wrong, String cell, boolean want, boolean got) {
        if (want != got) wrong.add(cell + (want ? " should connect" : " should refuse"));
    }

    /** Build 2 from the wiki, "Junk to travel": a Reclamation Unit on top of a Goop Canister fills it from junk. */
    @GameTest(template = "test_pad", batch = "machines_tour", timeoutTicks = 260)
    public static void junkToTravel(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos canister = helper.absolutePos(new BlockPos(2, 2, 2));
        BlockPos unit = canister.above();
        level.setBlock(unit.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(canister, ModBlocks.GOOP_CANISTER.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(unit, ModBlocks.RECLAMATION_UNIT.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(canister.east(), ModBlocks.TRANSIT_PAD.get().defaultBlockState(), Block.UPDATE_ALL);
        IItemHandler in = level.getCapability(Capabilities.ItemHandler.BLOCK, unit, Direction.UP);
        helper.assertTrue(in != null && ItemHandlerHelper.insertItem(in, new ItemStack(Items.DIAMOND, 8), false).isEmpty(), "the unit takes junk");
        helper.runAfterDelay(200, () -> {
            GoopCanisterBlockEntity box = (GoopCanisterBlockEntity) level.getBlockEntity(canister);
            helper.assertTrue(box != null && box.goop() > 0, "goop arrives in the canister below: " + (box == null ? "none" : box.goop()));
            helper.succeed();
        });
    }
}
