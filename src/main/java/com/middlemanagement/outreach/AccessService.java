package com.middlemanagement.outreach;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.career.ActiveTask;
import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.career.TaskTracker;
import com.middlemanagement.career.TaskType;
import com.middlemanagement.network.Net;
import com.middlemanagement.network.OpenScreenPayload;
import com.middlemanagement.registry.ModBlocks;
import com.middlemanagement.registry.ModItems;
import com.middlemanagement.util.Days;
import com.middlemanagement.util.ItemMatch;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.raid.Raid;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Company Access Terminals: an employee puts a village "on file" by placing one there and naming it. From then on
 * <ul>
 *   <li>nobody else can claim that village;</li>
 *   <li>outreach work (cameras, company bookshelves) only counts within 50 blocks of your own terminal, and each spot
 *       counts once, ever. Breaking a counted block before the task is handed in takes the progress back. After it's
 *       handed in, the spot stays on file (it never counts again) but the block drops as usual, so it can be reused
 *       somewhere new;</li>
 *   <li>with a raid directive open, the terminal can schedule a "community preparedness drill" (a real raid), once a
 *       Minecraft day.</li>
 * </ul>
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class AccessService {
    public static final String ITEM = "middlemanagement:access_terminal";
    /** One drill per terminal per Minecraft day. */
    public static final long DRILL_COOLDOWN = 24000;
    public static final int NAME_MAX = 24;

    /** The terminal each player last opened (its screen data goes out with the desk sync). */
    private static final Map<UUID, BlockPos> OPEN = new HashMap<>();

    private AccessService() {}

    /** How many villages an employee can keep on file: one per level. */
    /** Communities one employee can keep on file. Claims are exclusive, so this only stops one player taking them all. */
    public static final int MAX_CLAIMS = 15;

    public static int maxClaims(int level) {
        return MAX_CLAIMS;
    }

    // ---------------------------------------------------------------- claiming

    /** Why this player can't put a terminal here, or null if they can. */
    @Nullable
    public static Component refusal(ServerPlayer player, ServerLevel level, BlockPos pos) {
        CareerData data = CareerService.get(player);
        if (!data.hired) return Component.translatable("middlemanagement.desk.not_employee");
        TerritoryData territory = TerritoryData.get(player.server);
        TerritoryData.Claim other = territory.claimAt(level.dimension(), pos);
        BlockPos bell = Villages.bell(level, pos);
        if (other == null && bell != null) other = territory.claimAt(level.dimension(), bell);
        if (other != null) {
            return other.owner.equals(player.getUUID())
                    ? Component.translatable("middlemanagement.access.yours", other.name)
                    : Component.translatable("middlemanagement.access.taken", other.name, other.ownerName);
        }
        TerritoryData.Village v = territory.villageAt(level.dimension(), pos);
        if (v != null && v.by != null && !v.by.equals(player.getUUID())) {
            return Component.translatable("middlemanagement.access.taken", v.name, v.byName);
        }
        if (!Villages.inVillage(level, pos)) return Component.translatable("middlemanagement.access.no_village");
        int max = maxClaims(data.level);
        if (territory.claimsOf(player.getUUID()).size() >= max) return Component.translatable("middlemanagement.access.too_many", max);
        return null;
    }

    /** A terminal went down: the village is on file under a suggested name until its owner renames it. */
    public static void claimed(ServerPlayer player, ServerLevel level, BlockPos pos) {
        TerritoryData territory = TerritoryData.get(player.server);
        TerritoryData.Claim c = new TerritoryData.Claim();
        c.owner = player.getUUID();
        c.ownerName = player.getGameProfile().getName();
        TerritoryData.Village v = territory.villageAt(level.dimension(), pos);
        BlockPos bell = Villages.bell(level, pos);
        c.name = v != null ? v.name : VillageService.suggestName(bell != null ? bell : pos, level.dimension());
        c.dim = level.dimension();
        c.pos = pos.immutable();
        c.day = Days.gameDay(player.server);
        territory.addClaim(c);
        level.playSound(null, pos, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.6F, 1.4F);
        player.displayClientMessage(Component.translatable("middlemanagement.access.claimed", c.name, TerritoryData.CLAIM_RADIUS)
                .withStyle(ChatFormatting.AQUA), false);
        open(player, pos);
    }

    /** The terminal is gone: the village is off file. Counted spots stay counted. */
    public static void released(ServerLevel level, BlockPos pos) {
        TerritoryData territory = TerritoryData.get(level.getServer());
        TerritoryData.Claim c = territory.claimByTerminal(level.dimension(), pos);
        if (c == null) return;
        territory.removeClaim(c);
        ServerPlayer owner = level.getServer().getPlayerList().getPlayer(c.owner);
        if (owner != null) {
            owner.displayClientMessage(Component.translatable("middlemanagement.access.released", c.name).withStyle(ChatFormatting.GRAY), false);
            CareerService.sync(owner);
        }
    }

    /** Hands out a terminal with an outreach task, unless you already carry one or have a village on file. */
    public static void issue(ServerPlayer player) {
        if (ItemMatch.count(player, ITEM) > 0 || !TerritoryData.get(player.server).claimsOf(player.getUUID()).isEmpty()) return;
        ItemMatch.give(player, new ItemStack(ModItems.ACCESS_TERMINAL.get()), 1);
        player.displayClientMessage(Component.translatable("middlemanagement.access.issued").withStyle(ChatFormatting.AQUA), false);
    }

    /** An outreach task was quit: an unplaced, issued terminal goes back, and its spots stop counting. */
    public static void dropped(ServerPlayer player, ActiveTask task) {
        TerritoryData territory = TerritoryData.get(player.server);
        if (territory.spots.values().removeIf(s -> s.owner().equals(player.getUUID()) && s.task().equals(task.id))) territory.setDirty();
        CareerData data = CareerService.get(player);
        boolean otherOutreach = data.active.stream().anyMatch(t -> t != task && (t.type == TaskType.OUTREACH || t.type == TaskType.ACQUIRE));
        if (!otherOutreach && territory.claimsOf(player.getUUID()).isEmpty()) ItemMatch.remove(player, ITEM, 1);
    }

    /** An outreach task was handed in: everything it counted is company property now. */
    public static void finished(ServerPlayer player, ActiveTask task) {
        TerritoryData territory = TerritoryData.get(player.server);
        boolean changed = false;
        for (Map.Entry<String, TerritoryData.Spot> e : territory.spots.entrySet()) {
            TerritoryData.Spot s = e.getValue();
            if (!s.done() && s.owner().equals(player.getUUID()) && s.task().equals(task.id)) {
                e.setValue(s.finished());
                changed = true;
            }
        }
        if (changed) territory.setDirty();
    }

    /**
     * Before an outreach task is handed in: drops progress for counted blocks that aren't standing any more (blown up,
     * pushed, broken while you were away). Returns true if it all still stands.
     */
    public static boolean verify(ServerPlayer player, ActiveTask task) {
        TerritoryData territory = TerritoryData.get(player.server);
        int standing = 0;
        var it = territory.spots.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, TerritoryData.Spot> e = it.next();
            TerritoryData.Spot s = e.getValue();
            if (!s.owner().equals(player.getUUID()) || !s.task().equals(task.id)) continue;
            String[] key = e.getKey().split("\\|");
            net.minecraft.resources.ResourceLocation dim = net.minecraft.resources.ResourceLocation.tryParse(key[0]);
            ServerLevel level = dim == null ? null : player.server.getLevel(net.minecraft.resources.ResourceKey.create(
                    net.minecraft.core.registries.Registries.DIMENSION, dim));
            BlockPos pos = BlockPos.of(Long.parseLong(key[1]));
            if (level != null && BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()).toString().equals(s.block())) {
                standing++;
            } else {
                it.remove();
                territory.setDirty();
            }
        }
        if (standing >= task.progress) return true;
        int missing = task.progress - standing;
        task.progress = standing;
        player.displayClientMessage(Component.translatable("middlemanagement.access.missing", missing).withStyle(ChatFormatting.RED), false);
        CareerService.sync(player);
        return false;
    }

    /** A block went down. Counts toward an open outreach task if it's in your own claim and the spot is new. */
    public static void placed(ServerPlayer player, ServerLevel level, BlockPos pos, BlockState state) {
        CareerData data = CareerService.get(player);
        if (!data.hired) return;
        ActiveTask task = null;
        for (ActiveTask t : data.active) {
            if (t.type == TaskType.OUTREACH && t.progress < t.count && ItemMatch.block(state, t.target)) {
                task = t;
                break;
            }
        }
        if (task == null) return;
        TerritoryData territory = TerritoryData.get(player.server);
        TerritoryData.Claim c = territory.claimAt(level.dimension(), pos);
        if (c == null) {
            hint(player, Component.translatable("middlemanagement.access.outside", TerritoryData.CLAIM_RADIUS));
            return;
        }
        if (!c.owner.equals(player.getUUID())) {
            hint(player, Component.translatable("middlemanagement.access.not_yours", c.name, c.ownerName));
            return;
        }
        String key = TerritoryData.spotKey(level.dimension(), pos);
        if (territory.spots.containsKey(key)) {
            hint(player, Component.translatable("middlemanagement.access.on_file"));
            return;
        }
        territory.spots.put(key, new TerritoryData.Spot(player.getUUID(), task.id,
                BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString(), false));
        territory.setDirty();
        TaskTracker.adjust(player, task, 1);
    }

    private static void hint(ServerPlayer player, Component msg) {
        player.displayClientMessage(msg.copy().withStyle(ChatFormatting.YELLOW), true);
    }

    @SubscribeEvent
    static void onBreak(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        BlockPos pos = event.getPos();
        if (event.getState().is(ModBlocks.ACCESS_TERMINAL.get())) {
            TerritoryData.Claim c = TerritoryData.get(level.getServer()).claimByTerminal(level.dimension(), pos);
            if (c != null && !c.owner.equals(event.getPlayer().getUUID()) && !event.getPlayer().getAbilities().instabuild
                    && !com.middlemanagement.union.UnionService.mayVandalize(event.getPlayer())) {
                event.setCanceled(true);
                event.getPlayer().displayClientMessage(Component.translatable("middlemanagement.access.protected", c.name, c.ownerName)
                        .withStyle(ChatFormatting.RED), true);
            }
            return;
        }
        TerritoryData territory = TerritoryData.get(level.getServer());
        if (territory.spots.isEmpty()) return;
        String key = TerritoryData.spotKey(level.dimension(), pos);
        TerritoryData.Spot s = territory.spots.get(key);
        if (s == null || s.done()) return;
        // Still counting toward an open task: the spot is free again and the progress goes back.
        territory.spots.remove(key);
        territory.setDirty();
        ServerPlayer owner = level.getServer().getPlayerList().getPlayer(s.owner());
        if (owner == null) return; // checked again when they hand the task in
        CareerService.get(owner).findActive(s.task()).ifPresent(task -> {
            TaskTracker.adjust(owner, task, -1);
            owner.displayClientMessage(Component.translatable("middlemanagement.access.lost").withStyle(ChatFormatting.RED), true);
        });
    }

    // ---------------------------------------------------------------- the terminal's screen

    public static void open(ServerPlayer player, BlockPos pos) {
        OPEN.put(player.getUUID(), pos.immutable());
        CareerService.sync(player);
        Net.send(player, new OpenScreenPayload(OpenScreenPayload.ACCESS, pos));
    }

    /** What the terminal screen shows. Empty when no terminal is open. */
    public static CompoundTag view(ServerPlayer player) {
        CompoundTag tag = new CompoundTag();
        BlockPos pos = OPEN.get(player.getUUID());
        if (pos == null) return tag;
        TerritoryData territory = TerritoryData.get(player.server);
        TerritoryData.Claim c = territory.claimByTerminal(player.level().dimension(), pos);
        if (c == null) {
            tag.putBoolean("gone", true);
            return tag;
        }
        CareerData data = CareerService.get(player);
        tag.putString("name", c.name);
        tag.putString("ownerName", c.ownerName);
        tag.putBoolean("owner", c.owner.equals(player.getUUID()));
        tag.putLong("day", c.day);
        tag.putLong("pos", c.pos.asLong());
        tag.putInt("radius", TerritoryData.CLAIM_RADIUS);
        int cams = 0;
        for (CameraData.Cam cam : CameraData.get(player.server).owned(c.owner)) if (c.covers(cam.dim(), cam.pos())) cams++;
        tag.putInt("cams", cams);
        int shelves = 0;
        int property = 0;
        String prefix = c.dim.location() + "|";
        for (Map.Entry<String, TerritoryData.Spot> e : territory.spots.entrySet()) {
            if (!e.getKey().startsWith(prefix) || !e.getValue().owner().equals(c.owner)) continue;
            if (!c.covers(c.dim, BlockPos.of(Long.parseLong(e.getKey().substring(prefix.length()))))) continue;
            if (e.getValue().block().equals("middlemanagement:company_bookshelf")) shelves++;
            if (e.getValue().done()) property++;
        }
        tag.putInt("shelves", shelves);
        tag.putInt("property", property);
        TerritoryData.Village v = territory.villageAt(c.dim, c.pos);
        if (v != null) tag.putString("partner", v.name);
        tag.putInt("claims", territory.claimsOf(c.owner).size());
        tag.putInt("maxClaims", maxClaims(data.level));
        tag.putString("drill", drillBlocker(player, c));
        long left = c.drill == Long.MIN_VALUE ? 0 : DRILL_COOLDOWN - (player.level().getGameTime() - c.drill);
        tag.putLong("drillLeft", Math.max(0, left / 20));
        return tag;
    }

    public static boolean isAccessAction(String action) {
        return action.startsWith("access_");
    }

    /** The terminal's buttons. The caller has checked the player stands next to it. */
    public static void act(ServerPlayer player, BlockPos pos, String action, String arg) {
        TerritoryData territory = TerritoryData.get(player.server);
        TerritoryData.Claim c = territory.claimByTerminal(player.level().dimension(), pos);
        if (c == null || !c.owner.equals(player.getUUID())) return;
        switch (action) {
            case "access_name" -> rename(player, territory, c, arg);
            case "access_drill" -> drill(player, territory, c);
            default -> { }
        }
        CareerService.sync(player);
    }

    static String cleanName(String raw) {
        StringBuilder b = new StringBuilder();
        for (char ch : raw.strip().toCharArray()) {
            if (ch >= 32 && ch != 127 && ch != '§' && b.length() < NAME_MAX) b.append(ch);
        }
        return b.toString().strip();
    }

    private static void rename(ServerPlayer player, TerritoryData territory, TerritoryData.Claim c, String raw) {
        String name = cleanName(raw);
        if (name.isEmpty()) return;
        c.name = name;
        // A partner village you run takes the same name.
        TerritoryData.Village v = territory.villageAt(c.dim, c.pos);
        if (v != null && player.getUUID().equals(v.by)) v.name = name;
        territory.setDirty();
        player.displayClientMessage(Component.translatable("middlemanagement.access.renamed", name).withStyle(ChatFormatting.GREEN), true);
    }

    /** Empty if a drill can start now, otherwise the reason's lang key suffix. */
    static String drillBlocker(ServerPlayer player, TerritoryData.Claim c) {
        CareerData data = CareerService.get(player);
        boolean raidTask = data.active.stream().anyMatch(t -> t.type == TaskType.RAID && t.progress < t.count);
        if (!raidTask) return "no_task";
        ServerLevel level = player.server.getLevel(c.dim);
        if (level == null) return "no_village";
        if (c.drill != Long.MIN_VALUE && level.getGameTime() - c.drill < DRILL_COOLDOWN) return "cooldown";
        if (level.getDifficulty() == Difficulty.PEACEFUL) return "peaceful";
        if (level.getGameRules().getBoolean(GameRules.RULE_DISABLE_RAIDS) || !level.dimensionType().hasRaids()) return "disabled";
        if (level.getRaids().getNearbyRaid(c.pos, 96 * 96) != null) return "underway";
        if (!level.isVillage(c.pos)) return "no_village";
        return "";
    }

    private static void drill(ServerPlayer player, TerritoryData territory, TerritoryData.Claim c) {
        String blocker = drillBlocker(player, c);
        if (!blocker.isEmpty()) {
            player.displayClientMessage(Component.translatable("middlemanagement.access.drill." + blocker).withStyle(ChatFormatting.RED), true);
            return;
        }
        ServerLevel level = player.server.getLevel(c.dim);
        if (level == null) return;
        // Vanilla starts a raid by soaking up a Raid Omen; hand one over and start it at the terminal.
        player.addEffect(new MobEffectInstance(MobEffects.RAID_OMEN, 600, 0));
        Raid raid = level.getRaids().createOrExtendRaid(player, c.pos);
        player.removeEffect(MobEffects.RAID_OMEN);
        if (raid == null) {
            player.displayClientMessage(Component.translatable("middlemanagement.access.drill.no_village").withStyle(ChatFormatting.RED), true);
            return;
        }
        c.drill = level.getGameTime();
        territory.setDirty();
        level.playSound(null, c.pos, SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 4.0F, 1.0F);
        player.displayClientMessage(Component.translatable("middlemanagement.access.drill.started", c.name).withStyle(ChatFormatting.GOLD), false);
    }
}
