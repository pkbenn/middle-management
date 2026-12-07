package com.middlemanagement.network;

import com.middlemanagement.MiddleManagement;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Server to client: a remote view started (target name, ticks left) or ended (empty name). Drives the view overlay. */
public record RemoteViewPayload(String target, String feed, int ticks) implements CustomPacketPayload {
    public static final Type<RemoteViewPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "remote_view"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RemoteViewPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(64), RemoteViewPayload::target,
            ByteBufCodecs.stringUtf8(16), RemoteViewPayload::feed,
            ByteBufCodecs.VAR_INT, RemoteViewPayload::ticks,
            RemoteViewPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
