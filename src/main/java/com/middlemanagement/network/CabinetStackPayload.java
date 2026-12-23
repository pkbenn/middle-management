package com.middlemanagement.network;

import com.middlemanagement.MiddleManagement;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** Server to client: the hidden backpack inside your upgraded Filing Cabinet, sent before its screen opens. */
public record CabinetStackPayload(ItemStack stack) implements CustomPacketPayload {
    public static final Type<CabinetStackPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "cabinet_stack"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CabinetStackPayload> STREAM_CODEC = StreamCodec.composite(
            ItemStack.OPTIONAL_STREAM_CODEC, CabinetStackPayload::stack, CabinetStackPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
