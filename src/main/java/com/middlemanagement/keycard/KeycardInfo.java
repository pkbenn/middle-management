package com.middlemanagement.keycard;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.UUID;

/**
 * What is printed on a keycard. Stored on the item stack as a data component.
 *
 * @param owner    the employee it was issued to (override cards: nobody, any player may use them)
 * @param name     the owner's name, for the tooltip
 * @param serial   matches the owner's current card serial; a reprint bumps the serial and voids older cards
 * @param level    clearance level, 1 to 12
 * @param override a creative "Executive Override" card: works for anyone and can set your career level
 */
public record KeycardInfo(UUID owner, String name, int serial, int level, boolean override) {
    public static final UUID NOBODY = new UUID(0L, 0L);

    public static final Codec<KeycardInfo> CODEC = RecordCodecBuilder.create(i -> i.group(
            UUIDUtil.CODEC.fieldOf("owner").forGetter(KeycardInfo::owner),
            Codec.STRING.fieldOf("name").forGetter(KeycardInfo::name),
            Codec.INT.fieldOf("serial").forGetter(KeycardInfo::serial),
            Codec.INT.fieldOf("level").forGetter(KeycardInfo::level),
            Codec.BOOL.optionalFieldOf("override", false).forGetter(KeycardInfo::override)
    ).apply(i, KeycardInfo::new));

    public static final StreamCodec<ByteBuf, KeycardInfo> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, KeycardInfo::owner,
            ByteBufCodecs.STRING_UTF8, KeycardInfo::name,
            ByteBufCodecs.VAR_INT, KeycardInfo::serial,
            ByteBufCodecs.VAR_INT, KeycardInfo::level,
            ByteBufCodecs.BOOL, KeycardInfo::override,
            KeycardInfo::new);

    public static KeycardInfo override(int level) {
        return new KeycardInfo(NOBODY, "", 0, level, true);
    }

    public KeycardInfo withLevel(int newLevel) {
        return new KeycardInfo(owner, name, serial, newLevel, override);
    }
}
