package com.middlemanagement.outreach;

import com.middlemanagement.OfficeConfig;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.registry.ModBlocks;
import com.middlemanagement.registry.ModEntities;
import com.middlemanagement.tracking.CameraEyeEntity;
import com.middlemanagement.tracking.JammerService;
import com.middlemanagement.tracking.LocatorService;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Registers Company Cameras as they're placed and broken, lists them for the desk, and opens their feeds. */
public final class CameraService {
    /** How far down the cameras look, in degrees. */
    private static final float PITCH = 18.0F;

    private CameraService() {}

    static void placed(ServerLevel level, BlockPos pos, net.minecraft.core.Direction facing, ServerPlayer player) {
        boolean village = Villages.inVillage(level, pos);
        CameraData.Cam cam = CameraData.get(level.getServer()).add(player.getUUID(), player.getGameProfile().getName(),
                level.dimension(), pos, facing, village);
        player.displayClientMessage(Component.translatable("middlemanagement.camera.online", cam.label())
                .withStyle(ChatFormatting.GREEN), true);
        CareerService.sync(player);
    }

    static void removed(ServerLevel level, BlockPos pos) {
        CameraData.Cam cam = CameraData.get(level.getServer()).remove(level.dimension(), pos);
        if (cam == null) return;
        ServerPlayer owner = level.getServer().getPlayerList().getPlayer(cam.owner());
        if (owner != null) {
            owner.displayClientMessage(Component.translatable("middlemanagement.camera.lost", cam.label())
                    .withStyle(ChatFormatting.RED), false);
            CareerService.sync(owner);
        }
    }

    static void describe(ServerPlayer player, BlockPos pos) {
        CameraData.Cam cam = CameraData.get(player.server).at(player.level().dimension(), pos);
        if (cam == null) {
            player.displayClientMessage(Component.translatable("middlemanagement.camera.unregistered"), true);
            return;
        }
        player.displayClientMessage(Component.translatable("middlemanagement.camera.info", cam.label(), cam.ownerName()), true);
    }

    /** The player's cameras for the desk: number, position, dimension, whether it's in a village, whether it's jammed. */
    public static ListTag listFor(ServerPlayer player) {
        ListTag list = new ListTag();
        for (CameraData.Cam cam : CameraData.get(player.server).owned(player.getUUID())) {
            CompoundTag t = new CompoundTag();
            t.putInt("n", cam.number());
            t.putString("label", cam.label());
            t.putString("dim", cam.dim().location().toString());
            t.putLong("pos", cam.pos().asLong());
            t.putBoolean("village", cam.village());
            ServerLevel level = player.server.getLevel(cam.dim());
            t.putBoolean("jammed", level != null && JammerService.isJammed(level, cam.pos()));
            list.add(t);
        }
        return list;
    }

    public static int count(ServerPlayer player) {
        return CameraData.get(player.server).owned(player.getUUID()).size();
    }

    /** Opens a camera's feed for its owner. Free; ends after the configured time, on sneak, or if a jammer appears. */
    public static void view(ServerPlayer viewer, int number) {
        CameraData data = CameraData.get(viewer.server);
        CameraData.Cam cam = data.find(viewer.getUUID(), number);
        if (cam == null) return;
        if (LocatorService.viewing(viewer)) {
            deny(viewer, "middlemanagement.locator.already_viewing");
            return;
        }
        if (viewer.isPassenger() || viewer.isSleeping()) {
            deny(viewer, "middlemanagement.locator.busy");
            return;
        }
        ServerLevel level = viewer.server.getLevel(cam.dim());
        if (level == null) return;
        level.getChunk(cam.pos()); // load it so the camera and its eye exist
        if (!level.getBlockState(cam.pos()).is(ModBlocks.COMPANY_CAMERA.get())) {
            data.remove(cam.dim(), cam.pos());
            deny(viewer, "middlemanagement.camera.offline");
            CareerService.sync(viewer);
            return;
        }
        if (JammerService.isJammed(level, cam.pos())) {
            showStatic(viewer, cam.number());
            return;
        }
        CompanyCameraBlock.upgrade(level, cam.pos());
        CameraEyeEntity eye = spawnEye(level, cam.pos(), cam.facing());
        eye.camera = cam.pos();
        LocatorService.startFeed(viewer, eye, cam.label(), LocatorService.FEED_CAMERA, OfficeConfig.cameraSeconds() * 20, true);
    }

    /** Opens the Field Drone's feed. It must be loaded (with you, or parked on Stay, which keeps its chunk loaded). */
    public static void viewDrone(ServerPlayer viewer) {
        com.middlemanagement.company.DroneEntity drone = com.middlemanagement.company.DroneEntity.find(viewer);
        if (drone == null) {
            deny(viewer, "middlemanagement.drone.no_feed");
            return;
        }
        if (LocatorService.viewing(viewer)) {
            deny(viewer, "middlemanagement.locator.already_viewing");
            return;
        }
        if (viewer.isPassenger() || viewer.isSleeping()) {
            deny(viewer, "middlemanagement.locator.busy");
            return;
        }
        if (JammerService.isJammed((ServerLevel) drone.level(), drone.blockPosition())) {
            showStatic(viewer, 0);
            return;
        }
        LocatorService.startFeed(viewer, drone, "DRONE", LocatorService.FEED_DRONE, OfficeConfig.cameraSeconds() * 20, false);
    }

    /** An invisible eye just in front of the lens, looking the camera's way and a little down. */
    public static CameraEyeEntity spawnEye(ServerLevel level, BlockPos pos, net.minecraft.core.Direction facing) {
        CameraEyeEntity eye = new CameraEyeEntity(ModEntities.CAMERA_EYE.get(), level);
        Vec3 at = Vec3.atCenterOf(pos).add(facing.getStepX() * 0.62, 0.18, facing.getStepZ() * 0.62);
        eye.moveTo(at.x, at.y - eye.getEyeHeight(), at.z, facing.toYRot(), PITCH);
        level.addFreshEntity(eye);
        return eye;
    }

    /** The viewer turned their head: turn the camera they're watching to match, for everyone to see. */
    public static void look(ServerPlayer viewer, float yaw, float pitch) {
        if (!(viewer.getCamera() instanceof CameraEyeEntity eye) || eye.camera == null) return;
        if (eye.level().getBlockEntity(eye.camera) instanceof CameraBlockEntity cam) cam.look(yaw, pitch);
    }

    /** A jammed feed: animated static instead of a picture. id = camera number, 0 = drone. */
    public static void showStatic(ServerPlayer viewer, int id) {
        viewer.displayClientMessage(Component.translatable("middlemanagement.camera.static").withStyle(ChatFormatting.RED), true);
        com.middlemanagement.network.Net.send(viewer, new com.middlemanagement.network.OpenScreenPayload(
                com.middlemanagement.network.OpenScreenPayload.STATIC, new BlockPos(id, 0, 0)));
    }

    private static void deny(ServerPlayer player, String key) {
        player.displayClientMessage(Component.translatable(key).withStyle(ChatFormatting.RED), true);
    }
}
