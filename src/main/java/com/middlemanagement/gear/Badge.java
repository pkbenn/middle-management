package com.middlemanagement.gear;

import java.util.Locale;

/**
 * Corporate accessories worn in curio slots. The five career badges are issued at their level and get stronger every
 * three levels after it. The four special ones come from Special Projects and do one thing well.
 */
public enum Badge {
    ID_BADGE(1, "necklace"),
    PEDOMETER(3, "belt"),
    WRISTWATCH(5, "bracelet"),
    POCKET_PROTECTOR(7, "charm"),
    EXECUTIVE_CUFFLINKS(9, "ring"),
    HAZMAT_BADGE(0, "body"),
    NOISE_CANCELLING_HEADPHONES(0, "head"),
    COMMUNITY_LIAISON_PIN(0, "necklace"),
    FREQUENT_FLYER_CARD(0, "charm"),
    /** Round 22: full radiation immunity (Mekanism's, the only player radiation in the pack). Also fits belt and necklace slots. */
    DOSIMETER_BADGE(0, "charm");

    public static final int MAX_TIER = 4;

    /** Level the badge is issued at; 0 for special-project awards, which don't scale. */
    public final int unlockLevel;
    /** Curios slot the badge goes in. */
    public final String slot;

    Badge(int unlockLevel, String slot) {
        this.unlockLevel = unlockLevel;
        this.slot = slot;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public boolean career() {
        return unlockLevel > 0;
    }

    /** 0 below the unlock level, then 1, rising by one every three levels, up to 4. Special awards are always 1. */
    public int tier(int level) {
        if (!career()) return 1;
        if (level < unlockLevel) return 0;
        return Math.min(MAX_TIER, 1 + (level - unlockLevel) / 3);
    }

    /** The level at which the next tier arrives, or -1 if there isn't one. */
    public int nextTierLevel(int level) {
        if (!career()) return -1;
        int tier = tier(level);
        int next = unlockLevel + 3 * tier;
        return tier >= MAX_TIER || next > com.middlemanagement.career.CareerLevels.MAX_LEVEL ? -1 : Math.max(next, unlockLevel);
    }

    // Per-tier strengths, in one place so tooltips and effects agree.
    public static final double HEALTH_PER_TIER = 2.0;          // ID Badge: max health
    public static final double SPEED_PER_TIER = 0.05;          // Pedometer: movement speed
    public static final double XP_PER_TIER = 0.10;             // Wristwatch: experience
    public static final double PROJECTILE_PER_TIER = 0.15;     // Pocket Protector: projectile damage taken
    public static final double LUCK_PER_TIER = 1.0;            // Cufflinks: luck
    public static final double ATTACK_PER_TIER = 0.10;         // Cufflinks: attack damage
}
