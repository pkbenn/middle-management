package com.middlemanagement.gametest;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.desert.ElderWormEntity;
import com.middlemanagement.desert.SandbiterEntity;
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
}
