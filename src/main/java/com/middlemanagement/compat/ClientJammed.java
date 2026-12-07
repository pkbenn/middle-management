package com.middlemanagement.compat;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Client copy of who is jammed. Plain Java with no client classes, so map-mod hooks on either side can call it.
 */
public final class ClientJammed {
    private static volatile Set<UUID> jammed = Set.of();

    private ClientJammed() {}

    public static void update(List<UUID> players) {
        jammed = Set.copyOf(new HashSet<>(players));
    }

    public static boolean isJammed(UUID player) {
        return jammed.contains(player);
    }
}
