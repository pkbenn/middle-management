package com.middlemanagement.client;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.network.CameraLookPayload;
import com.middlemanagement.outreach.CameraBlockEntity;
import com.middlemanagement.tracking.CameraEyeEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Looking around through a Company Camera: the mouse turns your own (unseen) head as usual, and the camera view follows
 * it, held within {@link CameraBlockEntity#MAX_TURN} degrees of where the camera points. A few times a second the look
 * is sent to the server so the camera's head turns for everyone else too.
 */
@EventBusSubscriber(modid = MiddleManagement.MODID, value = Dist.CLIENT)
public final class CameraLook {
    private static int eyeId = -1;
    private static float sentYaw = Float.NaN, sentPitch = Float.NaN;

    private CameraLook() {}

    /** Turn relative to the camera's mounting (clockwise degrees) and pitch, clamping the player's own look to match. */
    private static float[] look(LocalPlayer player, CameraEyeEntity eye) {
        if (eye.getId() != eyeId) {
            // A new feed starts looking where the camera points.
            eyeId = eye.getId();
            player.setYRot(eye.getYRot());
            player.setXRot(eye.getXRot());
        }
        float rel = Mth.clamp(Mth.wrapDegrees(player.getYRot() - eye.getYRot()), -CameraBlockEntity.MAX_TURN, CameraBlockEntity.MAX_TURN);
        float pitch = Mth.clamp(player.getXRot(), CameraBlockEntity.MIN_PITCH, CameraBlockEntity.MAX_PITCH);
        player.setYRot(eye.getYRot() + rel);
        player.setXRot(pitch);
        return new float[] {rel, pitch};
    }

    @SubscribeEvent
    static void onAngles(ViewportEvent.ComputeCameraAngles event) {
        Minecraft mc = Minecraft.getInstance();
        if (!(mc.getCameraEntity() instanceof CameraEyeEntity eye) || mc.player == null) return;
        float[] l = look(mc.player, eye);
        event.setYaw(eye.getYRot() + l[0]);
        event.setPitch(l[1]);
    }

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (!(mc.getCameraEntity() instanceof CameraEyeEntity eye) || mc.player == null) {
            eyeId = -1;
            return;
        }
        if (mc.player.tickCount % 4 != 0) return;
        float[] l = look(mc.player, eye);
        if (Math.abs(l[0] - sentYaw) < 1 && Math.abs(l[1] - sentPitch) < 1 && mc.player.tickCount % 20 != 0) return;
        sentYaw = l[0];
        sentPitch = l[1];
        PacketDistributor.sendToServer(new CameraLookPayload(l[0], l[1]));
    }
}
