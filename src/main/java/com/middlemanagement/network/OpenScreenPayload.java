package com.middlemanagement.network;

import com.middlemanagement.MiddleManagement;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Server to client: open a terminal screen. The server decides, so the client can't open a desk it doesn't own.
 *
 * @param screen {@link #HIRING}, {@link #DESK} or {@link #PAGER}
 * @param pos    the block that was used (BlockPos.ZERO for the pager)
 */
public record OpenScreenPayload(int screen, BlockPos pos) implements CustomPacketPayload {
    public static final int HIRING = 0;
    public static final int DESK = 1;
    public static final int PAGER = 2;
    /** Inbox Chute: the pager view, but delivery hand-ins work. */
    public static final int CHUTE = 3;
    public static final int SYNTH = 4;
    /** Pocket computer: the pager view plus the shop and mob drop sales. */
    public static final int POCKET = 5;
    /** A vehicle's fuel tank; pos.x is the vehicle's entity id. */
    public static final int FUEL = 6;
    /** A company village mayor; pos.x is the mayor's entity id. */
    public static final int MAYOR = 7;
    public static final int TERRITORY = 8;
    public static final int VENDING = 9;
    /** A Transit Pad's destination list. */
    public static final int TRANSIT = 10;
    public static final int REASSEMBLER = 11;
    /** A Company Access Terminal (village claim). */
    public static final int ACCESS = 12;
    /** A camera feed that's jammed: animated static. */
    public static final int STATIC = 13;
    /** The Employee Handbook (a book). */
    public static final int HANDBOOK = 14;
    /** Research & Development's prototype program; pos.x is the researcher's entity id. */
    public static final int RESEARCH = 15;
    /** The Hiring Terminal's requisition window (the shop, requisitions only). */
    public static final int REQUISITION = 16;
    /** Round 21: a village notice board; pos is the board. */
    public static final int NOTICE_BOARD = 17;

    public static final Type<OpenScreenPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "open_screen"));
    public static final StreamCodec<RegistryFriendlyByteBuf, OpenScreenPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, OpenScreenPayload::screen,
            BlockPos.STREAM_CODEC, OpenScreenPayload::pos,
            OpenScreenPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
