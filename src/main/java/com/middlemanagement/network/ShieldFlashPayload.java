package com.middlemanagement.network;

import com.middlemanagement.MiddleManagement;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Server to client: a Deflector Belt just stopped something; flash the shield around this entity. */
public record ShieldFlashPayload(int entityId) implements CustomPacketPayload {
    public static final Type<ShieldFlashPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "shield_flash"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ShieldFlashPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ShieldFlashPayload::entityId, ShieldFlashPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
