package com.middlemanagement.career;

import net.minecraft.util.RandomSource;

import java.util.Locale;

/** The filing minigame: the terminal shows a form code and you type it back exactly. */
public final class Paperwork {
    private static final String[] FORMS = {"FORM", "MEMO", "TICKET", "REQ", "CLAIM", "WAIVER", "AUDIT", "LEDGER"};
    private static final String[] SUFFIX = {"A", "B", "C", "D", "K", "R", "X", "Z"};
    private static final String[] DEPTS = {"HR", "LEGAL", "SALES", "PAYROLL", "SECURITY", "ARCHIVES", "FACILITIES", "COMPLIANCE"};
    /** Seconds to type a form once it's open (the screen counts down; the server allows a little lag on top). */
    public static final int SECONDS = 20;
    private static final long GRACE_MS = 2_000;
    /** When each player last opened which form: player -> "taskId|millis". In memory only. */
    private static final java.util.Map<java.util.UUID, String> OPENED = new java.util.concurrent.ConcurrentHashMap<>();

    private Paperwork() {}

    /** Something like "LEDGER 88-B 4417 PAYROLL ZR-207 COPY 3" (up to about 40 characters). */
    public static String newCode(RandomSource random) {
        return FORMS[random.nextInt(FORMS.length)] + " "
                + (10 + random.nextInt(90)) + "-" + SUFFIX[random.nextInt(SUFFIX.length)] + " "
                + (1000 + random.nextInt(9000)) + " "
                + DEPTS[random.nextInt(DEPTS.length)] + " "
                + SUFFIX[random.nextInt(SUFFIX.length)] + SUFFIX[random.nextInt(SUFFIX.length)] + "-" + (100 + random.nextInt(900)) + " "
                + "COPY " + (2 + random.nextInt(8));
    }

    public static void opened(java.util.UUID player, String taskId) {
        OPENED.put(player, taskId + "|" + System.currentTimeMillis());
    }

    /** Whether this form was opened no more than {@link #SECONDS} (plus lag) ago. Uses up the opening either way. */
    public static boolean inTime(java.util.UUID player, String taskId) {
        String o = OPENED.remove(player);
        if (o == null || !o.startsWith(taskId + "|")) return false;
        return System.currentTimeMillis() - Long.parseLong(o.substring(taskId.length() + 1)) <= SECONDS * 1000L + GRACE_MS;
    }

    public static boolean matches(String code, String typed) {
        return normalize(code).equals(normalize(typed));
    }

    private static String normalize(String s) {
        return s == null ? "" : s.trim().replaceAll("\\s+", " ").toUpperCase(Locale.ROOT);
    }
}
