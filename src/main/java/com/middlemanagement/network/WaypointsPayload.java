package com.middlemanagement.network;

import com.middlemanagement.MiddleManagement;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Server to client: the company places a player should see on their map (towers, pads, company villages). */
public record WaypointsPayload(CompoundTag data) implements CustomPacketPayload {
    public static final Type<WaypointsPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "waypoints"));
    public static final StreamCodec<RegistryFriendlyByteBuf, WaypointsPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.COMPOUND_TAG, WaypointsPayload::data, WaypointsPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
