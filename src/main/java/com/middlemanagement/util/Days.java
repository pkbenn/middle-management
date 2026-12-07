package com.middlemanagement.util;

import net.minecraft.server.MinecraftServer;

import java.time.LocalDate;

/** The two clocks the company runs on. */
public final class Days {
    private Days() {}

    /** Real-world day number on the server's clock. Directives and mob drop sales reset on this. */
    public static long realDay() {
        return LocalDate.now().toEpochDay();
    }

    /**
     * Real-world week number (day / 7). Weekly limits reset on this, so friends who play two long nights a week get the
     * same allowance as someone who logs in every day.
     */
    public static long realWeek() {
        return realDay() / 7;
    }

    /** Minecraft day number in the overworld (one every 20 real minutes). The task board refreshes on this. */
    public static long gameDay(MinecraftServer server) {
        return server.overworld().getDayTime() / 24000L;
    }
}
