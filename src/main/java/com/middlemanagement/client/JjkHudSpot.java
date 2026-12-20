package com.middlemanagement.client;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Where the JJK sorcerer HUD ends on screen when it sits in the top-left corner, so ours can go right under it.
 * Read by reflection from JJK's last drawn frame (its HudRecorder bounds and HUD config); 0 when JJK is absent,
 * hidden, anchored elsewhere, or its internals ever change.
 */
final class JjkHudSpot {
    private static boolean resolved;
    private static Field rec, minY, maxY;
    private static Method empty, show, anchor, offsetY, scale;

    private JjkHudSpot() {}

    /** GUI y just below the JJK HUD, or 0. */
    static int bottom() {
        if (!resolve()) return 0;
        try {
            Object r = rec.get(null);
            if (r == null || (boolean) empty.invoke(r) || !(boolean) show.invoke(null)) return 0;
            if (!"TOP_LEFT".equals(String.valueOf(anchor.invoke(null)))) return 0;
            int height = (int) maxY.get(r) - (int) minY.get(r) + 6;   // the recorder pads 3 on each side
            return (int) offsetY.invoke(null) + (int) Math.ceil(height * (float) scale.invoke(null));
        } catch (ReflectiveOperationException | RuntimeException e) {
            rec = null;
            return 0;
        }
    }

    private static boolean resolve() {
        if (!resolved) {
            resolved = true;
            try {
                Class<?> hud = Class.forName("com.jacob.jjk.client.SorcererHud");
                Class<?> recorder = Class.forName("com.jacob.jjk.client.hud.HudRecorder");
                Class<?> config = Class.forName("com.jacob.jjk.client.hud.HudConfig");
                rec = hud.getDeclaredField("rec");
                minY = recorder.getDeclaredField("minY");
                maxY = recorder.getDeclaredField("maxY");
                rec.setAccessible(true);
                minY.setAccessible(true);
                maxY.setAccessible(true);
                empty = recorder.getMethod("empty");
                show = config.getMethod("show");
                anchor = config.getMethod("anchor");
                offsetY = config.getMethod("offsetY");
                scale = config.getMethod("scale");
            } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
                rec = null;
            }
        }
        return rec != null;
    }
}
