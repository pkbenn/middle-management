package com.middlemanagement.client;

import com.middlemanagement.util.EnglishPlural;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** Task text plurals ("Kill 24 Skeletons and bring back 6 Bones") in English; other languages keep the name as is. */
public final class Plurals {
    private Plurals() {}

    /** The name, pluralized when the count isn't 1. */
    public static Component of(int count, Component name, boolean entity) {
        if (count == 1 || !english()) return name;
        return Component.literal(EnglishPlural.plural(name.getString(), entity));
    }

    static boolean english() {
        Minecraft mc = Minecraft.getInstance();
        String code = mc.getLanguageManager() == null ? "en_us" : mc.getLanguageManager().getSelected();
        return code.startsWith("en");
    }
}
