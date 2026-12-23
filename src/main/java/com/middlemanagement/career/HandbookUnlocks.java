package com.middlemanagement.career;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.union.Union;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * Round 16: when a handbook entry opens. A condition is a list of requirements joined with commas (all of them) and
 * bars (any group): {@code level:4}, {@code item:goop_shard}, {@code union:1}, {@code mail:1}, {@code board}, {@code won}, {@code hired},
 * {@code always}. For example {@code item:signal_jammer|level:9}. Used by the handbook's {@code <Unlock>} tag.
 */
public final class HandbookUnlocks {
    private HandbookUnlocks() {}

    public static boolean test(CareerData data, String when) {
        if (when == null || when.isBlank()) return true;
        for (String any : when.split("\\|")) {
            boolean all = true;
            for (String need : any.split(",")) {
                if (!one(data, need.trim())) {
                    all = false;
                    break;
                }
            }
            if (all) return true;
        }
        return false;
    }

    static boolean one(CareerData data, String need) {
        if (need.isEmpty() || need.equals("always")) return true;
        if (need.equals("hired")) return data.hired;
        if (need.equals("board")) return Union.board(data);
        if (need.equals("won")) return Union.wins(data) > 0;
        int colon = need.indexOf(':');
        if (colon < 0) return false;
        String kind = need.substring(0, colon), arg = need.substring(colon + 1);
        try {
            return switch (kind) {
                case "level" -> data.hired && data.level >= Integer.parseInt(arg);
                case "union" -> Union.step(data) >= Integer.parseInt(arg);
                case "mail" -> Union.mail(data) >= Integer.parseInt(arg);   // Pike's first email goes out when the takeover starts
                case "item" -> Discoveries.seen(data, arg);
                default -> false;
            };
        } catch (NumberFormatException e) {
            return false;
        }
    }

    /** What a locked entry says about how to open it: the first thing missing from the first group. */
    public static Component hint(CareerData data, String when) {
        String first = when == null ? "" : when.split("\\|")[0];
        for (String need : first.split(",")) {
            need = need.trim();
            if (one(data, need)) continue;
            if (need.startsWith("level:")) {
                return Component.translatable("middlemanagement.handbook.locked.level", need.substring(6));
            }
            if (need.startsWith("item:")) {
                String arg = need.substring(5);
                ResourceLocation id = arg.contains(":") ? ResourceLocation.tryParse(arg) : ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, arg);
                Component name = id != null && BuiltInRegistries.ITEM.containsKey(id)
                        ? BuiltInRegistries.ITEM.get(id).getDescription() : Component.literal(arg);
                return Component.translatable("middlemanagement.handbook.locked.item", name);
            }
            if (need.equals("hired")) return Component.translatable("middlemanagement.handbook.locked.hired");
            return Component.translatable("middlemanagement.handbook.locked.classified");
        }
        return Component.translatable("middlemanagement.handbook.locked.classified");
    }
}
