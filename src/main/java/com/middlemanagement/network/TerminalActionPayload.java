package com.middlemanagement.network;

import com.middlemanagement.MiddleManagement;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Client to server: a button press on a terminal. The server re-checks everything (level, distance to the desk,
 * inventory) before acting, so a modified client can't cheat.
 *
 * @param source the terminal block used, or BlockPos.ZERO when sent from the pager
 * @param action see {@link com.middlemanagement.career.TerminalActions}
 * @param arg    text argument (task id, item id, typed code)
 * @param number number argument (board slot, reward choice, amount)
 */
public record TerminalActionPayload(BlockPos source, String action, String arg, int number) implements CustomPacketPayload {
    public static final Type<TerminalActionPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "terminal_action"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TerminalActionPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, TerminalActionPayload::source,
            ByteBufCodecs.stringUtf8(64), TerminalActionPayload::action,
            ByteBufCodecs.stringUtf8(256), TerminalActionPayload::arg,
            ByteBufCodecs.VAR_INT, TerminalActionPayload::number,
            TerminalActionPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
