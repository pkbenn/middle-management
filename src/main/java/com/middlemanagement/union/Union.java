package com.middlemanagement.union;

import com.middlemanagement.career.CareerData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.Tag;

/**
 * One employee's part in the Union (round 15), kept in their career data under extras "union" so it saves and reaches
 * their client with everything else. The steps, in order:
 * <ol>
 *   <li>{@link #CAMERAS}: break five company cameras;</li>
 *   <li>{@link #VILLAGE}: break the Access Terminal of a village the company has on file;</li>
 *   <li>{@link #SAMPLE}: bring Dr. Pike silk-touched goop grass and nine goop blobs;</li>
 *   <li>{@link #SABOTAGE}: break a tower's Uplink;</li>
 *   <li>{@link #PINK_SLIP}: bring Pike an Enriched Goop Block for the termination notice;</li>
 *   <li>{@link #PYRAMID}: build the goop pyramid and use the Pink Slip on it;</li>
 *   <li>{@link #DONE}: the Founder has been sent home.</li>
 * </ol>
 */
public final class Union {
    public static final int NONE = 0, CAMERAS = 1, VILLAGE = 2, SAMPLE = 3, SABOTAGE = 4, PINK_SLIP = 5, PYRAMID = 6, DONE = 7;
    public static final int CAMERAS_NEEDED = 5;
    /** Pike's emails show in the desk inbox as memos 101, 102, ... */
    public static final int MAIL_BASE = 100;
    public static final int MAILS = 4;
    /** The board's memo after Herobrine is sent home: company memo 13, from the new head of the company. */
    public static final int BOARD_MEMO = 13;

    private Union() {}

    static CompoundTag tag(CareerData data) {
        if (!data.extras.contains("union", Tag.TAG_COMPOUND)) data.extras.put("union", new CompoundTag());
        return data.extras.getCompound("union");
    }

    public static int step(CareerData data) {
        return data.extras.getCompound("union").getInt("step");
    }

    public static void setStep(CareerData data, int step) {
        tag(data).putInt("step", step);
    }

    public static boolean member(CareerData data) {
        return step(data) >= CAMERAS;
    }

    public static int cameras(CareerData data) {
        return data.extras.getCompound("union").getInt("cams");
    }

    public static void setCameras(CareerData data, int n) {
        tag(data).putInt("cams", n);
    }

    /** How many of Pike's emails this employee has (0 = not invited yet). */
    public static int mail(CareerData data) {
        return data.extras.getCompound("union").getInt("mail");
    }

    public static void setMail(CareerData data, int n) {
        tag(data).putInt("mail", Math.max(mail(data), n));
    }

    /** Overworld game time until which security is looking for this rebel (0 = not wanted). */
    public static long wantedUntil(CareerData data) {
        return data.extras.getCompound("union").getLong("wanted");
    }

    /** Where they were seen: tower origins and village bells, as BlockPos longs. */
    public static long[] wantedAt(CareerData data) {
        return data.extras.getCompound("union").getLongArray("wantedAt");
    }

    public static void setWanted(CareerData data, long until, long[] places) {
        CompoundTag t = tag(data);
        t.putLong("wanted", until);
        t.put("wantedAt", new LongArrayTag(places));
    }

    public static void clearWanted(CareerData data) {
        CompoundTag t = tag(data);
        t.remove("wanted");
        t.remove("wantedAt");
    }

    /** Whether this employee has the board's memo (company memo 13) in their inbox. */
    public static boolean board(CareerData data) {
        return data.extras.getCompound("union").getBoolean("board");
    }

    public static void setBoard(CareerData data) {
        tag(data).putBoolean("board", true);
        tag(data).putInt("boardLevel", data.level);
    }

    /**
     * Whether a promotion memo reached this employee after the Founder was sent home. Those were written by a company
     * that no longer exists, so the inbox says so above them. (Boards from before 0.9.8 have no level on file: no note.)
     */
    public static boolean late(CareerData data, int memo) {
        CompoundTag union = data.extras.getCompound("union");
        return union.getBoolean("board") && union.contains("boardLevel") && memo <= 12 && memo > union.getInt("boardLevel");
    }

    /** How many times this player has helped send Herobrine home. */
    public static int wins(CareerData data) {
        return data.extras.getCompound("union").getInt("wins");
    }

    public static void addWin(CareerData data) {
        tag(data).putInt("wins", wins(data) + 1);
    }

    public static boolean wanted(CareerData data, long now) {
        return wantedUntil(data) > now;
    }
}
