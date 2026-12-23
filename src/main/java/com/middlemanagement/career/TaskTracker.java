package com.middlemanagement.career;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.util.ItemMatch;
import com.middlemanagement.worldgen.TowerService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Watches the world and fills in task progress: kills, block breaks, crafting, placing and eating.
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class TaskTracker {
    /** Teammates this close to a kill share it (the same range the R&amp;D boss tests use). */
    public static final int TEAM_RANGE = 48;

    private TaskTracker() {}

    private interface Matcher {
        boolean test(ActiveTask task);
    }

    /** Adds {@code amount} progress to every matching task of this type; syncs if anything changed. */
    private static void bump(ServerPlayer player, TaskType type, int amount, Matcher matcher) {
        CareerData data = CareerService.get(player);
        if (!data.hired) return;
        boolean changed = false;
        for (ActiveTask task : data.active) {
            if (task.type == type && task.progress < task.count && matcher.test(task)) {
                task.progress = Math.min(task.count, task.progress + amount);
                changed = true;
                if (task.progress >= task.count) {
                    player.displayClientMessage(net.minecraft.network.chat.Component
                            .translatable("middlemanagement.msg.objective_done"), true);
                }
            }
        }
        if (changed) {
            CareerService.sync(player);
        }
    }

    /** Moves one task's counter (outreach spots counted or taken back). */
    public static void adjust(ServerPlayer player, ActiveTask task, int delta) {
        int before = task.progress;
        task.progress = Math.max(0, Math.min(task.count, task.progress + delta));
        if (task.progress >= task.count && before < task.count) {
            player.displayClientMessage(net.minecraft.network.chat.Component
                    .translatable("middlemanagement.msg.objective_done"), true);
        }
        CareerService.sync(player);
    }

    /** Progress for tasks whose events are handled elsewhere (village acquisition). */
    public static void bumpFor(ServerPlayer player, TaskType type, int amount) {
        bump(player, type, amount, t -> true);
    }

    /** A Pocket Scanner was used on a creature. Each creature only counts once. */
    public static void onScan(ServerPlayer player, net.minecraft.world.entity.LivingEntity target) {
        if (target.getPersistentData().getBoolean("middlemanagement_scanned_" + player.getStringUUID())) {
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("middlemanagement.scanner.creature_on_file"), true);
            return;
        }
        target.getPersistentData().putBoolean("middlemanagement_scanned_" + player.getStringUUID(), true);
        player.displayClientMessage(net.minecraft.network.chat.Component.translatable("middlemanagement.scanner.creature_filed",
                target.getType().getDescription()), true);
        player.level().playSound(null, player.blockPosition(), net.minecraft.sounds.SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT,
                net.minecraft.sounds.SoundSource.PLAYERS, 0.8F, 0.9F);
        bump(player, TaskType.SCAN, 1, t -> ItemMatch.entity(target.getType(), t.target));
        if (target instanceof net.minecraft.world.entity.npc.Villager && player.level() instanceof ServerLevel level) {
            var village = com.middlemanagement.outreach.TerritoryData.get(player.server).villageAt(level.dimension(), target.blockPosition());
            if (village != null) {
                com.middlemanagement.outreach.MayorService.progress(player, village, com.middlemanagement.outreach.MayorService.Step.CENSUS, 1);
            }
        }
    }

    @SubscribeEvent
    static void onKill(LivingDeathEvent event) {
        // Only kills a player landed the final blow on count, so mob farms don't fill specimen tasks. Teammates within
        // TEAM_RANGE blocks share the kill, so a group hunting together all make progress.
        Entity killer = event.getSource().getEntity();
        if (killer instanceof ServerPlayer player && !player.isFakePlayer() && !com.middlemanagement.goopified.Goopified.summoned(event.getEntity())) {
            var type = com.middlemanagement.goopified.Goopified.countsAs(event.getEntity());
            // A kill with a place on it (a fortress, the deep dark) only counts where the creature died.
            Matcher wanted = t -> ItemMatch.entity(type, t.target)
                    && inPlace(player.serverLevel(), event.getEntity().blockPosition(), t.location);
            bump(player, TaskType.SPECIMEN, 1, wanted);
            for (ServerPlayer mate : player.serverLevel().players()) {
                if (mate == player || mate.isSpectator() || !mate.isAlive()) continue;
                if (mate.distanceToSqr(event.getEntity()) > (double) TEAM_RANGE * TEAM_RANGE) continue;
                bump(mate, TaskType.SPECIMEN, 1, wanted);
            }
            // The tower's weekly goal counts each kill once, for whoever landed it.
            com.middlemanagement.company.TeamGoals.onKill(player, event.getEntity());
        }
    }

    @SubscribeEvent
    static void onBreak(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player) || !(event.getLevel() instanceof ServerLevel level)) return;
        BlockPos pos = event.getPos();
        bump(player, TaskType.SURVEY, 1, t -> ItemMatch.block(event.getState(), t.target) && inPlace(level, pos, t.location));
    }

    @SubscribeEvent
    static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        bump(player, TaskType.RENOVATION, 1, t -> ItemMatch.block(event.getPlacedBlock(), t.target)
                && TowerService.insidePlayersTower(player, event.getPos()));
        if (event.getLevel() instanceof ServerLevel level) {
            // Only inside your own Company Access Terminal's claim, and each spot only once.
            com.middlemanagement.outreach.AccessService.placed(player, level, event.getPos(), event.getPlacedBlock());
        }
    }

    @SubscribeEvent
    static void onCraft(PlayerEvent.ItemCraftedEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        int amount = event.getCrafting().getCount();
        bump(player, TaskType.PRODUCTION, amount, t -> ItemMatch.item(event.getCrafting(), t.target));
    }

    @SubscribeEvent
    static void onEat(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        bump(player, TaskType.WELLNESS, 1, t -> ItemMatch.item(event.getItem(), t.target)
                && TowerService.insidePlayersTower(player, player.blockPosition()));
    }

    @SubscribeEvent
    static void onEffect(MobEffectEvent.Added event) {
        // Winning a raid gives Hero of the Village; that's the cleanest "you won" signal vanilla offers.
        if (event.getEntity() instanceof ServerPlayer player
                && event.getEffectInstance().getEffect().value() == MobEffects.HERO_OF_THE_VILLAGE.value()) {
            bump(player, TaskType.RAID, 1, t -> true);
        }
    }

    /**
     * Whether a position counts as the named kind of place. Formats:
     * "#minecraft:is_jungle" (biome tag), "minecraft:desert" (biome), "dim:minecraft:the_nether",
     * "below:0" (under a height), "structure:#minecraft:village" or "structure:minecraft:monument".
     */
    public static boolean inPlace(ServerLevel level, BlockPos pos, String location) {
        if (location == null || location.isEmpty()) return true;
        if (location.equals("village")) return com.middlemanagement.outreach.Villages.inVillage(level, pos);
        if (location.startsWith("dim:")) {
            return level.dimension().location().toString().equals(location.substring(4));
        }
        if (location.startsWith("below:")) {
            try {
                return pos.getY() < Integer.parseInt(location.substring(6));
            } catch (NumberFormatException e) {
                return false;
            }
        }
        if (location.startsWith("structure:")) {
            String s = location.substring(10);
            if (s.startsWith("#")) {
                ResourceLocation rl = ResourceLocation.tryParse(s.substring(1));
                return rl != null && level.structureManager()
                        .getStructureWithPieceAt(pos, TagKey.create(Registries.STRUCTURE, rl)).isValid();
            }
            ResourceLocation rl = ResourceLocation.tryParse(s);
            if (rl == null) return false;
            Structure structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(rl);
            return structure != null && level.structureManager().getStructureWithPieceAt(pos, structure).isValid();
        }
        Holder<Biome> biome = level.getBiome(pos);
        if (location.startsWith("#")) {
            ResourceLocation rl = ResourceLocation.tryParse(location.substring(1));
            return rl != null && biome.is(TagKey.create(Registries.BIOME, rl));
        }
        ResourceLocation rl = ResourceLocation.tryParse(location);
        return rl != null && biome.is(rl);
    }

}
