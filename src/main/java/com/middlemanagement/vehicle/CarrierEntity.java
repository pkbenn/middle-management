package com.middlemanagement.vehicle;

import com.middlemanagement.registry.ModItems;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * The company carrier: an eight-seat people mover. Slower than the speeder, same tank and fuels. Driving needs clearance
 * 5; anyone can ride along in the other five seats.
 */
public class CarrierEntity extends SpeederEntity {
    public static final int CLEARANCE = 5;
    private static final Vec3[] SEATS = {
            new Vec3(0.55, 0.55, 1.69), new Vec3(-0.55, 0.55, 1.69),
            new Vec3(0.55, 0.55, 0.56), new Vec3(-0.55, 0.55, 0.56),
            new Vec3(0.55, 0.55, -0.56), new Vec3(-0.55, 0.55, -0.56),
            new Vec3(0.55, 0.55, -1.69), new Vec3(-0.55, 0.55, -1.69)};

    public CarrierEntity(EntityType<? extends CarrierEntity> type, Level level) {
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
        return 0.8;
    }

    @Override
    protected ItemStack pickupItem() {
        return new ItemStack(ModItems.CARRIER.get());
    }

    @Override
    protected Vec3 seatOffset(int index) {
        return SEATS[Math.min(index, SEATS.length - 1)];
    }
}
