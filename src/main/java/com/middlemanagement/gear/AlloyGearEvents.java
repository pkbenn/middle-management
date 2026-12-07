package com.middlemanagement.gear;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.npc.GuardEntity;
import com.middlemanagement.outreach.TerritoryData;
import com.middlemanagement.registry.ModItems;
import com.middlemanagement.worldgen.TowerData;
import com.middlemanagement.worldgen.TowerService;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Company Alloy gear rules that need events:
 * <ul>
 *   <li>the shield sends projectiles back where they came from, and is only down 3 seconds after an axe hit;</li>
 *   <li>the first time anyone working at a tower holds Company Alloy, R&amp;D "adopts" it and that tower's guards
 *       (and every contract or village guard its employees pay for) carry rifles from then on.</li>
 * </ul>
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class AlloyGearEvents {
    private static final String SHORTENED = "middlemanagement_alloy_shield_cd";

    private AlloyGearEvents() {}

    // ---------------------------------------------------------------- shield

    @SubscribeEvent
    static void onImpact(ProjectileImpactEvent event) {
        if (!(event.getRayTraceResult() instanceof EntityHitResult hit) || !(hit.getEntity() instanceof Player player)) return;
        Projectile projectile = event.getProjectile();
        if (!(projectile instanceof AbstractArrow) || !player.isBlocking() || !(player.getUseItem().getItem() instanceof AlloyShieldItem)) return;
        if (projectile.level().isClientSide()) return;
        Entity shooter = projectile.getOwner();
        DamageSource probe = player.damageSources().arrow((AbstractArrow) projectile, shooter);
        if (!player.isDamageSourceBlocked(probe)) return;
        reflect(player, projectile, shooter);
        event.setCanceled(true);
    }

    /** Turns a projectile around at whoever fired it (or straight back if nobody did), now owned by the blocker. */
    public static void reflect(Player blocker, Projectile projectile, @Nullable Entity shooter) {
        double speed = Math.max(1.0, projectile.getDeltaMovement().length());
        Vec3 dir = shooter != null && shooter != blocker
                ? shooter.getEyePosition().subtract(projectile.position()).normalize()
                : projectile.getDeltaMovement().scale(-1).normalize();
        projectile.setDeltaMovement(dir.scale(speed));
        projectile.setOwner(blocker);
        projectile.hasImpulse = true;
        // Step it clear of the shield so it doesn't hit the blocker on the next tick.
        projectile.setPos(projectile.position().add(dir.scale(0.6)));
        blocker.getUseItem().hurtAndBreak(1, blocker, blocker.getUsedItemHand() == net.minecraft.world.InteractionHand.OFF_HAND
                ? net.minecraft.world.entity.EquipmentSlot.OFFHAND : net.minecraft.world.entity.EquipmentSlot.MAINHAND);
        blocker.level().playSound(null, blocker.getX(), blocker.getY(), blocker.getZ(), SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 1.0F, 1.3F);
    }

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player.level().isClientSide()) return;
        // An axe knocked the alloy shield down: shorten vanilla's 5 seconds to 3, once per hit.
        Item shield = GearItems.ALLOY_SHIELD.get();
        var cooldowns = player.getCooldowns();
        long now = player.level().getGameTime();
        if (cooldowns.isOnCooldown(shield) && cooldowns.getCooldownPercent(shield, 0.0F) > 0.95F
                && now - player.getPersistentData().getLong(SHORTENED) > AlloyShieldItem.AXE_COOLDOWN + 1) {
            cooldowns.addCooldown(shield, AlloyShieldItem.AXE_COOLDOWN);
            player.getPersistentData().putLong(SHORTENED, now);
        }
        if (player instanceof ServerPlayer sp && (player.tickCount + player.getId()) % 100 == 0) checkAlloy(sp);
    }

    // ---------------------------------------------------------------- guard rifles

    static boolean holdsAlloy(Player player) {
        for (ItemStack s : player.getInventory().items) {
            if (s.is(ModItems.COMPANY_ALLOY.get()) || s.is(ModItems.COMPANY_ALLOY_BLOCK.get())) return true;
        }
        return false;
    }

    /** The first employee at a tower to hold Company Alloy gets their tower's guards rifles. */
    public static void checkAlloy(ServerPlayer player) {
        if (!holdsAlloy(player)) return;
        TowerData.Tower tower = TowerService.homeTower(player);
        if (tower == null || tower.alloyUnlocked) return;
        unlock(player.server, tower);
    }

    public static void unlock(net.minecraft.server.MinecraftServer server, TowerData.Tower tower) {
        tower.alloyUnlocked = true;
        for (ServerLevel level : server.getAllLevels()) {
            if (TowerService.towers(level).contains(tower)) TowerData.get(level).setDirty();
        }
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (tower.employeeLevels.containsKey(p.getUUID())) {
                p.sendSystemMessage(Component.translatable("middlemanagement.alloy.adopted").withStyle(ChatFormatting.AQUA));
            }
        }
    }

    /**
     * Whether a guard should carry a rifle: tower guards follow their tower; contract and village guards follow the
     * tower of the employee paying for them. Null if it can't be told right now.
     */
    @Nullable
    public static Boolean rifleFor(GuardEntity guard) {
        if (!(guard.level() instanceof ServerLevel level)) return null;
        if (guard.towerOrigin() != null) {
            for (TowerData.Tower t : TowerService.towers(level)) {
                if (t.origin.equals(guard.towerOrigin())) return t.alloyUnlocked;
            }
            return null;
        }
        UUID who = guard.client();
        if (who == null && guard.post() != null) {
            var village = TerritoryData.get(level.getServer()).villageAt(level.dimension(), guard.post());
            if (village != null) who = village.by;
        }
        if (who == null) return null;
        for (ServerLevel l : level.getServer().getAllLevels()) {
            for (TowerData.Tower t : TowerService.towers(l)) {
                if (t.employeeLevels.containsKey(who)) return t.alloyUnlocked;
            }
        }
        return false;
    }
}
