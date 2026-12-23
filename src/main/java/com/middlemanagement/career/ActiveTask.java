package com.middlemanagement.career;

import net.minecraft.nbt.CompoundTag;

import java.util.UUID;

/**
 * A task on a player's board or in progress. It copies everything it needs from its template, so a task the
 * player already took keeps working even if a datapack later changes or removes the template.
 */
public final class ActiveTask {
    public String id;
    public String templateId;
    public TaskType type;
    public String target;
    public String location;
    public String locationKey;
    public int count;
    public String deliver;
    public int deliverCount;
    public boolean directive;
    /** Kills / breaks / crafts / placements / meals so far. */
    public int progress;
    /** Paperwork: the code the player must type. */
    public String code = "";
    /** Optional translation key for a flavor title. */
    public String title = "";
    /** Rush task: real minutes allowed once accepted (0 = no timer). Late = full credits, no task credit. */
    public int rushMinutes;
    /** Difficulty, 1 to 4 (see {@link TaskTemplate}). Tasks saved before grades existed are routine. */
    public int grade = 1;
    /** Pays more than the standard rate for the level it was offered at. The board says so, never by how much. */
    public boolean bonus;
    /** Rush deadline (this machine's clock, ms) once accepted; 0 on the board. Saved as time left, so offline time is free. */
    public long deadline;
    /** Already told this rush job ran late (not saved; a restart repeats the note once). */
    public boolean lateWarned;

    /** Real minutes for a rush version of this task: about 12 for 64 items, more for kills, 5 to 30, plus travel. */
    public static int rushMinutesFor(ActiveTask t) {
        int size = Math.max(t.count * (t.type == TaskType.SPECIMEN ? 3 : 1), t.deliverCount);
        // A job with a place on it gets 20 more for the trip there.
        return Math.max(5, Math.min(30, 6 + size / 10)) + (t.location.isEmpty() ? 0 : 20);
    }

    /** Milliseconds left on the rush clock, or -1 if this task has none running. */
    public long rushLeft() {
        return deadline > 0 ? Math.max(0, deadline - System.currentTimeMillis()) : -1;
    }

    public void startRush() {
        if (rushMinutes > 0) deadline = System.currentTimeMillis() + rushMinutes * 60_000L;
    }

    private ActiveTask() {}

    /**
     * Counts grow 25% for each level you are past the task's first level, up to 3x (0.9.4: the person wants work to get
     * harder as you climb). Single-target jobs (one boss, one beacon) stay at one.
     */
    public static int scaled(int base, TaskTemplate t, int level) {
        if (base <= 1) return base;
        double factor = Math.min(3.0, 1.0 + 0.25 * Math.max(0, level - t.minLevel()));
        return (int) Math.round(base * factor);
    }

    public static ActiveTask fromTemplate(String templateId, TaskTemplate t, String code) {
        return fromTemplate(templateId, t, code, t.minLevel());
    }

    public static ActiveTask fromTemplate(String templateId, TaskTemplate t, String code, int level) {
        ActiveTask a = new ActiveTask();
        a.id = UUID.randomUUID().toString();
        a.templateId = templateId;
        a.type = t.type();
        a.target = t.target();
        a.location = t.location();
        a.locationKey = t.locationKey();
        a.count = scaled(t.count(), t, level);
        a.deliver = t.deliver();
        a.deliverCount = scaled(t.deliverCount(), t, level);
        a.directive = t.directive();
        a.code = code == null ? "" : code;
        a.title = t.title();
        a.grade = t.grade();
        a.bonus = t.payAt(level) > CareerLevels.taskPay(level) / Math.max(0.0001, com.middlemanagement.OfficeConfig.creditMultiplier()) * (t.directive() ? CareerLevels.DIRECTIVE_PAY_MULTIPLIER : 1);
        return a;
    }

    /** True when the in-world part is done (or there is none). Delivery is checked separately at the desk. */
    public boolean objectiveDone() {
        if (!type.tracked) {
            return type != TaskType.PAPERWORK;
        }
        return progress >= Math.max(1, count);
    }

    public boolean needsDelivery() {
        return deliver != null && !deliver.isEmpty() && deliverCount > 0;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putString("id", id);
        tag.putString("template", templateId);
        tag.putString("type", type.name());
        tag.putString("target", target);
        tag.putString("location", location);
        tag.putString("locationKey", locationKey);
        tag.putInt("count", count);
        tag.putString("deliver", deliver);
        tag.putInt("deliverCount", deliverCount);
        tag.putBoolean("directive", directive);
        tag.putInt("progress", progress);
        tag.putString("code", code);
        tag.putString("title", title);
        tag.putInt("rush", rushMinutes);
        tag.putInt("grade", grade);
        tag.putBoolean("bonus", bonus);
        if (deadline > 0) tag.putLong("rushLeft", rushLeft());
        return tag;
    }

    public static ActiveTask load(CompoundTag tag) {
        ActiveTask a = new ActiveTask();
        a.id = tag.getString("id");
        a.templateId = tag.getString("template");
        try {
            a.type = TaskType.valueOf(tag.getString("type"));
        } catch (IllegalArgumentException e) {
            a.type = TaskType.SUPPLY;
        }
        a.target = tag.getString("target");
        a.location = tag.getString("location");
        a.locationKey = tag.getString("locationKey");
        a.count = tag.getInt("count");
        a.deliver = tag.getString("deliver");
        a.deliverCount = tag.getInt("deliverCount");
        a.directive = tag.getBoolean("directive");
        a.progress = tag.getInt("progress");
        a.code = tag.getString("code");
        a.title = tag.getString("title");
        a.rushMinutes = tag.getInt("rush");
        a.grade = Math.max(1, Math.min(4, tag.getInt("grade")));
        a.bonus = tag.getBoolean("bonus");
        if (tag.contains("rushLeft")) a.deadline = System.currentTimeMillis() + tag.getLong("rushLeft");
        return a;
    }
}
