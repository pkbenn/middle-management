package com.middlemanagement.office;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.OfficeConfig;
import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerLevels;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.ending.BrianEntity;
import com.middlemanagement.ending.LivingGoopEntity;
import com.middlemanagement.ending.TakeoverService;
import com.middlemanagement.npc.EmployeeEntity;
import com.middlemanagement.registry.ModBlocks;
import com.middlemanagement.registry.ModEntities;
import com.middlemanagement.registry.ModItems;
import com.middlemanagement.worldgen.TowerData;
import com.middlemanagement.worldgen.TowerLayout;
import com.middlemanagement.worldgen.TowerService;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Office incidents (round 18). About once every one to two Minecraft days per tower ({@code incidents.minDays} to
 * {@code incidents.maxDays}, a quarter sooner once the goop is spreading), during office hours and only when an
 * employee is in or near the tower, the PA announces one of:
 * <ul>
 *   <li>a containment breach: three to five small living goop loose on one floor; clear them in 3 minutes and everyone
 *       who hit one is paid, otherwise they slip into the vents and leave Goop Residue behind;</li>
 *   <li>a fire drill: everyone inside has 60 seconds to reach the front steps;</li>
 *   <li>a surprise audit: an Auditor at reception for 5 minutes asks each employee three questions;</li>
 *   <li>an interoffice package at reception for someone at the tower, to be handed over within 5 minutes.</li>
 * </ul>
 * Rewards are a quarter of one assignment's pay (a third for the package), or Company Goop before credits unlock.
 * One incident at a time per tower, never while Herobrine is around. Nothing here is saved: a restart ends an incident
 * and the next one is scheduled afresh.
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class IncidentService {
    private IncidentService() {}

    public enum Kind {
        BREACH, DRILL, AUDIT, PACKAGE;

        public String id() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    public static final int TICK = 20;
    public static final double NEAR = 48;
    public static final int BREACH_TICKS = 3 * 60 * 20, DRILL_TICKS = 60 * 20, AUDIT_TICKS = 5 * 60 * 20, PACKAGE_TICKS = 5 * 60 * 20;
    public static final String BREACH_TAG = "middlemanagement_breach";
    public static final double REWARD = 0.25, PACKAGE_REWARD = 1.0 / 3.0;
    /** Where people gather for a fire drill: within this many blocks of the front steps. */
    public static final double ASSEMBLY_RADIUS = 4.5;

    public static final class Active {
        public final Kind kind;
        public final ResourceKey<Level> dim;
        public final BlockPos tower;
        public final long startedAt, endsAt;
        /** Breach: who hit a goop. Drill: who was inside when it started. Audit: who has been audited. */
        public final Set<UUID> helpers = new HashSet<>();
        public final Set<UUID> paid = new HashSet<>();
        public final List<UUID> goop = new ArrayList<>();
        public int floor;
        /** Round 18: whether this breach is in the R&amp;D Annex rather than the tower. */
        public boolean annex;
        @Nullable
        public UUID auditor;
        @Nullable
        public UUID packageTo;
        public boolean done;

        Active(Kind kind, ResourceKey<Level> dim, BlockPos tower, long now, int ticks) {
            this.kind = kind;
            this.dim = dim;
            this.tower = tower;
            this.startedAt = now;
            this.endsAt = now + ticks;
        }
    }

    private static final Map<String, Long> NEXT = new HashMap<>();
    private static final Map<String, Active> ACTIVE = new HashMap<>();

    private static String key(ResourceKey<Level> dim, BlockPos origin) {
        return dim.location() + "|" + origin.asLong();
    }

    @Nullable
    public static Active active(ServerLevel level, BlockPos towerOrigin) {
        return ACTIVE.get(key(level.dimension(), towerOrigin));
    }

    // ---------------------------------------------------------------- scheduling

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % TICK != 11) return;
        if (!ACTIVE.isEmpty()) {
            for (Active a : List.copyOf(ACTIVE.values())) {
                ServerLevel level = server.getLevel(a.dim);
                if (level == null) {
                    ACTIVE.remove(key(a.dim, a.tower));
                    continue;
                }
                tickActive(level, a);
            }
        }
        if (!OfficeConfig.incidents() || server.getTickCount() % (TICK * 5) != 11) return;
        for (ServerLevel level : server.getAllLevels()) {
            if (!EmployeeEntity.officeHours(level)) continue;
            long now = level.getGameTime();
            for (TowerData.Tower tower : TowerService.towers(level)) {
                String k = key(level.dimension(), tower.origin);
                if (ACTIVE.containsKey(k)) continue;
                Long next = NEXT.get(k);
                if (next == null) {
                    NEXT.put(k, now + interval(server, level.random));
                    continue;
                }
                if (now < next || bossAround(level, tower)) continue;
                // Waits until nobody here has had a surprise lately, from us or any other mod.
                List<ServerPlayer> around = employeesAround(level, tower);
                if (around.isEmpty() || !around.stream().allMatch(com.middlemanagement.util.Surprises::due)) continue;
                Kind kind = pick(level, tower, level.random);
                if (start(level, tower, kind) == null) continue;
                around.forEach(com.middlemanagement.util.Surprises::note);
                NEXT.put(k, now + interval(server, level.random));
            }
        }
    }

    /** Ticks until a tower's next incident: one to two days by default, a quarter sooner once the goop is spreading. */
    static long interval(MinecraftServer server, RandomSource random) {
        double min = OfficeConfig.incidentMinDays(), max = Math.max(min, OfficeConfig.incidentMaxDays());
        double days = min + random.nextDouble() * (max - min);
        if (TakeoverService.stage(server) >= TakeoverService.EXPANSION) days *= 0.75;
        return Math.max(1200L, Math.round(days * 24000));
    }

    static Kind pick(ServerLevel level, TowerData.Tower tower, RandomSource random) {
        boolean late = TakeoverService.stage(level.getServer()) >= TakeoverService.EXPANSION;
        int breach = late ? 5 : 3, drill = 2, audit = 2, pkg = packageRecipient(level, tower, null, random) != null ? 2 : 0;
        int roll = random.nextInt(breach + drill + audit + pkg);
        if (roll < breach) return Kind.BREACH;
        if ((roll -= breach) < drill) return Kind.DRILL;
        if ((roll -= drill) < audit) return Kind.AUDIT;
        return Kind.PACKAGE;
    }

    public static List<ServerPlayer> employeesAround(ServerLevel level, TowerData.Tower tower) {
        AABB box = new AABB(tower.center()).inflate(TowerLayout.SIZE / 2.0 + NEAR, 96, TowerLayout.SIZE / 2.0 + NEAR);
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : level.players()) {
            if (!p.isSpectator() && box.contains(p.position()) && TowerService.isEmployee(p)) out.add(p);
        }
        return out;
    }

    static boolean bossAround(ServerLevel level, TowerData.Tower tower) {
        return !level.getEntitiesOfClass(BrianEntity.class, new AABB(tower.center()).inflate(192)).isEmpty();
    }

    // ---------------------------------------------------------------- starting

    /** Starts {@code kind} at {@code tower} now. Returns the incident, or null if it couldn't start (nobody to involve). */
    @Nullable
    public static Active start(ServerLevel level, TowerData.Tower tower, Kind kind) {
        String k = key(level.dimension(), tower.origin);
        Active old = ACTIVE.remove(k);
        if (old != null) cleanUp(level, old);
        long now = level.getGameTime();
        RandomSource random = level.random;
        Active a;
        switch (kind) {
            case BREACH -> {
                a = new Active(kind, level.dimension(), tower.origin, now, BREACH_TICKS);
                // Round 18: once the R&D Annex is open, specimens get out there instead.
                a.annex = com.middlemanagement.department.AnnexService.done(tower);
                a.floor = a.annex ? 1 + random.nextInt(2) : tower.builtFloors >= 2 ? 2 + random.nextInt(tower.builtFloors - 1) : 1;
                List<BlockPos> spots = breachSpots(level, tower, a, 3 + random.nextInt(3), random);
                if (spots.isEmpty()) return null;
                a.goop.addAll(spawnBreach(level, spots));
                announce(level, tower, Component.translatable(late(level, a.annex ? "middlemanagement.incident.breach.annex"
                        : "middlemanagement.incident.breach.start"), a.floor));
            }
            case DRILL -> {
                a = new Active(kind, level.dimension(), tower.origin, now, DRILL_TICKS);
                for (ServerPlayer p : employeesAround(level, tower)) {
                    if (tower.contains(p.blockPosition())) a.helpers.add(p.getUUID());
                }
                if (a.helpers.isEmpty()) return null;
                announce(level, tower, Component.translatable(late(level, "middlemanagement.incident.drill.start")));
                for (ServerPlayer p : employeesAround(level, tower)) {
                    p.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("middlemanagement.incident.drill.title")
                            .withStyle(ChatFormatting.RED)));
                    p.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("middlemanagement.incident.drill.subtitle")));
                }
            }
            case AUDIT -> {
                a = new Active(kind, level.dimension(), tower.origin, now, AUDIT_TICKS);
                AuditorEntity auditor = ModEntities.AUDITOR.get().create(level);
                if (auditor == null) return null;
                auditor.post(auditorPost(level, tower), 0.0F, a.endsAt);
                level.addFreshEntity(auditor);
                a.auditor = auditor.getUUID();
                announce(level, tower, Component.translatable(late(level, "middlemanagement.incident.audit.start")));
            }
            case PACKAGE -> {
                a = new Active(kind, level.dimension(), tower.origin, now, PACKAGE_TICKS);
                Recipient to = packageRecipient(level, tower, null, random);
                if (to == null) return null;
                a.packageTo = to.id();
                BlockPos drop = tower.origin.offset(TowerLayout.TERMINAL.getX(), 1, TowerLayout.TERMINAL.getZ() + 2);
                ItemEntity item = new ItemEntity(level, drop.getX() + 0.5, drop.getY() + 0.2, drop.getZ() + 0.5,
                        InterofficePackageItem.addressed(to.id(), to.name(), a.endsAt));
                item.setDeltaMovement(0, 0, 0);
                item.setNoPickUpDelay();
                level.addFreshEntity(item);
                announce(level, tower, Component.translatable(late(level, "middlemanagement.incident.package.start"), to.name()));
            }
            default -> {
                return null;
            }
        }
        ACTIVE.put(k, a);
        return a;
    }

    /** The upbeat variant of a PA line once the goop is spreading, if the lang file has one. */
    static String late(ServerLevel level, String key) {
        return TakeoverService.stage(level.getServer()) >= TakeoverService.EXPANSION ? key + ".late" : key;
    }

    /** Up to {@code count} standing spots on {@code floor}'s open office space (solid floor, two blocks of air). */
    static List<BlockPos> breachSpots(ServerLevel level, TowerData.Tower tower, Active a, int count, RandomSource random) {
        return a.annex ? com.middlemanagement.department.AnnexService.spots(level, tower, a.floor, count, random)
                : floorSpots(level, tower, a.floor, count, random);
    }

    public static List<BlockPos> floorSpots(ServerLevel level, TowerData.Tower tower, int floor, int count, RandomSource random) {
        List<BlockPos> out = new ArrayList<>();
        int y = tower.origin.getY() + TowerLayout.floorBaseY(floor) + 1;
        int maxZ = floor == 1 ? TowerLayout.SECURITY_Z - 1 : TowerLayout.SIZE - 3;
        for (int i = 0; i < count * 12 && out.size() < count; i++) {
            BlockPos p = tower.origin.offset(2 + random.nextInt(TowerLayout.SIZE - 4), 0, 2 + random.nextInt(maxZ - 1));
            p = new BlockPos(p.getX(), y, p.getZ());
            if (standable(level, p) && !out.contains(p)) out.add(p);
        }
        return out;
    }

    static boolean standable(ServerLevel level, BlockPos feet) {
        return level.getBlockState(feet.below()).isFaceSturdy(level, feet.below(), Direction.UP)
                && level.getBlockState(feet).getCollisionShape(level, feet).isEmpty()
                && level.getBlockState(feet.above()).getCollisionShape(level, feet.above()).isEmpty();
    }

    /** Small living goop, one at each spot, marked as escaped specimens. Returns their ids. */
    public static List<UUID> spawnBreach(ServerLevel level, List<BlockPos> spots) {
        List<UUID> out = new ArrayList<>();
        for (BlockPos p : spots) {
            LivingGoopEntity goop = ModEntities.LIVING_GOOP.get().create(level);
            if (goop == null) continue;
            goop.setSize(1, true);
            goop.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, level.random.nextFloat() * 360F, 0);
            goop.addTag(BREACH_TAG);
            goop.setPersistenceRequired();
            level.addFreshEntity(goop);
            out.add(goop.getUUID());
        }
        return out;
    }

    static BlockPos auditorPost(ServerLevel level, TowerData.Tower tower) {
        BlockPos base = tower.origin.offset(TowerLayout.TERMINAL.getX() - 3, 1, TowerLayout.TERMINAL.getZ() + 2);
        for (int dx = 0; dx < 6; dx++) {
            for (int dz = 0; dz < 4; dz++) {
                BlockPos p = base.offset(dx, 0, dz);
                if (standable(level, p)) return p;
            }
        }
        return base;
    }

    // ---------------------------------------------------------------- running

    static void tickActive(ServerLevel level, Active a) {
        long now = level.getGameTime();
        TowerData.Tower tower = TowerData.get(level).towers().get(a.tower);
        if (tower == null) {
            finish(level, a, null);
            return;
        }
        switch (a.kind) {
            case BREACH -> {
                if (breachLeft(level, a) == 0) {
                    for (UUID id : a.helpers) {
                        if (level.getServer().getPlayerList().getPlayer(id) instanceof ServerPlayer p) reward(p, REWARD, "breach");
                    }
                    announce(level, tower, Component.translatable("middlemanagement.incident.breach.cleared", a.helpers.size()));
                    finish(level, a, tower);
                } else if (now >= a.endsAt) {
                    int stains = 0;
                    for (UUID id : a.goop) {
                        Entity e = level.getEntity(id);
                        if (e != null && e.isAlive()) {
                            if (stain(level, e.blockPosition())) stains++;
                            e.discard();
                        }
                    }
                    for (BlockPos p : breachSpots(level, tower, a, 3, level.random)) {
                        if (stain(level, p)) stains++;
                    }
                    announce(level, tower, Component.translatable("middlemanagement.incident.breach.vents"));
                    finish(level, a, tower);
                }
            }
            case DRILL -> {
                if ((now - a.startedAt) % 40 < TICK) {
                    for (ServerPlayer p : employeesAround(level, tower)) {
                        level.playSound(null, p.blockPosition(), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 0.9F, 1.6F);
                    }
                }
                for (UUID id : a.helpers) {
                    if (a.paid.contains(id) || !(level.getServer().getPlayerList().getPlayer(id) instanceof ServerPlayer p)) continue;
                    if (p.level() == level && atAssembly(tower, p.position())) {
                        a.paid.add(id);
                        int secs = (int) ((now - a.startedAt) / 20);
                        p.sendSystemMessage(Component.translatable("middlemanagement.incident.drill.made_it", secs).withStyle(ChatFormatting.GREEN));
                        reward(p, REWARD, "drill");
                    }
                }
                if (now >= a.endsAt || a.paid.size() == a.helpers.size()) {
                    announce(level, tower, Component.translatable("middlemanagement.incident.drill.end", a.paid.size(), a.helpers.size()));
                    finish(level, a, tower);
                }
            }
            case AUDIT -> {
                if (now >= a.endsAt) {
                    announce(level, tower, Component.translatable("middlemanagement.incident.audit.end", a.helpers.size()));
                    finish(level, a, tower);
                }
            }
            case PACKAGE -> {
                if (a.done) {
                    finish(level, a, tower);
                } else if (now >= a.endsAt) {
                    announce(level, tower, Component.translatable("middlemanagement.incident.package.late"));
                    finish(level, a, tower);
                }
            }
        }
    }

    /** How many of a breach's escaped goop are still loose. */
    public static int breachLeft(ServerLevel level, Active a) {
        int left = 0;
        for (UUID id : a.goop) {
            Entity e = level.getEntity(id);
            if (e != null && e.isAlive()) left++;
        }
        return left;
    }

    /** Whether {@code pos} is at the fire drill's assembly point, the tower's front steps. */
    public static boolean atAssembly(TowerData.Tower tower, net.minecraft.world.phys.Vec3 pos) {
        BlockPos steps = tower.origin.offset(TowerLayout.FRONT_STEPS);
        double dx = pos.x - (steps.getX() + 0.5), dz = pos.z - (steps.getZ() + 0.5);
        return dx * dx + dz * dz <= ASSEMBLY_RADIUS * ASSEMBLY_RADIUS && Math.abs(pos.y - steps.getY()) <= 4;
    }

    /** Leaves Goop Residue at {@code feet} if there's floor under it and nothing in the way. Never replaces a block. */
    public static boolean stain(ServerLevel level, BlockPos feet) {
        if (!level.getBlockState(feet).isAir()) return false;
        if (!level.getBlockState(feet.below()).isFaceSturdy(level, feet.below(), Direction.UP)) return false;
        return level.setBlock(feet, ModBlocks.GOOP_RESIDUE.get().defaultBlockState(), net.minecraft.world.level.block.Block.UPDATE_ALL);
    }

    static void finish(ServerLevel level, Active a, @Nullable TowerData.Tower tower) {
        ACTIVE.remove(key(a.dim, a.tower));
        cleanUp(level, a);
    }

    static void cleanUp(ServerLevel level, Active a) {
        if (a.auditor != null && level.getEntity(a.auditor) instanceof AuditorEntity auditor) auditor.discard();
        SESSIONS.values().removeIf(s -> s.incident == a);
    }

    /** Ends whatever is happening at {@code tower}, quietly (admin command, tests). */
    public static boolean stop(ServerLevel level, BlockPos towerOrigin) {
        Active a = ACTIVE.remove(key(level.dimension(), towerOrigin));
        if (a == null) return false;
        for (UUID id : a.goop) {
            Entity e = level.getEntity(id);
            if (e != null) e.discard();
        }
        cleanUp(level, a);
        return true;
    }

    @SubscribeEvent
    static void onHurt(LivingIncomingDamageEvent event) {
        LivingEntity target = event.getEntity();
        if (ACTIVE.isEmpty() || !target.getTags().contains(BREACH_TAG) || !(event.getSource().getEntity() instanceof ServerPlayer p)) return;
        for (Active a : ACTIVE.values()) {
            if (a.kind == Kind.BREACH && a.goop.contains(target.getUUID())) a.helpers.add(p.getUUID());
        }
    }

    // ---------------------------------------------------------------- pay

    /**
     * Pays {@code player} a share of one assignment at their level, or Company Goop before credits unlock. Returns the
     * credits paid (0 when it paid in goop).
     */
    public static long reward(ServerPlayer player, double share, String why) {
        CareerData data = CareerService.get(player);
        long pay = Math.round(CareerLevels.taskPay(data.level) * share);
        if (pay > 0) {
            data.credits += pay;
            player.sendSystemMessage(Component.translatable("middlemanagement.incident.paid", pay,
                    Component.translatable("middlemanagement.incident.kind." + why)).withStyle(ChatFormatting.AQUA));
        } else {
            ItemStack goop = new ItemStack(ModItems.COMPANY_GOOP.get(), 2);
            if (!player.getInventory().add(goop)) player.drop(goop, false);
            player.sendSystemMessage(Component.translatable("middlemanagement.incident.paid_goop",
                    Component.translatable("middlemanagement.incident.kind." + why)).withStyle(ChatFormatting.AQUA));
        }
        CareerService.sync(player);
        return pay;
    }

    static void announce(ServerLevel level, TowerData.Tower tower, Component body) {
        MutableComponent line = Component.translatable("middlemanagement.incident.pa").withStyle(ChatFormatting.GOLD)
                .append(Component.literal(" ")).append(body.copy().withStyle(ChatFormatting.YELLOW));
        for (ServerPlayer p : employeesAround(level, tower)) p.sendSystemMessage(line);
    }

    // ---------------------------------------------------------------- the package

    public record Recipient(UUID id, String name) {}

    /** Who a package can be for: a coworker on the roster who's in today, or else another employee at the tower. */
    @Nullable
    public static Recipient packageRecipient(ServerLevel level, TowerData.Tower tower, @Nullable ServerPlayer not, RandomSource random) {
        Recipient coworker = CoworkerHooks.packageRecipient(level, tower, random);
        if (coworker != null) return coworker;
        List<ServerPlayer> around = employeesAround(level, tower);
        if (around.size() < 2) return null;
        ServerPlayer p = around.get(random.nextInt(around.size()));
        return p == not ? null : new Recipient(p.getUUID(), p.getGameProfile().getName());
    }

    /** {@code player} hands a package to {@code target}. Returns true if it was for them (and it's delivered). */
    public static boolean deliver(ServerPlayer player, ItemStack stack, LivingEntity target) {
        UUID to = InterofficePackageItem.recipient(stack);
        if (to == null) return false;
        if (!to.equals(target.getUUID())) {
            player.sendSystemMessage(Component.translatable("middlemanagement.incident.package.wrong",
                    InterofficePackageItem.recipientName(stack)).withStyle(ChatFormatting.GRAY));
            return false;
        }
        if (target == player) return false;
        stack.shrink(1);
        player.serverLevel().playSound(null, target.blockPosition(), SoundEvents.BUNDLE_DROP_CONTENTS, SoundSource.PLAYERS, 0.8F, 1.0F);
        reward(player, PACKAGE_REWARD, "package");
        if (target instanceof ServerPlayer other) {
            other.sendSystemMessage(Component.translatable("middlemanagement.incident.package.got", player.getDisplayName()).withStyle(ChatFormatting.GRAY));
        }
        CoworkerHooks.delivered(player, target);
        for (Active a : ACTIVE.values()) {
            if (a.kind == Kind.PACKAGE && to.equals(a.packageTo)) a.done = true;
        }
        return true;
    }

    // ---------------------------------------------------------------- the audit

    /** One audit question: its lang id, the lowest level that's expected to know it, and the right answer (1 to 3). */
    public record Question(String id, int minLevel, int answer) {}

    public static final List<Question> QUESTIONS = List.of(
            new Question("keycard", 1, 2), new Question("board", 1, 1), new Question("hours", 1, 1),
            new Question("cabinet", 1, 2), new Question("cafeteria", 1, 1), new Question("scanning", 4, 1),
            new Question("biodiversity", 4, 2), new Question("lawn", 4, 2));

    static final class Session {
        final Active incident;
        final List<Question> asked;
        int at, right;

        Session(Active incident, List<Question> asked) {
            this.incident = incident;
            this.asked = asked;
        }
    }

    private static final Map<UUID, Session> SESSIONS = new HashMap<>();

    /** Three questions a player at {@code level} is expected to know, shuffled. */
    public static List<Question> questionsFor(int level, RandomSource random) {
        List<Question> pool = new ArrayList<>(QUESTIONS.stream().filter(q -> q.minLevel() <= Math.max(1, level)).toList());
        java.util.Collections.shuffle(pool, new java.util.Random(random.nextLong()));
        return pool.subList(0, Math.min(3, pool.size()));
    }

    /** {@code player} talks to the auditor: starts their three questions, or repeats the current one. */
    public static void audit(ServerPlayer player, AuditorEntity auditor) {
        Active a = null;
        for (Active x : ACTIVE.values()) {
            if (x.kind == Kind.AUDIT && auditor.getUUID().equals(x.auditor)) a = x;
        }
        if (a == null || !TowerService.isEmployee(player)) {
            player.sendSystemMessage(Component.translatable("middlemanagement.incident.audit.not_you").withStyle(ChatFormatting.GRAY));
            return;
        }
        if (a.helpers.contains(player.getUUID())) {
            player.sendSystemMessage(Component.translatable("middlemanagement.incident.audit.done_already").withStyle(ChatFormatting.GRAY));
            return;
        }
        Session s = SESSIONS.get(player.getUUID());
        if (s == null || s.incident != a) {
            s = new Session(a, questionsFor(CareerService.get(player).level, player.getRandom()));
            SESSIONS.put(player.getUUID(), s);
            player.sendSystemMessage(Component.translatable("middlemanagement.incident.audit.hello").withStyle(ChatFormatting.GRAY));
        }
        ask(player, s);
    }

    static void ask(ServerPlayer player, Session s) {
        Question q = s.asked.get(s.at);
        String base = "middlemanagement.audit." + q.id();
        player.sendSystemMessage(Component.translatable("middlemanagement.incident.audit.question", s.at + 1, Component.translatable(base))
                .withStyle(ChatFormatting.WHITE));
        MutableComponent options = Component.empty();
        for (int i = 1; i <= 3; i++) {
            String cmd = "/company audit " + i;
            options.append(Component.literal("[" + (char) ('A' + i - 1) + "] ").withStyle(Style.EMPTY.withColor(ChatFormatting.AQUA)
                            .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, cmd))
                            .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal(cmd)))))
                    .append(Component.translatable(base + "." + i).withStyle(ChatFormatting.GRAY))
                    .append(Component.literal("   "));
        }
        player.sendSystemMessage(options);
    }

    /** {@code player} picks answer {@code choice} (1 to 3). Returns 1 if that was right, 0 if wrong, -1 if no audit is on. */
    public static int answer(ServerPlayer player, int choice) {
        Session s = SESSIONS.get(player.getUUID());
        if (s == null || !ACTIVE.containsValue(s.incident)) {
            SESSIONS.remove(player.getUUID());
            player.sendSystemMessage(Component.translatable("middlemanagement.incident.audit.none").withStyle(ChatFormatting.GRAY));
            return -1;
        }
        Question q = s.asked.get(s.at);
        boolean right = choice == q.answer();
        if (right) s.right++;
        s.at++;
        if (s.at < s.asked.size()) {
            ask(player, s);
        } else {
            SESSIONS.remove(player.getUUID());
            s.incident.helpers.add(player.getUUID());
            if (s.right == s.asked.size()) {
                player.sendSystemMessage(Component.translatable("middlemanagement.incident.audit.passed").withStyle(ChatFormatting.GREEN));
                reward(player, REWARD, "audit");
            } else {
                player.sendSystemMessage(Component.translatable("middlemanagement.incident.audit.noted", s.right, s.asked.size())
                        .withStyle(ChatFormatting.GRAY));
            }
        }
        return right ? 1 : 0;
    }

    /** For tests: start an audit session for {@code player} against {@code a} with set questions. */
    public static void auditForTests(ServerPlayer player, Active a, List<Question> questions) {
        SESSIONS.put(player.getUUID(), new Session(a, new ArrayList<>(questions)));
    }

    /** For tests: put an incident on file without starting anything. */
    public static Active fileForTests(ServerLevel level, BlockPos towerOrigin, Kind kind, int ticks) {
        Active a = new Active(kind, level.dimension(), towerOrigin, level.getGameTime(), ticks);
        ACTIVE.put(key(level.dimension(), towerOrigin), a);
        return a;
    }
}
