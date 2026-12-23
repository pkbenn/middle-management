package com.middlemanagement.department;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.career.ActiveTask;
import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerLevels;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.career.TaskTemplate;
import com.middlemanagement.data.OfficeData;
import com.middlemanagement.worldgen.TowerData;
import com.middlemanagement.worldgen.TowerService;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Enemy;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Departments (round 18). At Level 4 an employee joins R&amp;D, Security, Logistics or Facilities, and can switch once
 * every {@link #SWITCH_DAYS} Minecraft days. Each gives one small perk and one extra department task on the board each
 * day; finishing it adds a point to that department's budget at the employee's tower.
 *
 * <p>Perks: R&amp;D gets a bounty for scanning a new item and Dr. Pike's spare modules for less; Security gets Guard
 * Contracts for less and a bounty for hostiles killed on company grounds; Logistics burns less vehicle fuel and rides
 * public Transit Pads free; Facilities' goop farms hold more per block.
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class DepartmentService {
    public static final int PICK_LEVEL = CareerLevels.CREDITS_LEVEL;
    public static final int SWITCH_DAYS = 7;
    static final String KEY = "department", DAY_KEY = "departmentDay", BOUNTY_DAY = "securityBountyDay", BOUNTIES = "securityBounties",
            ASKED = "departmentAsked";

    /** R&amp;D: a new scan pays this share of a task (percent); spare modules cost this share of the usual price. */
    public static final int RD_SCAN_BOUNTY_PERCENT = 5;
    /** Scan bounties a Minecraft day (half an assignment, like Security's): a big pack has thousands of items to file. */
    public static final int RD_BOUNTIES_PER_DAY = 10;
    public static final int RD_MODULE_PERCENT = 80;
    /** Security: Guard Contracts cost this share; each hostile killed on company grounds pays 1/50 of a task, 25 a day. */
    public static final int SECURITY_CONTRACT_PERCENT = 85;
    public static final int SECURITY_BOUNTY_DIVISOR = 50;
    public static final int SECURITY_BOUNTIES_PER_DAY = 25;
    /** How close to a tower's middle counts as company grounds for Security's bounty. */
    public static final int GROUNDS_RADIUS = 64;
    /** Logistics: every 4th tick of driving is free (a quarter less fuel). */
    public static final int LOGISTICS_FREE_TICK = 4;
    /** Facilities: goop farms near a Facilities employee hold this share of the usual cap (5 stacks instead of 4). */
    public static final int FACILITIES_FARM_PERCENT = 125;
    public static final int FACILITIES_RANGE = 48;

    private DepartmentService() {}

    // ---------------------------------------------------------------- who's in what

    /** The employee's department, or null if they haven't picked one (or aren't Level 4 yet). */
    @Nullable
    public static Department of(CareerData d) {
        if (d == null || !d.hired || d.level < PICK_LEVEL) return null;
        return Department.byId(d.extras.getString(KEY));
    }

    public static boolean in(ServerPlayer player, Department dept) {
        return of(CareerService.get(player)) == dept;
    }

    /** Minecraft days until the employee may switch again (0 = now). */
    public static long daysUntilSwitch(ServerLevel level, CareerData d) {
        if (!d.extras.contains(DAY_KEY) || of(d) == null) return 0;
        long since = com.middlemanagement.util.Days.gameDay(level.getServer()) - d.extras.getLong(DAY_KEY);
        return Math.max(0, SWITCH_DAYS - since);
    }

    /** Joins {@code id}. Returns 1 if it worked. */
    public static int pick(ServerPlayer player, String id) {
        CareerData d = CareerService.get(player);
        Department dept = Department.byId(id);
        if (dept == null) {
            player.sendSystemMessage(Component.translatable("middlemanagement.department.unknown", id).withStyle(ChatFormatting.RED));
            return 0;
        }
        if (!d.hired || d.level < PICK_LEVEL) {
            player.sendSystemMessage(Component.translatable("middlemanagement.department.too_junior", PICK_LEVEL).withStyle(ChatFormatting.GRAY));
            return 0;
        }
        if (of(d) == dept) {
            player.sendSystemMessage(Component.translatable("middlemanagement.department.already", dept.title()).withStyle(ChatFormatting.GRAY));
            return 0;
        }
        long wait = daysUntilSwitch(player.serverLevel(), d);
        if (wait > 0 && !player.getAbilities().instabuild) {
            player.sendSystemMessage(Component.translatable("middlemanagement.department.wait", wait).withStyle(ChatFormatting.GRAY));
            return 0;
        }
        d.extras.putString(KEY, dept.id);
        d.extras.putLong(DAY_KEY, com.middlemanagement.util.Days.gameDay(player.server));
        // Swap today's department task for the new department's.
        d.board.removeIf(DepartmentService::isDepartmentTask);
        addBoardTask(player, d);
        player.sendSystemMessage(Component.translatable("middlemanagement.department.joined", dept.title(), dept.perk()).withStyle(ChatFormatting.AQUA));
        CareerService.sync(player);
        return 1;
    }

    /** The department line in chat, with clickable choices when there's something to pick. */
    public static int status(ServerPlayer player) {
        CareerData d = CareerService.get(player);
        if (!d.hired || d.level < PICK_LEVEL) {
            player.sendSystemMessage(Component.translatable("middlemanagement.department.too_junior", PICK_LEVEL).withStyle(ChatFormatting.GRAY));
            return 0;
        }
        Department dept = of(d);
        if (dept == null) {
            prompt(player);
            return 1;
        }
        player.sendSystemMessage(Component.translatable("middlemanagement.department.status", dept.title(), dept.perk()).withStyle(ChatFormatting.AQUA));
        TowerData.Tower tower = TowerService.towerOf(player, d);
        if (tower != null) {
            player.sendSystemMessage(Component.translatable("middlemanagement.department.budget", dept.title(), budget(tower, dept))
                    .withStyle(ChatFormatting.GRAY));
            if (budget(tower, dept) > 0 && d.level >= EMBEZZLE_LEVEL) {
                player.sendSystemMessage(Component.literal("[").append(Component.translatable("middlemanagement.department.embezzle.button")).append("]")
                        .setStyle(Style.EMPTY.withColor(ChatFormatting.DARK_RED)
                                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/company department embezzle"))
                                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.translatable("middlemanagement.department.embezzle.hover",
                                        String.format("%,d CR", embezzlePay(d.level)))))));
            }
        }
        long wait = daysUntilSwitch(player.serverLevel(), d);
        if (wait > 0) {
            player.sendSystemMessage(Component.translatable("middlemanagement.department.wait", wait).withStyle(ChatFormatting.DARK_GRAY));
        } else {
            player.sendSystemMessage(choices(dept));
        }
        return 1;
    }

    /** Asks a new Level 4 to pick a department. */
    public static void prompt(ServerPlayer player) {
        player.sendSystemMessage(Component.translatable("middlemanagement.department.prompt").withStyle(ChatFormatting.AQUA));
        player.sendSystemMessage(choices(null));
    }

    static Component choices(@Nullable Department current) {
        MutableComponent line = Component.empty();
        for (Department dept : Department.values()) {
            if (dept == current) continue;
            MutableComponent option = Component.literal("[").append(dept.title()).append("]");
            option.setStyle(Style.EMPTY.withColor(ChatFormatting.GREEN)
                    .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/company department " + dept.id))
                    .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, dept.perk())));
            line.append(option).append(Component.literal(" "));
        }
        return line;
    }

    /** Every promotion from Level 4 up asks again until they've picked. */
    public static void onPromoted(ServerPlayer player, CareerData d) {
        if (d.level >= PICK_LEVEL && of(d) == null) {
            d.extras.putBoolean(ASKED, true);
            prompt(player);
        }
    }

    /**
     * Players who were already Level 4 or higher before departments existed never get the promotion prompt, so they're asked
     * once when they next log in.
     */
    @SubscribeEvent
    static void onLogin(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        CareerData d = CareerService.get(player);
        if (!d.hired || d.level < PICK_LEVEL || of(d) != null || d.extras.getBoolean(ASKED)) return;
        d.extras.putBoolean(ASKED, true);
        prompt(player);
    }

    // ---------------------------------------------------------------- the daily department task

    public static boolean isDepartmentTask(ActiveTask task) {
        TaskTemplate t = OfficeData.tasks().get(task.templateId);
        return t != null && !t.department().isEmpty();
    }

    /** Adds today's department task to the board, if the employee has a department and doesn't have one already. */
    public static void addBoardTask(ServerPlayer player, CareerData d) {
        Department dept = of(d);
        if (dept == null) return;
        if (d.board.stream().anyMatch(DepartmentService::isDepartmentTask)) return;
        if (d.active.stream().anyMatch(DepartmentService::isDepartmentTask)) return;
        List<Map.Entry<String, TaskTemplate>> pool = new ArrayList<>();
        for (Map.Entry<String, TaskTemplate> e : OfficeData.tasks().entrySet()) {
            TaskTemplate t = e.getValue();
            if (!dept.id.equals(t.department()) || t.directive() || !t.availableAt(d.level) || !CareerService.isPossible(t)) continue;
            pool.add(e);
        }
        if (pool.isEmpty()) return;
        RandomSource random = player.getRandom();
        int total = pool.stream().mapToInt(e -> Math.max(1, e.getValue().weight())).sum();
        int r = random.nextInt(total);
        for (Map.Entry<String, TaskTemplate> e : pool) {
            r -= Math.max(1, e.getValue().weight());
            if (r < 0) {
                d.board.add(ActiveTask.fromTemplate(e.getKey(), e.getValue(), "", d.level));
                return;
            }
        }
    }

    /** A finished department task adds a point to that department's budget at the employee's tower. */
    public static void onTaskDone(ServerPlayer player, CareerData d, ActiveTask task) {
        TaskTemplate t = OfficeData.tasks().get(task.templateId);
        if (t == null || t.department().isEmpty()) return;
        Department dept = Department.byId(t.department());
        TowerData.Tower tower = TowerService.towerOf(player, d);
        if (dept == null || tower == null) return;
        tower.budgets.merge(dept.id, 1, Integer::sum);
        TowerData.get(TowerService.towerLevel(player, d)).setDirty();
        player.sendSystemMessage(Component.translatable("middlemanagement.department.budget_up", dept.title(), budget(tower, dept))
                .withStyle(ChatFormatting.GRAY));
    }

    /** Credits start at Level 4, and so does skimming. */
    public static final int EMBEZZLE_LEVEL = 4;

    /** What one budget point is worth to a creative accountant: half an assignment at your level. */
    public static long embezzlePay(int level) {
        return CareerLevels.taskPay(level) / 2;
    }

    /**
     * Moves the whole of your department's budget at your branch into your own credit account. The budget is shared,
     * so whoever gets there first gets all of it. Nobody is fired. The company simply notices.
     */
    public static int embezzle(ServerPlayer player) {
        CareerData d = CareerService.get(player);
        Department dept = of(d);
        TowerData.Tower tower = TowerService.towerOf(player, d);
        int points = dept == null || tower == null ? 0 : budget(tower, dept);
        if (!d.hired || d.level < EMBEZZLE_LEVEL || points <= 0) {
            player.sendSystemMessage(Component.translatable("middlemanagement.department.embezzle.nothing").withStyle(ChatFormatting.GRAY));
            return 0;
        }
        long pay = points * embezzlePay(d.level);
        tower.budgets.remove(dept.id);
        TowerData.get(TowerService.towerLevel(player, d)).setDirty();
        d.credits += pay;
        player.sendSystemMessage(Component.translatable("middlemanagement.department.embezzle.done", points, dept.title(), String.format("%,d CR", pay))
                .withStyle(ChatFormatting.DARK_RED));
        CareerService.sync(player);
        return 1;
    }

    public static int budget(TowerData.Tower tower, Department dept) {
        return tower.budgets.getOrDefault(dept.id, 0);
    }

    // ---------------------------------------------------------------- perks

    /** Spare module price for this employee (R&amp;D pays less). */
    public static long modulePrice(CareerData d, long base) {
        return of(d) == Department.RD ? base * RD_MODULE_PERCENT / 100 : base;
    }

    /** Guard Contract price for this employee (Security pays less). */
    public static long contractPrice(CareerData d, long base) {
        return of(d) == Department.SECURITY ? base * SECURITY_CONTRACT_PERCENT / 100 : base;
    }

    /** Logistics rides public Transit Pads free. */
    public static boolean freePads(ServerPlayer player) {
        return in(player, Department.LOGISTICS);
    }

    /** Whether this tick of driving burns no fuel: every 4th one for a Logistics driver. */
    public static boolean freeFuelTick(@Nullable Entity driver, int tick) {
        return driver instanceof ServerPlayer sp && tick % LOGISTICS_FREE_TICK == 0 && in(sp, Department.LOGISTICS);
    }

    /** How much more a goop farm at {@code pos} holds: a quarter more with a Facilities employee nearby. */
    public static double farmCapFactor(ServerLevel level, BlockPos pos) {
        for (ServerPlayer p : level.players()) {
            if (p.blockPosition().distSqr(pos) <= (double) FACILITIES_RANGE * FACILITIES_RANGE && in(p, Department.FACILITIES)) {
                return FACILITIES_FARM_PERCENT / 100.0;
            }
        }
        return 1.0;
    }

    /** R&amp;D's bounty for filing a new scan. Returns the credits paid. */
    public static long onScan(ServerPlayer player) {
        CareerData d = CareerService.get(player);
        if (of(d) != Department.RD) return 0;
        long today = com.middlemanagement.util.Days.gameDay(player.server);
        if (d.extras.getLong("rdBountyDay") != today) {
            d.extras.putLong("rdBountyDay", today);
            d.extras.putInt("rdBounties", 0);
        }
        int n = d.extras.getInt("rdBounties");
        if (n >= RD_BOUNTIES_PER_DAY) return 0;
        long pay = CareerLevels.taskPay(d.level) * RD_SCAN_BOUNTY_PERCENT / 100;
        if (pay <= 0) return 0;
        d.extras.putInt("rdBounties", n + 1);
        d.credits += pay;
        player.sendSystemMessage(Component.translatable("middlemanagement.department.rd.bounty", String.format("%,d", pay)).withStyle(ChatFormatting.GRAY));
        return pay;
    }

    /** Whether {@code pos} is on company grounds: within {@link #GROUNDS_RADIUS} blocks of a tower's middle. */
    public static boolean onGrounds(ServerLevel level, BlockPos pos) {
        for (TowerData.Tower t : TowerData.get(level).towers().values()) {
            BlockPos c = t.center();
            double dx = c.getX() - pos.getX(), dz = c.getZ() - pos.getZ();
            if (dx * dx + dz * dz <= (double) GROUNDS_RADIUS * GROUNDS_RADIUS) return true;
        }
        return false;
    }

    /** Security's bounty: a hostile killed on company grounds. Returns the credits paid. */
    public static long securityBounty(ServerPlayer player, Entity dead) {
        CareerData d = CareerService.get(player);
        if (of(d) != Department.SECURITY || !(dead instanceof Enemy) || !onGrounds(player.serverLevel(), dead.blockPosition())) return 0;
        long today = com.middlemanagement.util.Days.gameDay(player.server);
        if (d.extras.getLong(BOUNTY_DAY) != today) {
            d.extras.putLong(BOUNTY_DAY, today);
            d.extras.putInt(BOUNTIES, 0);
        }
        int n = d.extras.getInt(BOUNTIES);
        if (n >= SECURITY_BOUNTIES_PER_DAY) return 0;
        long pay = CareerLevels.taskPay(d.level) / SECURITY_BOUNTY_DIVISOR;
        if (pay <= 0) return 0;
        d.extras.putInt(BOUNTIES, n + 1);
        d.credits += pay;
        player.displayClientMessage(Component.translatable("middlemanagement.department.security.bounty", String.format("%,d", pay))
                .withStyle(ChatFormatting.GRAY), true);
        return pay;
    }

    @SubscribeEvent
    static void onDeath(LivingDeathEvent event) {
        if (event.getEntity().level().isClientSide()) return;
        if (event.getSource().getEntity() instanceof ServerPlayer player) securityBounty(player, event.getEntity());
    }
}
