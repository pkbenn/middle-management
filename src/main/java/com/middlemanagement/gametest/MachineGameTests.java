package com.middlemanagement.gametest;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.career.ActiveTask;
import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.career.TaskType;
import com.middlemanagement.career.TerminalActions;
import com.middlemanagement.data.OfficeData;
import com.middlemanagement.keycard.KeycardService;
import com.middlemanagement.machine.ReclamationBlockEntity;
import com.middlemanagement.network.TerminalActionPayload;
import com.middlemanagement.registry.ModBlocks;
import com.middlemanagement.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

/** Round 13 QA: the machines that had no test of what they actually do (the sweep only proves they don't crash). */
@GameTestHolder(MiddleManagement.MODID)
@PrefixGameTestTemplate(false)
public final class MachineGameTests {
    private MachineGameTests() {}

    private static void use(GameTestHelper helper, ServerPlayer player, BlockPos rel) {
        BlockPos at = helper.absolutePos(rel);
        helper.getLevel().getBlockState(at).useWithoutItem(helper.getLevel(), player, new BlockHitResult(Vec3.atCenterOf(at), Direction.NORTH, at, false));
    }

    private static ServerPlayer employee(GameTestHelper helper, int level) {
        ServerPlayer player = TestPlayers.mock(helper);
        CareerService.setLevel(player, level);
        if (KeycardService.clearance(player) <= 0) KeycardService.issue(player, CareerService.get(player));
        return player;
    }

