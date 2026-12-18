package com.middlemanagement.gametest;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.career.CareerLevels;
import com.middlemanagement.desert.Lifeblood;
import com.middlemanagement.desert.SandbiterEntity;
import com.middlemanagement.gear.EnergyDrain;
import com.middlemanagement.gear.GearItems;
import com.middlemanagement.gear.HostileTakeover;
import com.middlemanagement.registry.ModBlocks;
import com.middlemanagement.registry.ModEffects;
import com.middlemanagement.registry.ModEntities;
import com.middlemanagement.registry.ModItems;
import com.middlemanagement.security.AccessCardItem;
import com.middlemanagement.security.AlloySolventItem;
import com.middlemanagement.security.CompanyDoorBlock;
import com.middlemanagement.security.HarmonyProjectorBlockEntity;
import com.middlemanagement.security.Security;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Round 26: base security, the Hostile Takeover, Lifeblood's new worth and strength, worms hunting in packs. */
@GameTestHolder(MiddleManagement.MODID)
@PrefixGameTestTemplate(false)
public final class Round26GameTests {
    private Round26GameTests() {}

    @GameTest(template = "test_pad")
    public static void companyBlocksTakeObsidianTimeAndShrugOffBlasts(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(1, 1, 1));
        float obsidian = Blocks.OBSIDIAN.defaultBlockState().getDestroySpeed(level, at);
        helper.assertValueEqual(ModBlocks.COMPANY_ALLOY_BLOCK.get().defaultBlockState().getDestroySpeed(level, at), obsidian, "alloy = obsidian hardness");
        helper.assertValueEqual(Security.ALLOY_GLASS.get().defaultBlockState().getDestroySpeed(level, at), obsidian, "alloy glass matches");
        helper.assertValueEqual(Security.ENRICHED_ALLOY_BLOCK.get().defaultBlockState().getDestroySpeed(level, at), obsidian * 2, "enriched: twice");
        helper.assertValueEqual(Security.ENRICHED_ALLOY_GLASS.get().defaultBlockState().getDestroySpeed(level, at), obsidian * 2, "enriched glass matches");
        helper.assertTrue(ModBlocks.COMPANY_ALLOY_BLOCK.get().getExplosionResistance() >= 3_600_000F
                && Security.ENRICHED_ALLOY_GLASS.get().getExplosionResistance() >= 3_600_000F, "no explosion moves them");
        helper.setBlock(new BlockPos(1, 1, 1), ModBlocks.COMPANY_ALLOY_BLOCK.get());
        helper.setBlock(new BlockPos(2, 1, 1), Security.ALLOY_GLASS.get());
        level.explode(null, at.getX() + 1.5, at.getY() + 1.5, at.getZ() + 1.5, 6F, Level.ExplosionInteraction.TNT);
        helper.assertBlockPresent(ModBlocks.COMPANY_ALLOY_BLOCK.get(), new BlockPos(1, 1, 1));
        helper.assertBlockPresent(Security.ALLOY_GLASS.get(), new BlockPos(2, 1, 1));
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void companyDoorOpensOnlyForItsCard(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = TestPlayers.survivor(helper);
        BlockPos rel = new BlockPos(2, 1, 2), pos = helper.absolutePos(rel);
        BlockState lower = Security.COMPANY_DOOR.get().defaultBlockState().setValue(DoorBlock.FACING, Direction.NORTH);
        level.setBlock(pos, lower, 3);
        Security.COMPANY_DOOR.get().setPlacedBy(level, pos, lower, owner, new ItemStack(Security.COMPANY_DOOR_ITEM.get()));
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.NORTH, pos, false);

