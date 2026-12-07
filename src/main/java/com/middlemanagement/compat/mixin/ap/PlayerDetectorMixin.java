package com.middlemanagement.compat.mixin.ap;

import com.middlemanagement.tracking.JammerService;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;
import java.util.stream.Stream;

/**
 * Advanced Peripherals' Player Detector (blocks, turtles and pocket computers): a jammed player is left out of every
 * "who's around" list, is never "in range", and getPlayerPos reports them at 1, 1, 1.
 */
@Mixin(targets = "de.srendi.advancedperipherals.common.addons.computercraft.peripheral.PlayerDetectorPeripheral", remap = false)
public abstract class PlayerDetectorMixin {
    private static boolean mm$jammed(ServerPlayer player) {
        return player != null && JammerService.isJammed(player.getUUID());
    }

    private static boolean mm$jammed(String name) {
        var server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server == null || name == null) return false;
        return mm$jammed(server.getPlayerList().getPlayerByName(name));
    }

    @Inject(method = "getPlayers", at = @At("RETURN"), cancellable = true, require = 0)
    private void mm$hideJammed(CallbackInfoReturnable<Stream<ServerPlayer>> cir) {
        Stream<ServerPlayer> players = cir.getReturnValue();
        if (players != null) cir.setReturnValue(players.filter(p -> !mm$jammed(p)));
    }

    @Inject(method = "isPlayerInRange", at = @At("HEAD"), cancellable = true, require = 0)
    private void mm$inRange(int range, String username, CallbackInfoReturnable<Boolean> cir) {
        if (mm$jammed(username)) cir.setReturnValue(false);
    }

    @Inject(method = "isPlayerInCubic", at = @At("HEAD"), cancellable = true, require = 0)
    private void mm$inCubic(int x, int y, int z, String username, CallbackInfoReturnable<Boolean> cir) {
        if (mm$jammed(username)) cir.setReturnValue(false);
    }

    @Inject(method = "isPlayerInCoords", at = @At("HEAD"), cancellable = true, require = 0)
    private void mm$inCoords(Map<?, ?> first, Map<?, ?> second, String username, CallbackInfoReturnable<Boolean> cir) {
        if (mm$jammed(username)) cir.setReturnValue(false);
    }

    @Redirect(method = "getPlayerPos", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;getX()D"), require = 0)
    private double mm$x(ServerPlayer player) {
        return mm$jammed(player) ? 1 : player.getX();
    }

    @Redirect(method = "getPlayerPos", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;getY()D"), require = 0)
    private double mm$y(ServerPlayer player) {
        return mm$jammed(player) ? 1 : player.getY();
    }

    @Redirect(method = "getPlayerPos", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;getZ()D"), require = 0)
    private double mm$z(ServerPlayer player) {
        return mm$jammed(player) ? 1 : player.getZ();
    }
}
