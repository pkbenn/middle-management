package com.middlemanagement.economy;

import net.minecraft.nbt.CompoundTag;

/**
 * The last credit or Goop trade a player made, so it can be undone ("I bought 64 by accident").
 *
 * @param kind         "buy", "sell_sample" or "goop"; picks the message shown
 * @param paidItem     item id the player handed over ("" for none)
 * @param paidCount    how many
 * @param gotItem      item id the player received ("" for none)
 * @param gotCount     how many
 * @param creditsDelta credits the player gained (negative: spent)
 * @param discovery    sample sales: whether it was the first sale of that type (paid double)
 * @param day          real day of the trade; sample counters only roll back on the same day
 */
public record Transaction(String kind, String paidItem, int paidCount, String gotItem, int gotCount, long creditsDelta,
                          boolean discovery, long day) {

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putString("kind", kind);
        tag.putString("paidItem", paidItem);
        tag.putInt("paidCount", paidCount);
        tag.putString("gotItem", gotItem);
        tag.putInt("gotCount", gotCount);
        tag.putLong("credits", creditsDelta);
        tag.putBoolean("discovery", discovery);
        tag.putLong("day", day);
        return tag;
    }

    public static Transaction load(CompoundTag tag) {
        return new Transaction(tag.getString("kind"), tag.getString("paidItem"), tag.getInt("paidCount"),
                tag.getString("gotItem"), tag.getInt("gotCount"), tag.getLong("credits"), tag.getBoolean("discovery"),
                tag.getLong("day"));
    }
}
