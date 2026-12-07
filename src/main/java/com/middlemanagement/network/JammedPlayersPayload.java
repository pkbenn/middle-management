package com.middlemanagement.network;

import com.middlemanagement.MiddleManagement;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.UUID;

/** Server to client: who is inside a running Signal Jammer, so map mods on the client can leave them off. */
public record JammedPlayersPayload(List<UUID> players) implements CustomPacketPayload {
    public static final Type<JammedPlayersPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "jammed_players"));
    public static final StreamCodec<RegistryFriendlyByteBuf, JammedPlayersPayload> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC.apply(ByteBufCodecs.list()), JammedPlayersPayload::players,
            JammedPlayersPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
