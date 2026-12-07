package com.middlemanagement.tracking;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.OfficeConfig;
import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.network.LocateResultPayload;
import com.middlemanagement.network.Net;
import com.middlemanagement.network.RemoteViewPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetCameraPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * The company locator, used from your own desk from Level 9.
 * <ul>
 *   <li>LOCATE: coordinates, dimension, biome, health, held item and a small map around another player.</li>
 *   <li>VIEW: see through their eyes for a short time. You go into spectator mode at their side with their camera,
 *       and come back to where you stood (same game mode) when time is up, when you sneak, or when the signal drops.</li>
 * </ul>
 * A running Signal Jammer near the target makes LOCATE report 1, 1, 1 and makes VIEW fail (VIEW is not charged then).
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class LocatorService {
    public static final int LEVEL = 9;
    /** Where a jammed target "is". */
    public static final BlockPos JAMMED_POS = new BlockPos(1, 1, 1);
    private static final String VIEW_TAG = MiddleManagement.MODID + "_view";
    /** Ticks between moving the viewer and switching their camera, so their client has the target loaded. */
    private static final int CAMERA_DELAY = 6;

    private LocatorService() {}

    // ------------------------------------------------------------------ locate

    public static void locate(ServerPlayer viewer, String targetName) {
        ServerPlayer target = find(viewer, targetName);
        if (target != null) locate(viewer, target);
    }

    /** Charges the locate cost and sends the result. Returns the result, or null if refused. */
    @Nullable
    public static LocateResultPayload locate(ServerPlayer viewer, ServerPlayer target) {
        if (!allowed(viewer, target)) return null;
        CareerData data = CareerService.get(viewer);
        int cost = OfficeConfig.locateCost();
        if (data.credits < cost) {
            deny(viewer, Component.translatable("middlemanagement.locator.too_poor", String.format("%,d", cost)));
            return null;
        }
        data.credits -= cost;
        CareerService.sync(viewer);
        LocateResultPayload result = JammerService.isJammed(target) ? jammedResult(target) : scan(viewer, target);
        Net.send(viewer, result);
        viewer.level().playSound(null, viewer.blockPosition(), SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, SoundSource.PLAYERS, 0.5F, 1.4F);
        return result;
    }

    private static LocateResultPayload jammedResult(ServerPlayer target) {
        return new LocateResultPayload(target.getGameProfile().getName(), true, "???",
                JAMMED_POS.getX(), JAMMED_POS.getY(), JAMMED_POS.getZ(), "", -1, -1, "", -1, 0, new int[0]);
    }

    private static LocateResultPayload scan(ServerPlayer viewer, ServerPlayer target) {
        ServerLevel level = target.serverLevel();
        BlockPos pos = target.blockPosition();
        String biome = level.getBiome(pos).unwrapKey().map(k -> k.location().toString()).orElse("");
        String held = target.getMainHandItem().isEmpty() ? "" : BuiltInRegistries.ITEM.getKey(target.getMainHandItem().getItem()).toString();
        int distance = -1;
        float bearing = 0;
        if (viewer.level() == level) {
            double dx = target.getX() - viewer.getX();
            double dz = target.getZ() - viewer.getZ();
            distance = (int) Math.round(Math.sqrt(dx * dx + dz * dz));
            bearing = (float) Mth.wrapDegrees(Math.toDegrees(Math.atan2(dx, -dz)));
            if (bearing < 0) bearing += 360;
        }
        return new LocateResultPayload(target.getGameProfile().getName(), false, level.dimension().location().toString(),
                pos.getX(), pos.getY(), pos.getZ(), biome, target.getHealth(), target.getMaxHealth(), held,
                distance, bearing, map(level, pos));
    }

    /** A top-down map around {@code centre}, like a vanilla map, from chunks that are already loaded (black otherwise). */
    static int[] map(ServerLevel level, BlockPos centre) {
        int size = LocateResultPayload.MAP_SIZE;
        int step = LocateResultPayload.MAP_STEP;
        int half = size / 2;
        boolean ceiling = level.dimensionType().hasCeiling();
        int[] heights = new int[size * size];
        MapColor[] colors = new MapColor[size * size];
        int[] water = new int[size * size];
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int j = 0; j < size; j++) {
            for (int i = 0; i < size; i++) {
                int x = centre.getX() + (i - half) * step;
                int z = centre.getZ() + (j - half) * step;
                int idx = j * size + i;
                LevelChunk chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
                if (chunk == null) {
                    heights[idx] = Integer.MIN_VALUE;
                    continue;
                }
                int y;
                if (ceiling) {
                    y = Math.min(centre.getY() + 12, level.getMinBuildHeight() + level.dimensionType().logicalHeight() - 2);
                    while (y > level.getMinBuildHeight() && !(chunk.getBlockState(m.set(x, y, z)).isAir()
                            && !chunk.getBlockState(m.set(x, y - 1, z)).isAir())) y--;
                    y--;
                } else {
                    y = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x & 15, z & 15);
                }
                BlockState state = chunk.getBlockState(m.set(x, y, z));
                int depth = 0;
                if (!state.getFluidState().isEmpty()) {
                    while (depth < 12 && !chunk.getBlockState(m.set(x, y - depth - 1, z)).getFluidState().isEmpty()) depth++;
                }
                heights[idx] = y;
                water[idx] = depth;
                colors[idx] = state.getMapColor(level, m.set(x, y, z));
            }
        }
        int[] out = new int[size * size];
        for (int j = 0; j < size; j++) {
            for (int i = 0; i < size; i++) {
                int idx = j * size + i;
                if (heights[idx] == Integer.MIN_VALUE || colors[idx] == null || colors[idx] == MapColor.NONE) {
                    out[idx] = 0xFF000000;
                    continue;
                }
                int shade;
                if (colors[idx] == MapColor.WATER) {
                    shade = water[idx] > 6 ? 180 : water[idx] > 2 ? 220 : 255;
                } else {
                    int north = j > 0 ? heights[idx - size] : heights[idx];
                    if (north == Integer.MIN_VALUE) north = heights[idx];
                    shade = heights[idx] > north ? 255 : heights[idx] < north ? 180 : 220;
                }
                int c = colors[idx].col;
                int r = ((c >> 16) & 0xFF) * shade / 255;
                int g = ((c >> 8) & 0xFF) * shade / 255;
                int b = (c & 0xFF) * shade / 255;
                out[idx] = 0xFF000000 | r << 16 | g << 8 | b;
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ remote view

    public static void startView(ServerPlayer viewer, String targetName) {
        ServerPlayer target = find(viewer, targetName);
        if (target != null) startView(viewer, target);
    }

    /** Starts seeing through {@code target}'s eyes. Returns false (and charges nothing) if it can't connect. */
    public static boolean startView(ServerPlayer viewer, ServerPlayer target) {
        if (!allowed(viewer, target)) return false;
        if (viewing(viewer)) {
            deny(viewer, Component.translatable("middlemanagement.locator.already_viewing"));
            return false;
        }
        if (viewer.isPassenger() || viewer.isSleeping()) {
            deny(viewer, Component.translatable("middlemanagement.locator.busy"));
            return false;
        }
        if (JammerService.isJammed(target)) {
            deny(viewer, Component.translatable("middlemanagement.locator.view_jammed"));
            return false;
        }
        CareerData data = CareerService.get(viewer);
        int cost = OfficeConfig.viewCost();
        if (data.credits < cost) {
            deny(viewer, Component.translatable("middlemanagement.locator.too_poor", String.format("%,d", cost)));
            return false;
        }
        data.credits -= cost;
        CareerService.sync(viewer);

        startFeed(viewer, target, target.getGameProfile().getName(), FEED_PLAYER, OfficeConfig.viewSeconds() * 20, false);
        return true;
    }

    public static final String FEED_PLAYER = "player";
    public static final String FEED_CAMERA = "camera";
    public static final String FEED_DRONE = "drone";

    /**
     * Puts the viewer behind {@code target}'s eyes: spectator mode at its side, camera switched after a few ticks.
     * Works for players, Company Camera eyes and drones. Checks (level, credits, jammers) are the caller's job.
     *
     * @param discardTarget remove the target entity when the view ends (camera eyes are made just for the view)
     */
    public static void startFeed(ServerPlayer viewer, Entity target, String label, String feed, int ticks, boolean discardTarget) {
        MinecraftServer server = viewer.server;
        CompoundTag tag = new CompoundTag();
        tag.putString("dim", viewer.level().dimension().location().toString());
        tag.putDouble("x", viewer.getX());
        tag.putDouble("y", viewer.getY());
        tag.putDouble("z", viewer.getZ());
        tag.putFloat("yaw", viewer.getYRot());
        tag.putFloat("pitch", viewer.getXRot());
        tag.putInt("mode", viewer.gameMode.getGameModeForPlayer().getId());
        tag.putUUID("target", target.getUUID());
        tag.putBoolean("isPlayer", target instanceof ServerPlayer);
        tag.putString("targetDim", target.level().dimension().location().toString());
        tag.putBoolean("discard", discardTarget);
        tag.putLong("cameraAt", server.getTickCount() + CAMERA_DELAY);
        tag.putLong("ends", server.getTickCount() + CAMERA_DELAY + ticks);
        tag.putBoolean("camera", false);
        viewer.getPersistentData().put(VIEW_TAG, tag);

        tag.putLong("scramble", viewer.getRandom().nextLong());
        tag.putInt("staticId", FEED_CAMERA.equals(feed) && label.startsWith("CAM-") ? parseOr(label.substring(4), -1)
                : FEED_DRONE.equals(feed) ? 0 : -1);
        viewer.closeContainer();
        viewer.setGameMode(GameType.SPECTATOR);
        viewer.refreshTabListName();
        viewer.teleportTo((ServerLevel) target.level(), target.getX(), target.getY(), target.getZ(), target.getYRot(), target.getXRot());
        Net.send(viewer, new RemoteViewPayload(label, feed, ticks + CAMERA_DELAY));
    }

    @Nullable
    private static Entity findTarget(ServerPlayer viewer, CompoundTag tag) {
        if (!tag.hasUUID("target")) return null;
        if (tag.getBoolean("isPlayer") || !tag.contains("targetDim")) {
            return viewer.server.getPlayerList().getPlayer(tag.getUUID("target"));
        }
        ServerLevel level = viewer.server.getLevel(ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(tag.getString("targetDim"))));
        return level == null ? null : level.getEntity(tag.getUUID("target"));
    }

    public static boolean viewing(ServerPlayer player) {
        return player.getPersistentData().contains(VIEW_TAG);
    }

    /** Ends a remote view: camera back, body back where it stood, game mode back. Reason is a lang key suffix or null. */
    public static void endView(ServerPlayer viewer, @Nullable String reason) {
        CompoundTag tag = viewer.getPersistentData().getCompound(VIEW_TAG);
        if (tag.isEmpty()) return;
        viewer.getPersistentData().remove(VIEW_TAG);
        if (tag.getBoolean("discard")) {
            Entity eye = findTarget(viewer, tag);
            if (eye != null && !(eye instanceof ServerPlayer)) eye.discard();
        }
        viewer.setCamera(viewer);
        ServerLevel home = viewer.server.getLevel(ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(tag.getString("dim"))));
        if (home == null) home = viewer.server.overworld();
        viewer.teleportTo(home, tag.getDouble("x"), tag.getDouble("y"), tag.getDouble("z"), tag.getFloat("yaw"), tag.getFloat("pitch"));
        viewer.setGameMode(GameType.byId(tag.getInt("mode")));
        viewer.refreshTabListName();
        viewer.fallDistance = 0;
        Net.send(viewer, new RemoteViewPayload("", "", 0));
        if (reason != null) {
            viewer.displayClientMessage(Component.translatable("middlemanagement.locator.end." + reason).withStyle(ChatFormatting.GREEN), true);
        }
        if ("jammed".equals(reason)) {
            Net.send(viewer, new com.middlemanagement.network.OpenScreenPayload(com.middlemanagement.network.OpenScreenPayload.STATIC,
                    new BlockPos(tag.getInt("staticId"), 0, 0)));
        }
    }

    /**
     * While someone watches through a feed, the player list shows a spectator whose name is enchanting-table glyphs:
     * random letters (so it can't be decoded) in the enchanting table's alphabet.
     */
    @SubscribeEvent
    static void onTabListName(net.neoforged.neoforge.event.entity.player.PlayerEvent.TabListNameFormat event) {
        CompoundTag tag = event.getEntity().getPersistentData().getCompound(VIEW_TAG);
        if (tag.isEmpty()) return;
        event.setDisplayName(scrambled(event.getEntity().getGameProfile().getName().length(), tag.getLong("scramble")));
    }

    private static int parseOr(String s, int fallback) {
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    public static Component scrambled(int length, long seed) {
        java.util.Random rng = new java.util.Random(seed);
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < Math.max(3, length); i++) b.append((char) ('a' + rng.nextInt(26)));
        return Component.literal(b.toString()).withStyle(style -> style
                .withFont(ResourceLocation.withDefaultNamespace("alt")).withColor(ChatFormatting.DARK_GRAY));
    }

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer viewer)) return;
        CompoundTag tag = viewer.getPersistentData().getCompound(VIEW_TAG);
        if (tag.isEmpty()) return;
        long now = viewer.server.getTickCount();
        Entity target = findTarget(viewer, tag);
        if (target == null || target.isRemoved() || !target.isAlive() || target.level() != viewer.level()) {
            endView(viewer, "lost");
            return;
        }
        boolean jammed = target instanceof ServerPlayer p ? JammerService.isJammed(p)
                : JammerService.isJammed((ServerLevel) target.level(), target.blockPosition());
        if (now % 10 == 0 && jammed) {
            endView(viewer, "jammed");
            return;
        }
        if (now >= tag.getLong("ends")) {
            endView(viewer, "time");
            return;
        }
        boolean cameraSet = tag.getBoolean("camera");
        Entity camera = viewer.getCamera();
        if (!cameraSet) {
            if (now >= tag.getLong("cameraAt")) {
                viewer.setCamera(target);
                tag.putBoolean("camera", true);
            } else {
                // Keep the body next to the target until the camera switches.
                viewer.teleportTo((ServerLevel) target.level(), target.getX(), target.getY(), target.getZ(), target.getYRot(), target.getXRot());
            }
            return;
        }
        if (camera != target) {
            // Sneaking (vanilla's "stop spectating") or picking something else to watch ends the view.
            endView(viewer, "disconnected");
            return;
        }
        // In case the client wasn't tracking the target yet when the camera switched, say it again a few times.
        long since = now - tag.getLong("cameraAt");
        if (since == 10 || since == 30 || since == 60) {
            viewer.connection.send(new ClientboundSetCameraPacket(target));
        }
    }

    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) endView(player, null);
    }

    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        // Only if the server stopped mid-view: put them back.
        if (event.getEntity() instanceof ServerPlayer player) endView(player, null);
    }

    // ------------------------------------------------------------------ helpers

    @Nullable
    private static ServerPlayer find(ServerPlayer viewer, String name) {
        ServerPlayer target = viewer.server.getPlayerList().getPlayerByName(name);
        if (target == null) deny(viewer, Component.translatable("middlemanagement.locator.offline", name));
        return target;
    }

    private static boolean allowed(ServerPlayer viewer, ServerPlayer target) {
        if (CareerService.get(viewer).level < LEVEL) {
            deny(viewer, Component.translatable("middlemanagement.locator.locked", LEVEL));
            return false;
        }
        if (viewer == target) {
            deny(viewer, Component.translatable("middlemanagement.locator.self"));
            return false;
        }
        return true;
    }

    private static void deny(ServerPlayer player, Component message) {
        player.displayClientMessage(message.copy().withStyle(ChatFormatting.RED), true);
    }
}
