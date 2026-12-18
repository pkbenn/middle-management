package com.middlemanagement.gametest;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerLevels;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.places.LastShareholderEntity;
import com.middlemanagement.places.NightCustodianEntity;
import com.middlemanagement.places.Overtime;
import com.middlemanagement.places.Places;
import com.middlemanagement.places.PlacesLife;
import com.middlemanagement.places.RuinedBranchFeature;
import com.middlemanagement.places.Travel;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Round 27: the Unpaid Overtime and Home. */
@GameTestHolder(MiddleManagement.MODID)
@PrefixGameTestTemplate(false)
public final class Round27GameTests {
    private Round27GameTests() {}

    @GameTest(template = "test_pad")
    public static void theOvertimeHasEveryZoneAndExitsWithinReach(GameTestHelper helper) {
        EnumSet<Overtime.Zone> seen = EnumSet.noneOf(Overtime.Zone.class);
        for (int x = -40; x < 40; x++) {
            for (int z = -40; z < 40; z++) seen.add(Overtime.zone(x * Overtime.ZONE, z * Overtime.ZONE));
        }
        helper.assertTrue(seen.size() == Overtime.Zone.values().length, "every zone turns up: " + seen);
        BlockState[] col = new BlockState[Overtime.HEIGHT];
        for (int[] from : new int[][] {{0, 0}, {5000, -3000}, {-12345, 777}}) {
            BlockPos door = Overtime.nearestExit(new BlockPos(from[0], Overtime.FLOOR + 1, from[1]), 48);
            helper.assertTrue(door != null && door.distSqr(new BlockPos(from[0], door.getY(), from[1])) < 200 * 200, "an exit near " + from[0] + "," + from[1]);
            Overtime.column(door.getX(), door.getZ(), col);
            helper.assertTrue(col[door.getY()].is(Places.EXIT_DOOR.get()) && col[door.getY()].getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER
                    && col[door.getY() + 1].is(Places.EXIT_DOOR.get()), "the door is really there");
            Overtime.column(door.getX(), door.getZ() + 1, col);
            helper.assertTrue(col[door.getY()].isAir() && col[door.getY() + 1].isAir(), "and you can walk up to it");
        }
        helper.succeed();
    }