    @GameTest(template = "test_pad", skyAccess = true)
    public static void elevatorRidesUpAndDown(GameTestHelper helper) {
        BlockPos low = new BlockPos(2, 0, 2);
        BlockPos high = new BlockPos(2, 4, 2);
        helper.setBlock(low, ModBlocks.ELEVATOR.get());
        helper.setBlock(high, ModBlocks.ELEVATOR.get());
        for (int y : new int[]{1, 2, 3, 5, 6}) helper.setBlock(new BlockPos(2, y, 2), Blocks.AIR);
        ServerPlayer player = TestPlayers.mock(helper);
        BlockPos lowAbs = helper.absolutePos(low);
        BlockPos highAbs = helper.absolutePos(high);
        player.teleportTo(lowAbs.getX() + 0.5, lowAbs.getY() + 1, lowAbs.getZ() + 0.5);
        player.jumpFromGround();
        helper.assertTrue(Math.abs(player.getY() - (highAbs.getY() + 1)) < 0.01, "jumping rides up to the next elevator (y " + player.getY() + ")");
        // Sneaking (the moment it starts) rides down.
        player.setShiftKeyDown(true);
        player.doTick();
        helper.assertTrue(Math.abs(player.getY() - (lowAbs.getY() + 1)) < 0.01, "sneaking rides back down (y " + player.getY() + ")");
        // A blocked landing is skipped.
        helper.setBlock(new BlockPos(2, 5, 2), Blocks.STONE);
        player.setShiftKeyDown(false);
        player.doTick();
        player.teleportTo(lowAbs.getX() + 0.5, lowAbs.getY() + 1, lowAbs.getZ() + 0.5);
        player.jumpFromGround();
        helper.assertTrue(player.getY() < highAbs.getY(), "an elevator with no headroom isn't a stop");
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void filingCabinetIsOneDrawerEverywhere(GameTestHelper helper) {
        ServerPlayer player = employee(helper, 1);
        helper.assertTrue(KeycardService.clearance(player) > 0, "a new hire carries a keycard");
        BlockPos a = new BlockPos(0, 1, 0);
        BlockPos b = new BlockPos(4, 1, 4);
        helper.setBlock(a, ModBlocks.FILING_CABINET.get());
        helper.setBlock(b, ModBlocks.FILING_CABINET.get());
        player.teleportTo(helper.absolutePos(new BlockPos(2, 1, 2)).getX() + 0.5, helper.absolutePos(new BlockPos(2, 1, 2)).getY(), helper.absolutePos(new BlockPos(2, 1, 2)).getZ() + 0.5);
        use(helper, player, a);
        helper.assertTrue(player.containerMenu instanceof ChestMenu, "a cabinet opens your drawer");
        Container drawer = ((ChestMenu) player.containerMenu).getContainer();
        drawer.setItem(0, new ItemStack(Items.DIAMOND, 3));
        player.closeContainer();
        use(helper, player, b);
        helper.assertTrue(player.containerMenu instanceof ChestMenu chest && chest.getContainer().getItem(0).is(Items.DIAMOND)
                && chest.getContainer().getItem(0).getCount() == 3, "the other cabinet shows the same drawer");
        player.closeContainer();
        // Someone else's drawer is their own.
        ServerPlayer other = employee(helper, 1);
        other.teleportTo(player.getX(), player.getY(), player.getZ());
        use(helper, other, b);
        helper.assertTrue(other.containerMenu instanceof ChestMenu chest && chest.getContainer().getItem(0).isEmpty(), "another employee gets their own drawer");
        other.closeContainer();
        // No keycard, no drawer.
        ServerPlayer visitor = TestPlayers.mock(helper);
        visitor.teleportTo(player.getX(), player.getY(), player.getZ());
        use(helper, visitor, a);
        helper.assertFalse(visitor.containerMenu instanceof ChestMenu, "no keycard, no drawer");
        helper.succeed();
    }

    @GameTest(template = "test_pad", timeoutTicks = 200)
    public static void keycardReaderPulsesAnIronDoor(GameTestHelper helper) {
        BlockPos reader = new BlockPos(1, 1, 2);
        BlockPos door = new BlockPos(2, 1, 2);
        helper.setBlock(reader, ModBlocks.KEYCARD_READER.get());
        BlockState lower = Blocks.IRON_DOOR.defaultBlockState();
        helper.setBlock(door, lower.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        helper.setBlock(door.above(), lower.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        ServerPlayer visitor = TestPlayers.mock(helper);
        BlockPos stand = helper.absolutePos(new BlockPos(1, 1, 1));
        visitor.teleportTo(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5);
        use(helper, visitor, reader);
        helper.assertBlockProperty(door, DoorBlock.OPEN, false);
        ServerPlayer player = employee(helper, 3);
        player.teleportTo(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5);
        use(helper, player, reader);
        helper.assertBlockProperty(door, DoorBlock.OPEN, true);
        helper.runAfterDelay(80, () -> {
            helper.assertBlockProperty(door, DoorBlock.OPEN, false);
            helper.succeed();
        });
    }

    @GameTest(template = "test_pad")
    public static void inboxChuteTakesDeliveriesLikeTheDesk(GameTestHelper helper) {
        ServerPlayer player = employee(helper, 2);
        CareerData data = CareerService.get(player);
        var template = OfficeData.tasks().entrySet().stream().filter(e -> e.getValue().type() == TaskType.SUPPLY).findFirst().orElse(null);
        helper.assertTrue(template != null, "there is a supply task to test with");
        ActiveTask task = ActiveTask.fromTemplate(template.getKey(), template.getValue(), "", data.level);
        task.deliver = "minecraft:oak_log";
        task.deliverCount = 4;
        data.active.add(task);
        BlockPos chute = new BlockPos(2, 1, 3);
        helper.setBlock(chute, ModBlocks.INBOX_CHUTE.get());
        BlockPos stand = helper.absolutePos(new BlockPos(2, 1, 2));
        player.teleportTo(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5);
        player.getInventory().clearContent();
        player.getInventory().add(new ItemStack(Items.OAK_LOG, 4));
        int before = data.points;
        int levelBefore = data.level;
        // Not at a desk or chute: refused.
        BlockPos stone = new BlockPos(1, 1, 3);
        helper.setBlock(stone, Blocks.STONE);
        TerminalActions.handle(player, new TerminalActionPayload(helper.absolutePos(stone), TerminalActions.FILE, task.id, 0));
        helper.assertTrue(data.findActive(task.id).isPresent(), "a delivery can't be filed from a random block");
        TerminalActions.handle(player, new TerminalActionPayload(helper.absolutePos(chute), TerminalActions.FILE, task.id, 0));
        helper.assertTrue(data.findActive(task.id).isEmpty(), "the chute takes the delivery");
        helper.assertTrue(player.getInventory().countItem(Items.OAK_LOG) == 0, "the logs went down the chute");
        helper.assertTrue(data.points > before || data.level > levelBefore, "the task counted");
        helper.succeed();
    }

    @GameTest(template = "test_pad", timeoutTicks = 200)
    public static void reclamationTurnsItemsIntoGoopBelow(GameTestHelper helper) {
        BlockPos unit = new BlockPos(2, 2, 2);
        BlockPos chest = new BlockPos(2, 1, 2);
        helper.setBlock(chest, Blocks.CHEST);
        helper.setBlock(unit, ModBlocks.RECLAMATION_UNIT.get());
        IItemHandler in = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(unit), Direction.UP);
        helper.assertTrue(in != null, "hoppers can feed it");
        helper.assertTrue(!in.insertItem(0, new ItemStack(ModItems.COMPANY_GOOP.get(), 4), true).isEmpty(), "it won't take Goop itself");
        ItemStack left = in.insertItem(0, new ItemStack(Items.DIAMOND, 16), false);
        helper.assertTrue(left.isEmpty(), "it takes diamonds");
        helper.runAfterDelay(160, () -> {
            ChestBlockEntity box = (ChestBlockEntity) helper.getBlockEntity(chest);
            int goop = 0;
            for (int i = 0; i < box.getContainerSize(); i++) if (box.getItem(i).is(ModItems.COMPANY_GOOP.get())) goop += box.getItem(i).getCount();
            helper.assertTrue(goop > 0, "Goop arrives in the chest below");
            helper.succeed();
        });
    }

    @GameTest(template = "test_pad")
    public static void vendingMachineSellsForGoopThenCredits(GameTestHelper helper) {
        BlockPos machine = new BlockPos(2, 1, 3);
        helper.setBlock(machine, ModBlocks.VENDING_MACHINE.get());
        BlockPos stand = helper.absolutePos(new BlockPos(2, 1, 2));
        // Before the shop opens it takes a Goop.
        ServerPlayer junior = employee(helper, 1);
        junior.teleportTo(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5);
        junior.getInventory().clearContent();
        TerminalActions.handle(junior, new TerminalActionPayload(helper.absolutePos(machine), TerminalActions.VEND, "coffee", 0));
        helper.assertTrue(junior.getInventory().countItem(ModItems.COFFEE.get()) == 0, "no Goop, no coffee");
        junior.getInventory().add(new ItemStack(ModItems.COMPANY_GOOP.get(), 2));
        TerminalActions.handle(junior, new TerminalActionPayload(helper.absolutePos(machine), TerminalActions.VEND, "coffee", 0));
        helper.assertTrue(junior.getInventory().countItem(ModItems.COFFEE.get()) == 1
                && junior.getInventory().countItem(ModItems.COMPANY_GOOP.get()) == 1, "one Goop buys a coffee");
        // With the shop open it charges credits.
        ServerPlayer senior = employee(helper, 5);
        senior.teleportTo(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5);
        CareerData data = CareerService.get(senior);
        data.credits = 1_000;
        TerminalActions.handle(senior, new TerminalActionPayload(helper.absolutePos(machine), TerminalActions.VEND, "coffee", 0));
        helper.assertTrue(senior.getInventory().countItem(ModItems.COFFEE.get()) >= 1 && data.credits == 850, "coffee is 150 credits (left " + data.credits + ")");
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void goopDispenserGivesOneRationADay(GameTestHelper helper) {
        BlockPos dispenser = new BlockPos(2, 1, 3);
        helper.setBlock(dispenser, ModBlocks.GOOP_DISPENSER.get());
        BlockPos stand = helper.absolutePos(new BlockPos(2, 1, 2));
        ServerPlayer visitor = TestPlayers.mock(helper);
        visitor.teleportTo(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5);
        visitor.getInventory().clearContent();
        use(helper, visitor, dispenser);
        helper.assertTrue(visitor.getInventory().countItem(ModItems.COMPANY_GOOP.get()) == 0, "visitors get nothing");
        ServerPlayer player = employee(helper, 1);
        player.teleportTo(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5);
        player.getInventory().clearContent();
        CareerService.get(player).rationDay = -1;
        use(helper, player, dispenser);
        int first = player.getInventory().countItem(ModItems.COMPANY_GOOP.get());
        helper.assertTrue(first > 0, "an employee gets their ration");
        use(helper, player, dispenser);
        helper.assertTrue(player.getInventory().countItem(ModItems.COMPANY_GOOP.get()) == first, "only once a day");
        helper.succeed();
    }
}
