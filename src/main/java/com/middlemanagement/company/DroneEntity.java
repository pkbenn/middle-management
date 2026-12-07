package com.middlemanagement.company;

import com.middlemanagement.career.ActiveTask;
import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.career.TaskTracker;
import com.middlemanagement.career.TaskType;
import com.middlemanagement.goop.GoopFuel;
import com.middlemanagement.registry.ModItems;
import com.middlemanagement.util.ItemMatch;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Field Drone: follows its owner, hoovers up dropped items within 6 blocks into a 9-slot hold, and scans creatures
 * the owner has Field Scan tasks for. Runs on Goop (10 minutes each, 6 Goop tank). Can't be damaged.
 * Right-click: open the hold. Right-click with Goop: refuel. Sneak + right-click: Stay / Follow (staying keeps its
 * chunk loaded so you can watch it from your desk's CAMERAS tab). Hit it: pick it up, hold and fuel included.
 */
public class DroneEntity extends Entity {
    private static final EntityDataAccessor<Integer> FUEL = SynchedEntityData.defineId(DroneEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> STAY = SynchedEntityData.defineId(DroneEntity.class, EntityDataSerializers.BOOLEAN);
    public static final int TICKS_PER_GOOP = 12_000;
    public static final int TANK_GOOP = 6;
    public static final int MAX_FUEL = TICKS_PER_GOOP * TANK_GOOP;

    @Nullable
    private UUID owner;
    private String ownerName = "";
    public final SimpleContainer hold = new SimpleContainer(9);
    @Nullable
    private ChunkPos forced;
    private boolean warnedEmpty;

    public DroneEntity(EntityType<? extends DroneEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(FUEL, 0);
        builder.define(STAY, false);
    }

    public int fuel() {
        return entityData.get(FUEL);
    }

    public void setFuel(int f) {
        entityData.set(FUEL, Math.max(0, Math.min(MAX_FUEL, f)));
    }

    public boolean staying() {
        return entityData.get(STAY);
    }

    public void setOwner(Player player) {
        owner = player.getUUID();
        ownerName = player.getGameProfile().getName();
    }

    public boolean isOwner(Player player) {
        return owner != null && owner.equals(player.getUUID());
    }

    /** The player's deployed drone, if it's loaded. */
    @Nullable
    public static DroneEntity find(ServerPlayer player) {
        CareerData data = CareerService.get(player);
        if (!data.extras.hasUUID("droneId")) return null;
        ResourceLocation dim = ResourceLocation.tryParse(data.extras.getString("droneDim"));
        if (dim == null) return null;
        ServerLevel level = player.server.getLevel(ResourceKey.create(Registries.DIMENSION, dim));
        return level != null && level.getEntity(data.extras.getUUID("droneId")) instanceof DroneEntity d && !d.isRemoved() ? d : null;
    }

    // ---------------------------------------------------------------- flying

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel server)) return;
        ServerPlayer boss = owner == null ? null : server.getServer().getPlayerList().getPlayer(owner);
        if (fuel() > 0) setFuel(fuel() - 1);
        Vec3 velocity = getDeltaMovement().scale(0.8);
        boolean follow = fuel() > 0 && !staying() && boss != null && boss.level() == level() && !boss.isSpectator();
        if (follow) {
            double yaw = Math.toRadians(boss.getYRot());
            Vec3 want = boss.position().add(Math.sin(yaw) * 1.2 - Math.cos(yaw) * 0.9, 2.2, -Math.cos(yaw) * 1.2 - Math.sin(yaw) * 0.9);
            Vec3 to = want.subtract(position());
            if (to.lengthSqr() > 48 * 48) {
                setPos(want);
                velocity = Vec3.ZERO;
            } else {
                Vec3 push = to.scale(0.12);
                if (push.length() > 1.0) push = push.normalize();
                velocity = velocity.add(push).scale(0.7);
            }
        } else {
            velocity = velocity.add(0, Math.sin(tickCount / 10.0) * 0.004, 0);
            if (fuel() <= 0 && !staying()) velocity = velocity.add(0, -0.02, 0);
        }
        setDeltaMovement(velocity);
        setPos(position().add(velocity));
        if (velocity.horizontalDistanceSqr() > 0.001) setYRot((float) Math.toDegrees(Math.atan2(-velocity.x, velocity.z)));

        if (fuel() <= 0) {
            if (!warnedEmpty && boss != null) {
                boss.displayClientMessage(Component.translatable("middlemanagement.drone.empty").withStyle(ChatFormatting.RED), true);
                warnedEmpty = true;
            }
            return;
        }
        warnedEmpty = false;
        if (tickCount % 10 == 0) collect(server);
        if (tickCount % 40 == 0 && boss != null && boss.level() == level()) scan(boss);
    }

    private void collect(ServerLevel server) {
        for (ItemEntity item : server.getEntitiesOfClass(ItemEntity.class, getBoundingBox().inflate(6), e -> e.isAlive() && !e.hasPickUpDelay())) {
            ItemStack left = hold.addItem(item.getItem().copy());
            if (left.isEmpty()) item.discard();
            else item.setItem(left);
        }
    }

    private void scan(ServerPlayer boss) {
        CareerData data = CareerService.get(boss);
        for (ActiveTask task : data.active) {
            if (task.type != TaskType.SCAN || task.progress >= task.count) continue;
            for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(12),
                    e -> e != boss && ItemMatch.entity(e.getType(), task.target)
                            && !e.getPersistentData().getBoolean("middlemanagement_scanned_" + boss.getStringUUID()))) {
                TaskTracker.onScan(boss, e);
                return;
            }
        }
    }

    // ---------------------------------------------------------------- using it

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (level().isClientSide()) return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.PASS;
        if (!isOwner(sp)) {
            sp.displayClientMessage(Component.translatable("middlemanagement.drone.not_yours", ownerName).withStyle(ChatFormatting.GRAY), true);
            return InteractionResult.SUCCESS;
        }
        ItemStack stack = sp.getItemInHand(hand);
        int goop = GoopFuel.value(stack);
        if (goop > 0) {
            int each = goop * TICKS_PER_GOOP;
            int fits = sp.isSecondaryUseActive() ? Math.min(stack.getCount(), (MAX_FUEL - fuel()) / each) : (fuel() + each <= MAX_FUEL ? 1 : 0);
            if (fits > 0) {
                setFuel(fuel() + fits * each);
                if (!sp.isCreative()) stack.shrink(fits);
                playSound(SoundEvents.HONEY_BLOCK_PLACE, 0.6F, 1.4F);
            }
            status(sp);
            return InteractionResult.SUCCESS;
        }
        if (sp.isSecondaryUseActive()) {
            entityData.set(STAY, !staying());
            updateForcedChunk();
            sp.displayClientMessage(Component.translatable(staying() ? "middlemanagement.drone.stay" : "middlemanagement.drone.follow")
                    .withStyle(ChatFormatting.AQUA), true);
            CareerService.sync(sp);
            return InteractionResult.SUCCESS;
        }
        sp.openMenu(new SimpleMenuProvider((id, inv, p) -> new ChestMenu(MenuType.GENERIC_9x1, id, inv, hold, 1), Component.translatable("middlemanagement.drone.hold")));
        return InteractionResult.SUCCESS;
    }

    private void status(ServerPlayer player) {
        int mins = fuel() / 20 / 60;
        player.displayClientMessage(Component.translatable("middlemanagement.drone.fuel", mins / 60, String.format("%02d", mins % 60))
                .withStyle(ChatFormatting.AQUA), true);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!level().isClientSide() && source.getEntity() instanceof ServerPlayer sp && isOwner(sp)) pickUp(sp);
        return false;
    }

    @Override
    public boolean isInvulnerable() {
        return true;
    }

    @Override
    public boolean isPickable() {
        return !isRemoved();
    }

    @Override
    public boolean ignoreExplosion(net.minecraft.world.level.Explosion explosion) {
        return true;
    }

    private void pickUp(ServerPlayer player) {
        ItemStack item = new ItemStack(ModItems.FIELD_DRONE.get());
        CompoundTag tag = new CompoundTag();
        tag.putInt("fuel", fuel());
        tag.put("hold", com.middlemanagement.util.SlotSaves.save(hold, registryAccess()));
        item.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA, CustomData.of(tag));
        ItemMatch.give(player, item, 1);
        CareerData data = CareerService.get(player);
        data.extras.remove("droneId");
        data.extras.remove("droneDim");
        playSound(SoundEvents.ITEM_PICKUP, 0.6F, 0.8F);
        discard();
        CareerService.sync(player);
    }

    /** Restores fuel and hold from a picked-up drone item. */
    public void loadFromItem(ItemStack stack) {
        CustomData data = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
        if (data == null) {
            setFuel(TICKS_PER_GOOP);
            return;
        }
        CompoundTag tag = data.copyTag();
        setFuel(tag.getInt("fuel"));
        com.middlemanagement.util.SlotSaves.load(hold, tag.getList("hold", Tag.TAG_COMPOUND), registryAccess());
    }

    private void updateForcedChunk() {
        if (!(level() instanceof ServerLevel server)) return;
        if (forced != null) {
            server.setChunkForced(forced.x, forced.z, false);
            forced = null;
        }
        if (staying() && !isRemoved()) {
            forced = chunkPosition();
            server.setChunkForced(forced.x, forced.z, true);
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        if (reason.shouldDestroy() && forced != null && level() instanceof ServerLevel server) {
            server.setChunkForced(forced.x, forced.z, false);
            forced = null;
        }
        super.remove(reason);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        owner = tag.hasUUID("owner") ? tag.getUUID("owner") : null;
        ownerName = tag.getString("ownerName");
        setFuel(tag.getInt("fuel"));
        entityData.set(STAY, tag.getBoolean("stay"));
        com.middlemanagement.util.SlotSaves.load(hold, tag.getList("hold", Tag.TAG_COMPOUND), registryAccess());
        if (tag.contains("forced")) forced = new ChunkPos(tag.getLong("forced"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        if (owner != null) tag.putUUID("owner", owner);
        tag.putString("ownerName", ownerName);
        tag.putInt("fuel", fuel());
        tag.putBoolean("stay", staying());
        tag.put("hold", com.middlemanagement.util.SlotSaves.save(hold, registryAccess()));
        if (forced != null) tag.putLong("forced", forced.toLong());
    }
}
