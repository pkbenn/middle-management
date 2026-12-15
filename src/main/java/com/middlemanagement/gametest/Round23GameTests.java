package com.middlemanagement.gametest;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.company.GuardPostBlockEntity;
import com.middlemanagement.gear.EnergyDrain;
import com.middlemanagement.gear.EnergySiphonItem;
import com.middlemanagement.gear.GearItems;
import com.middlemanagement.gear.GoopTools;
import com.middlemanagement.gear.SeverancePulseBlock;
import com.middlemanagement.gear.SuitPower;
import com.middlemanagement.npc.GuardEntity;
import com.middlemanagement.npc.GuardService;
import com.middlemanagement.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Round 23: guard posts heal instead of charging upkeep, Goop-Forged tools, the Energy Siphon and the Severance Pulse. */
@GameTestHolder(MiddleManagement.MODID)
@PrefixGameTestTemplate(false)
public final class Round23GameTests {
    private Round23GameTests() {}

    @GameTest(template = "test_pad")
    public static void guardPostGoopHealsGuards(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(2, 2, 2));
        level.setBlock(at, ModBlocks.GUARD_POST.get().defaultBlockState(), Block.UPDATE_ALL);
        GuardPostBlockEntity post = (GuardPostBlockEntity) level.getBlockEntity(at);
        GuardEntity guard = GuardService.spawnPostGuard(level, at.above(), at, GuardPostBlockEntity.RADIUS, null);
        helper.assertTrue(post != null && guard != null, "post and guard exist");
        guard.setHealth(guard.getMaxHealth() - 8);
        post.heal(guard);
        helper.assertTrue(guard.getHealth() < guard.getMaxHealth(), "no goop, no healing");
        post.add(5);
        post.heal(guard);
        helper.assertValueEqual(guard.getHealth(), guard.getMaxHealth(), "8 health healed");
        helper.assertValueEqual(post.goop(), 3, "8 health costs 2 goop");
        guard.discard();
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void goopSwordDissolvesArmor(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.mock(helper);
        Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(2, 2, 2));
        ItemStack chest = new ItemStack(Items.NETHERITE_CHESTPLATE);
        zombie.setItemSlot(EquipmentSlot.CHEST, chest);
        float before = zombie.getHealth();
        GoopTools.dissolve(player, zombie, 10.0F);
        helper.assertValueEqual(zombie.getItemBySlot(EquipmentSlot.CHEST).getDamageValue(), GoopTools.CORRODE, "armor corroded");
        helper.assertTrue(zombie.getHealth() <= before - 5.0F, "goop damage goes through netherite (" + zombie.getHealth() + ")");
        zombie.discard();
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void goopToolsDigAndFell(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = TestPlayers.mock(helper);
        player.setGameMode(GameType.SURVIVAL);
        BlockPos c = helper.absolutePos(new BlockPos(2, 3, 2));
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-1, -1, -1), c.offset(1, 1, 1))) level.setBlock(p, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        player.moveTo(c.getX() + 0.5, c.getY() - 0.6, c.getZ() + 4.5, 180, 0);
        ItemStack pick = new ItemStack(GearItems.GOOP_PICKAXE.get());
        helper.assertValueEqual(GoopTools.area(player, c, level.getBlockState(c), pick).size(), 8, "3 x 3 around the aimed block");
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-1, -1, -1), c.offset(1, 1, 1))) level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        BlockPos base = helper.absolutePos(new BlockPos(4, 2, 4));
        for (int y = 0; y < 5; y++) level.setBlock(base.above(y), Blocks.OAK_LOG.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(base.offset(1, 5, 0), Blocks.OAK_LOG.defaultBlockState(), Block.UPDATE_ALL);
        helper.assertValueEqual(GoopTools.tree(level, base).size(), 5, "the rest of the tree, diagonal branch included");
        helper.assertTrue(!GoopTools.natural(level, base), "bare logs (a cabin wall) aren't felled");
        level.setBlock(base.offset(1, 6, 0), Blocks.OAK_LEAVES.defaultBlockState(), Block.UPDATE_ALL);
        helper.assertTrue(GoopTools.natural(level, base), "logs under natural leaves are a tree");
        level.setBlock(base.offset(1, 6, 0), Blocks.OAK_LEAVES.defaultBlockState().setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true), Block.UPDATE_ALL);
        helper.assertTrue(!GoopTools.natural(level, base), "player-placed leaves don't count");
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void siphonAndPulseDrainPower(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(1, 2, 1));
        ItemStack suit = new ItemStack(GearItems.SYNERGY_CHESTPLATE.get());
        SuitPower.setCharge(suit, SuitPower.UNITS * 10);
        zombie.setItemSlot(EquipmentSlot.CHEST, suit);
        int got = EnergyDrain.drainEntity(zombie, 1_000 * EnergyDrain.FE_PER_SUIT_UNIT);
        helper.assertValueEqual(got, SuitPower.UNITS * 10 * EnergyDrain.FE_PER_SUIT_UNIT, "suit charge comes out as FE");
        helper.assertValueEqual(SuitPower.charge(zombie.getItemBySlot(EquipmentSlot.CHEST)), 0, "suit is dry");
        ItemStack siphon = new ItemStack(GearItems.ENERGY_SIPHON.get());
        EnergySiphonItem.setStored(siphon, got);
        helper.assertValueEqual(EnergySiphonItem.stored(siphon), got, "the siphon keeps what it took");

        ServerPlayer player = TestPlayers.mock(helper);
        player.setGameMode(GameType.SURVIVAL);
        ItemStack boots = new ItemStack(GearItems.SYNERGY_BOOTS.get());
        SuitPower.setCharge(boots, SuitPower.UNITS * 5);
        player.setItemSlot(EquipmentSlot.FEET, boots);
        BlockPos at = helper.absolutePos(new BlockPos(2, 2, 2));
        level.setBlock(at, ModBlocks.SEVERANCE_PULSE.get().defaultBlockState(), Block.UPDATE_ALL);
        player.moveTo(at.getX() + 3.5, at.getY(), at.getZ() + 0.5);
        level.removeBlock(at, false);
        long gone = SeverancePulseBlock.pulse(level, at);
        helper.assertTrue(gone > 0, "the pulse destroyed power");
        helper.assertValueEqual(SuitPower.charge(player.getItemBySlot(EquipmentSlot.FEET)), 0, "boots drained");
        helper.assertTrue(SeverancePulseBlock.severed(player) && !SuitPower.canRun(player, player.getItemBySlot(EquipmentSlot.FEET)),
                "the suit stays offline, credits or not");
        zombie.discard();
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void deflectorBeltRunsOnCharge(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.mock(helper);
        ItemStack belt = new ItemStack(GearItems.DEFLECTOR_BELT.get());
        var storage = belt.getCapability(net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.ITEM);
        helper.assertTrue(storage != null && storage.receiveEnergy(com.middlemanagement.gear.DeflectorBelt.MAX_IO, false)
                == com.middlemanagement.gear.DeflectorBelt.MAX_IO, "any FE charger can fill it");
        player.getInventory().add(belt);
        int before = com.middlemanagement.gear.DeflectorBelt.energy(com.middlemanagement.gear.DeflectorBelt.worn(player));
        helper.assertTrue(com.middlemanagement.gear.DeflectorBelt.spend(player, com.middlemanagement.gear.DeflectorBelt.PER_SHOT), "a charged belt stops a shot");
        helper.assertValueEqual(com.middlemanagement.gear.DeflectorBelt.energy(com.middlemanagement.gear.DeflectorBelt.worn(player)),
                before - com.middlemanagement.gear.DeflectorBelt.PER_SHOT, "the shot costs charge");
        com.middlemanagement.gear.DeflectorBelt.setEnergy(com.middlemanagement.gear.DeflectorBelt.worn(player), 0);
        helper.assertTrue(!com.middlemanagement.gear.DeflectorBelt.spend(player, com.middlemanagement.gear.DeflectorBelt.PER_SHOT), "a flat belt stops nothing");
        ItemStack goop = new ItemStack(com.middlemanagement.registry.ModItems.PRESCIENCE_GOOP.get());
        goop.finishUsingItem(helper.getLevel(), player);
        helper.assertTrue(player.hasEffect(com.middlemanagement.registry.ModEffects.PRESCIENCE), "Prescience Goop gives Prescience");
        helper.succeed();
    }

    @GameTest(template = "test_pad", timeoutTicks = 200)
    public static void ornithopterPatrolHuntsMonsters(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        com.middlemanagement.vehicle.OrnithopterEntity thopter = com.middlemanagement.vehicle.PatrolService.launch(level, helper.absolutePos(new BlockPos(2, 1, 2)));
        helper.assertTrue(thopter != null && thopter.isPatrol() && thopter.getFirstPassenger() instanceof GuardEntity
                && thopter.getPassengers().size() == com.middlemanagement.vehicle.OrnithopterEntity.CREW, "patrol up, four guards aboard");
        Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(3, 2, 3));
        helper.succeedWhen(() -> {
            // any monster counts: neighbouring tests (worms, biters) can be nearer to a thopter 24 blocks up
            helper.assertTrue(thopter.prey() instanceof net.minecraft.world.entity.monster.Enemy || !zombie.isAlive(), "the patrol goes after a monster");
            thopter.getPassengers().forEach(net.minecraft.world.entity.Entity::discard);
            thopter.discard();
            zombie.discard();
        });
    }

    @GameTest(template = "test_pad")
    public static void onlyTheOwnerPicksUpAVehicle(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = TestPlayers.survivor(helper), other = TestPlayers.survivor(helper);
        var speeder = com.middlemanagement.registry.ModEntities.SPEEDER.get().create(level);
        speeder.moveTo(helper.absoluteVec(new net.minecraft.world.phys.Vec3(2.5, 2, 2.5)));
        speeder.setOwner(owner.getUUID());
        level.addFreshEntity(speeder);
        other.setShiftKeyDown(true);
        speeder.interact(other, net.minecraft.world.InteractionHand.MAIN_HAND);
        helper.assertTrue(speeder.isAlive(), "someone else can't pocket it");
        owner.setShiftKeyDown(true);
        speeder.interact(owner, net.minecraft.world.InteractionHand.MAIN_HAND);
        helper.assertTrue(speeder.isRemoved(), "the owner can");
        owner.discard();
        other.discard();
        helper.succeed();
    }
}
