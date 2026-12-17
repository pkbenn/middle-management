package com.middlemanagement.gear;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerLevels;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.career.PromotionPerks;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerXpEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Applies badge and Synergy module effects. Every half second it works out what each player wears and refreshes the
 * attribute bonuses; the cheaper per-tick checks (cleansing effects, elytra wear) read that cached answer.
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class GearService {
    private static final int REFRESH_TICKS = 10;

    private record State(EnumSet<Badge> badges, EnumSet<Module> modules, int level) {}

    private static final Map<UUID, State> STATE = new HashMap<>();

    private GearService() {}

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, path);
    }

    private static final ResourceLocation BADGE_HEALTH = id("badge.id_badge");
    private static final ResourceLocation BADGE_SPEED = id("badge.pedometer");
    private static final ResourceLocation BADGE_LUCK = id("badge.cufflinks_luck");
    private static final ResourceLocation BADGE_ATTACK = id("badge.cufflinks_attack");
    private static final ResourceLocation MOD_FAST_TRACK = id("module.fast_track");
    private static final ResourceLocation MOD_JUMP = id("module.career_ladder_jump");
    private static final ResourceLocation MOD_SAFE_FALL = id("module.career_ladder_fall");
    private static final ResourceLocation MOD_STEP = id("module.upward_mobility_step");
    private static final ResourceLocation MOD_WATER = id("module.upward_mobility_water");
    private static final ResourceLocation MOD_FLIGHT = id("module.executive_flight");

    /** Mekanism is the only source of player radiation in the pack; without it the Dosimeter Badge has nothing to do. */
    private static final boolean RADIATION = net.neoforged.fml.ModList.get().isLoaded("mekanism");

    /** The worn badges and active modules as of the last refresh. Empty for players not seen yet. */
    public static EnumSet<Badge> badges(LivingEntity entity) {
        State s = STATE.get(entity.getUUID());
        return s == null ? EnumSet.noneOf(Badge.class) : s.badges;
    }

    public static EnumSet<Module> modules(LivingEntity entity) {
        State s = STATE.get(entity.getUUID());
        return s == null ? EnumSet.noneOf(Module.class) : s.modules;
    }

    private static int level(LivingEntity entity) {
        State s = STATE.get(entity.getUUID());
        return s == null ? 0 : s.level;
    }

    /** Modules fitted to the Synergy pieces actually worn, on pieces that have charge (or an account to bill). */
    public static EnumSet<Module> activeModules(LivingEntity entity) {
        EnumSet<Module> out = EnumSet.noneOf(Module.class);
        for (EquipmentSlot slot : CompanyArmor.ARMOR_SLOTS) {
            ItemStack piece = entity.getItemBySlot(slot);
            if (!(piece.getItem() instanceof SynergyArmorItem)) continue;
            if (entity instanceof net.minecraft.world.entity.player.Player p && !SuitPower.canRun(p, piece)) continue;
            for (Module m : SynergyArmorItem.modules(piece)) if (m.slot == slot) out.add(m);
        }
        return out;
    }

    /** Recomputes now (tests call this instead of waiting for the next refresh). */
    public static void refresh(ServerPlayer player) {
        CareerData data = CareerService.get(player);
        int level = data.hired ? data.level : 0;
        State state = new State(Wearables.worn(player), activeModules(player), level);
        STATE.put(player.getUUID(), state);
        applyAttributes(player, state);
    }

    // ---------------------------------------------------------------- ticking

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (player.tickCount % REFRESH_TICKS == 0) {
            refresh(player);
            State s = STATE.get(player.getUUID());
            pulse(player, s);
        }
        State s = STATE.get(player.getUUID());
        if (s == null) return;
        // Cleansing has to happen every tick so the effect never gets a hit in.
        if (s.badges.contains(Badge.HAZMAT_BADGE)) {
            if (player.hasEffect(MobEffects.WITHER)) player.removeEffect(MobEffects.WITHER);
            if (player.hasEffect(MobEffects.POISON)) player.removeEffect(MobEffects.POISON);
        }
        if (s.badges.contains(Badge.DOSIMETER_BADGE) && RADIATION) {
            com.middlemanagement.compat.mekanism.MekanismRadiation.clear(player);
        }
        if (s.badges.contains(Badge.NOISE_CANCELLING_HEADPHONES) && player.hasEffect(MobEffects.DARKNESS)) {
            player.removeEffect(MobEffects.DARKNESS);
        }
        if (s.badges.contains(Badge.FREQUENT_FLYER_CARD) && player.isFallFlying() && player.tickCount % 20 == 0) {
            ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
            if (chest.is(Items.ELYTRA) && chest.getDamageValue() > 0) chest.setDamageValue(chest.getDamageValue() - 1);
        }
        if (player.tickCount % SuitPower.BILL_TICKS == 0) SuitPower.bill(player);
    }

    /** Effects refreshed twice a second: potion-style perks and the hostile highlight. */
    private static void pulse(ServerPlayer player, State s) {
        if (s.badges.contains(Badge.COMMUNITY_LIAISON_PIN)) {
            player.addEffect(new MobEffectInstance(MobEffects.HERO_OF_THE_VILLAGE, 300, 0, true, false, true));
        }
        if (s.modules.contains(Module.NIGHT_SHIFT)) {
            player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 320, 0, true, false, true));
        }
        if (s.modules.contains(Module.REBREATHER)) {
            player.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 60, 0, true, false, true));
        }
        if (s.modules.contains(Module.HAZARD_PAY)) {
            player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 60, 0, true, false, true));
        }
        if (s.modules.contains(Module.RISK_ASSESSMENT) && player.tickCount % 20 == 0) {
            for (LivingEntity e : player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(24), e -> e instanceof Enemy)) {
                e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 30, 0, true, false, false));
            }
        }
    }

    private static void applyAttributes(ServerPlayer player, State s) {
        int lvl = s.level;
        set(player, Attributes.MAX_HEALTH, BADGE_HEALTH, s.badges.contains(Badge.ID_BADGE) ? Badge.HEALTH_PER_TIER * Badge.ID_BADGE.tier(lvl) : 0,
                AttributeModifier.Operation.ADD_VALUE);
        set(player, Attributes.MOVEMENT_SPEED, BADGE_SPEED, s.badges.contains(Badge.PEDOMETER) ? Badge.SPEED_PER_TIER * Badge.PEDOMETER.tier(lvl) : 0,
                AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        int cuff = s.badges.contains(Badge.EXECUTIVE_CUFFLINKS) ? Badge.EXECUTIVE_CUFFLINKS.tier(lvl) : 0;
        set(player, Attributes.LUCK, BADGE_LUCK, Badge.LUCK_PER_TIER * cuff, AttributeModifier.Operation.ADD_VALUE);
        set(player, Attributes.ATTACK_DAMAGE, BADGE_ATTACK, Badge.ATTACK_PER_TIER * cuff, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        set(player, Attributes.MOVEMENT_SPEED, MOD_FAST_TRACK, s.modules.contains(Module.FAST_TRACK) ? 0.30 : 0, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        set(player, Attributes.JUMP_STRENGTH, MOD_JUMP, s.modules.contains(Module.CAREER_LADDER) ? 0.20 : 0, AttributeModifier.Operation.ADD_VALUE);
        set(player, Attributes.SAFE_FALL_DISTANCE, MOD_SAFE_FALL, s.modules.contains(Module.CAREER_LADDER) ? 4.0 : 0, AttributeModifier.Operation.ADD_VALUE);
        set(player, Attributes.STEP_HEIGHT, MOD_STEP, s.modules.contains(Module.UPWARD_MOBILITY) ? 0.5 : 0, AttributeModifier.Operation.ADD_VALUE);
        set(player, Attributes.WATER_MOVEMENT_EFFICIENCY, MOD_WATER, s.modules.contains(Module.UPWARD_MOBILITY) ? 1.0 : 0, AttributeModifier.Operation.ADD_VALUE);
        if (player.getHealth() > player.getMaxHealth()) player.setHealth(player.getMaxHealth());
        // Only powered pieces' modules are in s.modules, so a dry chestplate drops you (gently) out of the sky.
        boolean fly = s.modules.contains(Module.EXECUTIVE_FLIGHT);
        AttributeInstance flight = player.getAttribute(NeoForgeMod.CREATIVE_FLIGHT);
        if (flight != null) {
            if (fly && !flight.hasModifier(MOD_FLIGHT)) {
                flight.addTransientModifier(new AttributeModifier(MOD_FLIGHT, 1.0, AttributeModifier.Operation.ADD_VALUE));
            } else if (!fly && flight.hasModifier(MOD_FLIGHT)) {
                flight.removeModifier(MOD_FLIGHT);
                if (!player.onGround()) player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 200, 0, true, false, true));
            }
        }
    }

    private static void set(ServerPlayer player, Holder<Attribute> attribute, ResourceLocation id, double amount, AttributeModifier.Operation op) {
        AttributeInstance inst = player.getAttribute(attribute);
        if (inst == null) return;
        if (amount == 0) {
            if (inst.hasModifier(id)) inst.removeModifier(id);
            return;
        }
        AttributeModifier existing = inst.getModifier(id);
        if (existing == null || existing.amount() != amount || existing.operation() != op) {
            inst.addOrUpdateTransientModifier(new AttributeModifier(id, amount, op));
        }
    }

    // ---------------------------------------------------------------- damage, falls, experience

    @SubscribeEvent
    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        EnumSet<Badge> badges = badges(player);
        EnumSet<Module> modules = modules(player);
        float amount = event.getAmount();
        if (badges.contains(Badge.POCKET_PROTECTOR) && event.getSource().is(DamageTypeTags.IS_PROJECTILE)) {
            amount *= (float) (1.0 - Badge.PROJECTILE_PER_TIER * Badge.POCKET_PROTECTOR.tier(level(player)));
        }
        if (modules.contains(Module.HAZARD_PAY) && event.getSource().is(DamageTypeTags.IS_EXPLOSION)) amount *= 0.5F;
        if (modules.contains(Module.LIABILITY_SHIELD)) amount *= 0.8F;
        if (amount != event.getAmount()) event.setAmount(Math.max(0, amount));
    }

    @SubscribeEvent
    static void onFall(LivingFallEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && modules(player).contains(Module.GOLDEN_PARACHUTE)) {
            event.setDamageMultiplier(0);
        }
    }

    /** Wristwatch: extra experience, with the fraction rounded by chance so small orbs still benefit. */
    @SubscribeEvent
    static void onXp(PlayerXpEvent.XpChange event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getAmount() <= 0) return;
        if (!badges(player).contains(Badge.WRISTWATCH)) return;
        double extra = event.getAmount() * Badge.XP_PER_TIER * Badge.WRISTWATCH.tier(level(player));
        int whole = (int) extra;
        if (player.getRandom().nextDouble() < extra - whole) whole++;
        event.setAmount(event.getAmount() + whole);
    }

    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID id = event.getEntity().getUUID();
        STATE.remove(id);
    }

    // ---------------------------------------------------------------- issuing

    /** Badges and kit that come with a level: the ID Badge at hire, then one badge every two levels, the uniform at 3. */
    public static void issueFor(ServerPlayer player, int level) {
        for (Badge b : Badge.values()) {
            if (b.career() && b.unlockLevel == level) {
                com.middlemanagement.util.ItemMatch.give(player, new ItemStack(GearItems.badge(b)), 1);
                player.sendSystemMessage(Component.translatable("middlemanagement.badge.issued",
                        Component.translatable("item.middlemanagement." + b.id())).withStyle(ChatFormatting.AQUA));
            }
        }
        if (level == UNIFORM_LEVEL) {
            for (EquipmentSlot slot : CompanyArmor.ARMOR_SLOTS) {
                com.middlemanagement.util.ItemMatch.give(player, CompanyArmor.piece(CompanyArmor.Line.SECURITY, slot), 1);
            }
            player.sendSystemMessage(Component.translatable("middlemanagement.armor.uniform_issued").withStyle(ChatFormatting.AQUA));
        }
    }

    public static final int UNIFORM_LEVEL = 3, RIOT_SHOP_LEVEL = 5, ASSET_SHOP_LEVEL = 8;

    /** Lowest level that may buy this company item in the shop; 0 if there's no extra gate. */
    /** The Override Tablet is on the shelves from this level (same as the player locator's tier of snooping). */
    public static final int OVERRIDE_TABLET_LEVEL = 8;

    public static int shopLevel(net.minecraft.world.item.Item item) {
        if (item instanceof BadgeItem badge) return badge.badge().career() ? badge.badge().unlockLevel : Integer.MAX_VALUE;
        if (item instanceof SynergyArmorItem || item instanceof ModuleItem) return Integer.MAX_VALUE;
        if (item == com.middlemanagement.security.Security.OVERRIDE_TABLET.get()) return OVERRIDE_TABLET_LEVEL;
        if (item == com.middlemanagement.places.Places.HOME_TRANSFER.get()) return com.middlemanagement.places.HomeTransferItem.LEVEL;
        if (item instanceof net.minecraft.world.item.ArmorItem armor) {
            if (armor.getMaterial().is(CompanyArmor.ASSET.getKey())) return ASSET_SHOP_LEVEL;
            if (armor.getMaterial().is(CompanyArmor.RIOT.getKey())) return RIOT_SHOP_LEVEL;
            if (armor.getMaterial().is(CompanyArmor.SECURITY.getKey())) return UNIFORM_LEVEL;
        }
        return 0;
    }

    static List<Badge> careerBadges() {
        return java.util.Arrays.stream(Badge.values()).filter(Badge::career).toList();
    }
}
