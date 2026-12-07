package com.middlemanagement.network;

import com.middlemanagement.MiddleManagement;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Server to client: a fresh copy of the player's career, for screens and the task tracker. */
public record CareerSyncPayload(CompoundTag data) implements CustomPacketPayload {
    public static final Type<CareerSyncPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "career_sync"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CareerSyncPayload> STREAM_CODEC =
            StreamCodec.composite(ByteBufCodecs.COMPOUND_TAG, CareerSyncPayload::data, CareerSyncPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
