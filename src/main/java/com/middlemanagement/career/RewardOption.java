package com.middlemanagement.career;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.nbt.CompoundTag;

/**
 * One choice in a promotion's "pick 1 of 3". Either an item stack or a credit grant.
 * Loaded from data/&lt;namespace&gt;/middlemanagement/rewards/level_N.json.
 */
public record RewardOption(String item, int count, long credits) {
    public static final Codec<RewardOption> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.optionalFieldOf("item", "").forGetter(RewardOption::item),
            Codec.INT.optionalFieldOf("count", 1).forGetter(RewardOption::count),
            Codec.LONG.optionalFieldOf("credits", 0L).forGetter(RewardOption::credits)
    ).apply(i, RewardOption::new));

    public static final Codec<java.util.List<RewardOption>> FILE_CODEC =
            CODEC.listOf().fieldOf("options").codec();

    public boolean isCredits() {
        return item.isEmpty();
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putString("item", item);
        tag.putInt("count", count);
        tag.putLong("credits", credits);
        return tag;
    }

    public static RewardOption load(CompoundTag tag) {
        return new RewardOption(tag.getString("item"), tag.getInt("count"), tag.getLong("credits"));
    }
}
