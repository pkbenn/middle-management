package com.middlemanagement.gear;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.registry.ModItems;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.AnvilUpdateEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * The Hostile Takeover: a Lifeblood-tempered blade that grows without a cap, two ways.
 * <ul>
 *   <li>Acquisitions (slow, cheap): every kill feeds it the victim's max health (bosses 10x; players and Herobrine's
 *       summons don't count). Bonus = 0.5 x log2(1 + fed / 500): +0.8 at 1,000 fed, +2.5 at 16,000, +5.5 at a million.</li>
 *   <li>Funding rounds (fast, dear): in an anvil, each round adds {@link #ROUND_DAMAGE}. Round r costs 2^(r+1) points:
 *       Enriched Goop Block 1, Lifeblood Vial 16, Elder Worm Tooth 64. Cost doubles, damage adds.</li>
 * </ul>
 * The person chose full damage against players too (no PvP cap). Rounds stop at {@link #MAX_ROUND} so cost math
 * (a long) never overflows; fed health is a double, so it can't wrap either.
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class HostileTakeover extends SwordItem {
    public static final float ROUND_DAMAGE = 1.5F, MOTHER_DAMAGE = 15.0F;
    public static final int MAX_ROUND = 60, BOSS_MULTIPLIER = 10;
    public static final double FED_STEP = 500;
    private static final String[] STAGES = {"seed", "series_a", "series_b", "series_c", "series_d", "ipo", "blue_chip", "blue_chip",
            "blue_chip", "conglomerate", "conglomerate", "conglomerate", "monopoly"};

    public HostileTakeover(Properties properties) {
        super(GoopTools.TIER, properties.attributes(SwordItem.createAttributes(GoopTools.TIER, 4, -2.4F)));
    }

    public static int round(ItemStack stack) {
        return tag(stack).getInt("round");
    }

    public static double fed(ItemStack stack) {
        return tag(stack).getDouble("fed");
    }

    private static net.minecraft.nbt.CompoundTag tag(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
    }

    /** Points the next round costs: 2^(round + 1), round counted from 1. */
    public static long roundCost(int round) {
        return 1L << Math.min(round + 1, 62);
    }

    /** What one item of {@code stack} is worth towards a round, or 0. */
    public static long points(ItemStack stack) {
        if (stack.is(ModItems.ELDER_WORM_TOOTH.get())) return 64;
        if (stack.is(ModItems.LIFEBLOOD_VIAL.get())) return 16;
        if (stack.is(ModItems.ENRICHED_GOOP_BLOCK.get())) return 1;
        return 0;
    }

    public static float bonus(ItemStack stack) {
        double appetite = 0.5 * Math.log(1 + fed(stack) / FED_STEP) / Math.log(2);
        return (float) (ROUND_DAMAGE * round(stack) + appetite + (mothered(stack) ? MOTHER_DAMAGE : 0));
    }

    /** Whether Mother Goop has been worked into this blade (once per sword; R&amp;D's last field test). */
    public static boolean mothered(ItemStack stack) {
        return tag(stack).getBoolean("mother");
    }

    public static void mother(ItemStack stack) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, t -> t.putBoolean("mother", true));
    }

    public static String stage(int round) {
        return STAGES[Math.min(round, STAGES.length - 1)];
    }

    @SubscribeEvent
    static void onHurt(LivingIncomingDamageEvent event) {
        DamageSource source = event.getSource();
        if (!(source.getEntity() instanceof LivingEntity attacker) || source.getDirectEntity() != attacker) return;
        if (!source.is(DamageTypes.PLAYER_ATTACK) && !source.is(DamageTypes.MOB_ATTACK)) return;
        ItemStack held = attacker.getMainHandItem();
        if (held.getItem() instanceof HostileTakeover) event.setAmount(event.getAmount() + bonus(held));
    }

    @SubscribeEvent
    static void onKill(LivingDeathEvent event) {
        LivingEntity victim = event.getEntity();
        if (!(event.getSource().getEntity() instanceof Player killer) || victim instanceof Player
                || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                || com.middlemanagement.goopified.Goopified.summoned(victim)) return;
        ItemStack held = killer.getMainHandItem();
        if (!(held.getItem() instanceof HostileTakeover)) return;
        double meal = victim.getMaxHealth() * (victim.getType().is(Tags.EntityTypes.BOSSES) ? BOSS_MULTIPLIER : 1);
        double fed = fed(held) + meal;
        CustomData.update(DataComponents.CUSTOM_DATA, held, t -> t.putDouble("fed", fed));
    }

    /** Sword + material in an anvil: one funding round, if the stack covers it; only the items needed are used. */
    @SubscribeEvent
    static void onAnvil(AnvilUpdateEvent event) {
        ItemStack sword = event.getLeft(), material = event.getRight();
        if (!(sword.getItem() instanceof HostileTakeover)) return;
        if (material.is(com.middlemanagement.places.AfterHours.MOTHER_GOOP.get())) {
            // Once R&D has shown you how (their last field test), Mother Goop can be worked into any other blade too.
            if (mothered(sword) || !(event.getPlayer() instanceof net.minecraft.server.level.ServerPlayer sp)
                    || com.middlemanagement.research.ResearchService.done(com.middlemanagement.career.CareerService.get(sp)) < com.middlemanagement.research.ResearchService.STEPS) {
                event.setCanceled(true);
                return;
            }
            ItemStack out = sword.copy();
            mother(out);
            event.setOutput(out);
            event.setMaterialCost(1);
            event.setCost(30);
            return;
        }
        long each = points(material);
        int next = round(sword) + 1;
        if (each == 0 || next > MAX_ROUND) return;
        long needed = (roundCost(next) + each - 1) / each;
        if (needed > material.getCount()) {
            event.setCanceled(true);
            return;
        }
        ItemStack out = sword.copy();
        CustomData.update(DataComponents.CUSTOM_DATA, out, t -> t.putInt("round", next));
        if (event.getName() != null && !event.getName().isBlank()) out.set(DataComponents.CUSTOM_NAME, Component.literal(event.getName()));
        event.setOutput(out);
        event.setMaterialCost((int) needed);
        event.setCost(Math.min(30, 5 + next * 2));
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return round(stack) > 0 || mothered(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        int round = round(stack);
        tooltip.add(Component.translatable("middlemanagement.takeover.stage." + stage(round)).withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("middlemanagement.takeover.bonus", String.format("%.1f", bonus(stack))).withStyle(ChatFormatting.BLUE));
        if (mothered(stack)) tooltip.add(Component.translatable("middlemanagement.takeover.mother", (int) MOTHER_DAMAGE).withStyle(ChatFormatting.LIGHT_PURPLE));
        tooltip.add(Component.translatable("middlemanagement.takeover.fed", String.format("%,.0f", fed(stack))).withStyle(ChatFormatting.GRAY));
        if (round < MAX_ROUND) {
            tooltip.add(Component.translatable("middlemanagement.takeover.next", round + 1, String.format("%,d", roundCost(round + 1))).withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
