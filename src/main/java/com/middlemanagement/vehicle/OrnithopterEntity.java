package com.middlemanagement.vehicle;

import com.middlemanagement.registry.ModItems;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * The ornithopter: a four-seat flapping-wing flier between the speeder and the carrier (clearance 4, same fuels): pilot
 * and co-pilot up front, and a gunner in each side door, facing out, free to shoot with whatever they carry.
 * The company's own ornithopters are transit traffic ({@code ModEntities.TRANSIT_ORNITHOPTER}), like the cargo ships.
 */
public class OrnithopterEntity extends SpeederEntity {
    public static final int CLEARANCE = 4;
    /** Pilot, co-pilot, left door gunner, right door gunner. */
    private static final Vec3[] SEATS = {new Vec3(-0.375, 0.5, 1.4), new Vec3(0.375, 0.5, 1.4),
            new Vec3(-0.66, 0.5, -0.45), new Vec3(0.66, 0.5, -0.45)};

    /** An old company patrol from a save before 0.9.3: removes itself and its crew on its first tick. */
    private boolean oldPatrol;

    public OrnithopterEntity(EntityType<? extends OrnithopterEntity> type, Level level) {
        super(type, level);
    }

    @Override
    public int seats() {
        return SEATS.length;
    }

    @Override
    public int driveClearance() {
        return CLEARANCE;
    }

    @Override
    protected double topSpeed() {
        return 1.0;
    }

    @Override
    protected ItemStack pickupItem() {
        return new ItemStack(ModItems.ORNITHOPTER.get());
    }

    @Override
    protected Vec3 seatOffset(int index) {
        return SEATS[Math.min(index, SEATS.length - 1)];
    }

    @Override
    public void tick() {
        if (oldPatrol && !level().isClientSide()) {
            getPassengers().forEach(Entity::discard);
            discard();
            return;
        }
        super.tick();
    }

    @Override
    protected void positionRider(Entity passenger, MoveFunction move) {
        super.positionRider(passenger, move);
        int seat = getPassengers().indexOf(passenger);
        if (seat >= 2 && passenger instanceof LivingEntity living) {
            living.yBodyRot = getYRot() + (seat == 2 ? 90 : -90);   // door gunners face out of their door
            if (!(passenger instanceof Player)) living.setYHeadRot(living.yBodyRot);
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        oldPatrol = tag.getBoolean("patrol");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
    }
}
