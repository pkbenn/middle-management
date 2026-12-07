package com.middlemanagement.outreach;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.OfficeConfig;
import com.middlemanagement.ending.TakeoverData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.decoration.Painting;
import net.minecraft.world.entity.decoration.PaintingVariant;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * Company posters (round 19, the person's ask): cheerful propaganda paintings the company hangs on the outside walls of
 * its partner villages. A few go up when a village signs and more as the company grows (the server-wide highest level
 * and the takeover), one at a time while someone is nearby. A liberated village takes them all down. They're ordinary
 * paintings: anyone can knock one off the wall, and the company puts another up later. They never replace or touch a
 * block. The art lives in assets/middlemanagement/textures/painting (tools/textures.py round19), the sizes in
 * data/middlemanagement/painting_variant. They aren't in the random-painting pool, so a painting you place stays vanilla.
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class PosterService {
    public static final List<String> POSTERS = List.of("we_want_you", "goop_is_good", "happy_village", "friendly_guards",
            "now_hiring", "smile");
    /** How far from the bell, sideways, posters go up. */
    public static final int REACH = 28;
    static final int TICKS = 600;

    private PosterService() {}

    public static ResourceKey<PaintingVariant> key(String name) {
        return ResourceKey.create(Registries.PAINTING_VARIANT, ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, name));
    }

    public static Optional<? extends Holder<PaintingVariant>> variant(ServerLevel level, String name) {
        return level.registryAccess().registryOrThrow(Registries.PAINTING_VARIANT).getHolder(key(name));
    }

    public static boolean isPoster(Painting painting) {
        return painting.getVariant().unwrapKey().map(k -> k.location().getNamespace().equals(MiddleManagement.MODID)).orElse(false);
    }

    /** How many posters a partner village has, by how far the company has got: 3, 4 from the landscaping level, 6 from the expansion level, 8 in the takeover. */
    public static int wanted(MinecraftServer server) {
        if (!OfficeConfig.villagePosters()) return 0;
        TakeoverData data = TakeoverData.get(server);
        if (data.active) return 8;
        if (data.peakLevel >= OfficeConfig.takeoverExpansionLevel()) return 6;
        if (data.peakLevel >= OfficeConfig.takeoverLandscapingLevel()) return 4;
        return 3;
    }

    static AABB area(BlockPos bell) {
        return new AABB(bell).inflate(REACH + 2, 16, REACH + 2);
    }

    public static List<Painting> posters(ServerLevel level, BlockPos bell) {
        return level.getEntitiesOfClass(Painting.class, area(bell), PosterService::isPoster);
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % TICKS != 211) return;
        if (server instanceof net.minecraft.gametest.framework.GameTestServer) return;
        int wanted = wanted(server);
        for (TerritoryData.Village v : TerritoryData.get(server).villages) {
            ServerLevel level = server.getLevel(v.dim);
            if (level == null || !level.isLoaded(v.bell)
                    || level.getNearestPlayer(v.bell.getX(), v.bell.getY(), v.bell.getZ(), 96, false) == null) continue;
            if (v.liberated) {
                tearDown(level, v.bell);
            } else if (posters(level, v.bell).size() < wanted) {
                hangOne(level, v.bell, level.getRandom());
            }
        }
    }

    /** Takes every company poster down around a village (it was liberated). Returns how many came down. */
    public static int tearDown(ServerLevel level, BlockPos bell) {
        List<Painting> all = posters(level, bell);
        for (Painting p : all) p.discard();
        return all.size();
    }

    /**
     * Hangs one poster on an outside wall near the bell: somewhere open to the sky, on a wall it fits, not overlapping
     * another painting. Picks the poster the village has fewest of. Returns it, or null if no wall fit this time.
     */
    public static Painting hangOne(ServerLevel level, BlockPos bell, RandomSource random) {
        List<String> order = new ArrayList<>(POSTERS);
        Collections.shuffle(order, new java.util.Random(random.nextLong()));
        List<Painting> up = posters(level, bell);
        order.sort(java.util.Comparator.comparingInt(name -> (int) up.stream()
                .filter(p -> p.getVariant().is(key(name))).count()));
        for (int attempt = 0; attempt < 48; attempt++) {
            BlockPos pos = bell.offset(random.nextInt(REACH * 2 + 1) - REACH, random.nextInt(9) - 2, random.nextInt(REACH * 2 + 1) - REACH);
            if (!level.isLoaded(pos) || !level.getBlockState(pos).isAir() || !level.canSeeSky(pos)) continue;
            Painting hung = tryHang(level, pos, Direction.Plane.HORIZONTAL.getRandomDirection(random), order);
            if (hung != null) return hung;
        }
        return null;
    }

    /** Tries each poster, in order, on the wall behind {@code pos} facing {@code facing}. Public for the game tests. */
    public static Painting tryHang(ServerLevel level, BlockPos pos, Direction facing, List<String> order) {
        BlockPos wall = pos.relative(facing.getOpposite());
        if (!level.getBlockState(wall).isFaceSturdy(level, wall, facing)) return null;
        for (String name : order) {
            Optional<? extends Holder<PaintingVariant>> variant = variant(level, name);
            if (variant.isEmpty()) continue;
            Painting painting = new Painting(level, pos, facing, variant.get());
            if (painting.survives()) {
                level.addFreshEntity(painting);
                return painting;
            }
        }
        return null;
    }
}
