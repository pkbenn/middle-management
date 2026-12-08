package com.middlemanagement.outreach;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.OfficeConfig;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.ending.TakeoverData;
import com.middlemanagement.goopified.Goopified;
import com.middlemanagement.npc.GuardEntity;
import com.middlemanagement.registry.ModBlocks;
import com.middlemanagement.wildlife.Assimilated;
import com.middlemanagement.wildlife.GoopDrifterEntity;
import com.middlemanagement.wildlife.GoopNestBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.npc.Villager;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Round 19b (the person's ask, after Skyrim's townsfolk): villagers, mayors and guards remark on what's going on around
 * them and what you've done as you walk past. Each remark is picked from the topics that apply right now: how the
 * company is treating their village (friendly, watchful, the takeover's peacekeeping, or relief once Herobrine is
 * beaten and the company is under new leadership), being outside the company or freed from it, goop grass at the fence,
 * goopified monsters and goop livestock nearby, drifters at night, the posters, whether you work for the company, the
 * dragon, wither or warden you've killed, and news of other villages joining or throwing the company out. A player
 * hears at most one every {@code villages.remarkSeconds}; everyone within 12 blocks of the speaker hears it.
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class Remarks {
    private Remarks() {}

    /** How many lines each speaker has on each topic (keys middlemanagement.remark.SPEAKER.TOPIC.N). */
    public static final Map<String, Integer> LINES = Map.ofEntries(
            Map.entry("villager.friendly", 6),
            Map.entry("villager.watchful", 6),
            Map.entry("villager.peacekeepers", 8),
            Map.entry("villager.after", 6),
            Map.entry("mayor.friendly", 4),
            Map.entry("mayor.watchful", 4),
            Map.entry("mayor.peacekeepers", 6),
            Map.entry("mayor.after", 4),
            Map.entry("villager.outsider", 6),
            Map.entry("villager.outsider_takeover", 5),
            Map.entry("villager.liberated", 6),
            Map.entry("villager.goop_near", 6),
            Map.entry("villager.goopified", 5),
            Map.entry("villager.goop_animals", 5),
            Map.entry("villager.drifters", 4),
            Map.entry("villager.posters", 4),
            Map.entry("villager.employee_friendly", 4),
            Map.entry("villager.employee_wary", 5),
            Map.entry("villager.employee_after", 3),
            Map.entry("villager.deed_dragon", 3),
            Map.entry("villager.deed_wither", 2),
            Map.entry("villager.deed_warden", 2),
            Map.entry("villager.rumor_joined", 3),
            Map.entry("villager.rumor_liberated", 3),
            Map.entry("guard.friendly", 4),
            Map.entry("guard.watchful", 4),
            Map.entry("guard.peacekeepers", 5),
            Map.entry("guard.after", 4),
            Map.entry("guard.goopified", 3),
            Map.entry("guard.deed_dragon", 2),
            Map.entry("guard.deed_wither", 1),
            Map.entry("guard.deed_warden", 1),
            // Round 20: markets, prosperity, the crews, caravans, and news that travels.
            Map.entry("villager.prosperity_struggling", 4),
            Map.entry("villager.prosperity_steady", 3),
            Map.entry("villager.prosperity_thriving", 4),
            Map.entry("villager.prosperity_grand", 4),
            Map.entry("villager.stall", 3),
            Map.entry("villager.market", 4),
            Map.entry("villager.building", 4),
            Map.entry("villager.caravan_arrived", 3),
            Map.entry("villager.caravan_departed", 3),
            Map.entry("villager.job_stallkeeper", 3),
            Map.entry("villager.job_grocer", 3),
            Map.entry("villager.job_broker", 3),
            Map.entry("villager.job_mekanism_trader", 3),
            Map.entry("villager.news_dragon", 4),
            Map.entry("villager.news_wither", 3),
            Map.entry("villager.news_warden", 3),
            Map.entry("villager.news_elder_guardian", 3),
            Map.entry("villager.news_herobrine", 3),
            Map.entry("villager.news_management", 3),
            Map.entry("villager.news_caravan_lost", 3),
            Map.entry("guard.news_dragon", 2),
            Map.entry("guard.news_wither", 1),
            Map.entry("guard.news_warden", 1),
            Map.entry("guard.news_elder_guardian", 1),
            Map.entry("guard.news_herobrine", 2),
            Map.entry("guard.news_management", 2),
            Map.entry("guard.news_caravan_lost", 2),
            Map.entry("villager.market_day", 4),
            Map.entry("villager.festival_hero", 4),
            Map.entry("villager.festival_grand", 3),
            Map.entry("villager.requests", 3),
            Map.entry("guard.festival_hero", 2),
            Map.entry("villager.title_friend", 3),
            Map.entry("villager.title_trusted", 3),
            Map.entry("villager.title_hero", 3),
            Map.entry("villager.title_thane", 4),
            Map.entry("guard.title_thane", 3),
            Map.entry("villager.introduce", 4));
    private static final String[] TIERS = {"struggling", "steady", "thriving", "grand"};
    /** How close a speaker must be to start talking, and how far a remark carries. */
    public static final double REACH = 8, CARRY = 12;
    private static final Map<UUID, Long> NEXT = new HashMap<>();

    /** One topic a speaker could bring up: its line key (without the number), how likely, and a name to put in it. */
    public record Topic(String key, int weight, @Nullable String arg) {}

    @SubscribeEvent
    static void onTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % 20 != 13 || !OfficeConfig.villageChatter()) return;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.isSpectator()) continue;
            ServerLevel level = player.serverLevel();
            long now = level.getGameTime();
            Long next = NEXT.get(player.getUUID());
            if (next != null && now < next && next - now <= OfficeConfig.remarkSeconds() * 20L) continue;
            if (player.getRandom().nextInt(4) != 0) continue;
            LivingEntity speaker = speaker(level, player);
            if (speaker == null) continue;
            if (remark(level, speaker, player, player.getRandom()) != null) NEXT.put(player.getUUID(), now + OfficeConfig.remarkSeconds() * 20L);
        }
    }

    /** The closest villager or guard within {@link #REACH} blocks who can see {@code player} and isn't busy. */
    @Nullable
    static LivingEntity speaker(ServerLevel level, ServerPlayer player) {
        LivingEntity best = null;
        double bestD = REACH * REACH;
        for (Mob m : level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(REACH),
                e -> e.isAlive() && !e.isBaby() && !e.isSleeping() && (e instanceof Villager || e instanceof GuardEntity))) {
            if (m instanceof GuardEntity g && g.getTarget() != null) continue;
            double d = m.distanceToSqr(player);
            if (d < bestD && m.hasLineOfSight(player)) {
                bestD = d;
                best = m;
            }
        }
        return best;
    }

    /** {@code speaker} says something to {@code player} and everyone near. Returns the line, or null if it had nothing to say. */
    @Nullable
    public static Component remark(ServerLevel level, LivingEntity speaker, ServerPlayer player, RandomSource random) {
        List<Topic> topics = topics(level, speaker, player);
        int total = 0;
        for (Topic t : topics) total += t.weight();
        if (total <= 0) return null;
        int roll = random.nextInt(total);
        Topic pick = topics.get(0);
        for (Topic t : topics) {
            roll -= t.weight();
            if (roll < 0) {
                pick = t;
                break;
            }
        }
        Integer count = LINES.get(pick.key());
        if (count == null) return null;
        String key = "middlemanagement.remark." + pick.key() + "." + random.nextInt(count);
        Component said = pick.arg() == null ? Component.translatable(key) : Component.translatable(key, pick.arg());
        Component line = Component.translatable("middlemanagement.remark", speaker.getDisplayName(), said);
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(speaker) <= CARRY * CARRY) p.sendSystemMessage(line);
        }
        if (speaker instanceof Mob mob) mob.getLookControl().setLookAt(player, 30F, 30F);
        return line;
    }

    /** Everything {@code speaker} could bring up with {@code player} right now. Public for the game tests. */
    public static List<Topic> topics(ServerLevel level, LivingEntity speaker, ServerPlayer player) {
        List<Topic> out = new ArrayList<>();
        MinecraftServer server = level.getServer();
        TakeoverData data = TakeoverData.get(server);
        String tone = GuardDuty.tone(server);
        boolean guard = speaker instanceof GuardEntity;
        String who = guard ? "guard" : VillageService.isMayor(speaker) ? "mayor" : "villager";
        TerritoryData territory = TerritoryData.get(server);
        TerritoryData.Village home = homeOf(level, territory, speaker.blockPosition());
        boolean partner = home != null && !home.liberated;
        boolean employed = CareerService.get(player).hired;

        if (guard) {
            add(out, "guard." + tone, 4, null);
        } else if (partner) {
            add(out, who + "." + tone, 4, null);
            add(out, "villager." + tone, who.equals("mayor") ? 1 : 0, null);
            if (!PosterService.posters(level, home.bell).isEmpty()) add(out, "villager.posters", 1, null);
            if (employed) {
                String e = switch (tone) {
                    case "friendly" -> "villager.employee_friendly";
                    case "after" -> "villager.employee_after";
                    default -> "villager.employee_wary";
                };
                add(out, e, 2, null);
            }
        } else if (home != null) {
            add(out, "villager.liberated", 4, null);
        } else {
            add(out, data.active ? "villager.outsider_takeover" : "villager.outsider", 4, null);
        }

        String place = guard ? "guard." : "villager.";
        var near = speaker.getBoundingBox().inflate(24);
        if (!level.getEntitiesOfClass(Mob.class, near, e -> Goopified.is(e) && !Goopified.summoned(e)).isEmpty()) add(out, place + "goopified", 2, null);
        if (!guard) {
            if (goopGrassNear(level, speaker.blockPosition())) add(out, "villager.goop_near", 2, null);
            if (!level.getEntitiesOfClass(Animal.class, near, e -> e instanceof Assimilated.GoopAnimal).isEmpty()) add(out, "villager.goop_animals", 2, null);
            if (GoopNestBlock.night(level) && !level.getEntitiesOfClass(GoopDrifterEntity.class, speaker.getBoundingBox().inflate(32)).isEmpty()) {
                add(out, "villager.drifters", 2, null);
            }
            List<String> joined = new ArrayList<>(), freed = new ArrayList<>();
            for (TerritoryData.Village v : territory.villages) {
                if (v == home || v.name.isEmpty()) continue;
                (v.liberated ? freed : joined).add(v.name);
            }
            if (!joined.isEmpty() && !data.stalemate) add(out, "villager.rumor_joined", 1, joined.get(level.getRandom().nextInt(joined.size())));
            if (!freed.isEmpty()) add(out, "villager.rumor_liberated", 2, freed.get(level.getRandom().nextInt(freed.size())));
        }
        town(level, server, speaker, player, guard, place, out);
        if (killed(player, EntityType.ENDER_DRAGON)) add(out, place + "deed_dragon", 1, null);
        if (killed(player, EntityType.WITHER)) add(out, place + "deed_wither", 1, null);
        if (killed(player, EntityType.WARDEN)) add(out, place + "deed_warden", 1, null);
        return out;
    }

    /** Round 20: how the village is doing, its market and crews, caravans, the speaker's market job, and the news. */
    private static void town(ServerLevel level, MinecraftServer server, LivingEntity speaker, ServerPlayer player, boolean guard,
                             String place, List<Topic> out) {
        com.middlemanagement.town.TownData.Town town = com.middlemanagement.town.TownService.townAt(level, speaker.blockPosition());
        if (!guard && town != null) {
            add(out, "villager.prosperity_" + TIERS[com.middlemanagement.town.TownService.tier(town.prosperity)], 2, null);
            if (town.market) add(out, "villager.market", 1, null);
            else if (town.stall != null) add(out, "villager.stall", 1, null);
            if (town.build != null) add(out, "villager.building", 3, null);
            var arrived = com.middlemanagement.town.CaravanService.recentArrival(server, town);
            if (arrived != null) add(out, "villager.caravan_arrived", 2, arrived.name(server));
            var departed = com.middlemanagement.town.CaravanService.recentDeparture(server, town);
            if (departed != null) add(out, "villager.caravan_departed", 1, departed.name(server));
            // Round 21: market day, festivals and the notice board.
            if (com.middlemanagement.town.MarketDayService.marketOpen(server) && (town.stall != null || town.market)) {
                add(out, "villager.market_day", 4, null);
            }
            boolean asks = false;
            for (net.minecraft.nbt.Tag t : com.middlemanagement.town.RequestService.notes(town)) {
                asks |= t instanceof net.minecraft.nbt.CompoundTag c && !c.getBoolean("done");
            }
            if (asks) add(out, "villager.requests", 1, null);
        }
        if (town != null) {
            // Round 21: your standing in this village, and villagers saying who they are.
            int title = com.middlemanagement.town.RequestService.title(town, player.getUUID());
            boolean thane = title == com.middlemanagement.town.RequestService.TITLES.length - 1;
            if (title > 0 && (!guard || thane)) {
                add(out, (guard ? "guard." : "villager.") + "title_" + com.middlemanagement.town.RequestService.TITLES[title],
                        title + 1, player.getGameProfile().getName());
            }
            if (!guard && speaker.hasCustomName() && speaker.getCustomName() != null) {
                add(out, "villager.introduce", 1, speaker.getCustomName().getString());
            }
            net.minecraft.nbt.CompoundTag fest = com.middlemanagement.town.MarketDayService.festival(town);
            if (fest != null) {
                boolean grand = fest.getString("kind").equals(com.middlemanagement.town.MarketDayService.GRAND);
                add(out, (guard ? "guard." : "villager.") + (grand ? "festival_grand" : "festival_hero"), 5, fest.getString("subject"));
            }
        }
        if (speaker instanceof Villager v) {
            var job = v.getVillagerData().getProfession();
            if (com.middlemanagement.town.MarketProfessions.isMarketJob(job)) {
                add(out, "villager.job_" + net.minecraft.core.registries.BuiltInRegistries.VILLAGER_PROFESSION.getKey(job).getPath(), 2, null);
            }
        }
        int told = 0;
        long now = com.middlemanagement.town.NewsService.now(server);
        for (com.middlemanagement.town.TownData.News n : com.middlemanagement.town.NewsService.known(server, level.dimension(),
                speaker.blockPosition(), player.getUUID())) {
            if (told >= 2) break;
            add(out, place + "news_" + n.kind, now - n.time < 5 * 24000L ? 3 : 1, n.subject);
            told++;
        }
    }

    private static void add(List<Topic> out, String key, int weight, @Nullable String arg) {
        if (weight > 0 && LINES.containsKey(key)) out.add(new Topic(key, weight, arg));
    }

    /** The company village (partner or freed) {@code pos} is in, or null. */
    @Nullable
    public static TerritoryData.Village homeOf(ServerLevel level, TerritoryData territory, BlockPos pos) {
        TerritoryData.Village best = null;
        double bestD = (double) Villages.RADIUS * Villages.RADIUS;
        for (TerritoryData.Village v : territory.villages) {
            if (!v.dim.equals(level.dimension())) continue;
            double d = v.bell.distSqr(pos);
            if (d <= bestD) {
                bestD = d;
                best = v;
            }
        }
        return best;
    }

    static boolean goopGrassNear(ServerLevel level, BlockPos at) {
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-12, -4, -12), at.offset(12, 3, 12))) {
            if (level.getBlockState(p).is(ModBlocks.GOOP_GRASS.get())) return true;
        }
        return false;
    }

    static boolean killed(ServerPlayer player, EntityType<?> type) {
        return player.getStats().getValue(Stats.ENTITY_KILLED.get(type)) > 0;
    }
}
