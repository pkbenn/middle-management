package com.middlemanagement.career;

import net.minecraft.nbt.CompoundTag;

import java.util.ArrayList;
import java.util.List;

/**
 * Which inbox memos an employee has read. New memos must be read (scrolled to the end) before they can take new work.
 * Kept in CareerData.extras under "inbox": "read" (memo numbers) and "tracked" (false for employees from before this
 * existed, whose old memos count as read the first time they're seen).
 */
public final class Inbox {
    private Inbox() {}

    /** Every memo in this employee's inbox: company memos up to their level, the board's memo, Dr. Pike's emails. */
    public static List<Integer> memos(CareerData d) {
        List<Integer> out = new ArrayList<>();
        for (int m = 1; m <= Math.max(1, d.level); m++) out.add(m);
        if (com.middlemanagement.union.Union.board(d)) out.add(com.middlemanagement.union.Union.BOARD_MEMO);
        for (int i = 1; i <= com.middlemanagement.union.Union.mail(d); i++) out.add(com.middlemanagement.union.Union.MAIL_BASE + i);
        return out;
    }

    private static CompoundTag tag(CareerData d) {
        if (!d.extras.contains("inbox")) d.extras.put("inbox", new CompoundTag());
        return d.extras.getCompound("inbox");
    }

    public static boolean isRead(CareerData d, int memo) {
        if (!d.extras.getCompound("inbox").getBoolean("tracked")) return true;
        for (int m : d.extras.getCompound("inbox").getIntArray("read")) if (m == memo) return true;
        return false;
    }

    public static void markRead(CareerData d, int memo) {
        if (isRead(d, memo) || !memos(d).contains(memo)) return;
        int[] old = tag(d).getIntArray("read");
        int[] read = java.util.Arrays.copyOf(old, old.length + 1);
        read[old.length] = memo;
        tag(d).putIntArray("read", read);
    }

    public static int unread(CareerData d) {
        int n = 0;
        for (int m : memos(d)) if (!isRead(d, m)) n++;
        return n;
    }

    /** Admin level changes: the whole inbox counts as read. */
    public static void readAll(CareerData d) {
        tag(d).putBoolean("tracked", false);
        track(d, true);
    }

    /** Starts tracking: with {@code markExisting}, everything already in the inbox counts as read. */
    public static void track(CareerData d, boolean markExisting) {
        CompoundTag t = tag(d);
        if (t.getBoolean("tracked")) return;
        t.putIntArray("read", markExisting ? memos(d).stream().mapToInt(Integer::intValue).toArray() : new int[0]);
        t.putBoolean("tracked", true);
    }
}
