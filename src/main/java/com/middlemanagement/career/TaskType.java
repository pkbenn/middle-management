package com.middlemanagement.career;

/** The kinds of task the desk computer hands out. How each is checked is in {@link TaskTracker}. */
public enum TaskType {
    /** Kill {@code count} of a mob (you land the final hit), then deliver its drops. */
    SPECIMEN(true),
    /** Deliver items to the desk. Also used for vendor orders (any mod's item, picked by tag). */
    SUPPLY(false),
    /** Break {@code count} blocks in a named kind of place, then deliver them. */
    SURVEY(true),
    /** Craft {@code count} of an item, then deliver it. */
    PRODUCTION(true),
    /** Place {@code count} blocks inside your tower. */
    RENOVATION(true),
    /** Eat {@code count} of an item (Goop) inside your tower. */
    WELLNESS(true),
    /** Type a form code back into the terminal. */
    PAPERWORK(false),
    /** Win a village raid. */
    RAID(true),
    /** Use a Pocket Scanner on {@code count} of a creature (bosses, rare animals). */
    SCAN(true),
    /** Place {@code count} blocks (cameras, company bookshelves) in a village. */
    OUTREACH(true),
    /** Use the Partnership Charter (given when you accept) on a village bell. */
    ACQUIRE(true);

    /** Whether the task has a progress counter that game events fill in. */
    public final boolean tracked;

    TaskType(boolean tracked) {
        this.tracked = tracked;
    }

    /** Whether counts grow with level inside a task's band (see ActiveTask.scaled). */
    public boolean scales() {
        return this == SPECIMEN || this == SUPPLY || this == SURVEY || this == PRODUCTION || this == RENOVATION;
    }
}
