package com.middlemanagement.town;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.OfficeConfig;
import com.middlemanagement.ending.BrianEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Round 20 (the person's ask: "did you hear about that guy that defeated the ender dragon?"): world news that travels.
 * Something big happens (a dragon, wither, warden or elder guardian killed, someone made management, Herobrine beaten,
 * a caravan lost on the road) and villages hear about it nearest first: news covers {@code villages.newsBlocksPerDay}
 * blocks a Minecraft day from where it happened. A caravan arriving brings everything its home village had heard.
 * Villagers name the player. News from the Nether or the End starts at world spawn. Old news is forgotten after
 * {@code villages.newsDays} days.
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class NewsService {
    private NewsService() {}

    public static final String DRAGON = "dragon", WITHER = "wither", WARDEN = "warden", ELDER = "elder_guardian",
            HEROBRINE = "herobrine", MANAGEMENT = "management", CARAVAN_LOST = "caravan_lost";

    /** The world clock news runs on: overworld day-time, so sleeping through the night moves it along too. */
    public static long now(MinecraftServer server) {
        return server.overworld().getDayTime();
    }

    @SubscribeEvent
    static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel level)) return;
        Entity dead = event.getEntity();
        String kind = dead.getType() == EntityType.ENDER_DRAGON ? DRAGON
                : dead.getType() == EntityType.WITHER ? WITHER
                : dead.getType() == EntityType.WARDEN ? WARDEN
                : dead.getType() == EntityType.ELDER_GUARDIAN ? ELDER
                : dead instanceof BrianEntity ? HEROBRINE : null;
        if (kind == null) return;
        Player killer = event.getSource().getEntity() instanceof Player p ? p : null;
        if (killer == null && dead instanceof net.minecraft.world.entity.LivingEntity le && le.getKillCredit() instanceof Player p) killer = p;
        if (killer == null) return;
        report(level.getServer(), kind, killer.getGameProfile().getName(), killer.getUUID(), level.dimension(), dead.blockPosition());
    }

    /** Someone reached the top level (called from the promotion code). */
    public static void promoted(ServerPlayer player, int level) {
        if (level < com.middlemanagement.career.CareerLevels.MAX_LEVEL) return;
        report(player.server, MANAGEMENT, player.getGameProfile().getName(), player.getUUID(), player.level().dimension(), player.blockPosition());
    }

    /**
     * Adds news. The same player doing the same thing twice within a day is one story. Returns the news, or null if it
     * was a repeat or news is off.
     */
    @Nullable
    public static TownData.News report(MinecraftServer server, String kind, String subject, @Nullable UUID player,
                                       ResourceKey<Level> dim, BlockPos where) {
        if (!OfficeConfig.villageNews()) return null;
        TownData data = TownData.get(server);
        long t = now(server);
        for (TownData.News n : data.news) {
            if (n.kind.equals(kind) && n.subject.equals(subject) && t - n.time < 24000L) return null;
        }
        BlockPos origin = where;
        ResourceKey<Level> originDim = dim;
        if (!dim.equals(Level.OVERWORLD)) {
            origin = server.overworld().getSharedSpawnPos();
            originDim = Level.OVERWORLD;
        }
        prune(server, data);
        return data.addNews(kind, subject, player, originDim, origin, t);
    }

    static void prune(MinecraftServer server, TownData data) {
        long t = now(server);
        long keep = OfficeConfig.newsDays() * 24000L;
        if (data.news.removeIf(n -> t - n.time > keep)) data.setDirty();
    }

    /** True if news has reached {@code pos} by now: it has spread that far, or a caravan brought it to that village. */
    public static boolean reached(MinecraftServer server, TownData.News n, ResourceKey<Level> dim, BlockPos pos, @Nullable TownData.Town town) {
        if (town != null && town.heard.contains(n.id)) return true;
        double dist;
        if (dim.equals(n.dim)) {
            double dx = pos.getX() - n.origin.getX(), dz = pos.getZ() - n.origin.getZ();
            dist = Math.sqrt(dx * dx + dz * dz);
        } else {
            dist = 2000;   // villages in other dimensions hear late
        }
        double days = (now(server) - n.time) / 24000.0;
        return days * OfficeConfig.newsBlocksPerDay() >= dist;
    }

    /** The news a speaker standing at {@code pos} would know, newest first, leaving out anything about {@code listener}. */
    public static List<TownData.News> known(MinecraftServer server, ResourceKey<Level> dim, BlockPos pos, @Nullable UUID listener) {
        TownData data = TownData.get(server);
        TownData.Town town = data.townAt(dim, pos);
        List<TownData.News> out = new ArrayList<>();
        long keep = OfficeConfig.newsDays() * 24000L;
        long t = now(server);
        for (int i = data.news.size() - 1; i >= 0; i--) {
            TownData.News n = data.news.get(i);
            if (t - n.time > keep) continue;
            if (listener != null && listener.equals(n.player)) continue;
            if (reached(server, n, dim, pos, town)) out.add(n);
        }
        return out;
    }
}
