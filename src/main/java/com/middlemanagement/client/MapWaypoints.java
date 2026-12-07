package com.middlemanagement.client;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.company.WaypointService;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Puts the company's places on the player's map. Works with FTB Chunks' map through its public waypoint API, called
 * by reflection so the mod has no compile or runtime dependency on it. Marks are added as session-only waypoints
 * where the map supports that (they come back each login, and one you delete stays gone until you log in again);
 * otherwise as normal waypoints, never twice at the same spot. Other map mods: /company waypoints lists the same places in chat.
 */
@EventBusSubscriber(modid = MiddleManagement.MODID, value = Dist.CLIENT)
public final class MapWaypoints {
    private static final int OFFICE_COLOR = 0xF2EBDD;
    private static final int TOWER_COLOR = 0xE8C35A;
    private static final int PAD_COLOR = 0x4FD6E0;
    private static final int VILLAGE_COLOR = 0x6BD66B;

    private static List<WaypointService.Mark> marks = List.of();
    /** Dimensions whose marks are already on the map this session. */
    private static final Set<String> placed = new HashSet<>();
    /** Marks the map accepted, so a resend after a change only adds what's new. */
    private static final Set<String> added = new HashSet<>();
    private static boolean broken;
    private static int retry;

    private MapWaypoints() {}

    public static void update(CompoundTag data) {
        List<WaypointService.Mark> fresh = WaypointService.load(data);
        if (fresh.equals(marks)) return;
        marks = List.copyOf(fresh);
        placed.clear();
        retry = 0;
    }

    /** What the client last heard (for the screenshot QA). */
    public static List<WaypointService.Mark> marks() {
        return marks;
    }

    @SubscribeEvent
    static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        marks = List.of();
        placed.clear();
        added.clear();
    }

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        if (broken || marks.isEmpty() || Minecraft.getInstance().level == null) return;
        if (retry > 0) {
            retry--;
            return;
        }
        retry = 100;
        if (!ModList.get().isLoaded("ftbchunks")) {
            broken = true;
            return;
        }
        List<String> dims = new ArrayList<>();
        for (WaypointService.Mark m : marks) if (!dims.contains(m.dim())) dims.add(m.dim());
        for (String dim : dims) {
            if (placed.contains(dim)) continue;
            try {
                if (FtbChunks.place(dim, marks)) placed.add(dim);
            } catch (Throwable t) {
                broken = true;
                MiddleManagement.LOGGER.warn("Couldn't add company waypoints to the map: {}", t.toString());
                return;
            }
        }
    }

    private static int color(int kind) {
        return switch (kind) {
            case WaypointService.OFFICE -> OFFICE_COLOR;
            case WaypointService.TOWER -> TOWER_COLOR;
            case WaypointService.PAD -> PAD_COLOR;
            default -> VILLAGE_COLOR;
        };
    }

    /** FTB Chunks' client waypoint API (dev.ftb.mods.ftbchunks.api.client), reached by reflection. */
    private static final class FtbChunks {
        private static Method clientApi;
        private static Method manager;
        private static Method addTransient;
        private static Method add;
        private static Method all;
        private static Method getPos;
        private static Method getName;
        private static Method setColor;

        private static void init() throws ReflectiveOperationException {
            if (clientApi != null) return;
            Class<?> api = Class.forName("dev.ftb.mods.ftbchunks.api.FTBChunksAPI");
            Class<?> client = Class.forName("dev.ftb.mods.ftbchunks.api.client.FTBChunksClientAPI");
            Class<?> wm = Class.forName("dev.ftb.mods.ftbchunks.api.client.waypoint.WaypointManager");
            Class<?> wp = Class.forName("dev.ftb.mods.ftbchunks.api.client.waypoint.Waypoint");
            manager = client.getMethod("getWaypointManager", ResourceKey.class);
            add = wm.getMethod("addWaypointAt", BlockPos.class, String.class);
            try {
                addTransient = wm.getMethod("addTransientWaypointAt", BlockPos.class, String.class);
            } catch (NoSuchMethodException older) {
                addTransient = null;
            }
            all = wm.getMethod("getAllWaypoints");
            getPos = wp.getMethod("getPos");
            getName = wp.getMethod("getName");
            setColor = wp.getMethod("setColor", int.class);
            clientApi = api.getMethod("clientApi");
        }

        /** Adds this dimension's marks. False if the map isn't ready for that dimension yet (try again later). */
        static boolean place(String dimId, List<WaypointService.Mark> marks) throws ReflectiveOperationException {
            init();
            ResourceLocation rl = ResourceLocation.tryParse(dimId);
            if (rl == null) return true;
            ResourceKey<Level> dim = ResourceKey.create(Registries.DIMENSION, rl);
            Object api = clientApi.invoke(null);
            if (api == null) return false;
            Optional<?> wm = (Optional<?>) manager.invoke(api, dim);
            if (wm.isEmpty()) return false;
            Object m = wm.get();
            Set<String> existing = new HashSet<>();
            for (Object w : (Collection<?>) all.invoke(m)) {
                existing.add(key((BlockPos) getPos.invoke(w), String.valueOf(getName.invoke(w))));
            }
            for (WaypointService.Mark mark : marks) {
                if (!mark.dim().equals(dimId)) continue;
                String k = key(mark.pos(), mark.name());
                if (existing.contains(k) || added.contains(dimId + k)) continue;
                Object w = (addTransient != null ? addTransient : add).invoke(m, mark.pos(), mark.name());
                if (w != null) setColor.invoke(w, color(mark.kind()));
                added.add(dimId + k);
            }
            return true;
        }

        private static String key(BlockPos pos, String name) {
            return pos.asLong() + "|" + name;
        }
    }
}