    /**
     * The game-test server only builds the three vanilla dimensions, so it can't travel. It does load (and parse) the
     * mod's dimension files; a real world builds them. Returns false (and passes the test) when travel isn't possible.
     */
    private static boolean canTravel(GameTestHelper helper, net.minecraft.resources.ResourceKey<Level> dim) {
        var server = helper.getLevel().getServer();
        if (server.getLevel(dim) != null) return true;
        // No level to go to: at least prove the dimension file decodes against the real registries, so a world loads it.
        var id = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(dim.location().getNamespace(), "dimension/" + dim.location().getPath() + ".json");
        var resource = server.getResourceManager().getResource(id);
        helper.assertTrue(resource.isPresent(), "the dimension file " + id + " is in the mod");
        try (var reader = resource.get().openAsReader()) {
            var json = com.google.gson.JsonParser.parseReader(reader);
            var ops = net.minecraft.resources.RegistryOps.create(com.mojang.serialization.JsonOps.INSTANCE, server.registryAccess());
            var stem = net.minecraft.world.level.dimension.LevelStem.CODEC.parse(ops, json).getOrThrow(msg -> new IllegalStateException(id + ": " + msg));
            helper.assertTrue(stem.type().is(dim.location()), "it uses its own dimension type");
            if (stem.generator() instanceof com.middlemanagement.places.OvertimeChunkGenerator gen) {
                var column = gen.getBaseColumn(4, 4, helper.getLevel(), null);
                helper.assertTrue(column.getBlock(Overtime.FLOOR).isSolid() || !column.getBlock(Overtime.FLOOR).getFluidState().isEmpty(), "the generator lays a floor");
            }
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
        helper.succeed();
        return false;
    }

    @GameTest(template = "test_pad", timeoutTicks = 400)
    public static void slipInAndWalkOutThroughAnExit(GameTestHelper helper) {
        if (!canTravel(helper, Places.OVERTIME)) return;
        ServerLevel level = helper.getLevel();
        ServerPlayer p = TestPlayers.survivor(helper);
        BlockPos start = helper.absolutePos(new BlockPos(2, 2, 2));
        p.teleportTo(level, start.getX() + 0.5, start.getY(), start.getZ() + 0.5, 0, 0);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Places.OVERTIME_SLIP.get(), 2));
        p.getMainHandItem().use(level, p, InteractionHand.MAIN_HAND);
        try {
            helper.assertTrue(p.level().dimension() == Places.OVERTIME, "the slip takes you there (now in " + p.level().dimension().location()
                    + ", levels " + level.getServer().levelKeys() + ")");
            ServerLevel overtime = (ServerLevel) p.level();
            BlockPos at = p.blockPosition();
            helper.assertTrue(overtime.getBlockState(at).getCollisionShape(overtime, at).isEmpty()
                    && overtime.getBlockState(at.above()).getCollisionShape(overtime, at.above()).isEmpty()
                    && !overtime.getBlockState(at.below()).getCollisionShape(overtime, at.below()).isEmpty(), "you land standing in a room, not in a wall: " + at);
            helper.assertTrue(p.getMainHandItem().getCount() == 1, "it uses one slip");
            Travel.exit(p);
            helper.assertTrue(p.level().dimension() == Level.OVERWORLD, "the exit puts you back in the overworld");
        } finally {
            level.getServer().getPlayerList().remove(p);
        }
        helper.succeed();
    }

    @GameTest(template = "test_pad", timeoutTicks = 600)
    public static void level9CanTransferHomeAndBack(GameTestHelper helper) {
        if (!canTravel(helper, Places.HOME)) return;
        ServerLevel level = helper.getLevel();
        ServerPlayer p = TestPlayers.survivor(helper);
        BlockPos start = helper.absolutePos(new BlockPos(2, 2, 2));
        p.teleportTo(level, start.getX() + 0.5, start.getY(), start.getZ() + 0.5, 0, 0);
        try {
            CareerData data = CareerService.get(p);
            data.hired = true;
            data.level = 8;
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Places.HOME_TRANSFER.get()));
            p.getMainHandItem().use(level, p, InteractionHand.MAIN_HAND);
            helper.assertTrue(p.level().dimension() == Level.OVERWORLD, "Level 8 isn't cleared");
            data.level = 9;
            p.getMainHandItem().use(level, p, InteractionHand.MAIN_HAND);
            helper.assertTrue(p.level().dimension() == Places.HOME, "Level 9 is");
            helper.assertTrue(p.getMainHandItem().getCount() == 1 && !p.getMainHandItem().isDamageableItem(), "it never wears out");
            p.getCooldowns().removeCooldown(Places.HOME_TRANSFER.get());
            p.getMainHandItem().use(p.level(), p, InteractionHand.MAIN_HAND);
            helper.assertTrue(p.level().dimension() == Level.OVERWORLD && p.blockPosition().closerThan(start, 2), "and back again");
        } finally {
            level.getServer().getPlayerList().remove(p);
        }
        helper.succeed();
    }

    @GameTest(template = "test_pad", batch = "platform_aRuinedBranchHasAGuardedVault")
    public static void aRuinedBranchHasAGuardedVault(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos base = TestPlatforms.platform(helper, 250, 14).above(10);
        level.getChunk(base);
        level.getChunk(base.offset(16, 0, 16));
        RuinedBranchFeature.build(level, base, level.getRandom(), true);
        helper.assertTrue(level.getBlockState(base.offset(5, -6, 8)).is(Blocks.CHEST) && level.getBlockState(base.offset(3, -6, 8)).is(Blocks.CHEST), "two chests in the vault");
        helper.assertTrue(level.getBlockState(base.offset(5, -3, 2)).is(Blocks.LADDER), "a ladder down to it");
        var guards = level.getEntitiesOfClass(LastShareholderEntity.class, new AABB(base).inflate(12));
        helper.assertTrue(guards.size() == 1, "and someone guarding it");
        helper.assertTrue(guards.get(0).getMaxHealth() >= LastShareholderEntity.HEALTH, "a real fight");
        guards.forEach(g -> g.discard());
        TestPlatforms.succeed(helper, 250, 14);
    }

    @GameTest(template = "test_pad")
    public static void theCustodianHearsYouUnlessYouSneak(GameTestHelper helper) {
        ServerPlayer p = TestPlayers.survivor(helper);
        NightCustodianEntity custodian = helper.spawnWithNoFreeWill(Places.NIGHT_CUSTODIAN.get(), new BlockPos(1, 2, 1));
        try {
            p.moveTo(custodian.getX() + 10, custodian.getY(), custodian.getZ());
            helper.assertTrue(NightCustodianEntity.hears(custodian, p), "walking ten blocks away: heard");
            p.setShiftKeyDown(true);
            helper.assertFalse(NightCustodianEntity.hears(custodian, p), "sneaking ten blocks away: not heard");
            p.moveTo(custodian.getX() + 3, custodian.getY(), custodian.getZ());
            helper.assertTrue(NightCustodianEntity.hears(custodian, p), "sneaking right past him: heard");
        } finally {
            p.discard();
        }
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void bondsPayThreeTasksUpToEightAWeek(GameTestHelper helper) {
        ServerPlayer p = TestPlayers.survivor(helper);
        try {
            CareerData data = CareerService.get(p);
            data.hired = true;
            data.level = 8;
            long before = data.credits;
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Places.HOME_OFFICE_BOND.get(), 10));
            for (int i = 0; i < 9; i++) PlacesLife.handInBond(p);
            helper.assertValueEqual(data.credits - before, CareerLevels.taskPay(8) * PlacesLife.BOND_PAY * PlacesLife.WEEKLY_BONDS, "eight bonds paid");
            helper.assertValueEqual(p.getMainHandItem().getCount(), 2, "the ninth stays in your hand");
        } finally {
            p.discard();
        }
        helper.succeed();
    }

    @GameTest(template = "test_pad", timeoutTicks = 100)
    public static void anExitTakesYouToYourBedThenYourDesk(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer p = TestPlayers.survivor(helper);
        CareerData data = CareerService.get(p);
        BlockPos bed = helper.absolutePos(new BlockPos(1, 2, 1));
        BlockPos desk = helper.absolutePos(new BlockPos(3, 2, 3));
        try {
            level.setBlockAndUpdate(bed, Blocks.RED_BED.defaultBlockState());
            p.setRespawnPosition(Level.OVERWORLD, bed, 0, false, false);
            data.desk = desk;
            data.towerDim = Level.OVERWORLD;
            p.teleportTo(level, bed.getX() + 40.5, bed.getY() + 5, bed.getZ() + 0.5, 0, 0);
            Travel.exit(p);
            helper.assertTrue(p.blockPosition().closerThan(bed, 4), "with a bed you come out by your bed: " + p.blockPosition());
            level.setBlockAndUpdate(bed, Blocks.AIR.defaultBlockState());
            p.teleportTo(level, bed.getX() + 40.5, bed.getY() + 5, bed.getZ() + 0.5, 0, 0);
            Travel.exit(p);
            helper.assertTrue(p.blockPosition().closerThan(desk, 4), "with no bed you come out at your desk: " + p.blockPosition());
        } finally {
            data.desk = null;
            level.getServer().getPlayerList().remove(p);
        }
        helper.succeed();
    }
}