        ItemStack stranger = new ItemStack(Security.ACCESS_CARD.get());
        owner.setItemInHand(InteractionHand.MAIN_HAND, stranger);
        level.getBlockState(pos).useItemOn(stranger, level, owner, InteractionHand.MAIN_HAND, hit);
        helper.assertFalse(level.getBlockState(pos).getValue(DoorBlock.OPEN), "a blank card doesn't open it");
        level.getBlockState(pos).useWithoutItem(level, owner, hit);
        helper.assertFalse(level.getBlockState(pos).getValue(DoorBlock.OPEN), "hands don't open it");
        level.setBlock(pos.east(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
        helper.assertFalse(level.getBlockState(pos).getValue(DoorBlock.OPEN), "redstone doesn't open it");
        level.setBlock(pos.east(), Blocks.AIR.defaultBlockState(), 3);

        ItemStack key = new ItemStack(Security.ACCESS_CARD.get());
        owner.setItemInHand(InteractionHand.MAIN_HAND, key);
        owner.setShiftKeyDown(true);
        level.getBlockState(pos).useItemOn(key, level, owner, InteractionHand.MAIN_HAND, hit);
        owner.setShiftKeyDown(false);
        helper.assertTrue(AccessCardItem.code(key) != 0, "the installer cuts a key");
        level.getBlockState(pos).useItemOn(key, level, owner, InteractionHand.MAIN_HAND, hit);
        helper.assertTrue(level.getBlockState(pos).getValue(DoorBlock.OPEN), "the linked card opens it");

        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(pos.above(), Blocks.AIR.defaultBlockState(), 3);
        owner.discard();
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void solventEatsCompanyBlocksEnrichedTakesTwo(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer p = TestPlayers.survivor(helper);
        helper.setBlock(new BlockPos(1, 1, 1), ModBlocks.COMPANY_ALLOY_BLOCK.get());
        helper.setBlock(new BlockPos(3, 1, 1), Security.ENRICHED_ALLOY_BLOCK.get());
        helper.setBlock(new BlockPos(2, 1, 3), Blocks.STONE);
        ItemStack one = new ItemStack(Security.ALLOY_SOLVENT.get(), 1);
        p.setItemInHand(InteractionHand.MAIN_HAND, one);
        use(level, p, helper.absolutePos(new BlockPos(3, 1, 1)));
        helper.assertBlockPresent(Security.ENRICHED_ALLOY_BLOCK.get(), new BlockPos(3, 1, 1));
        use(level, p, helper.absolutePos(new BlockPos(2, 1, 3)));
        helper.assertBlockPresent(Blocks.STONE, new BlockPos(2, 1, 3));
        use(level, p, helper.absolutePos(new BlockPos(1, 1, 1)));
        helper.assertBlockNotPresent(ModBlocks.COMPANY_ALLOY_BLOCK.get(), new BlockPos(1, 1, 1));
        helper.assertTrue(one.isEmpty(), "one flask for plain alloy");
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Security.ALLOY_SOLVENT.get(), 2));
        use(level, p, helper.absolutePos(new BlockPos(3, 1, 1)));
        helper.assertBlockNotPresent(Security.ENRICHED_ALLOY_BLOCK.get(), new BlockPos(3, 1, 1));
        helper.assertTrue(p.getMainHandItem().isEmpty(), "two flasks for enriched");
        p.discard();
        helper.succeed();
    }

