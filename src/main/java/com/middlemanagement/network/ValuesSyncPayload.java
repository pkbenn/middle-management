package com.middlemanagement.network;

import com.middlemanagement.MiddleManagement;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Server to client: the item value table, the store's levels and prices, and the Biodiversity Program list, so the shop can show prices.
 * Sent on login and after /reload. Purchases are still priced by the server.
 * Trusted tags: the plain ones stop at 2 MB, which a big pack passes, and every player would be kicked at login.
 */
public record ValuesSyncPayload(CompoundTag values, CompoundTag samples, CompoundTag shop) implements CustomPacketPayload {
    public static final Type<ValuesSyncPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "values_sync"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ValuesSyncPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.TRUSTED_COMPOUND_TAG, ValuesSyncPayload::values,
            ByteBufCodecs.TRUSTED_COMPOUND_TAG, ValuesSyncPayload::samples,
            ByteBufCodecs.TRUSTED_COMPOUND_TAG, ValuesSyncPayload::shop,
            ValuesSyncPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
