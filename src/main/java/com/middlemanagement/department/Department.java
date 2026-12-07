package com.middlemanagement.department;

import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/** The four departments an employee can join at Level 4. */
public enum Department {
    RD("rd"), SECURITY("security"), LOGISTICS("logistics"), FACILITIES("facilities");

    public final String id;

    Department(String id) {
        this.id = id;
    }

    @Nullable
    public static Department byId(String id) {
        for (Department d : values()) if (d.id.equals(id)) return d;
        return null;
    }

    public Component title() {
        return Component.translatable("middlemanagement.department." + id);
    }

    public Component perk() {
        return Component.translatable("middlemanagement.department." + id + ".perk");
    }
}