    private static void use(ServerLevel level, ServerPlayer p, BlockPos pos) {
        p.getMainHandItem().useOn(new UseOnContext(level, p, InteractionHand.MAIN_HAND, p.getMainHandItem(),
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false)));
    }

    @GameTest(template = "test_pad", timeoutTicks = HarmonyProjectorBlockEntity.WARMUP + 100)
    public static void harmonyProjectorSavesLivesAndStarves(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos rel = new BlockPos(1, 1, 1), pos = helper.absolutePos(rel);
        helper.setBlock(rel, Security.HARMONY_PROJECTOR.get());
        HarmonyProjectorBlockEntity be = (HarmonyProjectorBlockEntity) level.getBlockEntity(pos);
        helper.assertTrue(be != null, "a projector");
        while (be.energy.receiveEnergy(HarmonyProjectorBlockEntity.CAPACITY, false) > 0) {}
        helper.runAfterDelay(HarmonyProjectorBlockEntity.WARMUP + 5, () -> {
            Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(3, 2, 3));
            helper.assertTrue(be.running(), "warmed up");
            helper.assertTrue(HarmonyProjectorBlockEntity.covering(level, zombie.position()) != null, "the zombie is in the field");
            int before = be.energy.getEnergyStored();
            zombie.hurt(level.damageSources().generic(), 1000);
            helper.assertTrue(zombie.isAlive() && zombie.getHealth() == 1.0F, "a killing blow leaves it on 1 health (alive "
                    + zombie.isAlive() + ", health " + zombie.getHealth() + ")");
            helper.assertTrue(before - be.energy.getEnergyStored() >= HarmonyProjectorBlockEntity.SAVE_COST, "and costs the battery");
            zombie.invulnerableTime = 0;
            zombie.hurt(level.damageSources().generic(), 1000);
            helper.assertFalse(zombie.isAlive(), "but not twice in a row");
            int drained = 0;
            for (int i = 0; i < 64 && be.energy.getEnergyStored() > 0; i++) drained += EnergyDrain.drainBlock(level, pos, 1_000_000);
            helper.assertTrue(drained > 0 && be.energy.getEnergyStored() == 0, "a siphon empties it");
            HarmonyProjectorBlockEntity.serverTick(level, pos, level.getBlockState(pos), be);
            helper.assertFalse(be.running(), "dry: the field drops and has to warm up again");
            helper.succeed();
        });
    }

    @GameTest(template = "test_pad")
    public static void lifebloodIsWorthALotAndTheSerumIsAGoldenAppleAndAHalf(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer p = TestPlayers.survivor(helper);
        var data = com.middlemanagement.career.CareerService.get(p);
        data.hired = true;
        data.level = 8;
        long pay = CareerLevels.taskPay(8);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.LIFEBLOOD_VIAL.get()));
        long before = data.credits;
        Lifeblood.handIn(p, Lifeblood.COMPANY);
        helper.assertValueEqual(data.credits - before, pay * Lifeblood.COMPANY_PAY, "a vial pays ten tasks");
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.LIFEBLOOD_SERUM.get()));
        before = data.credits;
        Lifeblood.handIn(p, Lifeblood.COMPANY);
        helper.assertValueEqual((data.credits - before) * Lifeblood.SERUMS, pay * Lifeblood.COMPANY_PAY, "two serums pay what the vial does: no loop");

        p.addEffect(new MobEffectInstance(MobEffects.POISON, 200));
        new ItemStack(ModItems.LIFEBLOOD_SERUM.get()).finishUsingItem(level, p);
        helper.assertFalse(p.hasEffect(MobEffects.POISON), "harmful effects cleared");
        helper.assertTrue(p.getEffect(MobEffects.DAMAGE_RESISTANCE) != null && p.getEffect(MobEffects.DAMAGE_RESISTANCE).getAmplifier() == 1, "Resistance II");
        helper.assertTrue(p.getEffect(MobEffects.ABSORPTION) != null && p.getEffect(MobEffects.ABSORPTION).getAmplifier() == 5, "Absorption VI");
        helper.assertTrue(p.getEffect(MobEffects.REGENERATION) != null && p.getEffect(MobEffects.REGENERATION).getAmplifier() == 2, "Regeneration III");
        p.addEffect(new MobEffectInstance(MobEffects.WITHER, 200));
        helper.assertFalse(p.hasEffect(MobEffects.WITHER), "no harmful effect takes hold");
        helper.assertTrue(p.hasEffect(ModEffects.LIFEBLOOD), "Lifeblood in you");
        float health = p.getHealth() + p.getAbsorptionAmount();
        p.hurt(level.damageSources().explosion(null, null), 30);
        helper.assertValueEqual(p.getHealth() + p.getAbsorptionAmount(), health, "explosions can't hurt you");
        p.discard();
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void hostileTakeoverGrowsAndCostsDouble(GameTestHelper helper) {
        ItemStack sword = new ItemStack(GearItems.HOSTILE_TAKEOVER.get());
        helper.assertValueEqual(HostileTakeover.bonus(sword), 0F, "a fresh one has no growth");
        helper.assertValueEqual(HostileTakeover.roundCost(1), 4L, "round 1: 4 points");
        helper.assertValueEqual(HostileTakeover.roundCost(10), 2048L, "round 10: 2,048 points");
        helper.assertTrue(HostileTakeover.roundCost(HostileTakeover.MAX_ROUND) > 0, "no overflow at the top");
        for (int r = 2; r <= 20; r++) {
            helper.assertTrue(HostileTakeover.roundCost(r) == 2 * HostileTakeover.roundCost(r - 1), "cost doubles every round");
        }
        helper.assertValueEqual(HostileTakeover.points(new ItemStack(ModItems.ELDER_WORM_TOOTH.get())), 64L, "a tooth is 64");
        helper.succeed();
    }

    @GameTest(template = "test_pad", timeoutTicks = 100)
    public static void sandbitersHuntMonstersAndCallThePack(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        SandbiterEntity biter = ModEntities.SANDBITER.get().create(level);
        SandbiterEntity friend = ModEntities.SANDBITER.get().create(level);
        helper.assertTrue(biter != null && friend != null, "two sandbiters");
        biter.moveTo(helper.absoluteVec(new Vec3(1.5, 1, 1.5)));
        friend.moveTo(helper.absoluteVec(new Vec3(1.5, 1, 3.5)));
        biter.setBuried(true);
        friend.setBuried(true);
        level.addFreshEntity(biter);
        level.addFreshEntity(friend);
        Zombie zombie = helper.spawn(EntityType.ZOMBIE, new BlockPos(3, 2, 3));
        helper.succeedWhen(() -> {
            helper.assertFalse(biter.buried() || friend.buried(), "a monster walking by brings the whole pack up");
            biter.discard();
            friend.discard();
            zombie.discard();
        });
    }
}
