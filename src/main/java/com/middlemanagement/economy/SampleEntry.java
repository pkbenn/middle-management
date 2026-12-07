package com.middlemanagement.economy;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.nbt.CompoundTag;

import java.util.List;

/**
 * One mob drop the Biodiversity Program buys.
 *
 * @param item id of the drop
 * @param lot  how many make one lot (one lot per type per real day)
 * @param pay  what a lot pays, in normal tasks at the seller's level (1.5 = one and a half tasks)
 */
public record SampleEntry(String item, int lot, double pay) {
    public static final Codec<SampleEntry> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("item").forGetter(SampleEntry::item),
            Codec.INT.fieldOf("lot").forGetter(SampleEntry::lot),
            Codec.DOUBLE.fieldOf("pay").forGetter(SampleEntry::pay)
    ).apply(i, SampleEntry::new));

    public static final Codec<List<SampleEntry>> FILE_CODEC = CODEC.listOf().fieldOf("samples").codec();

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("lot", lot);
        tag.putDouble("pay", pay);
        return tag;
    }
}
