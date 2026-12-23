package com.middlemanagement.career;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * One task the desk computer can hand out, loaded from data/&lt;namespace&gt;/middlemanagement/tasks/*.json.
 * Server owners and modpack makers can add or replace these with a datapack.
 *
 * @param type          what kind of task (see {@link TaskType})
 * @param minLevel      lowest career level that can be offered this
 * @param maxLevel      highest career level that can be offered this
 * @param target        what to kill / craft / break / place / eat. An id, or "#tag" for a tag
 * @param location      survey only: "#minecraft:is_jungle", "minecraft:desert", "dim:minecraft:the_nether",
 *                      "below:0" or "structure:#minecraft:village"
 * @param locationKey   translation key for the place's display name (surveys)
 * @param count         how many kills / breaks / crafts / placements / meals
 * @param deliver       item id or "#tag" to hand in at the desk; empty for nothing
 * @param deliverCount  how many to hand in
 * @param directive     true for daily directives (harder, can't be rerolled, pays 10x)
 * @param weight        how often it's picked relative to others
 * @param title         optional translation key for a flavor title ("Replace the burnt-out ceiling lights")
 * @param department    round 18: a department id ("rd", "security", "logistics", "facilities") for that department's
 *                      one extra task a day; empty for ordinary tasks
 * @param grade         difficulty, 1 (routine) to 4 (executive risk). Higher grades pay more and are never rush jobs
 */
public record TaskTemplate(TaskType type, int minLevel, int maxLevel, String target, String location, String locationKey,
                           int count, String deliver, int deliverCount, boolean directive, int weight, String title,
                           String department, int grade) {

    public TaskTemplate(TaskType type, int minLevel, int maxLevel, String target, String location, String locationKey,
                        int count, String deliver, int deliverCount, boolean directive, int weight, String title, String department) {
        this(type, minLevel, maxLevel, target, location, locationKey, count, deliver, deliverCount, directive, weight, title, department, 1);
    }

    public TaskTemplate(TaskType type, int minLevel, int maxLevel, String target, String location, String locationKey,
                        int count, String deliver, int deliverCount, boolean directive, int weight, String title) {
        this(type, minLevel, maxLevel, target, location, locationKey, count, deliver, deliverCount, directive, weight, title, "");
    }

    public static final Codec<TaskType> TYPE_CODEC = Codec.STRING.xmap(
            s -> TaskType.valueOf(s.toUpperCase(java.util.Locale.ROOT)), t -> t.name().toLowerCase(java.util.Locale.ROOT));

    public static final Codec<TaskTemplate> CODEC = RecordCodecBuilder.create(i -> i.group(
            TYPE_CODEC.fieldOf("type").forGetter(TaskTemplate::type),
            Codec.INT.optionalFieldOf("min_level", 1).forGetter(TaskTemplate::minLevel),
            Codec.INT.optionalFieldOf("max_level", CareerLevels.MAX_LEVEL).forGetter(TaskTemplate::maxLevel),
            Codec.STRING.optionalFieldOf("target", "").forGetter(TaskTemplate::target),
            Codec.STRING.optionalFieldOf("location", "").forGetter(TaskTemplate::location),
            Codec.STRING.optionalFieldOf("location_name", "").forGetter(TaskTemplate::locationKey),
            Codec.INT.optionalFieldOf("count", 0).forGetter(TaskTemplate::count),
            Codec.STRING.optionalFieldOf("deliver", "").forGetter(TaskTemplate::deliver),
            Codec.INT.optionalFieldOf("deliver_count", 0).forGetter(TaskTemplate::deliverCount),
            Codec.BOOL.optionalFieldOf("directive", false).forGetter(TaskTemplate::directive),
            Codec.INT.optionalFieldOf("weight", 10).forGetter(TaskTemplate::weight),
            Codec.STRING.optionalFieldOf("title", "").forGetter(TaskTemplate::title),
            Codec.STRING.optionalFieldOf("department", "").forGetter(TaskTemplate::department),
            Codec.intRange(1, 4).optionalFieldOf("grade", 1).forGetter(TaskTemplate::grade)
    ).apply(i, TaskTemplate::new));

    public static final Codec<java.util.List<TaskTemplate>> FILE_CODEC =
            CODEC.listOf().fieldOf("tasks").codec();

    public boolean availableAt(int level) {
        return level >= minLevel && level <= maxLevel;
    }
}
