package com.middlemanagement.network;

import com.middlemanagement.MiddleManagement;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Client to server: where the viewer of a camera feed is looking (yaw clockwise from the camera's mounting, pitch). */
public record CameraLookPayload(float yaw, float pitch) implements CustomPacketPayload {
    public static final Type<CameraLookPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "camera_look"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CameraLookPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.FLOAT, CameraLookPayload::yaw, ByteBufCodecs.FLOAT, CameraLookPayload::pitch, CameraLookPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
