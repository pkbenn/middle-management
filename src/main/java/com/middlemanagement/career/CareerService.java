package com.middlemanagement.career;

import com.middlemanagement.network.Net;
import com.middlemanagement.data.OfficeData;
import com.middlemanagement.network.CareerSyncPayload;
import com.middlemanagement.registry.ModAttachments;
import com.middlemanagement.registry.ModItems;
import com.middlemanagement.util.Days;
import com.middlemanagement.util.ItemMatch;
import com.middlemanagement.worldgen.TowerService;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The career rules: hiring, the task board, finishing tasks, promotions and rewards.
 * Everything here runs on the server. Call {@link #sync} after changing a player's data.
 */
public final class CareerService {
    private CareerService() {}

    public static CareerData get(ServerPlayer player) {
        return player.getData(ModAttachments.CAREER.get());
    }

    public static void sync(ServerPlayer player) {
        CompoundTag tag = get(player).save();
        tag.put("towerInfo", TowerService.towerInfo(player));
        tag.put("company", com.middlemanagement.outreach.CompanyInfo.build(player));
        Net.send(player, new CareerSyncPayload(tag));
    }

    private static void say(ServerPlayer player, Component message) {
        player.sendSystemMessage(message);
    }

    // ---------------------------------------------------------------- hiring

    public static void hire(ServerPlayer player, net.minecraft.core.BlockPos terminalPos) {
        CareerData data = get(player);
        if (data.hired) {
            return;
        }
        data.hired = true;
        data.level = 1;
        data.points = 0;
        Inbox.track(data, false);
        ItemMatch.give(player, new ItemStack(ModItems.COMPANY_PAGER.get()), 1);
        Achievements.career(player, 1);
        ItemMatch.give(player, new ItemStack(ModItems.EMPLOYEE_HANDBOOK.get()), 1);
        ItemMatch.give(player, new ItemStack(ModItems.COMPANY_GOOP.get()), 8);
        com.middlemanagement.keycard.KeycardService.issue(player, data);
        TowerService.onHired(player, data, terminalPos);
        com.middlemanagement.gear.GearService.issueFor(player, 1);
        refreshBoard(player, data, true);
        say(player, Component.translatable("middlemanagement.msg.hired").withStyle(ChatFormatting.GREEN));
        player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.6F, 0.8F);
        sync(player);
        com.middlemanagement.research.SpecialProjects.catchUp(player);
    }

    // ---------------------------------------------------------------- board

    /** Tops up daily things: the board each Minecraft day, directive charges each real day. */
    public static void tick(ServerPlayer player, CareerData data) {
        if (!data.hired) return;
        long day = Days.gameDay(player.server);
        Inbox.track(data, true);   // employees from before inbox tracking: their old mail counts as read
        if (data.boardDay != day) {
            refreshBoard(player, data, false);
        }
        topUpDirectives(player, data);
        warnLateRushes(player, data);
    }

    public static void refreshBoard(ServerPlayer player, CareerData data, boolean force) {
        long day = Days.gameDay(player.server);
        if (!force && data.boardDay == day) return;
        data.boardDay = day;
        data.board.clear();
        data.board.addAll(roll(player, data, false, PromotionPerks.boardSize(data.level)));
        com.middlemanagement.department.DepartmentService.addBoardTask(player, data);
        markRush(player, data);
    }

    public static void topUpDirectives(ServerPlayer player, CareerData data) {
        if (data.level < CareerLevels.DIRECTIVE_LEVEL) return;
        long today = Days.realDay();
        if (data.directiveDay < 0) {
            data.directiveDay = today;
            data.directiveCharges = 1;
        } else if (today > data.directiveDay) {
            long gained = today - data.directiveDay;
            data.directiveCharges = (int) Math.min(CareerLevels.MAX_BANKED_DIRECTIVES, data.directiveCharges + gained);
            data.directiveDay = today;
        }
        if (data.directiveOffer == null && data.directiveCharges > 0 && !data.hasActiveDirective()) {
            List<ActiveTask> pick = roll(player, data, true, 1);
            data.directiveOffer = pick.isEmpty() ? null : pick.get(0);
        }
    }

    /** Picks {@code n} different task templates the player can do at their level. */
    static List<ActiveTask> roll(ServerPlayer player, CareerData data, boolean directive, int n) {
        List<Map.Entry<String, TaskTemplate>> pool = new ArrayList<>();
        for (Map.Entry<String, TaskTemplate> e : OfficeData.tasks().entrySet()) {
            TaskTemplate t = e.getValue();
            if (t.directive() != directive || !t.availableAt(data.level) || !isPossible(t) || !t.department().isEmpty()) continue;
            boolean taken = data.active.stream().anyMatch(a -> a.templateId.equals(e.getKey()));
            if (!taken) pool.add(e);
        }
        RandomSource random = player.getRandom();
        List<ActiveTask> out = new ArrayList<>();
        while (out.size() < n && !pool.isEmpty()) {
            int total = pool.stream().mapToInt(e -> Math.max(1, e.getValue().weight())).sum();
            int r = random.nextInt(total);
            for (int i = 0; i < pool.size(); i++) {
                r -= Math.max(1, pool.get(i).getValue().weight());
                if (r < 0) {
                    Map.Entry<String, TaskTemplate> chosen = pool.remove(i);
                    String code = chosen.getValue().type() == TaskType.PAPERWORK ? Paperwork.newCode(random) : "";
                    out.add(ActiveTask.fromTemplate(chosen.getKey(), chosen.getValue(), code, data.level));
                    break;
                }
            }
        }
        return out;
    }

    /** Never ask for something this modpack doesn't have (a vendor order for steel with no steel mod, say). */
    public static boolean isPossible(TaskTemplate t) {
        if (!t.deliver().isEmpty() && !ItemMatch.itemExists(t.deliver())) return false;
        return switch (t.type()) {
            case SPECIMEN, SCAN -> ItemMatch.entityExists(t.target());
            case SURVEY, RENOVATION -> ItemMatch.blockExists(t.target());
            case PRODUCTION, WELLNESS -> ItemMatch.itemExists(t.target());
            default -> true;
        };
    }

    public static void accept(ServerPlayer player, int slot) {
        CareerData data = get(player);
        if (!data.hired || slot < 0 || slot >= data.board.size() || unreadMail(player, data)) return;
        if (data.regularActiveCount() >= PromotionPerks.maxActiveTasks(data.level)) {
            say(player, Component.translatable("middlemanagement.msg.too_many_tasks", PromotionPerks.maxActiveTasks(data.level)).withStyle(ChatFormatting.RED));
            return;
        }
        ActiveTask taken = data.board.remove(slot);
        taken.startRush();
        data.active.add(taken);
        // The rewritten tasks each come with a one-line brief.
        if (taken.title.startsWith("middlemanagement.task.q.")) {
            say(player, Component.translatable(taken.title).append(": ").append(Component.translatable(taken.title + ".desc")).withStyle(ChatFormatting.GRAY));
        }
        if (taken.type == TaskType.ACQUIRE) {
            ItemMatch.give(player, new ItemStack(ModItems.PARTNERSHIP_CHARTER.get()), 1);
            say(player, Component.translatable("middlemanagement.charter.issued").withStyle(ChatFormatting.AQUA));
        }
        if (taken.type == TaskType.ACQUIRE || taken.type == TaskType.OUTREACH) {
            com.middlemanagement.outreach.AccessService.issue(player);
        }
        sync(player);
    }

    /** New memos come first: no new work until the inbox is read. Tells the player and returns true if mail is waiting. */
    static boolean unreadMail(ServerPlayer player, CareerData data) {
        int n = Inbox.unread(data);
        if (n > 0) say(player, Component.translatable("middlemanagement.msg.unread_mail", n).withStyle(ChatFormatting.RED));
        return n > 0;
    }

    public static void acceptDirective(ServerPlayer player) {
        CareerData data = get(player);
        topUpDirectives(player, data);
        if (data.directiveOffer == null || data.directiveCharges <= 0 || data.hasActiveDirective() || unreadMail(player, data)) return;
        data.active.add(data.directiveOffer);
        data.directiveOffer = null;
        data.directiveCharges--;
        sync(player);
    }

    public static void abandon(ServerPlayer player, String taskId) {
        CareerData data = get(player);
        data.findActive(taskId).ifPresent(task -> {
            data.active.remove(task);
            if (task.type == TaskType.ACQUIRE) {
                // The charter goes back with the task, so it can't be stockpiled by accepting and quitting.
                ItemMatch.remove(player, "middlemanagement:partnership_charter", 1);
            }
            if (task.type == TaskType.ACQUIRE || task.type == TaskType.OUTREACH) {
                com.middlemanagement.outreach.AccessService.dropped(player, task);
            }
            if (task.directive) {
                // An abandoned directive is gone for good; the charge was spent when it was accepted.
                say(player, Component.translatable("middlemanagement.msg.directive_abandoned").withStyle(ChatFormatting.GRAY));
            }
            sync(player);
        });
    }

    public static void reroll(ServerPlayer player) {
        CareerData data = get(player);
        long day = Days.gameDay(player.server);
        if (data.level < CareerLevels.REROLL_LEVEL || data.rerollDay == day) return;
        data.rerollDay = day;
        data.board.clear();
        data.board.addAll(roll(player, data, false, PromotionPerks.boardSize(data.level)));
        markRush(player, data);
        sync(player);
    }

    /** About one board task in three is a rush job: a real-time limit once accepted. Late ones still pay, but earn no task credit. */
    public static void markRush(ServerPlayer player, CareerData data) {
        for (ActiveTask t : data.board) {
            boolean timeable = t.type == TaskType.SPECIMEN || t.type == TaskType.SUPPLY || t.type == TaskType.SURVEY || t.type == TaskType.PRODUCTION;
            // Only routine work is ever timed: anything harder is yours for as long as it takes.
            if (!t.directive && t.grade <= 1 && timeable && player.getRandom().nextInt(3) == 0) t.rushMinutes = ActiveTask.rushMinutesFor(t);
        }
    }

    /** Rush jobs past their deadline stay on your desk, once told they now count for credits only. */
    static void warnLateRushes(ServerPlayer player, CareerData data) {
        for (ActiveTask t : data.active) {
            if (t.rushLeft() != 0 || t.lateWarned) continue;
            t.lateWarned = true;
            say(player, Component.translatable("middlemanagement.msg.rush_expired", Component.translatable(t.title.isEmpty()
                    ? "middlemanagement.task.type." + t.type.name().toLowerCase(java.util.Locale.ROOT) : t.title)).withStyle(ChatFormatting.RED));
        }
    }

    /** Resets the overtime counters when a new real day starts. */
    static void rollDay(CareerData data) {
        long today = Days.realDay();
        if (data.completedDay != today) {
            data.completedDay = today;
            data.completedToday = 0;
            data.overtimeRounds = 0;
        }
    }

    /**
     * Overtime boards are a weekly pool (7 x the daily setting), so a long Saturday can use the boards a weekday
     * evening didn't.
     */
    public static int overtimeAllowance(CareerData data) {
        return 7 * (com.middlemanagement.OfficeConfig.overtimeRounds() + com.middlemanagement.company.Benefits.extraOvertime(data));
    }

    /** Overtime boards used this real week. */
    public static int overtimeUsed(CareerData data) {
        return data.extras.getLong("overtimeWeek") == Days.realWeek() ? data.extras.getInt("overtimeUsed") : 0;
    }

    /** Whether the "request overtime" button should work: board cleared, nothing in progress, boards left this week. */
    public static boolean canRequestOvertime(CareerData data, long today) {
        int done = data.completedDay == today ? data.completedToday : 0;
        return data.hired && data.board.isEmpty() && data.regularActiveCount() == 0 && done > 0
                && overtimeUsed(data) < overtimeAllowance(data);
    }

    /** Finished everything on the board? Ask for more. */
    public static void requestOvertime(ServerPlayer player) {
        CareerData data = get(player);
        rollDay(data);
        if (!canRequestOvertime(data, Days.realDay())) return;
        data.overtimeRounds++;
        int used = overtimeUsed(data) + 1;
        data.extras.putLong("overtimeWeek", Days.realWeek());
        data.extras.putInt("overtimeUsed", used);
        data.board.addAll(roll(player, data, false, PromotionPerks.boardSize(data.level)));
        say(player, Component.translatable("middlemanagement.msg.overtime", used, overtimeAllowance(data)).withStyle(ChatFormatting.AQUA));
        sync(player);
    }

    // ---------------------------------------------------------------- finishing tasks

    /**
     * Hands in a task. Delivery tasks must be handed in at your desk ({@code atDesk}); the rest can be filed from the
     * pager.
     */
    public static void fileTask(ServerPlayer player, String taskId, boolean atDesk) {
        CareerData data = get(player);
        ActiveTask task = data.findActive(taskId).orElse(null);
        if (task == null) return;
        if (!task.objectiveDone()) {
            say(player, Component.translatable("middlemanagement.msg.not_done").withStyle(ChatFormatting.RED));
            return;
        }
        if (task.type == TaskType.OUTREACH && !com.middlemanagement.outreach.AccessService.verify(player, task)) return;
        if (task.needsDelivery()) {
            if (!atDesk) {
                say(player, Component.translatable("middlemanagement.msg.deliver_at_desk").withStyle(ChatFormatting.RED));
                return;
            }
            if (ItemMatch.count(player, task.deliver) < task.deliverCount) {
                say(player, Component.translatable("middlemanagement.msg.missing_items", task.deliverCount).withStyle(ChatFormatting.RED));
                return;
            }
            ItemMatch.remove(player, task.deliver, task.deliverCount);
        }
        complete(player, data, task);
    }

    public static void submitPaperwork(ServerPlayer player, String taskId, String typed) {
        CareerData data = get(player);
        ActiveTask task = data.findActive(taskId).orElse(null);
        if (task == null || task.type != TaskType.PAPERWORK) return;
        if (Paperwork.matches(task.code, typed)) {
            // Filed after the clock: full credits, but no task credit toward promotion.
            if (!Paperwork.inTime(player.getUUID(), taskId)) task.deadline = 1;
            complete(player, data, task);
        } else {
            say(player, Component.translatable("middlemanagement.msg.paperwork_wrong").withStyle(ChatFormatting.RED));
        }
    }

    public static void complete(ServerPlayer player, CareerData data, ActiveTask task) {
        data.active.remove(task);
        if (task.type == TaskType.OUTREACH) com.middlemanagement.outreach.AccessService.finished(player, task);
        data.tasksCompleted++;
        rollDay(data);
        data.completedToday++;
        boolean late = task.rushLeft() == 0;
        int points = late ? 0 : task.directive ? CareerLevels.DIRECTIVE_POINTS : CareerLevels.NORMAL_TASK_POINTS;
        long base = task.directive ? CareerLevels.directivePay(data.level) : CareerLevels.taskPay(data.level);
        // Each task names its own pay per level; one that doesn't (a datapack's, or one from before 0.10.1) pays the level's rate.
        TaskTemplate template = OfficeData.tasks().get(task.templateId);
        long own = template == null || data.level < CareerLevels.CREDITS_LEVEL ? -1 : template.payAt(data.level);
        if (own >= 0) base = Math.round(own * com.middlemanagement.OfficeConfig.creditMultiplier());
        long pay = base;
        pay += pay * com.middlemanagement.company.EmployeeOfMonth.payBonusPercent(data) / 100;
        pay += pay * Shares.dividendPercent(data) / 100;
        if (late) say(player, Component.translatable("middlemanagement.msg.late_no_credit").withStyle(ChatFormatting.GOLD));
        data.credits += pay;
        com.middlemanagement.company.EmployeeOfMonth.recordTask(player);
        if (base == 0 && data.completedToday > 1) {
            // Before credits unlock, a busy day pays in Goop.
            int goop = Math.min(8, data.completedToday - 1);
            ItemMatch.give(player, new ItemStack(ModItems.COMPANY_GOOP.get()), goop);
            say(player, Component.translatable("middlemanagement.msg.streak_goop", data.completedToday, goop)
                    .withStyle(ChatFormatting.AQUA));
        }
        if (pay > 0) {
            say(player, Component.translatable("middlemanagement.msg.task_done_paid", points, String.format("%,d", pay)).withStyle(ChatFormatting.GREEN));
        } else {
            say(player, Component.translatable("middlemanagement.msg.task_done", points).withStyle(ChatFormatting.GREEN));
        }
        player.level().playSound(null, player.blockPosition(), com.middlemanagement.registry.ModSounds.TASK_FILED.get(), SoundSource.PLAYERS, 0.8F, 1.0F);
        if (points > 0) addPoints(player, data, points);
        Shares.add(player, task.directive ? Shares.DIRECTIVE : Shares.TASK);
        com.middlemanagement.company.TeamGoals.onTask(player, task.directive);
        com.middlemanagement.department.DepartmentService.onTaskDone(player, data, task);
        sync(player);
    }

    // ---------------------------------------------------------------- promotions

    public static void addPoints(ServerPlayer player, CareerData data, int points) {
        data.points += points;
        while (data.level < CareerLevels.MAX_LEVEL && data.points >= data.pointsForNextLevel()) {
            data.points -= data.pointsForNextLevel();
            promote(player, data);
        }
        if (data.level >= CareerLevels.MAX_LEVEL) {
            data.points = 0;
        }
    }

    public static void promote(ServerPlayer player, CareerData data) {
        data.level = CareerLevels.clamp(data.level + 1);
        int level = data.level;
        Achievements.career(player, level);
        PromotionPerks.announce(player, level);
        Perks.announce(player);
        com.middlemanagement.town.NewsService.promoted(player, level);
        if (level == PromotionPerks.BIG_BOARD) {
            // The bigger board starts today, not at tomorrow's refresh: one extra task the others don't duplicate.
            for (ActiveTask t : roll(player, data, false, PromotionPerks.boardSize(level))) {
                if (data.board.stream().noneMatch(b -> b.templateId.equals(t.templateId))) {
                    data.board.add(t);
                    break;
                }
            }
        }
        List<RewardOption> choices = rollRewards(player, level);
        if (!choices.isEmpty()) {
            data.pendingRewards.add(choices);
        }
        if (level == CareerLevels.DIRECTIVE_LEVEL) {
            topUpDirectives(player, data);
        }
        if (level == CareerLevels.CREDITS_LEVEL) {
            // Surveying begins: a pocket computer (shop on the go) and a Company Scanner for other mods' items.
            ItemMatch.give(player, new ItemStack(ModItems.POCKET_COMPUTER.get()), 1);
            ItemMatch.give(player, new ItemStack(ModItems.COMPANY_SCANNER.get()), 1);
            player.sendSystemMessage(Component.translatable("middlemanagement.msg.surveying_kit").withStyle(ChatFormatting.AQUA));
        }
        if (level == com.middlemanagement.vehicle.SpeederEntity.DRIVE_CLEARANCE) {
            // Company car: a speeder for every Senior Associate.
            ItemMatch.give(player, new ItemStack(ModItems.SPEEDER.get()), 1);
            player.sendSystemMessage(Component.translatable("middlemanagement.speeder.issued").withStyle(ChatFormatting.AQUA));
        }
        if (level == com.middlemanagement.vehicle.CarrierEntity.CLEARANCE) {
            ItemMatch.give(player, new ItemStack(ModItems.CARRIER.get()), 1);
            player.sendSystemMessage(Component.translatable("middlemanagement.carrier.issued").withStyle(ChatFormatting.AQUA));
        }
        if (level == com.middlemanagement.vehicle.FreighterEntity.CLEARANCE) {
            ItemMatch.give(player, new ItemStack(ModItems.FREIGHTER.get()), 1);
            player.sendSystemMessage(Component.translatable("middlemanagement.freighter.issued").withStyle(ChatFormatting.AQUA));
        }
        com.middlemanagement.gear.GearService.issueFor(player, level);
        TowerService.onPromoted(player, data);
        com.middlemanagement.department.DepartmentService.onPromoted(player, data);
        com.middlemanagement.ending.TakeoverService.notePeak(player, level);
        if (level == CareerLevels.MAX_LEVEL) {
            // The last memo says what the company is for. Outside, the grass starts to change.
            com.middlemanagement.ending.TakeoverService.begin(player);
        }
        player.sendSystemMessage(Component.translatable("middlemanagement.msg.promoted",
                Component.translatable(CareerLevels.titleKey(level))).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        player.sendSystemMessage(Component.translatable("middlemanagement.msg.new_memo").withStyle(ChatFormatting.GRAY));
        player.sendSystemMessage(Component.translatable("middlemanagement.handbook.updated").withStyle(ChatFormatting.GRAY));
        player.sendSystemMessage(Component.translatable("middlemanagement.keycard.visit_terminal", level).withStyle(ChatFormatting.GRAY));
        player.level().playSound(null, player.blockPosition(), com.middlemanagement.registry.ModSounds.PROMOTION_CHIME.get(), SoundSource.PLAYERS, 0.8F, 1.0F);
    }

    static List<RewardOption> rollRewards(ServerPlayer player, int level) {
        List<RewardOption> pool = new ArrayList<>();
        for (RewardOption o : OfficeData.rewardsFor(level)) {
            if (o.isCredits() || itemKnown(o.item())) pool.add(o);
        }
        List<RewardOption> out = new ArrayList<>();
        RandomSource random = player.getRandom();
        while (out.size() < 3 && !pool.isEmpty()) {
            out.add(pool.remove(random.nextInt(pool.size())));
        }
        return out;
    }

    private static boolean itemKnown(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        return rl != null && BuiltInRegistries.ITEM.containsKey(rl);
    }

    public static void pickReward(ServerPlayer player, int index) {
        CareerData data = get(player);
        if (data.pendingRewards.isEmpty()) return;
        List<RewardOption> choices = data.pendingRewards.get(0);
        if (index < 0 || index >= choices.size()) return;
        RewardOption o = choices.get(index);
        data.pendingRewards.remove(0);
        if (o.isCredits()) {
            data.credits += Math.round(o.credits() * com.middlemanagement.OfficeConfig.creditMultiplier());
        } else {
            ItemMatch.give(player, new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(o.item()))), o.count());
        }
        sync(player);
    }

    // ---------------------------------------------------------------- admin

    public static void setLevel(ServerPlayer player, int level) {
        CareerData data = get(player);
        int target = CareerLevels.clamp(level);
        if (target == 0) {
            reset(player);
            return;
        }
        if (!data.hired) {
            data.hired = true;
            data.level = 1;
            refreshBoard(player, data, true);
        }
        while (data.level < target) {
            promote(player, data);
        }
        if (data.level > target) {
            data.level = target;
        }
        data.points = 0;
        Inbox.readAll(data);
        com.middlemanagement.keycard.KeycardService.matchCardsToLevel(player, data);
        sync(player);
    }

    public static void reset(ServerPlayer player) {
        CareerData data = get(player);
        TowerService.releaseDesk(player, data);
        data.load(new CareerData().save());
        sync(player);
    }
}
