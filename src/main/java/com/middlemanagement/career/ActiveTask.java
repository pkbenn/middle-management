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

    private ActiveTask() {}

    /**
     * Task counts used to grow 25% a level inside a task's band. They don't any more: pay already rises 1.75x a level,
     * and a higher level shouldn't mean longer evenings. Kept as a hook so a datapack-driven curve can come back.
     */
    public static int scaled(int base, TaskTemplate t, int level) {
        return base;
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
        return a;
    }
}
