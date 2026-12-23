package com.middlemanagement.gametest;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.gear.GearItems;
import com.middlemanagement.gear.HostileTakeover;
import com.middlemanagement.goopified.Goopified;
import com.middlemanagement.places.AfterHours;
import com.middlemanagement.places.CrackedPearlItem;
import com.middlemanagement.places.GrinnerEntity;
import com.middlemanagement.places.Overtime;
import com.middlemanagement.places.Places;
import com.middlemanagement.places.PlacesLife;
import com.middlemanagement.registry.ModBlocks;
import com.middlemanagement.registry.ModEntities;
import com.middlemanagement.research.ResearchService;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(MiddleManagement.MODID)
@PrefixGameTestTemplate(false)
public class Round29GameTests {
    @GameTest(template = "test_pad")
    public static void aCrackedPearlGoesBackToWhereYouDied(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer p = TestPlayers.survivor(helper);
        try {
            helper.assertValueEqual(CrackedPearlItem.travel(p), "middlemanagement.cracked_pearl.nowhere", "no death, nowhere to go");
            BlockPos died = helper.absolutePos(new BlockPos(3, 1, 3));
            p.setLastDeathLocation(Optional.of(GlobalPos.of(level.dimension(), died)));
            p.teleportTo(died.getX() + 0.5, died.getY() + 40, died.getZ() + 0.5);
            helper.assertTrue(CrackedPearlItem.travel(p) == null, "it opens");
            helper.assertTrue(p.blockPosition().distManhattan(died) <= 6, "and drops you where you died: " + p.blockPosition());
            helper.assertTrue(p.getLastDeathLocation().isEmpty(), "one way only");
        } finally {
            level.getServer().getPlayerList().remove(p);
        }
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void goopifiedMobsCountAsTheirOriginals(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var zombie = ModEntities.GOOPIFIED_ZOMBIE.get().create(level);
        var spider = ModEntities.GOOPIFIED_SPIDER.get().create(level);
        helper.assertTrue(zombie != null && Goopified.countsAs(zombie) == EntityType.ZOMBIE, "a goopified zombie is a zombie on paper");
        helper.assertTrue(spider != null && Goopified.countsAs(spider) == EntityType.SPIDER, "a goopified spider is a spider");
        var cow = EntityType.COW.create(level);
        helper.assertTrue(cow != null && Goopified.countsAs(cow) == EntityType.COW, "anything else is itself");
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void pikeWorksMotherGoopIntoTheBlade(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer p = TestPlayers.survivor(helper);
        try {
            CareerData d = CareerService.get(p);
            d.hired = true;
            d.level = 12;
            d.extras.putInt(ResearchService.STEP, 5);
            ItemStack blade = new ItemStack(GearItems.HOSTILE_TAKEOVER.get());
            float before = HostileTakeover.bonus(blade);
            p.getInventory().add(blade);
            helper.assertFalse(ResearchService.ready(d, p), "not without the Mother Goop");
            p.getInventory().add(new ItemStack(AfterHours.MOTHER_GOOP.get()));
            helper.assertTrue(ResearchService.ready(d, p), "the blade and the goop: ready");
            ResearchService.claim(p);
            ItemStack after = p.getInventory().items.stream().filter(s -> s.getItem() instanceof HostileTakeover).findFirst().orElse(ItemStack.EMPTY);
            helper.assertTrue(HostileTakeover.mothered(after), "the blade has taken it");
            helper.assertTrue(Math.abs(HostileTakeover.bonus(after) - before - HostileTakeover.MOTHER_DAMAGE) < 0.01F, "+15 damage");
            helper.assertTrue(ResearchService.done(d) == ResearchService.STEPS, "and the program is done");
            helper.assertFalse(p.getInventory().items.stream().anyMatch(s -> s.is(AfterHours.MOTHER_GOOP.get())), "the goop is used");
        } finally {
            level.getServer().getPlayerList().remove(p);
        }
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void theOvertimeHasALabAndBreakRooms(GameTestHelper helper) {
        BlockPos lab = Overtime.nearestLab(BlockPos.ZERO, 40);
        helper.assertTrue(lab != null, "a lab within a thousand blocks of the middle");
        BlockState[] col = new BlockState[Overtime.HEIGHT];
        Overtime.column(lab.getX() + 12, lab.getZ() + 12, col);
        helper.assertTrue(col[Overtime.FLOOR].is(ModBlocks.LIQUID_GOOP.get()), "goop in the chamber");
        Overtime.column(lab.getX() + 11, lab.getZ() + 10, col);
        helper.assertTrue(col[Overtime.FLOOR + 2].is(ModBlocks.GOOP_BLOCK.get()), "the observation window, goop still in it");
        int gx0 = Math.floorDiv(lab.getX(), Overtime.CELL), gz0 = Math.floorDiv(lab.getZ(), Overtime.CELL);
        for (int dx = 0; dx < 3; dx++) for (int dz = 0; dz < 3; dz++) {
            helper.assertFalse(Overtime.exitCell(gx0 + dx, gz0 + dz), "no exit door inside the lab");
        }
        int found = 0;
        for (int gx = -60; gx <= 60 && found == 0; gx++) {
            for (int gz = -60; gz <= 60; gz++) {
                if (!Overtime.breakRoom(gx, gz)) continue;
                Overtime.column(gx * Overtime.CELL + 2, gz * Overtime.CELL + 1, col);
                helper.assertTrue(col[Overtime.FLOOR + 1].is(ModBlocks.VENDING_MACHINE.get()), "a vending machine on the north wall");
                Overtime.column(gx * Overtime.CELL + 4, gz * Overtime.CELL + 1, col);
                helper.assertTrue(col[Overtime.FLOOR + 1].is(AfterHours.AFTER_HOURS_TERMINAL.get()), "and the after-hours terminal");
                found++;
                break;
            }
        }
        helper.assertTrue(found > 0, "a break room somewhere near the middle");
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void aGrinnerComesApartInTheLight(GameTestHelper helper) {
        BlockPos at = helper.absolutePos(new BlockPos(2, 1, 2));
        helper.getLevel().setBlockAndUpdate(at.east(), Blocks.GLOWSTONE.defaultBlockState());
        GrinnerEntity g = AfterHours.GRINNER.get().create(helper.getLevel());
        helper.assertTrue(g != null, "a Grinner");
        g.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
        helper.getLevel().addFreshEntity(g);
        helper.runAfterDelay(15, () -> {
            helper.assertTrue(g.isRemoved(), "gone in the light");
            helper.succeed();
        });
    }

    @GameTest(template = "test_pad")
    public static void straysGoForWhoeverRuns(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer p = TestPlayers.survivor(helper);
        try {
            var stray = AfterHours.STRAY.get().create(level);
            helper.assertTrue(stray != null, "a Stray");
            stray.moveTo(p.getX() + 20, p.getY(), p.getZ(), 0, 0);
            p.setSprinting(false);
            helper.assertFalse(com.middlemanagement.places.StrayEntity.notices(stray, p), "walking at 20 blocks: it doesn't notice");
            p.setSprinting(true);
            helper.assertTrue(com.middlemanagement.places.StrayEntity.notices(stray, p), "running: it does");
        } finally {
            level.getServer().getPlayerList().remove(p);
        }
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void nothingInTheOvertimeOneShotsYou(GameTestHelper helper) {
        var custodian = Places.NIGHT_CUSTODIAN.get().create(helper.getLevel());
        float hit = PlacesLife.overtimeHit(Places.OVERTIME, custodian, 40F, 20F);
        helper.assertTrue(hit == 6F, "a 40-damage hit in the Overtime lands as 6: " + hit);
        helper.assertTrue(PlacesLife.overtimeHit(Places.OVERTIME, custodian, 3F, 20F) == 3F, "small hits are left alone");
        helper.assertTrue(PlacesLife.overtimeHit(net.minecraft.world.level.Level.OVERWORLD, custodian, 40F, 20F) == 40F, "only in the Overtime");
        helper.assertTrue(PlacesLife.overtimeHit(Places.OVERTIME, null, 40F, 20F) == 40F, "falls and the like aren't monsters");
        helper.succeed();
    }
}
