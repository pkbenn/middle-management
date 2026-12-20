package com.middlemanagement;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Per-player settings (config/middlemanagement-client.toml). */
public final class ClientConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.BooleanValue HUD_BOTTOM = BUILDER
            .comment("Show the task tracker in the bottom-left corner (true) or the top-left corner, under the JJK HUD if you have one (false).")
            .define("hud.bottomLeft", false);

    public static final ModConfigSpec SPEC = BUILDER.build();

    private ClientConfig() {}

    public static boolean hudBottom() {
        return SPEC.isLoaded() && HUD_BOTTOM.get();
    }
}
