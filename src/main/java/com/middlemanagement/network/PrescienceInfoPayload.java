package com.middlemanagement.network;

import com.middlemanagement.MiddleManagement;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Server to client: what the Prescience Crystal shows about everyone online ("players": a list of compounds). */
public record PrescienceInfoPayload(CompoundTag data) implements CustomPacketPayload {
    public static final Type<PrescienceInfoPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "prescience_info"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PrescienceInfoPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.COMPOUND_TAG, PrescienceInfoPayload::data, PrescienceInfoPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
