package com.middlemanagement.desert;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerLevels;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.ending.BrianEntity;
import com.middlemanagement.ending.GoopCoreEntity;
import com.middlemanagement.ending.LivingGoopEntity;
import com.middlemanagement.goopified.Goopified;
import com.middlemanagement.registry.ModDamageTypes;
import com.middlemanagement.registry.ModEffects;
import com.middlemanagement.registry.ModItems;
import com.middlemanagement.util.ItemMatch;
import com.middlemanagement.wildlife.Assimilated;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * Lifeblood, and who gets it. Every vial is its own choice, never locked in: the Home Office (use the vial on a desk
 * computer: {@link #COMPANY_PAY} task pays each) or Dr. Pike (use it on him: {@link #SERUMS} Lifeblood Serums each).
 * Each side's count is kept per player for later story beats.
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class Lifeblood {
    public static final String COMPANY = "company", PIKE = "pike";
    /**
     * Task pays per vial at the desk. A serum sells for half, so Pike's two serums come to the same credits as handing
     * the vial in: no route pays more than the other, so there's nothing to loop.
     */
    public static final int SERUMS = 2, COMPANY_PAY = 10, SERUM_PAY = COMPANY_PAY / SERUMS;
    /**
     * Vials' worth the Home Office buys from one player in a real week (a serum is half a vial). Ten task pays a vial
     * would otherwise let a tended Veinworm spot out-earn every task in the game.
     */
    public static final int WEEKLY_VIALS = 4;
    /** Lifeblood (from the serum) makes your hits on goop creatures land this much harder. */
    public static final float GOOP_BANE = 1.5F;
    /** Water-of-Life blue, for every Lifeblood particle. */
    public static final net.minecraft.core.particles.DustParticleOptions PARTICLE =
            new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(0.12F, 0.35F, 0.95F), 1.2F);

    private Lifeblood() {}

    /** How many vials this player has given {@code side} (kept for the story's later turns). */
    public static int given(CareerData data, String side) {
        return data.extras.getInt("lifeblood_" + side);
    }

    /** Hands the held vial to {@code side}. Returns true if a vial was handed in. */
    public static boolean handIn(ServerPlayer player, String side) {
        ItemStack held = player.getMainHandItem();
        boolean serum = side.equals(COMPANY) && held.is(ModItems.LIFEBLOOD_SERUM.get());
        if (!held.is(ModItems.LIFEBLOOD_VIAL.get()) && !serum) return false;
        CareerData data = CareerService.get(player);
        if (!data.hired) return false;
        if (side.equals(COMPANY)) {
            long week = com.middlemanagement.util.Days.realWeek();
            if (data.extras.getLong("lifebloodWeek") != week) {
                data.extras.putLong("lifebloodWeek", week);
                data.extras.putInt("lifebloodHalves", 0);
            }
            int halves = data.extras.getInt("lifebloodHalves") + (serum ? 1 : 2);
            if (halves > WEEKLY_VIALS * 2) {
                player.sendSystemMessage(Component.translatable("middlemanagement.lifeblood.company.quota", WEEKLY_VIALS).withStyle(ChatFormatting.YELLOW));
                return true;
            }
            data.extras.putInt("lifebloodHalves", halves);
        }
        if (serum) {
            if (!player.getAbilities().instabuild) held.shrink(1);
            long pay = CareerLevels.taskPay(Math.max(CareerLevels.CREDITS_LEVEL, data.level)) * SERUM_PAY;
            data.credits += pay;
            player.sendSystemMessage(Component.translatable("middlemanagement.lifeblood.company.paid", String.format("%,d", pay)).withStyle(ChatFormatting.GREEN));
            CareerService.sync(player);
            player.level().playSound(null, player.blockPosition(), SoundEvents.BOTTLE_EMPTY, SoundSource.PLAYERS, 1.0F, 0.8F);
            return true;
        }
        data.extras.putInt("lifeblood_" + side, given(data, side) + 1);
        if (!player.getAbilities().instabuild) held.shrink(1);
        if (side.equals(COMPANY)) {
            long pay = CareerLevels.taskPay(Math.max(CareerLevels.CREDITS_LEVEL, data.level)) * COMPANY_PAY;
            data.credits += pay;
            player.sendSystemMessage(Component.translatable("middlemanagement.lifeblood.company.paid", String.format("%,d", pay)).withStyle(ChatFormatting.GREEN));
            CareerService.sync(player);
        } else {
            ItemMatch.give(player, new ItemStack(ModItems.LIFEBLOOD_SERUM.get(), SERUMS), SERUMS);
            say(player, side, "serum");
        }
        player.level().playSound(null, player.blockPosition(), SoundEvents.BOTTLE_EMPTY, SoundSource.PLAYERS, 1.0F, 0.8F);
        return true;
    }

    private static void say(ServerPlayer player, String side, String line) {
        player.sendSystemMessage(Component.translatable("middlemanagement.lifeblood." + side + "." + line).withStyle(ChatFormatting.WHITE));
    }

    /** Anything made of goop: the goopified, living goop, goop animals, Brian and his cores. */
    public static boolean isGoop(Entity e) {
        return Goopified.is(e) || Assimilated.is(e) || e instanceof LivingGoopEntity || e instanceof BrianEntity || e instanceof GoopCoreEntity;
    }

    static boolean goopHarm(DamageSource source) {
        return source.is(ModDamageTypes.GOOP_RUIN) || source.is(ModDamageTypes.ABSORBED) || source.is(ModDamageTypes.DIGESTED);
    }

    /** With Lifeblood in you, no harmful effect takes hold. */
    @SubscribeEvent
    static void onEffect(net.neoforged.neoforge.event.entity.living.MobEffectEvent.Applicable event) {
        if (event.getEntity().hasEffect(ModEffects.LIFEBLOOD) && !event.getEffectInstance().getEffect().value().isBeneficial()) {
            event.setResult(net.neoforged.neoforge.event.entity.living.MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
        }
    }

    /** With Lifeblood in you, goop and explosions can't hurt you, and your hits on goop land half again as hard. */
    @SubscribeEvent
    static void onHurt(LivingIncomingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.hasEffect(ModEffects.LIFEBLOOD) && (goopHarm(event.getSource())
                || event.getSource().is(net.minecraft.tags.DamageTypeTags.IS_EXPLOSION))) {
            event.setCanceled(true);
            return;
        }
        if (event.getSource().getEntity() instanceof LivingEntity attacker && attacker.hasEffect(ModEffects.LIFEBLOOD) && isGoop(victim)) {
            event.setAmount(event.getAmount() * GOOP_BANE);
        }
    }
}
