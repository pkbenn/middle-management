package com.middlemanagement.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.middlemanagement.MiddleManagement;
import com.middlemanagement.network.LocateResultPayload;
import com.middlemanagement.network.RemoteViewPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/** Client copy of the last locator result (with its map as a texture) and of the running remote view. */
public final class ClientLocator {
    public static final ResourceLocation MAP_TEXTURE = ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "locator_map");

    private static LocateResultPayload last;
    private static long lastAt;
    private static DynamicTexture texture;
    private static int version;
    private static String viewTarget = "";
    private static String viewFeed = "";
    private static long viewEnds;
    private static long viewStarted;

    private ClientLocator() {}

    public static void result(LocateResultPayload payload) {
        last = payload;
        lastAt = gameTime();
        version++;
        int size = LocateResultPayload.MAP_SIZE;
        if (payload.map().length == size * size) {
            if (texture == null) {
                texture = new DynamicTexture(size, size, false);
                Minecraft.getInstance().getTextureManager().register(MAP_TEXTURE, texture);
            }
            NativeImage image = texture.getPixels();
            if (image != null) {
                for (int j = 0; j < size; j++) {
                    for (int i = 0; i < size; i++) {
                        int argb = payload.map()[j * size + i];
                        // NativeImage stores ABGR.
                        int abgr = (argb & 0xFF00FF00) | ((argb >> 16) & 0xFF) | ((argb & 0xFF) << 16);
                        image.setPixelRGBA(i, j, abgr);
                    }
                }
                texture.upload();
            }
        }
    }

    public static void view(RemoteViewPayload payload) {
        viewTarget = payload.target();
        viewFeed = payload.feed();
        viewStarted = gameTime();
        viewEnds = viewStarted + payload.ticks();
        if (!viewTarget.isEmpty()) {
            Minecraft.getInstance().setScreen(null);
        }
    }

    @Nullable
    public static LocateResultPayload last() {
        return last;
    }

    /** Seconds since the last result arrived. */
    public static long secondsSinceResult() {
        return Math.max(0, (gameTime() - lastAt) / 20);
    }

    public static int version() {
        return version;
    }

    public static boolean hasMap() {
        return last != null && !last.jammed() && last.map().length > 0 && texture != null;
    }

    public static boolean viewing() {
        return !viewTarget.isEmpty();
    }

    public static String viewFeed() {
        return viewFeed;
    }

    public static String viewTarget() {
        return viewTarget;
    }

    public static long viewTicksLeft() {
        return Math.max(0, viewEnds - gameTime());
    }

    public static long viewTicksIn() {
        return Math.max(0, gameTime() - viewStarted);
    }

    private static long gameTime() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level == null ? 0 : mc.level.getGameTime();
    }
}
