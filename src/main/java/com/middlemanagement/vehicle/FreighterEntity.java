package com.middlemanagement.vehicle;

import com.middlemanagement.registry.ModItems;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * The company freighter: two seats up front and a 54-slot cargo hold behind. Right-click the cargo bed (the back
 * half) to open the hold. The cargo stays aboard when you pick the freighter up. Driving needs clearance 6.
 */
public class FreighterEntity extends SpeederEntity {
    public static final int CLEARANCE = 6;
    public static final int SLOTS = 54;
    private static final Vec3[] SEATS = {new Vec3(0.5, 0.75, 0.9), new Vec3(-0.5, 0.75, 0.9)};

    private final SimpleContainer cargo = new SimpleContainer(SLOTS) {
        @Override
        public boolean stillValid(Player player) {
            return !isRemoved() && player.distanceToSqr(FreighterEntity.this) < 8 * 8;
        }
    };

    public FreighterEntity(EntityType<? extends FreighterEntity> type, Level level) {
        super(type, level);
    }

    public SimpleContainer cargo() {
        return cargo;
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
        return 0.75;
    }

    @Override
    protected ItemStack pickupItem() {
        return new ItemStack(ModItems.FREIGHTER.get());
    }

    @Override
    protected Vec3 seatOffset(int index) {
        return SEATS[Math.min(index, SEATS.length - 1)];
    }

    /** Clicking the back half (the cargo bed) opens the hold, unless you're holding fuel or sneaking. */
    @Override
    public InteractionResult interactAt(Player player, Vec3 hit, InteractionHand hand) {
        if (player.isSecondaryUseActive() || fuelValue(player.getItemInHand(hand)) > 0 || hasPassenger(player)) {
            return InteractionResult.PASS;
        }
        double yaw = Math.toRadians(getYRot());
        double forward = -Math.sin(yaw) * hit.x + Math.cos(yaw) * hit.z;
        if (forward > -0.3) return InteractionResult.PASS;
        if (!level().isClientSide()) {
            player.openMenu(new SimpleMenuProvider((id, inv, p) -> ChestMenu.sixRows(id, inv, cargo),
                    Component.translatable("middlemanagement.freighter.hold")));
            playSound(SoundEvents.BARREL_OPEN, 0.7F, 0.8F);
        }
        return InteractionResult.sidedSuccess(level().isClientSide());
    }

    @Override
    protected void savePickup(CompoundTag tag) {
        tag.put("cargo", com.middlemanagement.util.SlotSaves.save(cargo, registryAccess()));
        cargo.clearContent();
    }

    @Override
    public void loadPickup(CompoundTag tag) {
        if (tag.contains("cargo", Tag.TAG_LIST)) com.middlemanagement.util.SlotSaves.load(cargo, tag.getList("cargo", Tag.TAG_COMPOUND), registryAccess());
    }

    /** Anything that destroys it for real (commands, the void) spills the hold rather than losing it. */
    @Override
    public void remove(RemovalReason reason) {
        if (!level().isClientSide() && reason == RemovalReason.KILLED) Containers.dropContents(level(), blockPosition(), cargo);
        super.remove(reason);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        cargo.clearContent();
        if (tag.contains("cargo", Tag.TAG_LIST)) com.middlemanagement.util.SlotSaves.load(cargo, tag.getList("cargo", Tag.TAG_COMPOUND), registryAccess());
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        ListTag list = com.middlemanagement.util.SlotSaves.save(cargo, registryAccess());
        tag.put("cargo", list);
    }
}
