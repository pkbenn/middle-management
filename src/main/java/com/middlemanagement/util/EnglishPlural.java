package com.middlemanagement.util;

import java.util.Locale;
import java.util.Set;

/** Guesses English plurals of item and mob names (Minecraft only has the singular). Used by the task text. */
public final class EnglishPlural {
    private EnglishPlural() {}

    /** Words that read the same in the plural, or are counted as a mass ("16 Cobblestone", "6 Rotten Flesh"). */
    private static final Set<String> SAME = Set.of(
            "sheep", "fish", "cod", "salmon", "silverfish", "pufferfish", "drowned", "deer", "squid",
            "flesh", "string", "leather", "gunpowder", "coal", "cream", "wheat", "sand", "gravel", "dirt", "glass",
            "wool", "redstone", "dust", "meal", "sugar", "clay", "ice", "snow", "netherrack", "obsidian", "terracotta",
            "concrete", "quartz", "lazuli", "cobblestone", "stone", "deepslate", "blackstone", "wood", "kelp", "milk",
            "bread", "beef", "mutton", "moss", "mud", "sculk", "prismarine",
            "purpur", "basalt", "calcite", "tuff", "ore", "debris", "wart", "bamboo", "paper", "grass", "soil",
            "netherite", "copper", "iron", "gold", "amethyst", "goop", "slime", "magma", "lava",
            "water", "seagrass", "lichen", "dripstone", "glowstone");

    /** Mobs whose plural is the same word. */
    private static final Set<String> SAME_MOBS = Set.of("sheep", "fish", "cod", "salmon", "silverfish", "pufferfish", "drowned", "deer");

    public static String plural(String name, boolean entity) {
        if (name.isEmpty()) return name;
        int of = name.indexOf(" of ");
        if (of > 0) return plural(name.substring(0, of), entity) + name.substring(of);
        int space = name.lastIndexOf(' ');
        String head = name.substring(0, space + 1);
        String word = name.substring(space + 1);
        return head + pluralWord(word, entity);
    }

    private static String pluralWord(String word, boolean entity) {
        String lower = word.toLowerCase(Locale.ROOT);
        if (lower.isEmpty() || !Character.isLetter(lower.charAt(lower.length() - 1))) return word;
        if ((lower.endsWith("s") && !lower.endsWith("ss")) || (entity ? SAME_MOBS.contains(lower) : SAME.contains(lower))) return word;
        if (!entity && (lower.equals("chicken") || lower.equals("rabbit"))) return word;
        if (lower.endsWith("man")) return word.substring(0, word.length() - 3) + match(word, "men");
        if (lower.equals("wolf") || lower.equals("leaf") || lower.equals("loaf") || lower.endsWith("shelf") || lower.equals("half")) {
            return word.substring(0, word.length() - 1) + match(word, "ves");
        }
        if (lower.equals("potato") || lower.equals("tomato")) return word + match(word, "es");
        if (lower.endsWith("y") && lower.length() > 1 && "aeiou".indexOf(lower.charAt(lower.length() - 2)) < 0) {
            return word.substring(0, word.length() - 1) + match(word, "ies");
        }
        if (lower.endsWith("ss") || lower.endsWith("ch") || lower.endsWith("sh") || lower.endsWith("x") || lower.endsWith("z")) return word + match(word, "es");
        return word + match(word, "s");
    }

    /** Keeps SHOUTED names shouted. */
    private static String match(String word, String suffix) {
        return word.equals(word.toUpperCase(Locale.ROOT)) && word.length() > 1 ? suffix.toUpperCase(Locale.ROOT) : suffix;
    }
}
