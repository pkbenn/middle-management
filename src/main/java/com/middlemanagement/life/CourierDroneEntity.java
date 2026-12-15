package com.middlemanagement.life;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerLevels;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.registry.ModEntities;
import com.middlemanagement.worldgen.TowerData;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * A Courier Drone: company mail, flying high between branches (or off over the horizon from a lone branch). It carries
 * a Company Parcel. Shoot one down and the parcel is yours, but if you work for the company the mailroom notices and
 * docks half an assignment's pay. Spawns over a branch with a player near; leaves when it gets where it's going.
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public class CourierDroneEntity extends Mob {
    public static final double SPEED = 0.45, ALTITUDE = 36;
    static final int INTERVAL = 600, ODDS = 3, MAX_PER_TOWER = 2, LIFE = 6000;
    @Nullable
    private Vec3 destination;

    public CourierDroneEntity(EntityType<? extends CourierDroneEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 10.0).add(Attributes.ARMOR, 2.0);
    }

    public void sendTo(Vec3 to) {
        destination = to;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide() || isNoAi()) return;   // noAi = display piece, stays put
        if (destination == null || tickCount > LIFE) {
            discard();
            return;
        }
        Vec3 to = destination.subtract(position());
        if (to.lengthSqr() < 4) {
            discard();
            return;
        }
        Vec3 v = to.normalize().scale(SPEED);
        setDeltaMovement(v);
        setYRot((float) (Math.atan2(v.z, v.x) * 180 / Math.PI) - 90F);
        yBodyRot = getYRot();
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (source.getEntity() instanceof ServerPlayer player && CareerService.get(player).hired) {
            CareerData data = CareerService.get(player);
            long fine = Math.min(data.credits, CareerLevels.taskPay(Math.max(1, data.level)) / 2);
            data.credits -= fine;
            CareerService.sync(player);
            player.sendSystemMessage(Component.translatable("middlemanagement.courier.docked", String.format("%,d", fine)).withStyle(ChatFormatting.RED));
        }
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (destination != null) tag.put("to", NbtUtils.writeBlockPos(BlockPos.containing(destination)));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        NbtUtils.readBlockPos(tag, "to").ifPresent(p -> destination = Vec3.atCenterOf(p));
    }

    @SubscribeEvent
    static void onTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % INTERVAL != 233) return;
        for (ServerLevel level : event.getServer().getAllLevels()) {
            List<TowerData.Tower> towers = new ArrayList<>(TowerData.get(level).towers().values());
            for (TowerData.Tower tower : towers) {
                BlockPos c = tower.center();
                if (level.getNearestPlayer(c.getX(), c.getY(), c.getZ(), 96, false) == null || level.random.nextInt(ODDS) != 0) continue;
                if (level.getEntitiesOfClass(CourierDroneEntity.class, new net.minecraft.world.phys.AABB(c).inflate(160)).size() >= MAX_PER_TOWER) continue;
                launch(level, c, towers.stream().filter(t -> t != tower).map(TowerData.Tower::center).toList());
            }
        }
    }

    /** One drone up from the branch centred at {@code from}, bound for one of {@code others} or the horizon. */
    @Nullable
    public static CourierDroneEntity launch(ServerLevel level, BlockPos from, List<BlockPos> others) {
        CourierDroneEntity drone = ModEntities.COURIER_DRONE.get().create(level);
        if (drone == null) return null;
        Vec3 start = Vec3.atCenterOf(from).add(0, ALTITUDE, 0);
        Vec3 to;
        if (!others.isEmpty()) {
            to = Vec3.atCenterOf(others.get(level.random.nextInt(others.size()))).add(0, ALTITUDE, 0);
        } else {
            double a = level.random.nextDouble() * Math.PI * 2;
            to = start.add(Math.cos(a) * 400, 0, Math.sin(a) * 400);
        }
        drone.moveTo(start.x, start.y, start.z, 0, 0);
        drone.sendTo(to);
        level.addFreshEntity(drone);
        return drone;
    }
}
