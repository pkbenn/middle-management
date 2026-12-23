package com.middlemanagement.fortify;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerLevels;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.keycard.KeycardService;
import com.middlemanagement.util.ItemMatch;
import com.middlemanagement.worldgen.TowerData;
import com.middlemanagement.worldgen.TowerLayout;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The Level 6 building project, "Hardened Facility". Employees of a tower pool materials at their desks. Once it's
 * done, that tower:
 * <ul>
 *   <li>can't be damaged by explosions (TNT, creepers, withers, and any mod that uses normal explosions), and people
 *   inside are shielded from the blast;</li>
 *   <li>can't be broken or built on by anyone without a working keycard;</li>
 *   <li>sends anyone without a keycard who gets past the lobby back out of the front door.</li>
 * </ul>
 * Other threats (fire, mobs, mods that delete blocks directly) are still possible. The pack's nuke add-on reads
 * {@link TowerData.Tower#fortified} and {@link TowerData.Tower#contains} to leave these towers standing.
 *
 * <p>A finished tower also looks it: armor goes over the outside walls, one layer at a time from the ground up.
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class FortificationService {
    public static final int LEVEL = 6;
    public static final int POINTS = 6;

    /** Materials, in the order shown on the desk. Big on purpose: it's a team project. */
    public static final Map<String, Integer> REQUIREMENTS = new LinkedHashMap<>();
    static {
        REQUIREMENTS.put("minecraft:obsidian", 1024);
        REQUIREMENTS.put("minecraft:crying_obsidian", 128);
        REQUIREMENTS.put("minecraft:iron_block", 256);
        REQUIREMENTS.put("minecraft:redstone_block", 128);
        REQUIREMENTS.put("minecraft:diamond_block", 32);
        REQUIREMENTS.put("minecraft:netherite_ingot", 16);
        REQUIREMENTS.put("minecraft:nether_star", 1);
    }

    private FortificationService() {}

    // ---------------------------------------------------------------- the project

    /** Hand in whatever the player carries toward their tower's project. Desk only. */
    public static void contribute(ServerPlayer player, ServerLevel towerLevel, TowerData.Tower tower) {
        CareerData data = CareerService.get(player);
        if (data.level < LEVEL || tower.fortified) return;
        int given = 0;
        for (Map.Entry<String, Integer> req : REQUIREMENTS.entrySet()) {
            int have = tower.projectProgress.getOrDefault(req.getKey(), 0);
            int need = req.getValue() - have;
            if (need <= 0) continue;
            int take = Math.min(need, ItemMatch.count(player, req.getKey()));
            if (take <= 0) continue;
            ItemMatch.remove(player, req.getKey(), take);
            tower.projectProgress.put(req.getKey(), have + take);
            given += take;
        }
        TowerData.get(towerLevel).setDirty();
        if (given == 0) {
            player.sendSystemMessage(Component.translatable("middlemanagement.fortify.nothing").withStyle(ChatFormatting.GRAY));
            return;
        }
        player.sendSystemMessage(Component.translatable("middlemanagement.fortify.contributed", given).withStyle(ChatFormatting.GREEN));
        if (isComplete(tower)) {
            tower.fortified = true;
            TowerData.get(towerLevel).setDirty();
            CareerService.addPoints(player, data, POINTS);
            data.credits += CareerLevels.directivePay(data.level);
            for (ServerPlayer p : player.server.getPlayerList().getPlayers()) {
                CareerData d = CareerService.get(p);
                if (tower.origin.equals(d.tower)) {
                    p.sendSystemMessage(Component.translatable("middlemanagement.fortify.done", player.getGameProfile().getName())
                            .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
                    p.level().playSound(null, p.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.8F, 0.8F);
                    CareerService.sync(p);
                }
            }
        }
    }

    public static boolean isComplete(TowerData.Tower tower) {
        for (Map.Entry<String, Integer> req : REQUIREMENTS.entrySet()) {
            if (tower.projectProgress.getOrDefault(req.getKey(), 0) < req.getValue()) return false;
        }
        return true;
    }

    /** What the desk screen shows. */
    public static CompoundTag clientInfo(TowerData.Tower tower) {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("fortified", tower.fortified);
        CompoundTag progress = new CompoundTag();
        tower.projectProgress.forEach(progress::putInt);
        tag.put("progress", progress);
        return tag;
    }

    // ---------------------------------------------------------------- the armor

    private static final int LAYER_TICKS = 10;

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % LAYER_TICKS != 3) return;
        for (ServerLevel level : event.getServer().getAllLevels()) {
            TowerData towers = TowerData.get(level);
            for (TowerData.Tower tower : towers.towers().values()) {
                if (!tower.fortified || tower.builtFloors < tower.targetFloors || tower.armoredLayers >= TowerLayout.height(tower.builtFloors)) continue;
                if (!level.hasChunksAt(tower.origin, tower.origin.offset(TowerLayout.SIZE, 0, TowerLayout.SIZE))) continue;
                armorLayer(level, tower, tower.armoredLayers++);
                towers.setDirty();
            }
        }
    }

    /** Armors one layer of the outside walls. Only blocks still as the company built them are changed, never a player's. */
    public static void armorLayer(ServerLevel level, TowerData.Tower tower, int dy) {
        int last = TowerLayout.SIZE - 1;
        for (int x = 0; x <= last; x++) {
            for (int z = 0; z <= last; z += x == 0 || x == last ? 1 : last) {
                BlockState plain = TowerLayout.shellBlock(x, dy, z, tower.builtFloors);
                BlockState armor = TowerLayout.armored(plain, x, dy, z, tower.builtFloors);
                BlockPos pos = tower.origin.offset(x, dy, z);
                if (armor == plain || level.getBlockState(pos) != plain) continue;
                level.setBlock(pos, armor, Block.UPDATE_CLIENTS);
                if ((x + z) % 4 == 0) level.sendParticles(ParticleTypes.ELECTRIC_SPARK, x == 0 ? pos.getX() - 0.2 : x == last ? pos.getX() + 1.2 : pos.getX() + 0.5,
                        pos.getY() + 0.5, z == 0 ? pos.getZ() - 0.2 : z == last ? pos.getZ() + 1.2 : pos.getZ() + 0.5, 2, 0.1, 0.2, 0.1, 0.02);
            }
        }
        level.playSound(null, tower.center().above(dy), SoundEvents.NETHERITE_BLOCK_PLACE, SoundSource.BLOCKS, 3.0F, 0.6F + dy * 0.01F);
    }

    // ---------------------------------------------------------------- protection

    @Nullable
    private static TowerData.Tower fortifiedTowerAt(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel server)) return null;
        TowerData.Tower tower = TowerData.get(server).containing(pos);
        return tower != null && tower.fortified ? tower : null;
    }

    private static boolean cleared(Player player) {
        return player.isCreative() || player.isSpectator() || KeycardService.clearance(player) > 0;
    }

    @SubscribeEvent
    static void onExplosion(ExplosionEvent.Detonate event) {
        Level level = event.getLevel();
        if (level.isClientSide()) return;
        event.getAffectedBlocks().removeIf(pos -> fortifiedTowerAt(level, pos) != null);
        event.getAffectedEntities().removeIf((Entity e) -> fortifiedTowerAt(level, e.blockPosition()) != null);
    }

    @SubscribeEvent
    static void onBreak(BlockEvent.BreakEvent event) {
        if (fortifiedTowerAt(event.getPlayer().level(), event.getPos()) != null && !cleared(event.getPlayer())) {
            event.setCanceled(true);
            event.getPlayer().displayClientMessage(Component.translatable("middlemanagement.fortify.no_access").withStyle(ChatFormatting.RED), true);
        }
    }

    @SubscribeEvent
    static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            // Machines and mobs placing blocks into a fortified tower are refused too.
            if (event.getEntity() != null && fortifiedTowerAt(event.getEntity().level(), event.getPos()) != null) {
                event.setCanceled(true);
            }
            return;
        }
        if (fortifiedTowerAt(player.level(), event.getPos()) != null && !cleared(player)) {
            event.setCanceled(true);
            player.displayClientMessage(Component.translatable("middlemanagement.fortify.no_access").withStyle(ChatFormatting.RED), true);
        }
    }

    /**
     * Every tower, fortified or not: past the security line without a keycard, you're shown out the front door.
     * Fortification adds the explosion and block protection on top.
     */
    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 10 != 0) return;
        if (cleared(player)) return;
        TowerData.Tower tower = TowerData.get(player.serverLevel()).containing(player.blockPosition());
        if (tower == null) return;
        int dx = player.blockPosition().getX() - tower.origin.getX();
        int dy = player.blockPosition().getY() - tower.origin.getY();
        int dz = player.blockPosition().getZ() - tower.origin.getZ();
        if (!TowerLayout.isSecure(dx, dy, dz, tower.builtFloors)) return;
        BlockPos door = tower.origin.offset(TowerLayout.FRONT_STEPS);
        player.teleportTo(door.getX() + 0.5, door.getY(), door.getZ() + 0.5);
        player.displayClientMessage(Component.translatable("middlemanagement.fortify.escorted").withStyle(ChatFormatting.RED), true);
    }
}
