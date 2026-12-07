package com.middlemanagement.career;

import net.minecraft.util.RandomSource;

import java.util.Locale;

/** The filing minigame: the terminal shows a form code and you type it back exactly. */
public final class Paperwork {
    private static final String[] FORMS = {"FORM", "MEMO", "TICKET", "REQ", "CLAIM", "WAIVER", "AUDIT", "LEDGER"};
    private static final String[] SUFFIX = {"A", "B", "C", "D", "K", "R", "X", "Z"};

    private Paperwork() {}

    /** Something like "FORM 88-B 4417". */
    public static String newCode(RandomSource random) {
        return FORMS[random.nextInt(FORMS.length)] + " "
                + (10 + random.nextInt(90)) + "-" + SUFFIX[random.nextInt(SUFFIX.length)] + " "
                + (1000 + random.nextInt(9000));
    }

    public static boolean matches(String code, String typed) {
        return normalize(code).equals(normalize(typed));
    }

    private static String normalize(String s) {
        return s == null ? "" : s.trim().replaceAll("\\s+", " ").toUpperCase(Locale.ROOT);
    }
}
