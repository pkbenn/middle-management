package com.middlemanagement.gametest;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerLevels;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.department.AnnexLayout;
import com.middlemanagement.department.BarracksLayout;
import com.middlemanagement.department.BarracksService;
import com.middlemanagement.department.Outbuildings;
import com.middlemanagement.npc.EmployeeEntity;
import com.middlemanagement.npc.EmployeeNights;
import com.middlemanagement.registry.ModEntities;
import com.middlemanagement.worldgen.TowerData;
import com.middlemanagement.worldgen.TowerLayout;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 0.6.0 review changes: the Company Barracks, where employees go after dark, and the crew's building lots. */
@GameTestHolder(MiddleManagement.MODID)
@PrefixGameTestTemplate(false)
public final class ReviewGameTests {
    private ReviewGameTests() {}

    @GameTest(template = "test_pad")
    public static void barracksSitsClearOfTheTowerAndTheAnnex(GameTestHelper helper) {
        Map<BlockPos, BlockState> blocks = new HashMap<>();
        BarracksLayout.forEachBlock(blocks::put);
        Set<BlockPos> annex = new HashSet<>();
        AnnexLayout.forEachChecked(annex::add);
        AnnexLayout.forEachBlock((p, s) -> annex.add(p));
        for (BlockPos p : blocks.keySet()) {
            helper.assertTrue(p.getX() < 0, "west of the tower: " + p);
            helper.assertFalse(TowerLayout.inFootprint(p.getX(), p.getZ()), "not in the tower: " + p);
            helper.assertFalse(annex.contains(p), "not on the annex's lot: " + p);
        }
        Set<BlockPos> checked = new HashSet<>();
        BarracksLayout.forEachChecked(checked::add);
        for (BlockPos p : annex) helper.assertFalse(checked.contains(p), "the annex isn't on the barracks lot either: " + p);
        // Room to level around each lot without the two lots touching.
        helper.assertTrue(BarracksLayout.MAX_Z + Outbuildings.MARGIN < AnnexLayout.MIN_Z, "a gap between the barracks and the annex");

        List<BlockPos> beds = BarracksLayout.beds();
        helper.assertTrue(beds.size() == 8, "eight bunks");
        for (BlockPos head : beds) {
            BlockState h = blocks.get(head);
            helper.assertTrue(h != null && h.getBlock() instanceof BedBlock && h.getValue(BedBlock.PART) == BedPart.HEAD, "a bed head at " + head);
            Direction facing = h.getValue(BedBlock.FACING);
            BlockState foot = blocks.get(head.relative(facing.getOpposite()));
            helper.assertTrue(foot != null && foot.getBlock() instanceof BedBlock && foot.getValue(BedBlock.PART) == BedPart.FOOT,
                    "and its foot behind it: " + head);
            helper.assertTrue(blocks.get(head.below()).isSolid(), "on the floor: " + head);
        }
        BlockPos door = new BlockPos(BarracksLayout.MAX_X, 1, BarracksLayout.DOOR_Z);
        helper.assertTrue(blocks.get(door).getBlock() instanceof DoorBlock && blocks.get(door.above()).getBlock() instanceof DoorBlock, "a door");
        helper.assertTrue(blocks.get(door.east()).isAir() && blocks.get(door.east().above()).isAir(), "with a way in");
        BlockPos inside = BarracksLayout.INSIDE;
        helper.assertTrue(blocks.get(inside).isAir() && blocks.get(inside.above()).isAir() && blocks.get(inside.below()).isSolid(),
                "room to stand just inside");
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void employeesTakeAFreeBunkAndGiveItBack(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos head = helper.absolutePos(new BlockPos(2, 2, 2));
        level.setBlock(head.south(), Blocks.LIGHT_GRAY_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH)
                .setValue(BedBlock.PART, BedPart.FOOT), 2);
        level.setBlock(head, Blocks.LIGHT_GRAY_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH)
                .setValue(BedBlock.PART, BedPart.HEAD), 2);
        BlockPos origin = head.subtract(BarracksLayout.beds().get(0));
        TowerData.Tower tower = TowerData.get(level).register(origin, 1);
        try {
            helper.assertTrue(BarracksService.freeBed(level, tower, p -> false) == null, "no bunks before the barracks is open");
            tower.barracksState = Outbuildings.DONE;
            helper.assertTrue(head.equals(BarracksService.freeBed(level, tower, p -> false)), "the bunk is free");
            helper.assertTrue(BarracksService.freeBed(level, tower, head::equals) == null, "not if someone's heading for it");
            level.setBlock(head, level.getBlockState(head).setValue(BedBlock.OCCUPIED, true), 2);
            helper.assertTrue(head.equals(BarracksService.freeBed(level, tower, p -> false)), "occupied by nobody counts as free");
            helper.assertFalse(level.getBlockState(head).getValue(BedBlock.OCCUPIED), "and is put right");

            EmployeeEntity e = ModEntities.EMPLOYEE.get().create(level);
            e.moveTo(head.getX() + 0.5, head.getY(), head.getZ() + 1.5, 0, 0);
            level.addFreshEntity(e);
            e.startSleeping(head);
            helper.assertTrue(e.isSleeping() && level.getBlockState(head).getValue(BedBlock.OCCUPIED), "asleep in it");
            helper.assertTrue(BarracksService.freeBed(level, tower, p -> false) == null, "so it isn't free");
            e.clockOut();
            helper.assertFalse(level.getBlockState(head).getValue(BedBlock.OCCUPIED), "leaving for good gives the bunk back");
        } finally {
            TowerData.get(level).towers().remove(origin);
        }
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void afterDarkEmployeesHeadForCompanyProperty(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pad = helper.absolutePos(new BlockPos(2, 2, 2));
        BlockPos origin = pad.subtract(EmployeeNights.FRONT_STEPS);
        TowerData.Tower tower = TowerData.get(level).register(origin, 1);
        try {
            EmployeeNights.Rest rest = EmployeeNights.nearest(level, pad);
            helper.assertTrue(rest != null && rest.tower() == tower, "the nearest tower");
            helper.assertTrue(rest.centre().equals(pad) && !rest.barracks(), "its front steps while there's no barracks");
            tower.barracksState = Outbuildings.DONE;
            rest = EmployeeNights.nearest(level, pad);
            helper.assertTrue(rest != null && rest.barracks() && rest.centre().equals(BarracksService.inside(tower)), "the barracks once it's open");
            helper.assertTrue(EmployeeNights.nearest(level, pad.offset(EmployeeNights.RANGE * 4, 0, 0)) == null
                    || EmployeeNights.nearest(level, pad.offset(EmployeeNights.RANGE * 4, 0, 0)).tower() != tower, "not from far away");
            helper.assertTrue(EmployeeNights.DUSK > EmployeeEntity.WORK_END, "evenings still have time for trading");
        } finally {
            TowerData.get(level).towers().remove(origin);
        }
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void aBuildOnTheLotIsAQuestThatPaysOnce(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // A lot well above the test pad, in open air, so only what this test puts there is "built".
        BlockPos origin = helper.absolutePos(new BlockPos(30, 40, 0));
        TowerData.Tower tower = TowerData.get(level).register(origin, 1);
        BlockPos chest = origin.offset(BarracksLayout.MIN_X + 3, 1, BarracksLayout.MIN_Z + 3);
        ServerPlayer p = TestPlayers.mock(helper);
        try {
            CareerData d = CareerService.get(p);
            d.hired = true;
            d.level = 4;
            d.tower = origin;
            d.towerDim = level.dimension();
            BlockPos centre = origin.offset(BarracksLayout.centre());
            p.moveTo(centre.getX() + 0.5, centre.getY() + 2, centre.getZ() + 0.5);
            level.setBlock(chest, Blocks.CHEST.defaultBlockState(), 2);

            helper.assertTrue(chest.equals(BarracksService.begin(level, tower, false)), "the chest holds it up");
            helper.assertTrue(tower.barracksState == Outbuildings.BLOCKED, "waiting on the lot");
            long before = d.credits;
            helper.assertTrue(BarracksService.begin(level, tower, false) != null && d.credits == before, "nothing paid while it's still there");

            level.setBlock(chest, Blocks.AIR.defaultBlockState(), 2);
            helper.assertTrue(BarracksService.begin(level, tower, false) == null, "clear: the crew starts");
            helper.assertTrue(tower.barracksState == Outbuildings.BUILDING, "building");
            helper.assertTrue(d.credits == before + CareerLevels.taskPay(4), "one assignment's pay for clearing it: " + (d.credits - before));
            helper.assertTrue(BarracksService.begin(level, tower, false) == null && d.credits == before + CareerLevels.taskPay(4), "and only once");
            helper.assertTrue(Outbuildings.isNatural(Blocks.END_STONE.defaultBlockState()), "towers in the End can build too");
        } finally {
            level.setBlock(chest, Blocks.AIR.defaultBlockState(), 2);
            TowerData.get(level).towers().remove(origin);
            p.discard();
        }
        helper.succeed();
    }
}
