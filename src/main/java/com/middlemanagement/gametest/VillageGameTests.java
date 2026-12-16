package com.middlemanagement.gametest;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.career.ActiveTask;
import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.career.TaskTemplate;
import com.middlemanagement.career.TaskType;
import com.middlemanagement.economy.ShopRules;
import com.middlemanagement.outreach.AccessService;
import com.middlemanagement.outreach.MayorService;
import com.middlemanagement.outreach.TerritoryData;
import com.middlemanagement.registry.ModBlocks;
import com.middlemanagement.registry.ModEntities;
import com.middlemanagement.tracking.LocatorService;
import com.middlemanagement.vehicle.CarrierEntity;
import com.middlemanagement.vehicle.FreighterEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Round 8 checks: village claims and outreach counting, mayor discounts, vehicles, shop gates, scrambled names. */
@GameTestHolder(MiddleManagement.MODID)
@PrefixGameTestTemplate(false)
public final class VillageGameTests {
    private VillageGameTests() {}

    private static TerritoryData.Claim claim(ServerLevel level, ServerPlayer owner, BlockPos pos) {
        TerritoryData.Claim c = new TerritoryData.Claim();
        c.owner = owner.getUUID();
        c.ownerName = owner.getGameProfile().getName();
        c.name = "Testbrook";
        c.dim = level.dimension();
        c.pos = pos.immutable();
        return TerritoryData.get(level.getServer()).addClaim(c);
    }

    private static String key(Component c) {
        return c != null && c.getContents() instanceof TranslatableContents t ? t.getKey() : "";
    }

    private static ActiveTask cameraTask(CareerData data) {
        TaskTemplate t = new TaskTemplate(TaskType.OUTREACH, 3, 6, "middlemanagement:company_camera", "", "", 3, "", 0, false, 6, "");
        ActiveTask task = ActiveTask.fromTemplate("test/cameras", t, "", 3);
        data.active.add(task);
        return task;
    }

