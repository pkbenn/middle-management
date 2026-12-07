package com.middlemanagement.client;

import com.middlemanagement.career.CareerData;
import net.minecraft.nbt.CompoundTag;

/** The client's read-only copy of the local player's career. Screens watch {@link #version()} to refresh. */
public final class ClientCareer {
    private static final CareerData DATA = new CareerData();
    private static int version;

    private ClientCareer() {}

    public static CareerData get() {
        return DATA;
    }

    public static int version() {
        return version;
    }

    static void update(CompoundTag tag) {
        DATA.load(tag);
        version++;
    }
}
