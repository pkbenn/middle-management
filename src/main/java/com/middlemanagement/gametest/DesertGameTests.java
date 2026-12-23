package com.middlemanagement.gametest;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.desert.ElderWormEntity;
import com.middlemanagement.desert.SandbiterEntity;
import com.middlemanagement.desert.VeinwormEntity;
import com.middlemanagement.registry.ModItems;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import java.util.Collections;
import com.middlemanagement.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Round 24: Sandbiters, the Elder Worm and the Thumper. */
@GameTestHolder(MiddleManagement.MODID)
@PrefixGameTestTemplate(false)
public final class DesertGameTests {
    private DesertGameTests() {}

    @GameTest(template = "test_pad", timeoutTicks = 100)
    public static void sandbiterLeapsOutOfTheSand(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = TestPlayers.survivor(helper);
        player.moveTo(helper.absoluteVec(new Vec3(4.5, 2, 4.5)));
        SandbiterEntity biter = ModEntities.SANDBITER.get().create(level);
        helper.assertTrue(biter != null, "a sandbiter");
        biter.moveTo(helper.absoluteVec(new Vec3(1.5, 1, 1.5)));
        biter.setBuried(true);
        level.addFreshEntity(biter);
        helper.assertTrue(biter.isInvisible() && !biter.hurt(level.damageSources().generic(), 5), "buried: hidden and unhurt");
        helper.succeedWhen(() -> {
            helper.assertFalse(biter.buried(), "it bursts out at the player");
            biter.discard();
            player.discard();
        });
    }

