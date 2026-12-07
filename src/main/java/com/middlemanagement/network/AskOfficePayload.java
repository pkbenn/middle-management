package com.middlemanagement.network;

import com.middlemanagement.MiddleManagement;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Client to server: the "Where's your office?" button on a company employee's trade screen. Carries nothing: the
 * server answers for whichever employee is trading with the sender, if any.
 */
public record AskOfficePayload() implements CustomPacketPayload {
    public static final AskOfficePayload INSTANCE = new AskOfficePayload();
    public static final Type<AskOfficePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "ask_office"));
    public static final StreamCodec<ByteBuf, AskOfficePayload> STREAM_CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
