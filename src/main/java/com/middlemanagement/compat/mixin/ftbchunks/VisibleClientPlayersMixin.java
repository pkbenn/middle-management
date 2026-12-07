package com.middlemanagement.compat.mixin.ftbchunks;

import com.middlemanagement.compat.ClientJammed;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** FTB Chunks' minimap doesn't draw a jammed player's dot, even up close. */
@Mixin(targets = "dev.ftb.mods.ftbchunks.client.VisibleClientPlayers", remap = false)
public abstract class VisibleClientPlayersMixin {
    @Inject(method = "isPlayerVisible", at = @At("HEAD"), cancellable = true, require = 0)
    private static void mm$jammed(Player player, CallbackInfoReturnable<Boolean> cir) {
        if (player != null && ClientJammed.isJammed(player.getUUID())) cir.setReturnValue(false);
    }
}
