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
    public static final int COMPANY_PAY = 3, SERUMS = 2;
    /** Lifeblood (from the serum) makes your hits on goop creatures land this much harder. */
    public static final float GOOP_BANE = 1.5F;

    private Lifeblood() {}

    /** How many vials this player has given {@code side} (kept for the story's later turns). */
    public static int given(CareerData data, String side) {
        return data.extras.getInt("lifeblood_" + side);
    }

    /** Hands the held vial to {@code side}. Returns true if a vial was handed in. */
    public static boolean handIn(ServerPlayer player, String side) {
        ItemStack held = player.getMainHandItem();
        if (!held.is(ModItems.LIFEBLOOD_VIAL.get())) return false;
        CareerData data = CareerService.get(player);
        if (!data.hired) return false;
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

    /** With Lifeblood in you, goop can't hurt you, and your hits on goop land half again as hard. */
    @SubscribeEvent
    static void onHurt(LivingIncomingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.hasEffect(ModEffects.LIFEBLOOD) && goopHarm(event.getSource())) {
            event.setCanceled(true);
            return;
        }
        if (event.getSource().getEntity() instanceof LivingEntity attacker && attacker.hasEffect(ModEffects.LIFEBLOOD) && isGoop(victim)) {
            event.setAmount(event.getAmount() * GOOP_BANE);
        }
    }
}
