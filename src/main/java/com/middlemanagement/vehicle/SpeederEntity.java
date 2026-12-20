package com.middlemanagement.vehicle;

import com.middlemanagement.keycard.KeycardService;
import com.middlemanagement.registry.ModItems;
import com.middlemanagement.registry.ModTags;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

/**
 * The company speeder: a one-seat hover bike with creative-style flight: WASD moves along the way you face,
 * Space climbs, Ctrl (sprint) descends, and it hovers in place when you let go.
 * Runs on fuel: one full tank is 15 minutes of flight. Company Goop adds 1:30, bio fuel (speeder_fuel tag) 0:30 and
 * Enriched Goop 7:30. Fuel only burns while it's moving. Right-click it holding fuel to open the fuel tank.
 * Driving needs keycard clearance 3. It can't be damaged; sneak + right-click (with an empty hand) picks it up,
 * fuel and all.
 *
 * It is a plain entity rather than a mob, so it has no health and no health bar. The rider's own game moves it and
 * tells the server where it went, the same way boats work.
 */
public class SpeederEntity extends Entity {
    private static final EntityDataAccessor<Integer> FUEL = SynchedEntityData.defineId(SpeederEntity.class, EntityDataSerializers.INT);
    public static final int DRIVE_CLEARANCE = 3;
    public static final int MAX_FUEL = 20 * 60 * 15;
    public static final int GOOP_FUEL = 20 * 90;
    public static final int OTHER_FUEL = 20 * 30;
    public static final int ENRICHED_FUEL = 20 * 450;
    /** The fuels the tank takes, in the order the fuel screen lists them. */
    public static final String[] FUELS = {"goop", "bio", "enriched"};
    /** Fuel a brand-new speeder comes with. */
    public static final int STARTER_FUEL = 20 * 180;
    private static final double TOP_SPEED = 1.1;

    // ---------------------------------------------------------------- what kind of vehicle (overridden by the carrier and freighter)

    /** How many can ride. The first one aboard drives. */
    public int seats() {
        return 1;
    }

    /** Keycard clearance needed to drive (passengers need none). */
    public int driveClearance() {
        return DRIVE_CLEARANCE;
    }

    protected double topSpeed() {
        return TOP_SPEED;
    }

    /** The item you get when you pick it up. */
    protected ItemStack pickupItem() {
        return new ItemStack(ModItems.SPEEDER.get());
    }

    /** Extra state to keep in the item when picked up (the freighter's cargo). */
    protected void savePickup(CompoundTag tag) {
    }

    /** Reads what {@link #savePickup} kept, when the item is placed again. */
    public void loadPickup(CompoundTag tag) {
    }

    /** Where seat {@code index} is, relative to the vehicle: x to the left, y up, z forward. */
    protected Vec3 seatOffset(int index) {
        return new Vec3(0, getBbHeight(), 0);
    }

    /** Set by the client: the local rider's movement keys as (strafe, up, forward), each -1..1. */
    public static Supplier<Vec3> clientInput = () -> Vec3.ZERO;

    private double lastX, lastY, lastZ;

    public SpeederEntity(EntityType<? extends SpeederEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(FUEL, 0);
    }

    public int fuel() {
        return entityData.get(FUEL);
    }

    public void setFuel(int value) {
        entityData.set(FUEL, Math.max(0, Math.min(MAX_FUEL, value)));
    }

    /** Ticks of flight one of this item adds, or 0 if the tank doesn't take it. */
    public static int fuelValue(ItemStack stack) {
        if (stack.is(ModItems.COMPANY_GOOP.get())) return GOOP_FUEL;
        if (stack.is(ModItems.ENRICHED_GOOP.get())) return ENRICHED_FUEL;
        if (stack.is(ModTags.SPEEDER_FUEL)) return OTHER_FUEL;
        return 0;
    }

    /** Which of {@link #FUELS} an item is, or null. */
    @Nullable
    public static String fuelKind(ItemStack stack) {
        if (stack.is(ModItems.COMPANY_GOOP.get())) return "goop";
        if (stack.is(ModItems.ENRICHED_GOOP.get())) return "enriched";
        if (stack.is(ModTags.SPEEDER_FUEL)) return "bio";
        return null;
    }