    @GameTest(template = "test_pad")
    public static void outreachCountsEachSpotOnceInYourOwnClaim(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = TestPlayers.mock(helper);
        CareerService.setLevel(player, 3);
        CareerData data = CareerService.get(player);
        ActiveTask task = cameraTask(data);
        BlockPos terminal = helper.absolutePos(new BlockPos(1, 2, 1));
        TerritoryData.Claim c = claim(level, player, terminal);
        BlockState camera = ModBlocks.COMPANY_CAMERA.get().defaultBlockState();

        BlockPos a = terminal.offset(10, 0, 4);
        helper.getLevel().setBlock(a, camera, 3);
        AccessService.placed(player, level, a, camera);
        helper.assertValueEqual(task.progress, 1, "a camera inside your claim counts");
        AccessService.placed(player, level, a, camera);
        helper.assertValueEqual(task.progress, 1, "the same spot never counts twice");
        AccessService.placed(player, level, terminal.offset(TerritoryData.CLAIM_RADIUS + 5, 0, 0), camera);
        helper.assertValueEqual(task.progress, 1, "outside the 50-block claim it doesn't count");

        // Breaking it while the task is open takes the progress back and frees the spot.
        NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, a, camera, player));
        helper.assertValueEqual(task.progress, 0, "breaking a counted camera takes the progress back");
        AccessService.placed(player, level, a, camera);
        helper.assertValueEqual(task.progress, 1, "re-placing it counts once again (net zero)");

        // A counted camera that went missing some other way is caught at hand-in.
        BlockPos b = terminal.offset(-6, 0, 8);
        AccessService.placed(player, level, b, camera); // never actually set in the world
        helper.assertValueEqual(task.progress, 2, "second spot counted");
        helper.assertFalse(AccessService.verify(player, task), "hand-in check spots the missing camera");
        helper.assertValueEqual(task.progress, 1, "progress drops to what's really standing");

        // Someone else can't count work in your claim, or claim it.
        ServerPlayer rival = TestPlayers.mock(helper);
        CareerService.setLevel(rival, 3);
        ActiveTask rivalTask = cameraTask(CareerService.get(rival));
        AccessService.placed(rival, level, terminal.offset(3, 0, 3), camera);
        helper.assertValueEqual(rivalTask.progress, 0, "a rival's camera in your claim doesn't count for them");
        helper.assertValueEqual(key(AccessService.refusal(rival, level, terminal.offset(20, 0, 0))), "middlemanagement.access.taken",
                "a village already on file can't be claimed again");
        helper.assertValueEqual(key(AccessService.refusal(player, level, terminal.offset(20, 0, 0))), "middlemanagement.access.yours",
                "nor twice by its owner");
        helper.assertValueEqual(AccessService.maxClaims(3), 15, "15 communities at any level");

        // Handing it in keeps its spot on file, so the same spot never counts twice; the block itself still drops.
        AccessService.finished(player, task);
        TerritoryData.Spot spot = TerritoryData.get(level.getServer()).spots.get(TerritoryData.spotKey(level.dimension(), a));
        helper.assertTrue(spot != null && spot.done(), "handed-in spots stay on file");
        TerritoryData.get(level.getServer()).removeClaim(c);
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void mayorErrandsDiscountTheirOwnVillage(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.mock(helper);
        CareerService.setLevel(player, 6);
        CareerData data = CareerService.get(player);
        TerritoryData.Village a = new TerritoryData.Village();
        a.id = 9001;
        TerritoryData.Village b = new TerritoryData.Village();
        b.id = 9002;
        // An old save's single errand list moves to the first village opened.
        data.extras.putInt("mayorStep", 2);
        helper.assertValueEqual(MayorService.stepIndex(data, a), 2, "old progress carries over");
        helper.assertValueEqual(MayorService.stepIndex(data, b), 0, "each village has its own list");
        helper.assertValueEqual(MayorService.discount(data, a), 2 * MayorService.DISCOUNT_PER_STEP, "every errand done is a discount there");
        helper.assertValueEqual(MayorService.discount(data, b), 0, "and only there");
        helper.succeed();
    }

    /** A guard walled off from its post doesn't wander: with nobody watching, it is simply back at the post. */
    @GameTest(template = "test_pad", timeoutTicks = 200)
    public static void guardReturnsToAPostItCannotWalkTo(GameTestHelper helper) {
        for (int x = 0; x <= 2; x++) {
            for (int z = 0; z <= 2; z++) {
                for (int y = 2; y <= 4; y++) {
                    if (x == 1 && z == 1 && y < 4) continue;
                    helper.setBlock(new BlockPos(x, y, z), net.minecraft.world.level.block.Blocks.GLASS);
                }
            }
        }
        com.middlemanagement.npc.GuardEntity guard = helper.spawn(ModEntities.GUARD.get(), new BlockPos(1, 2, 1));
        BlockPos post = helper.absolutePos(new BlockPos(4, 2, 4));
        guard.assignStation(0, post, net.minecraft.core.Direction.SOUTH.toYRot());
        helper.succeedWhen(() -> helper.assertTrue(guard.blockPosition().equals(post), "guard is still behind the glass"));
    }

    @GameTest(template = "test_pad")
    public static void carrierAndFreighter(GameTestHelper helper) {
        CarrierEntity carrier = helper.spawn(ModEntities.CARRIER.get(), new BlockPos(2, 3, 2));
        helper.assertValueEqual(carrier.seats(), 8, "the carrier seats eight");
        helper.assertValueEqual(carrier.driveClearance(), 5, "clearance 5 to drive it");
        FreighterEntity freighter = helper.spawn(ModEntities.FREIGHTER.get(), new BlockPos(2, 3, 2));
        helper.assertValueEqual(freighter.seats(), 2, "the freighter seats two");
        helper.assertValueEqual(freighter.cargo().getContainerSize(), FreighterEntity.SLOTS, "54-slot hold");
        freighter.cargo().setItem(0, new ItemStack(Items.DIAMOND, 12));
        ServerPlayer player = TestPlayers.mock(helper);
        freighter.interact(player, net.minecraft.world.InteractionHand.MAIN_HAND); // not sneaking: boards or does nothing, never loses cargo
        helper.assertValueEqual(freighter.cargo().countItem(Items.DIAMOND), 12, "cargo survives being used");
        FreighterEntity copy = helper.spawn(ModEntities.FREIGHTER.get(), new BlockPos(1, 3, 1));
        CompoundTag saved = new CompoundTag();
        freighter.saveWithoutId(saved);
        saved.remove("UUID");
        saved.remove("Passengers");
        copy.load(saved);
        helper.assertValueEqual(copy.cargo().countItem(Items.DIAMOND), 12, "cargo is saved with the freighter");
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void premiumsAndScrambledNames(GameTestHelper helper) {
        helper.assertTrue(ShopRules.premium(1000, 8) == 2500, "premium is 2.5x at Level 8");
        helper.assertTrue(ShopRules.premium(1000, 12) == 1000, "and gone at Level 12");
        Component name = LocatorService.scrambled(8, 42L);
        helper.assertValueEqual(name.getString().length(), 8, "a scrambled name keeps the name's length");
        helper.assertFalse(name.getString().equals(LocatorService.scrambled(8, 43L).getString()), "and changes with every viewing");
        helper.assertTrue(name.getStyle().getFont().getPath().equals("alt"), "drawn in the enchanting table's alphabet");
        helper.succeed();
    }
}
