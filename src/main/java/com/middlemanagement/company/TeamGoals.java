package com.middlemanagement.company;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerLevels;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.career.Shares;
import com.middlemanagement.registry.ModItems;
import com.middlemanagement.scanner.ScannerService;
import com.middlemanagement.util.Days;
import com.middlemanagement.util.ItemMatch;
import com.middlemanagement.worldgen.TowerData;
import com.middlemanagement.worldgen.TowerService;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * The weekly team directive: one shared goal per tower, reset each real-world week. Everyone who works at the tower
 * pushes the same counter; when it's reached, everyone who added to it is paid one daily directive's worth (Goop
 * before credits unlock), plus the points of a directive. People who were offline are paid when they next log in.
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class TeamGoals {
    public static final String HOSTILES = "hostiles", TASKS = "tasks", DIRECTIVES = "directives", SCANS = "scans", BOSSES = "bosses";
    /** Bosses join the rotation once someone at the tower reaches this level. */
    public static final int BOSS_LEVEL = 9;
    /** Goop paid instead of credits before Level 4. */
    public static final int GOOP_PAY = 16;
    /** Targets grow with the team, but only up to this many people. */
    public static final int MAX_TEAM = 6;

    private TeamGoals() {}

    static String key(ResourceKey<Level> dim, BlockPos origin) {
        return dim.location() + "|" + origin.asLong();
    }

    /** The player's tower goal for this week, or null if they have no tower. */
    @Nullable
    public static TeamGoalData.Goal goalFor(ServerPlayer player) {
        CareerData data = CareerService.get(player);
        if (!data.hired || data.tower == null) return null;
        TowerData.Tower tower = TowerService.homeTower(player);
        return tower == null ? null : goal(player.server, data.towerDim, tower);
    }

    /** A tower's goal for this week, rolled fresh when the week turns over. */
    public static TeamGoalData.Goal goal(MinecraftServer server, ResourceKey<Level> dim, TowerData.Tower tower) {
        TeamGoalData all = TeamGoalData.get(server);
        String key = key(dim, tower.origin);
        long week = Days.realWeek();
        TeamGoalData.Goal goal = all.goals.get(key);
        if (goal == null || goal.week != week) {
            goal = roll(key, week, tower.highestLevel(), tower.employeeLevels.size());
            all.goals.put(key, goal);
            all.setDirty();
        }
        return goal;
    }

    /** Picks this week's goal: a rotation through what the tower's best employee can do, sized to the team. */
    public static TeamGoalData.Goal roll(String key, long week, int level, int employees) {
        List<String> kinds = new ArrayList<>(List.of(HOSTILES, TASKS));
        if (level >= CareerLevels.DIRECTIVE_LEVEL) kinds.add(DIRECTIVES);
        if (level >= ScannerService.LEVEL) kinds.add(SCANS);
        if (level >= BOSS_LEVEL) kinds.add(BOSSES);
        TeamGoalData.Goal goal = new TeamGoalData.Goal();
        goal.week = week;
        goal.kind = kinds.get(Math.floorMod(week * 31 + key.hashCode(), kinds.size()));
        int team = Math.max(1, Math.min(MAX_TEAM, employees));
        // Each extra person adds half a person's share: a big tower needs more, but not six times more.
        double scale = 1 + (team - 1) / 2.0;
        goal.target = (int) Math.ceil(switch (goal.kind) {
            case HOSTILES -> 100 * scale;
            case TASKS -> 12 * scale;
            case DIRECTIVES -> 3 * scale;
            case SCANS -> 10 * scale;
            default -> 1 + (team - 1) / 3.0;
        });
        return goal;
    }

    // ---------------------------------------------------------------- progress

    public static void onKill(ServerPlayer killer, LivingEntity dead) {
        TeamGoalData.Goal goal = goalFor(killer);
        if (goal == null || goal.done) return;
        // Living goop is company goop: knocking it about isn't the kind of hostile the directive means.
        if ((goal.kind.equals(HOSTILES) && dead instanceof Enemy && !(dead instanceof com.middlemanagement.ending.LivingGoopEntity)
                && !com.middlemanagement.goopified.Goopified.summoned(dead))
                || (goal.kind.equals(BOSSES) && dead.getType().is(Tags.EntityTypes.BOSSES))) {
            add(killer, goal, 1);
        }
    }

    public static void onTask(ServerPlayer player, boolean directive) {
        TeamGoalData.Goal goal = goalFor(player);
        if (goal == null || goal.done) return;
        if (goal.kind.equals(TASKS) || (directive && goal.kind.equals(DIRECTIVES))) add(player, goal, 1);
    }

    public static void onScan(ServerPlayer player) {
        TeamGoalData.Goal goal = goalFor(player);
        if (goal != null && !goal.done && goal.kind.equals(SCANS)) add(player, goal, 1);
    }

    public static void add(ServerPlayer player, TeamGoalData.Goal goal, int n) {
        goal.progress = Math.min(goal.target, goal.progress + n);
        int mine = goal.contributors.merge(player.getUUID(), n, Integer::sum);
        TeamGoalData.get(player.server).setDirty();
        if (goal.progress >= goal.target) {
            finish(player.server, goal, CareerService.get(player));
        } else if (mine % 10 == 0) {
            CareerService.sync(player);
        }
    }

    private static void finish(MinecraftServer server, TeamGoalData.Goal goal, CareerData any) {
        goal.done = true;
        TeamGoalData all = TeamGoalData.get(server);
        all.setDirty();
        for (UUID id : goal.contributors.keySet()) {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p != null) pay(p);
            else all.owed.merge(id, 1, Integer::sum);
        }
        // Tell everyone at the tower, contributors or not.
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            CareerData d = CareerService.get(p);
            if (d.tower != null && d.tower.equals(any.tower) && d.towerDim.equals(any.towerDim) && !goal.contributors.containsKey(p.getUUID())) {
                p.sendSystemMessage(Component.translatable("middlemanagement.team.done_others").withStyle(ChatFormatting.GRAY));
            }
        }
    }

    /** One finished team directive's pay. */
    public static void pay(ServerPlayer player) {
        CareerData data = CareerService.get(player);
        long credits = CareerLevels.directivePay(data.level);
        if (credits > 0) {
            data.credits += credits;
            player.sendSystemMessage(Component.translatable("middlemanagement.team.paid", String.format("%,d", credits)).withStyle(ChatFormatting.GOLD));
        } else {
            ItemMatch.give(player, new ItemStack(ModItems.COMPANY_GOOP.get()), GOOP_PAY);
            player.sendSystemMessage(Component.translatable("middlemanagement.team.paid_goop", GOOP_PAY).withStyle(ChatFormatting.GOLD));
        }
        CareerService.addPoints(player, data, CareerLevels.DIRECTIVE_POINTS);
        Shares.add(player, Shares.TEAM);
        CareerService.sync(player);
    }

    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        TeamGoalData all = TeamGoalData.get(player.server);
        Integer owed = all.owed.remove(player.getUUID());
        if (owed == null) return;
        all.setDirty();
        for (int i = 0; i < owed; i++) pay(player);
    }

    /** For the desk: this week's goal, how far along it is and the player's part in it. */
    public static CompoundTag clientInfo(ServerPlayer player, CareerData data, TowerData.Tower tower) {
        CompoundTag tag = new CompoundTag();
        if (!data.hired) return tag;
        TeamGoalData.Goal goal = goal(player.server, data.towerDim, tower);
        tag.putString("kind", goal.kind);
        tag.putInt("target", goal.target);
        tag.putInt("progress", goal.progress);
        tag.putBoolean("done", goal.done);
        tag.putInt("mine", goal.contributors.getOrDefault(player.getUUID(), 0));
        tag.putInt("days", (int) (7 - Math.floorMod(Days.realDay(), 7)));
        return tag;
    }
}
