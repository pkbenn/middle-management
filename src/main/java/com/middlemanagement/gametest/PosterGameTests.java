package com.middlemanagement.gametest;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.outreach.PosterService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.decoration.Painting;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/** Round 19: the company's propaganda posters in partner villages. */
@GameTestHolder(MiddleManagement.MODID)
@PrefixGameTestTemplate(false)
public final class PosterGameTests {
    private PosterGameTests() {}

    /**
     * Every poster is a real painting variant, hangs on a plain stone wall, counts as a company poster, never changes a
     * block, and comes down again when the village is liberated. A spot with no wall behind it gets nothing.
     */
    @GameTest(template = "test_pad")
    public static void postersHangOnWallsAndComeDown(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // A 4 wide, 4 tall stone wall; the posters hang on its north face.
        for (int x = 0; x <= 3; x++) {
            for (int y = 2; y <= 5; y++) {
                level.setBlock(helper.absolutePos(new BlockPos(x, y, 4)), Blocks.STONE.defaultBlockState(), 3);
            }
        }
        // Test pads have an invisible barrier ceiling just above the pad; the 3 tall poster needs that row clear.
        for (int x = 0; x <= 4; x++) {
            for (int y = 4; y <= 5; y++) level.setBlock(helper.absolutePos(new BlockPos(x, y, 3)), Blocks.AIR.defaultBlockState(), 3);
        }
        BlockPos front = helper.absolutePos(new BlockPos(2, 3, 3));
        BlockPos bell = helper.absolutePos(new BlockPos(2, 2, 1));
        for (String name : PosterService.POSTERS) {
            helper.assertTrue(PosterService.variant(level, name).isPresent(), name + " is a painting variant");
            Painting p = PosterService.tryHang(level, front, Direction.NORTH, List.of(name));
            helper.assertTrue(p != null, name + " hangs on a stone wall");
            helper.assertTrue(p.getVariant().is(PosterService.key(name)), "and it's " + name);
            helper.assertTrue(PosterService.isPoster(p), name + " counts as a company poster");
            helper.assertTrue(PosterService.posters(level, bell).size() == 1, "the village sees one poster");
            helper.assertTrue(PosterService.tearDown(level, bell) == 1, "liberation takes " + name + " down");
            helper.assertTrue(p.isRemoved(), name + " is gone");
        }
        for (int x = 0; x <= 3; x++) {
            for (int y = 2; y <= 5; y++) {
                helper.assertBlockPresent(Blocks.STONE, new BlockPos(x, y, 4));
            }
        }
        // Nothing to hang on.
        helper.assertTrue(PosterService.tryHang(level, helper.absolutePos(new BlockPos(4, 3, 1)), Direction.NORTH, PosterService.POSTERS) == null,
                "no wall, no poster");
        helper.succeed();
    }
}
