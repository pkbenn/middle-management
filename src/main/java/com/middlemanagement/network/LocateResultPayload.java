package com.middlemanagement.network;

import com.middlemanagement.MiddleManagement;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Server to client: what the locator found. A jammed result carries 1, 1, 1, "???" and no map.
 *
 * @param distance horizontal blocks from the viewer, or -1 when the target is in another dimension (or jammed)
 * @param bearing  degrees from the viewer to the target, 0 = north, clockwise
 * @param map      {@link #MAP_SIZE} x {@link #MAP_SIZE} ARGB pixels centred on the target, north up; empty when jammed
 */
public record LocateResultPayload(String name, boolean jammed, String dim, int x, int y, int z, String biome,
                                  float health, float maxHealth, String held, int distance, float bearing,
                                  int[] map) implements CustomPacketPayload {
    public static final int MAP_SIZE = 65;
    public static final int MAP_STEP = 2;

    public static final Type<LocateResultPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "locate_result"));

    public static final StreamCodec<RegistryFriendlyByteBuf, LocateResultPayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeUtf(p.name, 64);
                buf.writeBoolean(p.jammed);
                buf.writeUtf(p.dim, 256);
                buf.writeInt(p.x);
                buf.writeInt(p.y);
                buf.writeInt(p.z);
                buf.writeUtf(p.biome, 256);
                buf.writeFloat(p.health);
                buf.writeFloat(p.maxHealth);
                buf.writeUtf(p.held, 256);
                buf.writeVarInt(p.distance);
                buf.writeFloat(p.bearing);
                buf.writeVarInt(p.map.length);
                for (int c : p.map) buf.writeInt(c);
            },
            buf -> {
                String name = buf.readUtf(64);
                boolean jammed = buf.readBoolean();
                String dim = buf.readUtf(256);
                int x = buf.readInt();
                int y = buf.readInt();
                int z = buf.readInt();
                String biome = buf.readUtf(256);
                float health = buf.readFloat();
                float maxHealth = buf.readFloat();
                String held = buf.readUtf(256);
                int distance = buf.readVarInt();
                float bearing = buf.readFloat();
                int n = Math.min(buf.readVarInt(), MAP_SIZE * MAP_SIZE);
                int[] map = new int[n];
                for (int i = 0; i < n; i++) map[i] = buf.readInt();
                return new LocateResultPayload(name, jammed, dim, x, y, z, biome, health, maxHealth, held, distance, bearing, map);
            });

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
