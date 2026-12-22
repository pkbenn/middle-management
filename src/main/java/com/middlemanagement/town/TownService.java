package com.middlemanagement.town;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.OfficeConfig;
import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerLevels;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.npc.GuardEntity;
import com.middlemanagement.outreach.TerritoryData;
import com.middlemanagement.outreach.Villages;
import com.middlemanagement.registry.ModBlocks;
import com.middlemanagement.util.Days;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.TradeWithVillagerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Round 20: villages worth taking over. Every village a player walks into (whatever mod made it) is remembered by its
 * bell and gets a market stall with a Stallkeeper. A partner village also gets a full market with three new jobs, then
 * the company's crews put up a new building every few days (houses with beds and job sites, gardens, a well, lamp
 * posts) while the village is doing well. Every village has a prosperity score from its people, its trade with
 * players, its defenders, its market and buildings, less any goop grass at the fence. It decides how the village
 * talks, whether caravans set out from it, how fast a partner village grows, and the daily dividend its partner gets.
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class TownService {
    private TownService() {}

    public static final String CONTRACTOR_TAG = "middlemanagement_contractor";
    /** How close a player must be for a village's work to go on. */
    public static final int NEAR = 96;
    /** Market stall goes this far from the bell; growth buildings this far. */
    public static final int STALL_MIN = 5, STALL_MAX = 18, GROW_MIN = 12, GROW_MAX = 40;
    /** Blocks the crew puts down each half second. */
    public static final int BLOCKS_PER_STEP = 3;
    /** Prosperity tiers: struggling below 25, steady, thriving from 50, grand from 75. */
    public static final int STEADY = 25, THRIVING = 50, GRAND = 75;
    private static final Map<Integer, Long> LAST_SCORED = new HashMap<>();

    /** Minecraft days between dividends. */
    public static final int DIVIDEND_DAYS = 2;

    /**
     * Most that all of a partner's villages together pay in one real day, in percent of a task's pay: three tasks, or one
     * for each thriving village past that, up to eight.
     */
    public static long dividendCap(int thriving) {
        return 100L * Math.max(3, Math.min(8, thriving));
    }

    public static int tier(int prosperity) {
        return prosperity >= GRAND ? 3 : prosperity >= THRIVING ? 2 : prosperity >= STEADY ? 1 : 0;
    }

    /** Percent of one task's pay a partner gets each day from a village at this tier. */
    public static int dividendPercent(int tier) {
        return switch (tier) {
            case 1 -> 5;
            case 2 -> 10;
            case 3 -> 20;
            default -> 0;
        };
    }

    // ------------------------------------------------------------------ ticking

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server instanceof net.minecraft.gametest.framework.GameTestServer) return;
        int t = server.getTickCount();
        if (t % 10 == 3) stepBuilds(server);
        if (t % 100 == 53) discover(server);
        if (t % 100 == 71) upkeep(server);
        if (t % 400 == 117) payDividends(server);
    }

    /** Finds villages near players and remembers them, and makes sure every partner village is on the list. */
    static void discover(MinecraftServer server) {
        TownData data = TownData.get(server);
        long day = Days.gameDay(server);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.isSpectator()) continue;
            ServerLevel level = player.serverLevel();
            BlockPos bell = Villages.bell(level, player.blockPosition());
            if (bell == null || data.townAt(level.dimension(), bell) != null) continue;
            if (villagers(level, bell).size() < 2) continue;
            data.addTown(level.dimension(), bell, day);
        }
        for (TerritoryData.Village v : TerritoryData.get(server).villages) {
            if (data.townAt(v.dim, v.bell) == null) data.addTown(v.dim, v.bell, day);
        }
    }

    /** True if a player is close enough for a village's work to go on. */
    @Nullable
    static ServerLevel active(MinecraftServer server, TownData.Town town) {
        ServerLevel level = server.getLevel(town.dim);
        if (level == null || !level.isLoaded(town.bell)) return null;
        if (level.getNearestPlayer(town.bell.getX(), town.bell.getY(), town.bell.getZ(), NEAR, false) == null) return null;
        return level;
    }

    static void upkeep(MinecraftServer server) {
        TownData data = TownData.get(server);
        long day = Days.gameDay(server);
        for (TownData.Town town : List.copyOf(data.towns)) {
            ServerLevel level = active(server, town);
            if (level == null) continue;
            if (!level.getBlockState(town.bell).is(net.minecraft.world.level.block.Blocks.BELL)
                    && Villages.bell(level, town.bell) == null && town.partner(server) == null) {
                data.removeTown(town);   // the bell's gone and nobody's partnered here: no village any more
                continue;
            }
            if (OfficeConfig.villageMarkets() && town.stall == null && town.stallTries < 20) {
                buildStall(level, data, town, level.getRandom());
            }
            Long last = LAST_SCORED.get(town.id);
            if (last == null || server.getTickCount() - last >= 600) {
                score(level, data, town);
                LAST_SCORED.put(town.id, (long) server.getTickCount());
            }
            if (town.build == null && OfficeConfig.villageGrowth()) startNext(level, data, town, day);
            RequestService.refresh(server, data, town, level.getRandom());
            TownWatch.upkeep(level, town);
            if (town.build == null) dismissContractors(level, town);
        }
    }

    // ------------------------------------------------------------------ the stall

    /** Puts up the market stall right away and makes sure someone is there to run it. Returns true if it went up. */
    public static boolean buildStall(ServerLevel level, TownData data, TownData.Town town, RandomSource random) {
        Builds.Site site = Builds.findSite(level, town.bell, Builds.STALL, STALL_MIN, STALL_MAX, random, 40);
        if (site == null) {
            town.stallTries++;
            data.setDirty();
            return false;
        }
        String palette = Builds.palette(level, town.bell);
        for (Builds.Place p : Builds.plan(Builds.STALL, site.origin(), site.facing(), palette, town.bell.asLong())) place(level, p);
        town.stall = site.origin().immutable();
        data.setDirty();
        BlockPos stand = site.origin().relative(site.facing().getClockWise()).relative(site.facing().getOpposite());
        int wanted = MarketProfessions.chamber() != null ? 2 : 1;   // a Stallkeeper, and a Mekanism Trader when there's a chamber
        for (int i = unemployed(level, town.bell); i < wanted; i++) spawnVillager(level, stand);
        return true;
    }

    // ------------------------------------------------------------------ crews

    /** Starts the next building in a partner village if it's due: the market first, then the growth list. */
    static void startNext(ServerLevel level, TownData data, TownData.Town town, long day) {
        if (!town.isPartner(level.getServer())) return;
        String kind;
        if (!town.market) {
            // Round 21: the market square needs flat ground 13 by 11; after 30 tries with nothing that big, the old hall.
            kind = town.extra.getInt("marketTries") >= 30 ? Builds.HALL : Builds.MARKET;
        } else {
            if (town.grown >= OfficeConfig.growthMax() || town.prosperity < STEADY) return;
            if (town.lastBuilt >= 0 && day - town.lastBuilt < OfficeConfig.growthDays()) return;
            kind = Builds.GROWTH.get(town.grown % Builds.GROWTH.size());
        }
        if (start(level, data, town, kind, level.getRandom()) == null && kind.equals(Builds.MARKET)) {
            town.extra.putInt("marketTries", town.extra.getInt("marketTries") + 1);
            data.setDirty();
        }
    }

    /** Picks a site and starts building {@code kind}. Returns the build, or null if nothing fit. */
    @Nullable
    public static TownData.Build start(ServerLevel level, TownData data, TownData.Town town, String kind, RandomSource random) {
        boolean market = kind.equals(Builds.MARKET) || kind.equals(Builds.HALL);
        int min = market ? 6 : GROW_MIN;
        int max = market ? 26 : GROW_MAX;
        Builds.Site site = Builds.findSite(level, town.bell, kind, min, max, random, 60);
        if (site == null) return null;
        TownData.Build b = new TownData.Build();
        b.kind = kind;
        b.origin = site.origin().immutable();
        b.facing = site.facing();
        b.palette = Builds.palette(level, town.bell);
        town.build = b;
        data.setDirty();
        return b;
    }

    static long seed(TownData.Town town) {
        return town.bell.asLong() * 31 + town.grown * 7L + town.id;
    }

    static void stepBuilds(MinecraftServer server) {
        TownData data = TownData.get(server);
        for (TownData.Town town : data.towns) {
            if (town.build == null) continue;
            ServerLevel level = active(server, town);
            if (level == null || !level.isLoaded(town.build.origin)) continue;
            step(level, data, town, BLOCKS_PER_STEP);
        }
    }

    /** Puts down the next {@code n} blocks of the building under way. Returns true once it's finished. */
    public static boolean step(ServerLevel level, TownData data, TownData.Town town, int n) {
        TownData.Build b = town.build;
        if (b == null) return true;
        List<Builds.Place> plan = Builds.plan(b.kind, b.origin, b.facing, b.palette, seed(town));
        contractor(level, town, b);
        for (int i = 0; i < n && b.placed < plan.size(); i++) {
            Builds.Place p = plan.get(b.placed++);
            if (place(level, p) && i == 0 && level.getRandom().nextInt(3) == 0) {
                BlockState s = p.state();
                level.playSound(null, p.pos(), s.getSoundType().getPlaceSound(), SoundSource.BLOCKS, 0.7F, 0.9F);
            }
        }
        data.setDirty();
        if (b.placed < plan.size()) return false;
        finish(level, data, town, b);
        return true;
    }

    static boolean place(ServerLevel level, Builds.Place p) {
        BlockState now = level.getBlockState(p.pos());
        if (p.fill() && (!now.canBeReplaced() && level.getFluidState(p.pos()).isEmpty())) return false;
        if (now.equals(p.state())) return false;
        if (now.is(net.minecraft.world.level.block.Blocks.BELL) || now.hasBlockEntity() && !p.state().isAir() && now.getBlock() != p.state().getBlock()) {
            return false;   // never knock out a bell or someone's chest
        }
        level.setBlock(p.pos(), p.state(), 3);
        return true;
    }

    static void finish(ServerLevel level, TownData data, TownData.Town town, TownData.Build b) {
        MinecraftServer server = level.getServer();
        long day = Days.gameDay(server);
        town.build = null;
        town.lastBuilt = day;
        if (b.kind.equals(Builds.MARKET) || b.kind.equals(Builds.HALL)) {
            town.market = true;
            town.marketAt = b.origin.immutable();
            town.marketFacing = b.facing;
            BlockPos front = b.kind.equals(Builds.MARKET) ? Builds.squareEntrance(b.origin, b.facing)
                    : b.origin.relative(b.facing.getClockWise(), 4).relative(b.facing.getOpposite(), 3);
            int jobs = MarketProfessions.chamber() != null ? 4 : 3;
            for (int i = 0; i < jobs; i++) spawnVillager(level, front);
        } else {
            town.grown++;
        }
        data.setDirty();
        dismissContractors(level, town);
        level.playSound(null, b.origin, SoundEvents.VILLAGER_CELEBRATE, SoundSource.NEUTRAL, 1.0F, 1.0F);
        Component msg = Component.translatable("middlemanagement.town.built",
                Component.translatable("middlemanagement.town.kind." + b.kind), town.name(server)).withStyle(ChatFormatting.AQUA);
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(b.origin.getX(), b.origin.getY(), b.origin.getZ()) <= 80 * 80) p.sendSystemMessage(msg);
        }
    }

    /** The company contractor standing by the site while a building goes up. */
    static void contractor(ServerLevel level, TownData.Town town, TownData.Build b) {
        if (b.contractor != null && level.getEntity(b.contractor) != null) return;
        BlockPos at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, b.origin.relative(b.facing, 2));
        Villager v = EntityType.VILLAGER.create(level);
        if (v == null) return;
        v.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, b.facing.getOpposite().toYRot(), 0);
        v.setVillagerData(v.getVillagerData().setProfession(VillagerProfession.MASON).setLevel(5));
        v.setCustomName(Component.translatable("middlemanagement.town.contractor"));
        v.setCustomNameVisible(true);
        v.setNoAi(true);
        v.setInvulnerable(true);
        v.setPersistenceRequired();
        v.addTag(CONTRACTOR_TAG);
        level.addFreshEntity(v);
        b.contractor = v.getUUID();
    }

    static void dismissContractors(ServerLevel level, TownData.Town town) {
        AABB area = new AABB(town.bell).inflate(GROW_MAX + 16, 24, GROW_MAX + 16);
        for (Villager v : level.getEntitiesOfClass(Villager.class, area, e -> e.getTags().contains(CONTRACTOR_TAG))) {
            if (town.build != null && v.getUUID().equals(town.build.contractor)) continue;
            v.discard();
        }
    }

    public static boolean isContractor(Entity e) {
        return e.getTags().contains(CONTRACTOR_TAG);
    }

    /** A new villager, no job yet, standing at {@code at} (under a roof is fine). */
    static void spawnVillager(ServerLevel level, BlockPos at) {
        Villager v = EntityType.VILLAGER.create(level);
        if (v == null) return;
        v.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, level.random.nextFloat() * 360F, 0);
        v.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.EVENT, null);
        v.setVillagerData(v.getVillagerData().setProfession(VillagerProfession.NONE));
        level.addFreshEntity(v);
    }

    // ------------------------------------------------------------------ prosperity

    static List<Villager> villagers(ServerLevel level, BlockPos bell) {
        AABB area = new AABB(bell).inflate(Villages.RADIUS, 24, Villages.RADIUS);
        return level.getEntitiesOfClass(Villager.class, area, v -> v.isAlive() && !isContractor(v));
    }

    static int unemployed(ServerLevel level, BlockPos bell) {
        int n = 0;
        for (Villager v : villagers(level, bell)) {
            if (!v.isBaby() && v.getVillagerData().getProfession() == VillagerProfession.NONE) n++;
        }
        return n;
    }

    /** Works out a village's prosperity from what's there right now. Public for the game tests. */
    public static int score(ServerLevel level, TownData data, TownData.Town town) {
        long today = Days.gameDay(level.getServer());
        int people = villagers(level, town.bell).size();
        AABB area = new AABB(town.bell).inflate(Villages.RADIUS, 24, Villages.RADIUS);
        int defenders = level.getEntitiesOfClass(IronGolem.class, area, Entity::isAlive).size()
                + level.getEntitiesOfClass(GuardEntity.class, area, Entity::isAlive).size();
        town.population = Math.min(30, people * 2);
        int trade = Math.min(30, town.tradesThisWeek(today) / 2);
        town.safety = Math.min(15, defenders * 5);
        int built = Math.min(25, (town.stall != null ? 4 : 0) + (town.market ? 8 : 0) + Math.min(13, town.grown * 2));
        town.goop = goopPenalty(level, town.bell);
        town.prosperity = Math.max(0, Math.min(100, town.population + trade + town.safety + built - town.goop));
        data.setDirty();
        return town.prosperity;
    }

    /** Up to 40 off for goop grass round the village: about 2 points for every 1% of the ground it covers within 16 blocks. */
    public static int goopPenalty(ServerLevel level, BlockPos bell) {
        int n = 0, total = 0;
        for (int dx = -16; dx <= 16; dx += 2) {
            for (int dz = -16; dz <= 16; dz += 2) {
                int x = bell.getX() + dx, z = bell.getZ() + dz;
                BlockPos top = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1, z);
                total++;
                if (level.getBlockState(top).is(ModBlocks.GOOP_GRASS.get())) n++;
            }
        }
        return total == 0 ? 0 : Math.min(40, Math.round(n * 200F / total));
    }

    @SubscribeEvent
    static void onTrade(TradeWithVillagerEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        Entity v = event.getAbstractVillager();
        TownData data = TownData.get(player.server);
        TownData.Town town = data.townAt(v.level().dimension(), v.blockPosition());
        if (town == null) return;
        town.addTrade(Days.gameDay(player.server), 1, false);
        data.setDirty();
    }

    // ------------------------------------------------------------------ dividends

    /** How much of {@code owed} (percent of a task's pay) today's {@code cap} still lets through; counts it as paid. */
    public static long takeShare(CareerData career, long owed, long cap) {
        long today = Days.realDay();
        if (career.extras.getLong("dividendDay") != today) {
            career.extras.putLong("dividendDay", today);
            career.extras.putLong("dividendPercent", 0);
        }
        long paid = career.extras.getLong("dividendPercent");
        long share = Math.max(0, Math.min(owed, cap - paid));
        career.extras.putLong("dividendPercent", paid + share);
        return share;
    }

    /**
     * Every {@link #DIVIDEND_DAYS} Minecraft days, each partner village owes the player who signed it a share of one task's pay by its tier
     * (5%, 10% or 20% a day). It's paid when they're online; up to a week of it waits for them.
     */
    static void payDividends(MinecraftServer server) {
        if (!OfficeConfig.villageDividends()) return;
        TownData data = TownData.get(server);
        long day = Days.gameDay(server);
        for (TownData.Town town : data.towns) {
            TerritoryData.Village v = town.partner(server);
            if (v == null || v.liberated || v.by == null) continue;
            if (town.dividendDay + DIVIDEND_DAYS <= day) {
                town.dividendDay = day;
                town.owed = Math.min(7L * 20, town.owed + DIVIDEND_DAYS * dividendPercent(tier(town.prosperity)));
                data.setDirty();
            }
            ServerPlayer owner = server.getPlayerList().getPlayer(v.by);
            if (owner != null && town.owed > 0) {
                CareerData career = CareerService.get(owner);
                if (!career.hired) continue;
                long share = takeShare(career, town.owed, dividendCap((int) data.towns.stream().filter(o -> {
                    TerritoryData.Village p = o.partner(server);
                    return p != null && !p.liberated && v.by.equals(p.by) && tier(o.prosperity) >= 2;
                }).count()));
                if (share <= 0) continue;
                long pay = CareerLevels.taskPay(career.level) * share / 100;
                town.owed -= share;
                data.setDirty();
                if (pay <= 0) continue;
                career.credits += pay;
                CareerService.sync(owner);
                owner.sendSystemMessage(Component.translatable("middlemanagement.town.dividend", town.name(server), pay)
                        .withStyle(ChatFormatting.AQUA));
            }
        }
    }

    // ------------------------------------------------------------------ for remarks

    /** The village {@code pos} belongs to, if a player has found it. */
    @Nullable
    public static TownData.Town townAt(ServerLevel level, BlockPos pos) {
        return TownData.get(level.getServer()).townAt(level.dimension(), pos);
    }

    public static boolean partnerOf(TownData.Town town, ServerLevel level) {
        return town.isPartner(level.getServer());
    }
}
