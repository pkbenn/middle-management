package com.middlemanagement.economy;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.nbt.CompoundTag;

import java.util.List;

/**
 * One mob drop the Biodiversity Program takes. It pays in Goop Blobs, like a goop farm.
 *
 * @param item id of the drop
 * @param lot  how many make one lot
 */
public record SampleEntry(String item, int lot) {
    public static final Codec<SampleEntry> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("item").forGetter(SampleEntry::item),
            Codec.INT.fieldOf("lot").forGetter(SampleEntry::lot)
    ).apply(i, SampleEntry::new));

    public static final Codec<List<SampleEntry>> FILE_CODEC = CODEC.listOf().fieldOf("samples").codec();

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("lot", lot);
        return tag;
    }
}
