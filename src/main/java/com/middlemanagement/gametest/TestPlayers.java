package com.middlemanagement.gametest;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

import java.util.UUID;

/**
 * Vanilla's mock player (creative-flagged, not ticking), but on a connection that acts like a real NeoForge client.
 * Vanilla's version has a bare connection, so any mod that sends a packet without checking the channel first (Mekanism
 * does, when one player starts seeing another) throws inside the test. Real players never hit that.
 */
final class TestPlayers {
    private TestPlayers() {}

    static ServerPlayer mock(GameTestHelper helper) {
        return create(helper, true);
    }

    /** A mock player in survival: monsters (and bosses) treat it as a real target. Remove it at the end of the test. */
    static ServerPlayer survivor(GameTestHelper helper) {
        return create(helper, false);
    }

    private static ServerPlayer create(GameTestHelper helper, boolean creative) {
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "test-mock-player"), false);
        ServerPlayer player = new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(), cookie.gameProfile(), cookie.clientInformation()) {
            @Override
            public boolean isSpectator() {
                return false;
            }

            @Override
            public boolean isCreative() {
                return creative;
            }
        };
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        NetworkRegistry.configureMockConnection(connection);
        helper.getLevel().getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        if (!creative) {
            player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            player.getAbilities().invulnerable = false;
            player.getAbilities().instabuild = false;
            player.getAbilities().mayfly = false;
            player.getAbilities().flying = false;
            // A freshly joined player ignores damage for three seconds; mock players never tick it down.
            try {
                java.lang.reflect.Field f = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
                f.setAccessible(true);
                f.setInt(player, 0);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("can't clear the mock player's spawn protection", e);
            }
        }
        return player;
    }
}
