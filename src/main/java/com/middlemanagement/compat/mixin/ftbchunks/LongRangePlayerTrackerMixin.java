package com.middlemanagement.compat.mixin.ftbchunks;

import com.middlemanagement.tracking.JammerService;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** FTB Chunks' long-range player markers (the big map and minimap past render distance) skip jammed players. */
@Mixin(targets = "dev.ftb.mods.ftbchunks.LongRangePlayerTracker", remap = false)
public abstract class LongRangePlayerTrackerMixin {
    @Inject(method = "shouldTrack", at = @At("HEAD"), cancellable = true, require = 0)
    private void mm$jammed(ServerPlayer viewer, ServerPlayer tracked, int maxDistSq, CallbackInfoReturnable<Boolean> cir) {
        if (viewer != tracked && JammerService.isJammed(tracked.getUUID())) cir.setReturnValue(false);
    }
}
