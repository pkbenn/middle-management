package com.middlemanagement.client;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.compat.GuideMeCompat;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * Screenshot runs only: opens the GuideME handbook at a page on the client. Kept apart from the screenshot director so
 * GuideME's classes load only when this is called (and GuideME is installed).
 */
final class GuideMeShots {
    private GuideMeShots() {}

    @Nullable
    static Screen page(String page) {
        if (!GuideMeCompat.available()) return null;
        try {
            return Inner.page(page);
        } catch (LinkageError | RuntimeException e) {
            MiddleManagement.LOGGER.warn("Couldn't open the handbook page {} for a screenshot", page, e);
            return null;
        }
    }

    private static final class Inner {
        static Screen page(String page) {
            guideme.Guide guide = guideme.Guides.getById(GuideMeCompat.HANDBOOK);
            if (guide == null) return null;
            return guideme.internal.screen.GuideScreen.openNew(guide,
                    guideme.PageAnchor.page(ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, page)));
        }
    }
}
