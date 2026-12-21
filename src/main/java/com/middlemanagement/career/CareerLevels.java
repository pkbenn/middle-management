package com.middlemanagement.career;

import com.middlemanagement.OfficeConfig;

/**
 * The promotion ladder. All numbers come from the design doc and are starting guesses for playtesting.
 * Level 0 is "Applicant" (not hired yet). Levels 1 to 12 are jobs.
 */
public final class CareerLevels {
    public static final int MAX_LEVEL = 12;
    /** Level at which credits, the shop and mob drop selling unlock. */
    public static final int CREDITS_LEVEL = 3;
    public static final int DIRECTIVE_LEVEL = 2;
    public static final int REROLL_LEVEL = 3;
    /** From this level the shop cap disappears and gated items (ATM metals, boss drops) become buyable. */
    public static final int SYNTHESIS_LEVEL = 8;

    public static final int NORMAL_TASK_POINTS = 1;
    public static final int DIRECTIVE_POINTS = 3;
    public static final int DIRECTIVE_PAY_MULTIPLIER = 10;
    /** A week of directives can wait for you, so two nights a week loses nothing. */
    public static final int MAX_BANKED_DIRECTIVES = 7;
    public static final int MAX_ACTIVE_TASKS = 3;
    public static final int BOARD_SIZE = 3;

    private static final String[] TITLES = {
            "Applicant", "Junior Associate", "Associate", "Senior Associate", "Supervisor", "Manager", "Director",
            "Vice President", "Senior Vice President", "Executive Vice President", "Division Head",
            "Branch Director", "Regional Executive"
    };

    /**
     * Credits for one normal task, by level. Index = level. Zero below Level 3.
     * Grows about 1.75x a level, from under a diamond at Level 3 and 1.5 at Level 4 to two stacks of diamonds (128 x 8,192) at Level 12.
     */
    private static final long[] TASK_PAY = {0, 0, 0, 7_000, 12_000, 21_000, 36_000, 64_000, 112_000, 196_000, 344_000, 600_000, 1_048_576};

    /** Each task after the first in a real day pays this much more, up to {@link #MAX_STREAK_BONUS}. */
    public static final int STREAK_BONUS_PERCENT = 10;
    public static final int MAX_STREAK_BONUS = 100;

    /**
     * Bonus percent for the {@code n}th task finished today: 0 for the first, +10% for the second, +20% for the third
     * ... up to +100% from the eleventh on.
     */
    public static int streakBonus(int n) {
        return Math.max(0, Math.min(MAX_STREAK_BONUS, (n - 1) * STREAK_BONUS_PERCENT));
    }

    /** Mob drop sales stop growing at this level, so a lot of rotten flesh never pays like a Level 12 task. */
    public static final int SAMPLE_PAY_LEVEL = 7;

    /** Highest item value the shop sells, by level. 0 = no shop yet, -1 = no cap. */
    private static final long[] SHOP_CAP = {0, 0, 0, 16_384, 32_768, 65_536, 131_072, 262_144, -1, -1, -1, -1, -1};

    /** Guards at a tower, by the highest employee level there. */
    private static final int[] GUARDS = {0, 2, 3, 4, 6, 7, 8, 10, 11, 12, 14, 15, 16};

    private CareerLevels() {}

    public static int clamp(int level) {
        return Math.max(0, Math.min(MAX_LEVEL, level));
    }

    /** English fallback title. The screens use the translation key {@link #titleKey(int)}. */
    public static String title(int level) {
        return TITLES[clamp(level)];
    }

    public static String titleKey(int level) {
        return "middlemanagement.title.level_" + clamp(level);
    }

    /**
     * Task points needed to go from {@code level - 1} to {@code level}. Each promotion asks half again as many as the one
     * before (the person's call), capped so the last levels don't turn into a grind, plus one more task each (0.9.4):
     * 3, 4, 6, 8, 11, 16, 24, then 25 a level, 172 in all. Scaled by the server's pacing setting.
     */
    public static int pointsToReach(int level) {
        if (level <= 1 || level > MAX_LEVEL) {
            return 0;
        }
        double raw = OfficeConfig.firstPromotion() * Math.pow(OfficeConfig.levelGrowth(), level - 2);
        double capped = Math.min(raw, OfficeConfig.maxPointsPerLevel());
        return Math.max(1, (int) Math.round(capped * OfficeConfig.pacingMultiplier())) + 1;
    }

    public static long taskPay(int level) {
        return Math.round(TASK_PAY[clamp(level)] * OfficeConfig.creditMultiplier());
    }

    public static long directivePay(int level) {
        return taskPay(level) * DIRECTIVE_PAY_MULTIPLIER;
    }

    /** What one lot of a mob drop pays before its multiplier. */
    public static long samplePay(int level) {
        return taskPay(Math.min(level, SAMPLE_PAY_LEVEL));
    }

    /** Most credits mob drop sales can earn in a real week: seven directives' pay (it used to be one a day). */
    public static long sampleWeeklyCap(int level) {
        return 7 * directivePay(Math.min(level, SAMPLE_PAY_LEVEL));
    }

    /**
     * Goop the shop will sell you in a real week: tight in the middle game (Levels 4 to 7), loose at 8 to 10, unlimited
     * from 11. -1 = no limit. Farms, Reclamation Units and village trades are the middle game's real Goop supply.
     */
    public static long goopAllowance(int level) {
        if (level >= 11) return -1;
        if (level >= SYNTHESIS_LEVEL) return 4_032;
        return 448;
    }

    public static long shopCap(int level) {
        return SHOP_CAP[clamp(level)];
    }

    public static boolean hasShop(int level) {
        return level >= CREDITS_LEVEL;
    }

    public static int guardsFor(int highestLevel) {
        return GUARDS[clamp(highestLevel)];
    }

    /**
     * Price multiplier, matched to the pack's ProjectE costs (0.9.4): cheap items (value under 10,000) sell at value so a
     * Level 4 task still buys more than a diamond; pricier ones carry ProjectE's markup, 1.75x for valuables (metals,
     * gems, boss drops) and 1.1x for everything else. Levels 9 to 11 shave it down; Level 12 pays list price.
     */
    public static double markup(int level, long value, boolean valuable) {
        if (value < 10_000) {
            return 1.0;
        }
        double share = switch (clamp(level)) {
            case 9 -> 0.8;
            case 10 -> 0.6;
            case 11 -> 0.4;
            case 12 -> 0.0; // the Regional Executive pays list price
            default -> 1.0;
        };
        return 1.0 + (valuable ? 0.75 : 0.10) * share;
    }

    public static long price(int level, long value) {
        return price(level, value, false);
    }

    public static long price(int level, long value, boolean valuable) {
        // Whole-number percent math, so 100,000 x 1.1 is exactly 110,000 (doubles would give 110,000.0000001).
        long percent = Math.round(markup(level, value, valuable) * 100);
        return (value * percent + 99) / 100;
    }

    /** Story act for a level: 0 onboarding, 1 surveying, 2 extraction, 3 colonization, 4 the twist. */
    public static int act(int level) {
        if (level <= 3) return 0;
        if (level <= 6) return 1;
        if (level <= 8) return 2;
        if (level <= 11) return 3;
        return 4;
    }
}
