package com.middlemanagement.compat.guideme;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.compat.GuideMeCompat;
import guideme.Guide;
import guideme.GuideItemSettings;
import guideme.compiler.TagCompiler;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Optional;

/**
 * Round 16: the Employee Handbook defined in code instead of a guideme_guides JSON, so it can carry the {@code <Unlock>}
 * tag (entries that open as you play). The pages stay where they were: assets/middlemanagement/guides/middlemanagement/
 * handbook/. Client only, and only called when GuideME is installed.
 */
public final class HandbookGuide {
    private HandbookGuide() {}

    public static void register() {
        Guide.builder(GuideMeCompat.HANDBOOK)
                .itemSettings(new GuideItemSettings(Optional.of(Component.literal("Employee Handbook")),
                        List.of(Component.literal("Property of the Company.")),
                        Optional.of(ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "item/employee_handbook"))))
                .extension(TagCompiler.EXTENSION_POINT, new UnlockCompiler())
                .build();
    }
}
