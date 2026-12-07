package com.middlemanagement.compat;

import com.middlemanagement.MiddleManagement;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.ModList;

/**
 * Opens the Employee Handbook in GuideME, the guidebook system Powah's and AE2's manuals run on. The guide is built in
 * code (compat/guideme/HandbookGuide, for its unlocking entries) from the pages under
 * assets/middlemanagement/guides/middlemanagement/handbook/; nothing here runs unless GuideME is installed.
 */
public final class GuideMeCompat {
    public static final ResourceLocation HANDBOOK = ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "handbook");

    private GuideMeCompat() {}

    public static boolean available() {
        return ModList.get().isLoaded("guideme");
    }

    /** Opens the handbook for the player. Returns false (and does nothing) when GuideME isn't installed. */
    public static boolean openHandbook(ServerPlayer player) {
        if (!available()) return false;
        try {
            Inner.open(player);
            return true;
        } catch (LinkageError | RuntimeException e) {
            MiddleManagement.LOGGER.warn("GuideME is installed but the handbook couldn't be opened with it", e);
            return false;
        }
    }

    /** Kept in its own class so GuideME's classes are only loaded when the mod is present. */
    private static final class Inner {
        static void open(ServerPlayer player) {
            guideme.GuidesCommon.openGuide(player, HANDBOOK);
        }
    }
}
