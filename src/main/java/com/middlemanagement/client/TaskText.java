package com.middlemanagement.client;

import com.middlemanagement.career.ActiveTask;
import com.middlemanagement.util.ItemMatch;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** Turns a task into readable text for the screens and the tracker. */
public final class TaskText {
    private TaskText() {}

    public static Component itemName(String spec) {
        ItemStack stack = ItemMatch.displayStack(spec);
        Component name = stack.isEmpty() ? Component.literal(spec) : stack.getHoverName();
        return ItemMatch.isTag(spec) ? Component.translatable("middlemanagement.task.any", name) : name;
    }

    public static Component blockName(String spec) {
        ItemStack stack = ItemMatch.displayBlock(spec);
        Component name = stack.isEmpty() ? Component.literal(spec) : stack.getHoverName();
        return ItemMatch.isTag(spec) ? Component.translatable("middlemanagement.task.any", name) : name;
    }

    public static Component entityName(String spec) {
        if (ItemMatch.isTag(spec)) {
            return Component.literal(spec.substring(spec.indexOf(':') + 1).replace('_', ' '));
        }
        ResourceLocation id = ResourceLocation.tryParse(spec);
        if (id == null || !BuiltInRegistries.ENTITY_TYPE.containsKey(id)) return Component.literal(spec);
        return BuiltInRegistries.ENTITY_TYPE.get(id).getDescription();
    }

    public static Component placeName(ActiveTask task) {
        if (!task.locationKey.isEmpty()) return Component.translatable(task.locationKey);
        return Component.literal(task.location);
    }

    /** One line: what to do, naming the hand-in when there is one. */
    public static MutableComponent describe(ActiveTask t) {
        return switch (t.type) {
            case SPECIMEN -> !t.location.isEmpty() ? (t.needsDelivery()
                    ? Component.translatable("middlemanagement.task.specimen_in_deliver", t.count, Plurals.of(t.count, entityName(t.target), true),
                            placeName(t), t.deliverCount, items(t.deliverCount, t.deliver))
                    : Component.translatable("middlemanagement.task.specimen_in", t.count, Plurals.of(t.count, entityName(t.target), true), placeName(t)))
                    : t.needsDelivery()
                    ? Component.translatable("middlemanagement.task.specimen_deliver", t.count, Plurals.of(t.count, entityName(t.target), true),
                            t.deliverCount, items(t.deliverCount, t.deliver))
                    : Component.translatable("middlemanagement.task.specimen", t.count, Plurals.of(t.count, entityName(t.target), true));
            case SUPPLY -> Component.translatable("middlemanagement.task.supply", t.deliverCount, items(t.deliverCount, t.deliver));
            case SURVEY -> withHandIn(Component.translatable("middlemanagement.task.survey", t.count, blocks(t.count, t.target), placeName(t)), t,
                    "middlemanagement.task.and_bring_back");
            case PRODUCTION -> withHandIn(Component.translatable("middlemanagement.task.production", t.count, items(t.count, t.target)), t,
                    "middlemanagement.task.and_hand_in");
            case RENOVATION -> Component.translatable("middlemanagement.task.renovation", t.count, blocks(t.count, t.target));
            case WELLNESS -> Component.translatable("middlemanagement.task.wellness", t.count, items(t.count, t.target));
            case PAPERWORK -> Component.translatable("middlemanagement.task.paperwork", t.code.split(" ")[0]);
            case RAID -> Component.translatable("middlemanagement.task.raid");
            case SCAN -> Component.translatable("middlemanagement.task.scan", t.count, Plurals.of(t.count, entityName(t.target), true));
            case OUTREACH -> Component.translatable("middlemanagement.task.outreach", t.count, blocks(t.count, t.target));
            case ACQUIRE -> Component.translatable("middlemanagement.task.acquire");
        };
    }

    private static Component items(int count, String spec) {
        return Plurals.of(count, itemName(spec), false);
    }

    private static Component blocks(int count, String spec) {
        return Plurals.of(count, blockName(spec), false);
    }

    /** "... and bring them back" when the hand-in is what you gathered, else "... and bring back 16 Snowballs". */
    private static MutableComponent withHandIn(MutableComponent objective, ActiveTask t, String key) {
        if (!t.needsDelivery()) return objective;
        if (t.deliver.equals(t.target) && t.deliverCount == t.count) {
            return objective.append(Component.translatable(key + (t.count == 1 ? ".it" : ".them")));
        }
        return objective.append(Component.translatable(key, t.deliverCount, items(t.deliverCount, t.deliver)));
    }

    /** The one-line brief under a task's name, or null if it has none. */
    @org.jetbrains.annotations.Nullable
    public static Component brief(ActiveTask t) {
        String key = t.title + ".desc";
        return t.title.isEmpty() || !net.minecraft.client.resources.language.I18n.exists(key) ? null : Component.translatable(key);
    }

    /** " [HAZARDOUS +PAY]": how hard the job is and whether it pays extra, never how much. */
    public static MutableComponent grade(ActiveTask t) {
        return Component.translatable("middlemanagement.task.grade." + Math.max(1, Math.min(4, t.grade)), t.bonus ? " +PAY" : "")
                .withStyle(t.grade >= 3 ? net.minecraft.ChatFormatting.RED : t.grade == 2 ? net.minecraft.ChatFormatting.YELLOW : net.minecraft.ChatFormatting.DARK_GREEN);
    }

    /** Title line: the flavor title if the task has one, else the type name. */
    public static MutableComponent title(ActiveTask t) {
        MutableComponent base = !t.title.isEmpty()
                ? Component.translatable(t.title)
                : Component.translatable("middlemanagement.task.type." + t.type.name().toLowerCase(java.util.Locale.ROOT));
        MutableComponent named = t.directive ? Component.translatable("middlemanagement.task.directive_prefix", base) : base;
        named.append(grade(t));
        if (t.rushMinutes <= 0) return named;
        long left = t.rushLeft();
        // On the board: the time you'll get. Accepted: the clock, red in the last minute.
        return left < 0 ? named.append(Component.translatable("middlemanagement.task.rush_offer", t.rushMinutes).withStyle(net.minecraft.ChatFormatting.GOLD))
                : named.append(Component.literal(" " + clock(left)).withStyle(left < 60_000 ? net.minecraft.ChatFormatting.RED : net.minecraft.ChatFormatting.GOLD));
    }

    /** m:ss */
    public static String clock(long ms) {
        long s = (ms + 999) / 1000;
        return s / 60 + ":" + String.format("%02d", s % 60);
    }

    /** Short progress text, e.g. "3/8" or "ready". */
    public static Component progress(ActiveTask t, net.minecraft.world.entity.player.Player player) {
        if (t.type == com.middlemanagement.career.TaskType.PAPERWORK) {
            return Component.translatable("middlemanagement.task.progress.form");
        }
        if (!t.objectiveDone()) {
            return Component.translatable("middlemanagement.task.progress.count", t.progress, Math.max(1, t.count));
        }
        if (t.needsDelivery()) {
            int have = ItemMatch.count(player, t.deliver);
            return Component.translatable("middlemanagement.task.progress.deliver", Math.min(have, t.deliverCount),
                    t.deliverCount, itemName(t.deliver));
        }
        return Component.translatable("middlemanagement.task.progress.ready");
    }
}
