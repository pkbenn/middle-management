package com.middlemanagement.career;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.registry.ModDamageTypes;
import com.middlemanagement.registry.ModEntities;
import com.middlemanagement.util.Days;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerXpEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Performance Points: one per promotion and one for the first kill of each big boss (Ender Dragon, Wither, Warden,
 * Elder Worm, Brian, Nest Queen, the Chairman). Spent one a rank on personal perks in three columns, from the chat menu ({@code /company perks}).
 * Free respec once a real week. The numbers are pack-sized on purpose: a full build is a real power spike.
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class Perks {
    public enum Column { COMBAT, FIELD, OFFICE }

    /** A perk: an attribute bonus per rank, or (attribute null) behaviour handled by the events below. */
    public enum Perk {
        VITALITY(Column.COMBAT, 3, () -> Attributes.MAX_HEALTH, 4.0, AttributeModifier.Operation.ADD_VALUE),
        BRUISER(Column.COMBAT, 3, () -> Attributes.ATTACK_DAMAGE, 3.0, AttributeModifier.Operation.ADD_VALUE),
        PLATING(Column.COMBAT, 3, () -> Attributes.ARMOR, 4.0, AttributeModifier.Operation.ADD_VALUE),
        LIFESTEAL(Column.COMBAT, 2, null, 0, null),
        HAZARD_PAY(Column.COMBAT, 2, null, 0, null),
        SECOND_WIND(Column.COMBAT, 1, null, 0, null),
        FLEET_FOOT(Column.FIELD, 2, () -> Attributes.MOVEMENT_SPEED, 0.12, AttributeModifier.Operation.ADD_MULTIPLIED_BASE),
        STEP_UP(Column.FIELD, 1, () -> Attributes.STEP_HEIGHT, 0.5, AttributeModifier.Operation.ADD_VALUE),
        SURE_FOOTED(Column.FIELD, 2, () -> Attributes.SAFE_FALL_DISTANCE, 6.0, AttributeModifier.Operation.ADD_VALUE),
        NIGHT_SHIFT(Column.FIELD, 1, null, 0, null),
        HEAT_SHIELDING(Column.FIELD, 1, null, 0, null),
        DEEP_DIVER(Column.FIELD, 1, null, 0, null),
        LONG_REACH(Column.OFFICE, 3, () -> Attributes.BLOCK_INTERACTION_RANGE, 1.5, AttributeModifier.Operation.ADD_VALUE),
        QUICK_HANDS(Column.OFFICE, 3, () -> Attributes.BLOCK_BREAK_SPEED, 0.2, AttributeModifier.Operation.ADD_MULTIPLIED_BASE),
        LUCKY_BREAK(Column.OFFICE, 3, () -> Attributes.LUCK, 1.0, AttributeModifier.Operation.ADD_VALUE),
        CONTINUING_EDUCATION(Column.OFFICE, 2, null, 0, null);

        public final Column column;
        public final int max;
        @Nullable
        final Supplier<Holder<Attribute>> attribute;
        final double perRank;
        @Nullable
        final AttributeModifier.Operation op;

        Perk(Column column, int max, @Nullable Supplier<Holder<Attribute>> attribute, double perRank, @Nullable AttributeModifier.Operation op) {
            this.column = column;
            this.max = max;
            this.attribute = attribute;
            this.perRank = perRank;
            this.op = op;
        }

        public String id() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }

        ResourceLocation modifierId() {
            return ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "perk_" + id());
        }

        @Nullable
        public static Perk byId(String id) {
            for (Perk p : values()) if (p.id().equals(id)) return p;
            return null;
        }
    }

    /** Lifesteal heals this share of melee damage per rank; Hazard Pay cuts goop and worm damage this much per rank. */
    public static final float LIFESTEAL = 0.1F, HAZARD = 0.25F, XP_BONUS = 0.25F;
    public static final long SECOND_WIND_TICKS = 20 * 60 * 10;

    private Perks() {}

    public static int rank(CareerData d, Perk p) {
        return d.extras.getCompound("perks").getInt(p.id());
    }

    private static List<Supplier<EntityType<?>>> bosses() {
        return List.of(() -> EntityType.ENDER_DRAGON, () -> EntityType.WITHER, () -> EntityType.WARDEN,
                ModEntities.ELDER_WORM::get, ModEntities.BRIAN::get, ModEntities.NEST_QUEEN::get, ModEntities.CHAIRMAN::get, ModEntities.AUDITOR_GENERAL::get);
    }

    /** Points earned: one per promotion, one per boss kind ever killed. */
    public static int earned(ServerPlayer player, CareerData d) {
        int points = d.hired ? Math.max(0, d.level - 1) : 0;
        for (Supplier<EntityType<?>> boss : bosses()) {
            if (player.getStats().getValue(Stats.ENTITY_KILLED.get(boss.get())) > 0) points++;
        }
        return points;
    }

    public static int spent(CareerData d) {
        int n = 0;
        for (Perk p : Perk.values()) n += rank(d, p);
        return n;
    }

    public static int free(ServerPlayer player, CareerData d) {
        return earned(player, d) - spent(d);
    }

    // ---------------------------------------------------------------- the menu

    public static int menu(ServerPlayer player) {
        CareerData d = CareerService.get(player);
        player.sendSystemMessage(Component.translatable("middlemanagement.perks.header", free(player, d), earned(player, d))
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        for (Column c : Column.values()) {
            MutableComponent line = Component.translatable("middlemanagement.perks.column." + c.name().toLowerCase(java.util.Locale.ROOT))
                    .withStyle(ChatFormatting.YELLOW).append(Component.literal(": "));
            for (Perk p : Perk.values()) {
                if (p.column != c) continue;
                int r = rank(d, p);
                boolean can = r < p.max && free(player, d) > 0;
                MutableComponent entry = Component.literal("[").append(Component.translatable("middlemanagement.perk." + p.id()))
                        .append(Component.literal(" " + r + "/" + p.max + (can ? " +" : "") + "]"));
                Style style = Style.EMPTY.withColor(r == p.max ? ChatFormatting.AQUA : can ? ChatFormatting.GREEN : ChatFormatting.GRAY)
                        .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.translatable("middlemanagement.perk." + p.id() + ".desc")));
                if (can) style = style.withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/company perks buy " + p.id()));
                line.append(entry.setStyle(style)).append(Component.literal(" "));
            }
            player.sendSystemMessage(line);
        }
        boolean respec = d.extras.getLong("perkRespecWeek") != Days.realWeek() && spent(d) > 0;
        if (respec) {
            player.sendSystemMessage(Component.literal("[").append(Component.translatable("middlemanagement.perks.respec")).append("]")
                    .setStyle(Style.EMPTY.withColor(ChatFormatting.RED)
                            .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/company perks respec"))
                            .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.translatable("middlemanagement.perks.respec.hover")))));
        }
        return 1;
    }

    public static int buy(ServerPlayer player, String id) {
        CareerData d = CareerService.get(player);
        Perk p = Perk.byId(id);
        if (p == null || rank(d, p) >= p.max || free(player, d) <= 0) {
            player.sendSystemMessage(Component.translatable("middlemanagement.perks.cant").withStyle(ChatFormatting.RED));
            return 0;
        }
        var tag = d.extras.getCompound("perks");
        tag.putInt(p.id(), rank(d, p) + 1);
        d.extras.put("perks", tag);
        apply(player, d);
        player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.6F, 1.4F);
        return menu(player);
    }

    public static int respec(ServerPlayer player) {
        CareerData d = CareerService.get(player);
        if (d.extras.getLong("perkRespecWeek") == Days.realWeek()) {
            player.sendSystemMessage(Component.translatable("middlemanagement.perks.respec_used").withStyle(ChatFormatting.RED));
            return 0;
        }
        d.extras.remove("perks");
        d.extras.putLong("perkRespecWeek", Days.realWeek());
        apply(player, d);
        return menu(player);
    }

    /** Tells a newly promoted player they have a point to spend. */
    public static void announce(ServerPlayer player) {
        player.sendSystemMessage(Component.translatable("middlemanagement.perks.earned").withStyle(Style.EMPTY.withColor(ChatFormatting.GOLD)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/company perks"))));
    }

    // ---------------------------------------------------------------- effects

    /** Brings the player's attribute modifiers in line with their ranks. */
    public static void apply(ServerPlayer player, CareerData d) {
        for (Perk p : Perk.values()) {
            if (p.attribute == null) continue;
            AttributeInstance inst = player.getAttribute(p.attribute.get());
            if (inst == null) continue;
            int r = rank(d, p);
            if (r == 0) inst.removeModifier(p.modifierId());
            else inst.addOrUpdateTransientModifier(new AttributeModifier(p.modifierId(), p.perRank * r, p.op));
        }
        if (player.getHealth() > player.getMaxHealth()) player.setHealth(player.getMaxHealth());
    }

    @SubscribeEvent
    static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 100 != 0) return;
        CareerData d = CareerService.get(player);
        apply(player, d);
        keep(player, d, Perk.NIGHT_SHIFT, MobEffects.NIGHT_VISION);
        keep(player, d, Perk.HEAT_SHIELDING, MobEffects.FIRE_RESISTANCE);
        keep(player, d, Perk.DEEP_DIVER, MobEffects.WATER_BREATHING);
    }

    private static void keep(ServerPlayer player, CareerData d, Perk p, Holder<MobEffect> effect) {
        if (rank(d, p) > 0) player.addEffect(new MobEffectInstance(effect, 400, 0, true, false, true));
    }

    @SubscribeEvent
    static void onIncoming(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        int r = rank(CareerService.get(player), Perk.HAZARD_PAY);
        if (r == 0) return;
        var source = event.getSource();
        boolean hazard = source.is(ModDamageTypes.GOOP_RUIN) || source.is(ModDamageTypes.ABSORBED) || source.is(ModDamageTypes.DIGESTED)
                || source.is(ModDamageTypes.WORM_DIGEST) || source.getEntity() instanceof com.middlemanagement.desert.ElderWormEntity
                || source.getEntity() instanceof com.middlemanagement.desert.SandbiterEntity
                || (source.getEntity() != null && com.middlemanagement.desert.Lifeblood.isGoop(source.getEntity()));
        if (hazard) event.setAmount(event.getAmount() * (1 - HAZARD * r));
    }

    @SubscribeEvent
    static void onDealt(LivingDamageEvent.Post event) {
        if (!(event.getSource().getDirectEntity() instanceof ServerPlayer player) || event.getNewDamage() <= 0) return;
        int r = rank(CareerService.get(player), Perk.LIFESTEAL);
        if (r > 0) player.heal(event.getNewDamage() * LIFESTEAL * r);
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    static void onDeath(LivingDeathEvent event) {
        if (event.isCanceled() || !(event.getEntity() instanceof ServerPlayer player)) return;
        CareerData d = CareerService.get(player);
        if (rank(d, Perk.SECOND_WIND) == 0 || event.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        long now = player.serverLevel().getGameTime();
        if (now - d.extras.getLong("perkSecondWind") < SECOND_WIND_TICKS && d.extras.contains("perkSecondWind")) return;
        d.extras.putLong("perkSecondWind", now);
        event.setCanceled(true);
        player.setHealth(8.0F);
        player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 1));
        player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 200, 1));
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 100, 2));
        player.level().playSound(null, player.blockPosition(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 0.8F, 1.3F);
        player.sendSystemMessage(Component.translatable("middlemanagement.perks.second_wind").withStyle(ChatFormatting.GOLD));
    }

    @SubscribeEvent
    static void onXp(PlayerXpEvent.XpChange event) {
        if (event.getAmount() <= 0 || !(event.getEntity() instanceof ServerPlayer player)) return;
        int r = rank(CareerService.get(player), Perk.CONTINUING_EDUCATION);
        if (r > 0) event.setAmount(Math.round(event.getAmount() * (1 + XP_BONUS * r)));
    }
}