    /** The person's ask: a 50-health worm that ignores the charm, drops partial vials, nine to a vial. */
    @GameTest(template = "test_pad", timeoutTicks = 100)
    public static void veinwormIgnoresTheCharmAndNineVialsMakeOne(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = TestPlayers.survivor(helper);
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ModItems.SANDWALKER_CHARM.get()));
        player.moveTo(helper.absoluteVec(new Vec3(4.5, 2, 4.5)));
        VeinwormEntity worm = ModEntities.VEINWORM.get().create(level);
        helper.assertTrue(worm != null, "a veinworm");
        helper.assertValueEqual(worm.getMaxHealth(), 50.0F, "50 health");
        worm.moveTo(helper.absoluteVec(new Vec3(1.5, 1, 1.5)));
        worm.setBuried(true);
        level.addFreshEntity(worm);
        CraftingInput nine = CraftingInput.of(3, 3, Collections.nCopies(9, new ItemStack(ModItems.PARTIAL_LIFEBLOOD_VIAL.get())));
        var vial = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, nine, level);
        helper.assertTrue(vial.isPresent() && vial.get().value().assemble(nine, level.registryAccess()).is(ModItems.LIFEBLOOD_VIAL.get()),
                "nine partial vials make a Lifeblood Vial");
        helper.succeedWhen(() -> {
            helper.assertFalse(worm.buried(), "the charm doesn't fool it");
            worm.discard();
            player.discard();
        });
    }

    /** Every vial is its own choice: Pike gives serums, the company pays; the serum, its effect and the purifier work. */
    @GameTest(template = "test_pad")
    public static void lifebloodPicksASideAndTheSerumWorks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer p = TestPlayers.survivor(helper);
        var data = com.middlemanagement.career.CareerService.get(p);
        data.hired = true;
        data.level = 4;
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.LIFEBLOOD_VIAL.get(), 3));
        helper.assertTrue(com.middlemanagement.desert.Lifeblood.handIn(p, com.middlemanagement.desert.Lifeblood.PIKE), "Pike takes it");
        helper.assertValueEqual(p.getMainHandItem().getCount(), 2, "one vial to Pike");
        helper.assertValueEqual(com.middlemanagement.util.ItemMatch.count(p, ModItems.LIFEBLOOD_SERUM.get()), 2, "two serums back");
        long credits = data.credits;
        com.middlemanagement.desert.Lifeblood.handIn(p, com.middlemanagement.desert.Lifeblood.COMPANY);
        helper.assertTrue(p.getMainHandItem().getCount() == 1 && data.credits > credits, "the next one can go to the company instead");
        helper.assertTrue(com.middlemanagement.desert.Lifeblood.given(data, "pike") == 1 && com.middlemanagement.desert.Lifeblood.given(data, "company") == 1, "both counted");

        p.addEffect(new net.minecraft.world.effect.MobEffectInstance(com.middlemanagement.registry.ModEffects.LIFEBLOOD, 200, 0));
        float health = p.getHealth();
        p.hurt(com.middlemanagement.registry.ModDamageTypes.goopRuin(level, null, null), 5);
        helper.assertValueEqual(p.getHealth(), health, "goop can't hurt you with Lifeblood in you");

        var zombie = ModEntities.GOOPIFIED_ZOMBIE.get().create(level);
        helper.assertTrue(zombie != null, "a goopified zombie");
        zombie.moveTo(helper.absoluteVec(new Vec3(3.5, 2, 3.5)));
        level.addFreshEntity(zombie);
        new ItemStack(ModItems.LIFEBLOOD_SERUM.get()).interactLivingEntity(p, zombie, InteractionHand.MAIN_HAND);
        helper.assertTrue(zombie.isRemoved() && !level.getEntitiesOfClass(net.minecraft.world.entity.monster.Zombie.class,
                new AABB(helper.absolutePos(BlockPos.ZERO)).inflate(8), z -> z.getType() == net.minecraft.world.entity.EntityType.ZOMBIE).isEmpty(),
                "the serum washes the goop out: a plain zombie again");

        BlockPos grass = new BlockPos(2, 1, 6);
        helper.setBlock(grass, com.middlemanagement.registry.ModBlocks.GOOP_GRASS.get());
        int done = com.middlemanagement.desert.LifebloodPurifierBlock.purify(level, helper.absolutePos(new BlockPos(4, 2, 4)));
        helper.assertTrue(done >= 1, "the purifier found the goop grass");
        helper.assertBlockPresent(Blocks.GRASS_BLOCK, grass);
        level.getEntitiesOfClass(net.minecraft.world.entity.monster.Zombie.class, new AABB(helper.absolutePos(BlockPos.ZERO)).inflate(8)).forEach(z -> z.discard());
        p.discard();
        helper.succeed();
    }

    /** Desert villages fear the worm: villagers near one take cover as if the bell had rung. */
    @GameTest(template = "test_pad")
    public static void villagersHideFromWorms(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var villager = net.minecraft.world.entity.EntityType.VILLAGER.create(level);
        VeinwormEntity worm = ModEntities.VEINWORM.get().create(level);
        helper.assertTrue(villager != null && worm != null, "a villager and a worm");
        villager.moveTo(helper.absoluteVec(new Vec3(1.5, 2, 1.5)));
        worm.moveTo(helper.absoluteVec(new Vec3(5.5, 2, 5.5)));
        level.addFreshEntity(villager);
        level.addFreshEntity(worm);
        helper.assertTrue(com.middlemanagement.desert.WormAlarm.sound(worm) >= 1, "the alarm reaches the villager");
        helper.assertTrue(villager.getBrain().hasMemoryValue(net.minecraft.world.entity.ai.memory.MemoryModuleType.HEARD_BELL_TIME), "they heard it");
        villager.discard();
        worm.discard();
        helper.succeed();
    }

    /** Torches keep worms out of a camp: a lit spot is skipped, a dark one isn't. */
    @GameTest(template = "test_pad", timeoutTicks = 100)
    public static void wormsDontSpawnInLitGround(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos dark = new BlockPos(1, 1, 1), lit = new BlockPos(5, 1, 5);
        helper.setBlock(dark, Blocks.SAND);
        helper.setBlock(lit, Blocks.SAND);
        helper.setBlock(lit.above().east(), Blocks.GLOWSTONE);
        helper.runAfterDelay(10, () -> {
            SandbiterEntity.bury(ModEntities.VEINWORM.get(), level, helper.absolutePos(dark), 1, 0);
            SandbiterEntity.bury(ModEntities.VEINWORM.get(), level, helper.absolutePos(lit), 1, 0);
            // Pads sit side by side, so a neighbouring test's lights can reach the dark spot: judge it by its real light.
            BlockPos d = helper.absolutePos(dark);
            boolean darkIsDark = level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, d.above()) < 8;
            // A new worm can't be found until the pad's entities have finished loading, so keep looking for a bit.
            helper.succeedWhen(() -> {
                var worms = level.getEntitiesOfClass(VeinwormEntity.class, new AABB(helper.absolutePos(BlockPos.ZERO)).inflate(12));
                helper.assertTrue(worms.stream().noneMatch(w -> w.blockPosition().getX() == helper.absolutePos(lit).getX()), "nothing under the lit spot");
                helper.assertValueEqual(worms.size(), darkIsDark ? 1 : 0, "a worm only under the dark spot, if it is dark");
                worms.forEach(VeinwormEntity::discard);
            });
        });
    }

    @GameTest(template = "test_pad")
    public static void elderWormHasThreePhasesAndNeverHeals(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ElderWormEntity worm = ModEntities.ELDER_WORM.get().create(level);
        helper.assertTrue(worm != null, "a worm");
        worm.moveTo(helper.absoluteVec(new Vec3(2.5, 2, 2.5)));
        worm.pose();   // surfaced, so it can be hurt
        level.addFreshEntity(worm);
        helper.assertValueEqual(worm.getMaxHealth(), ElderWormEntity.MAX_HEALTH, "1000 health");
        worm.hurt(level.damageSources().generic(), 500);
        helper.assertValueEqual(worm.getHealth(), ElderWormEntity.MAX_HEALTH - ElderWormEntity.HIT_CAP, "no hit counts for more than 40");
        worm.heal(100);
        helper.assertValueEqual(worm.getHealth(), ElderWormEntity.MAX_HEALTH - ElderWormEntity.HIT_CAP, "it never heals");
        worm.setHealth(600);
        helper.runAfterDelay(2, () -> {
            helper.assertValueEqual(worm.phase(), 2, "phase 2 below two thirds");
            worm.setHealth(300);
            helper.runAfterDelay(2, () -> {
                helper.assertValueEqual(worm.phase(), 3, "phase 3 below one third");
                worm.discard();
                helper.succeed();
            });
        });
    }

    @GameTest(template = "test_pad", timeoutTicks = 120)
    public static void elderWormBiteHurtsThroughEnchantedDiamond(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = TestPlayers.survivor(helper);
        player.moveTo(helper.absoluteVec(new Vec3(2.5, 2, 2.5)));
        var protection = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.PROTECTION);
        for (var slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            ItemStack piece = new ItemStack(switch (slot) {
                case HEAD -> Items.DIAMOND_HELMET;
                case CHEST -> Items.DIAMOND_CHESTPLATE;
                case LEGS -> Items.DIAMOND_LEGGINGS;
                default -> Items.DIAMOND_BOOTS;
            });
            piece.enchant(protection, 4);
            player.setItemSlot(slot, piece);
        }
        player.setHealth(20);
        ElderWormEntity worm = ModEntities.ELDER_WORM.get().create(level);
        worm.moveTo(helper.absoluteVec(new Vec3(2.5, 2, 2.5)));
        worm.pose();
        level.addFreshEntity(worm);
        worm.bite(player);
        float afterBite = player.getHealth();
        helper.assertTrue(afterBite <= 13, "the bite alone takes a third of a diamond player's health (left " + afterBite + ")");
        helper.succeedWhen(() -> {
            helper.assertTrue(!player.isAlive() || player.getHealth() <= afterBite - 6, "then the gullet takes more, armour or not");
            worm.discard();
            player.discard();
        });
    }

    @GameTest(template = "test_pad", timeoutTicks = 60)
    public static void elderWormToughensPerFighterAndCanBeMadeToSpitYouOut(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer a = TestPlayers.survivor(helper), b = TestPlayers.survivor(helper);
        a.moveTo(helper.absoluteVec(new Vec3(1.5, 2, 1.5)));
        b.moveTo(helper.absoluteVec(new Vec3(3.5, 2, 3.5)));
        ElderWormEntity worm = ModEntities.ELDER_WORM.get().create(level);
        worm.moveTo(helper.absoluteVec(new Vec3(2.5, 2, 2.5)));
        worm.pose();
        level.addFreshEntity(worm);
        // Generic damage skips the worm's armour, so the numbers are exact.
        var generic = level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(net.minecraft.world.damagesource.DamageTypes.GENERIC);
        worm.hurt(new net.minecraft.world.damagesource.DamageSource(generic, a), 30);
        helper.assertValueEqual(worm.getHealth(), ElderWormEntity.MAX_HEALTH - 30, "one fighter: full damage");
        a.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 200, 4));   // survive the bite
        worm.bite(a);
        helper.assertTrue(worm.holds(a), "a is swallowed");
        worm.hurt(new net.minecraft.world.damagesource.DamageSource(generic, b), 40);
        helper.assertTrue(Math.abs(worm.getHealth() - (ElderWormEntity.MAX_HEALTH - 30 - 40 / 1.5F)) < 0.01F, "two fighters: each hit counts for 1/1.5 (health " + worm.getHealth() + ")");
        helper.assertTrue(!worm.holds(a), "b's big hit makes it spit a out");
        worm.discard();
        a.discard();
        b.discard();
        helper.succeed();
    }

    /** Worms hunt by sound: footsteps near the ground. Fliers are silent, and sneaking is heard only up close. */
    @GameTest(template = "test_pad")
    public static void wormsHearFootstepsNotFliers(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        net.minecraft.server.level.ServerPlayer p = TestPlayers.survivor(helper);
        try {
            p.moveTo(helper.absoluteVec(new Vec3(2.5, 2, 2.5)));
            SandbiterEntity worm = helper.spawn(ModEntities.SANDBITER.get(), new BlockPos(2, 2, 2));
            helper.assertTrue(ElderWormEntity.hears(worm, p, 32), "footsteps are heard");
            p.getAbilities().flying = true;
            helper.assertFalse(ElderWormEntity.hears(worm, p, 32), "a flier makes no sound");
            p.getAbilities().flying = false;
            p.setShiftKeyDown(true);
            p.moveTo(p.getX() + 12, p.getY(), p.getZ());
            helper.assertFalse(ElderWormEntity.hears(worm, p, 32), "sneaking is quiet past 8 blocks");
            worm.discard();
        } finally {
            level.getServer().getPlayerList().remove(p);
        }
        helper.succeed();
    }
}
