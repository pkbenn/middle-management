package com.middlemanagement.gear;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.registry.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.energy.ComponentEnergyStorage;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.List;

/**
 * The Deflector Belt: a personal shield worn in a belt slot (or carried, without Curios). While it holds charge it
 * stops every projectile that would hit you ({@link #PER_SHOT} FE each) and every fast blow: a player's swing before
 * their weapon has recharged ({@link #PER_BLOW} FE). A slow, full-strength strike gets through, and so do creatures'
 * bites and claws. It has its own battery and charges from any FE charger; the Energy Siphon and the Severance Pulse
 * can empty it.
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public class DeflectorBelt extends Item {
    public static final int CAPACITY = 2_000_000;
    public static final int MAX_IO = 50_000;
    public static final int PER_SHOT = 5_000;
    public static final int PER_BLOW = 10_000;
    /** Swings charged at least this much pass through the shield. */
    public static final float SLOW_BLADE = 0.9F;

    public DeflectorBelt(Properties properties) {
        super(properties);
    }

    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerItem(Capabilities.EnergyStorage.ITEM,
                (stack, ctx) -> new ComponentEnergyStorage(stack, ModDataComponents.BELT_ENERGY.get(), CAPACITY, MAX_IO, MAX_IO),
                GearItems.DEFLECTOR_BELT.get());
    }

    public static int energy(ItemStack belt) {
        return belt.getOrDefault(ModDataComponents.BELT_ENERGY.get(), 0);
    }

    public static void setEnergy(ItemStack belt, int fe) {
        belt.set(ModDataComponents.BELT_ENERGY.get(), Math.max(0, Math.min(CAPACITY, fe)));
    }

    /** The charged belt {@code entity} is wearing, or empty. */
    public static ItemStack worn(LivingEntity entity) {
        List<ItemStack> places = new java.util.ArrayList<>(Wearables.curios(entity));
        if (places.isEmpty() && entity instanceof Player p) {
            places.addAll(p.getInventory().items);
            places.addAll(p.getInventory().offhand);
        }
        for (ItemStack s : places) if (s.getItem() instanceof DeflectorBelt && energy(s) > 0) return s;
        return ItemStack.EMPTY;
    }

    /** Spends {@code cost} from the belt {@code entity} wears; false when there's no belt or not enough charge. */
    public static boolean spend(LivingEntity entity, int cost) {
        ItemStack belt = worn(entity);
        if (belt.isEmpty() || energy(belt) < cost) return false;
        setEnergy(belt, energy(belt) - cost);
        if (entity.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, entity.getX(), entity.getY(0.6), entity.getZ(), 6, 0.4, 0.5, 0.4, 0.1);
            level.playSound(null, entity.blockPosition(), com.middlemanagement.registry.ModSounds.SHIELD_BUZZ.get(), SoundSource.PLAYERS,
                    1.0F, 0.9F + level.random.nextFloat() * 0.2F);
            var flash = new com.middlemanagement.network.ShieldFlashPayload(entity.getId());
            for (ServerPlayer p : level.players()) {
                if (p.distanceToSqr(entity) < 96 * 96) com.middlemanagement.network.Net.send(p, flash);
            }
        }
        if (energy(belt) < cost && entity instanceof ServerPlayer p) {
            p.displayClientMessage(Component.translatable("middlemanagement.belt.empty").withStyle(ChatFormatting.RED), true);
        }
        return true;
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onImpact(ProjectileImpactEvent event) {
        if (!(event.getRayTraceResult() instanceof EntityHitResult hit) || !(hit.getEntity() instanceof LivingEntity target)) return;
        Projectile projectile = event.getProjectile();
        if (projectile.level().isClientSide() || projectile.getOwner() == target) return;
        if (!spend(target, PER_SHOT)) return;
        event.setCanceled(true);
        // The shield turns it aside: it drops away from you instead of carrying on.
        Vec3 v = projectile.getDeltaMovement();
        projectile.setDeltaMovement(v.scale(-0.15).add(0, -0.1, 0));
        if (!(projectile instanceof net.minecraft.world.entity.projectile.AbstractArrow)) projectile.discard();
    }

    private static final String SWING = "middlemanagement_swing";

    /** The swing's strength has to be read before vanilla resets it, which happens before the damage lands. */
    @SubscribeEvent
    static void onAttack(net.neoforged.neoforge.event.entity.player.AttackEntityEvent event) {
        event.getEntity().getPersistentData().putFloat(SWING, event.getEntity().getAttackStrengthScale(0.5F));
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onIncoming(LivingIncomingDamageEvent event) {
        if (!(event.getSource().getDirectEntity() instanceof Player attacker) || !event.getSource().is(DamageTypes.PLAYER_ATTACK)) return;
        if (attacker.getPersistentData().getFloat(SWING) >= SLOW_BLADE) return;
        if (spend(event.getEntity(), PER_BLOW)) event.setCanceled(true);
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return true;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13.0F * energy(stack) / CAPACITY);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return 0x60B2E2;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("middlemanagement.belt.charge", String.format("%,d", energy(stack)),
                String.format("%,d", CAPACITY), energy(stack) / PER_SHOT).withStyle(ChatFormatting.AQUA));
    }
}