    /**
     * Pours fuel of one kind from the player's inventory: one item, or as many as fit ("fill"). Never overfills.
     * Returns how many items went in.
     */
    public int refuel(Player player, String kind, boolean fill) {
        int poured = 0;
        var inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack stack = inv.getItem(i);
            if (stack.isEmpty() || !kind.equals(fuelKind(stack))) continue;
            int each = fuelValue(stack);
            while (!stack.isEmpty() && fuel() + each <= MAX_FUEL) {
                setFuel(fuel() + each);
                if (!player.getAbilities().instabuild) stack.shrink(1);
                poured++;
                if (!fill) break;
            }
            if (poured > 0 && !fill) break;
        }
        if (poured > 0) playSound(SoundEvents.BUCKET_FILL, 0.6F, 1.4F);
        return poured;
    }

    // ---------------------------------------------------------------- using it

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        boolean client = level().isClientSide();
        if (fuelValue(stack) > 0 && !isVehicle()) {
            // Holding fuel opens the fuel tank.
            if (!client && player instanceof ServerPlayer sp) {
                com.middlemanagement.network.Net.send(sp, new com.middlemanagement.network.OpenScreenPayload(
                        com.middlemanagement.network.OpenScreenPayload.FUEL, new net.minecraft.core.BlockPos(getId(), 0, 0)));
            }
            return InteractionResult.sidedSuccess(client);
        }
        if (player.isSecondaryUseActive() && stack.isEmpty()) {
            if (!client && !isVehicle()) {
                // Only whoever put it down (or an operator) can pocket it: friends can still ride and drive it.
                if (owner == null || owner.equals(player.getUUID()) || player.hasPermissions(2) || player.getAbilities().instabuild) pickUp(player);
                else player.displayClientMessage(Component.translatable("middlemanagement.speeder.not_yours").withStyle(ChatFormatting.RED), true);
            }
            return InteractionResult.sidedSuccess(client);
        }
        if (isVehicle()) {
            // Room for passengers: anyone can ride along, no keycard needed.
            if (hasPassenger(player) || getPassengers().size() >= seats()) return InteractionResult.PASS;
            if (!client) player.startRiding(this);
            return InteractionResult.sidedSuccess(client);
        }
        if (!client) {
            if (player instanceof ServerPlayer sp && (KeycardService.clearance(sp) >= driveClearance() || sp.isCreative())) {
                player.startRiding(this);
                player.displayClientMessage(fuel() > 0 ? fuelText()
                        : Component.translatable("middlemanagement.speeder.empty").withStyle(ChatFormatting.RED), true);
            } else {
                player.displayClientMessage(Component.translatable("middlemanagement.speeder.clearance", driveClearance())
                        .withStyle(ChatFormatting.RED), true);
            }
        }
        return InteractionResult.sidedSuccess(client);
    }

    /** Who put it down; null for vehicles placed before owners were recorded (anyone may pick those up). */
    @Nullable
    private java.util.UUID owner;

    public void setOwner(@Nullable java.util.UUID owner) {
        this.owner = owner;
    }

    protected void pickUp(Player player) {
        ItemStack item = pickupItem();
        CompoundTag tag = new CompoundTag();
        tag.putInt("fuel", fuel());
        savePickup(tag);
        item.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        if (!player.getInventory().add(item)) player.drop(item, false);   // full: at their feet, like any item
        playSound(SoundEvents.ITEM_PICKUP, 0.6F, 0.8F);
        discard();
    }

    private Component fuelText() {
        int secs = fuel() / 20;
        return Component.translatable("middlemanagement.speeder.fuel", secs / 60, String.format("%02d", secs % 60)).withStyle(ChatFormatting.AQUA);
    }

    // ---------------------------------------------------------------- unkillable

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean isInvulnerable() {
        return true;
    }

    @Override
    public boolean ignoreExplosion(net.minecraft.world.level.Explosion explosion) {
        return true;
    }

    @Override
    public boolean isPickable() {
        return !isRemoved();
    }

    @Override
    public boolean canBeCollidedWith() {
        return true;
    }

    // ---------------------------------------------------------------- driving

    @Nullable
    @Override
    public LivingEntity getControllingPassenger() {
        return getFirstPassenger() instanceof Player p ? p : null;
    }

    @Override
    public void tick() {
        super.tick();
        LivingEntity rider = getControllingPassenger();
        if (isControlledByLocalInstance()) {
            Vec3 velocity = getDeltaMovement();
            if (rider instanceof Player player && fuel() > 0) {
                setYRot(player.getYRot());
                setXRot(0);
                Vec3 input = level().isClientSide() ? clientInput.get() : Vec3.ZERO;
                double yaw = Math.toRadians(player.getYRot());
                Vec3 forward = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
                Vec3 right = new Vec3(-forward.z, 0, forward.x);
                double top = topSpeed();
                Vec3 want = forward.scale(input.z * top)
                        .add(right.scale(input.x * top * 0.8))
                        .add(0, input.y * top * 0.6, 0);
                // Snappy like creative flight: speeds up quickly and stops almost at once when you let go.
                velocity = velocity.lerp(want, want.lengthSqr() > 0 ? 0.3 : 0.5);
            } else {
                velocity = drift(velocity, rider);
            }
            setDeltaMovement(velocity);
            move(MoverType.SELF, velocity);
        }
        if (!level().isClientSide()) {
            if (pocketFor != null) {
                pocketAfterDismount();
                if (isRemoved()) return;
            }
            double moved = (getX() - lastX) * (getX() - lastX) + (getY() - lastY) * (getY() - lastY) + (getZ() - lastZ) * (getZ() - lastZ);
            lastX = getX();
            lastY = getY();
            lastZ = getZ();
            if (rider != null && fuel() > 0 && moved > 0.0025) {
                if (!com.middlemanagement.department.DepartmentService.freeFuelTick(rider, tickCount)) setFuel(fuel() - 1);
                if (fuel() == 20 * 60 && rider instanceof Player p) {
                    p.displayClientMessage(Component.translatable("middlemanagement.speeder.low").withStyle(ChatFormatting.GOLD), true);
                }
                if (fuel() == 0 && rider instanceof Player p) {
                    // Tops itself up from the driver's pockets, cheapest fuel first, so nobody drops out of the sky.
                    boolean topped = false;
                    for (String kind : new String[] {"bio", "goop", "enriched"}) if (!topped) topped = refuel(p, kind, false) > 0;
                    p.displayClientMessage(topped ? fuelText()
                            : Component.translatable("middlemanagement.speeder.empty").withStyle(ChatFormatting.RED), true);
                }
            }
        }
    }

    /** Movement with nobody steering: slows to a hover, or sinks when out of fuel. */
    protected Vec3 drift(Vec3 velocity, @Nullable LivingEntity rider) {
        velocity = velocity.scale(0.85);
        return rider != null && fuel() <= 0 ? velocity.add(0, -0.04, 0) : velocity;
    }

    /** The owner who just stepped off; the vehicle goes back in their pocket on the next tick if nobody else is aboard. */
    @Nullable
    private Player pocketFor;

    @Override
    protected void removePassenger(Entity passenger) {
        super.removePassenger(passenger);
        if (!level().isClientSide() && passenger instanceof Player p && (owner == null || owner.equals(p.getUUID()))) pocketFor = p;
    }

    /** Pockets the vehicle for {@link #pocketFor}: not if someone's still aboard, or they died or left. */
    private void pocketAfterDismount() {
        Player p = pocketFor;
        pocketFor = null;
        if (p != null && !isVehicle() && p.isAlive() && !p.isRemoved() && p.level() == level()) pickUp(p);
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return getPassengers().size() < seats();
    }

    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, net.minecraft.world.entity.EntityDimensions dimensions, float scale) {
        if (seats() <= 1) return super.getPassengerAttachmentPoint(passenger, dimensions, scale);
        int index = Math.max(0, getPassengers().indexOf(passenger));
        return seatOffset(index).yRot(-getYRot() * net.minecraft.util.Mth.DEG_TO_RAD);
    }

    @Override
    protected void positionRider(Entity passenger, MoveFunction move) {
        super.positionRider(passenger, move);
        if (passenger instanceof LivingEntity living) {
            living.yBodyRot = getYRot();
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        setFuel(tag.getInt("fuel"));
        owner = tag.hasUUID("owner") ? tag.getUUID("owner") : null;
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("fuel", fuel());
        if (owner != null) tag.putUUID("owner", owner);
    }
}
