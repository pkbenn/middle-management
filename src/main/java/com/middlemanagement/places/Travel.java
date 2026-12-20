package com.middlemanagement.places;

import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.state.BlockState;
import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerService;
import org.jetbrains.annotations.Nullable;
import com.middlemanagement.MiddleManagement;
import com.middlemanagement.life.LostInternEntity;
import com.middlemanagement.registry.ModBlocks;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/** Getting into the Overtime and Home, and back to wherever you came from. */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class Travel {
    /** Stuck in a wall: one suffocating hit in this many slips you through it into the Overtime. */
    public static final int NOCLIP_ODDS = 25;
    private static final String RETURN = "middlemanagement_return";

    private Travel() {}

    /** Sends {@code player} to {@code dim}, remembering where they left from (unless that was the other place). */
    public static boolean enter(ServerPlayer player, ResourceKey<Level> dim) {
        ServerLevel to = player.server.getLevel(dim);
        if (to == null || player.level().dimension() == dim) return false;
        if (!Places.isPlace(player.level().dimension())) remember(player);
        BlockPos at = dim == Places.OVERTIME ? overtimeLanding(to, player.blockPosition()) : homeLanding(to, player.blockPosition());
        player.teleportTo(to, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, player.getYRot(), player.getXRot());
        player.resetFallDistance();
        if (dim == Places.OVERTIME) {
            player.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 100, 0, false, false));
            to.playSound(null, at, SoundEvents.AMBIENT_CAVE.value(), SoundSource.AMBIENT, 1.0F, 0.6F);
            player.sendSystemMessage(Component.translatable("middlemanagement.overtime.arrive").withStyle(ChatFormatting.YELLOW, ChatFormatting.ITALIC));
        } else {
            to.playSound(null, at, SoundEvents.PORTAL_TRAVEL, SoundSource.PLAYERS, 0.4F, 0.5F);
            player.sendSystemMessage(Component.translatable("middlemanagement.home.arrive").withStyle(ChatFormatting.RED, ChatFormatting.ITALIC));
            player.sendSystemMessage(Component.translatable("middlemanagement.home.arrive.sign").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        }
        return true;
    }

    /** Back to where they came in from: the spot they left, or the world's spawn if that's lost. */
    public static void leave(ServerPlayer player) {
        CompoundTag tag = player.getPersistentData().getCompound(RETURN);
        ServerLevel to = null;
        BlockPos at = null;
        if (tag.contains("dim")) {
            ResourceLocation id = ResourceLocation.tryParse(tag.getString("dim"));
            to = id == null ? null : player.server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
            at = new BlockPos(tag.getInt("x"), tag.getInt("y"), tag.getInt("z"));
        }
        if (to == null || Places.isPlace(to.dimension())) {
            to = player.server.overworld();
            BlockPos spawn = to.getSharedSpawnPos();
            to.getChunk(spawn);
            at = spawn.atY(to.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, spawn.getX(), spawn.getZ()));
        }
        player.getPersistentData().remove(RETURN);
        player.teleportTo(to, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, player.getYRot(), player.getXRot());
        player.resetFallDistance();
        to.playSound(null, at, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 1.0F, 0.8F);
    }

    private static void remember(ServerPlayer player) {
        CompoundTag tag = new CompoundTag();
        tag.putString("dim", player.level().dimension().location().toString());
        BlockPos p = player.blockPosition();
        tag.putInt("x", p.getX());
        tag.putInt("y", p.getY());
        tag.putInt("z", p.getZ());
        player.getPersistentData().put(RETURN, tag);
    }

    /** Somewhere to stand in the room under {@code from}: its middle, or the nearest clear spot round it. */
    public static BlockPos overtimeLanding(ServerLevel level, BlockPos from) {
        int cx = Math.floorDiv(from.getX(), Overtime.CELL) * Overtime.CELL + 4, cz = Math.floorDiv(from.getZ(), Overtime.CELL) * Overtime.CELL + 4;
        int[][] tries = {{0, 0}, {2, 2}, {-2, -2}, {2, -2}, {-2, 2}, {0, 2}, {2, 0}};
        for (int[] t : tries) {
            BlockPos column = new BlockPos(cx + t[0], 0, cz + t[1]);
            level.getChunk(column);
            for (int y = Overtime.FLOOR - 2; y < Overtime.TOP; y++) {
                BlockPos p = column.atY(y);
                if (standable(level, p)) return p;
            }
        }
        BlockPos p = new BlockPos(cx, Overtime.FLOOR + 1, cz);
        level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(p.above(), Blocks.AIR.defaultBlockState(), 3);
        return p;
    }

    static boolean standable(ServerLevel level, BlockPos p) {
        return !level.getBlockState(p.below()).getCollisionShape(level, p.below()).isEmpty()
                && level.getBlockState(p).getCollisionShape(level, p).isEmpty()
                && level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty()
                && !level.getFluidState(p).is(FluidTags.LAVA);
    }

    /** The ground under {@code from} at Home; out at sea, a small company landing pad. */
    public static BlockPos homeLanding(ServerLevel level, BlockPos from) {
        level.getChunk(from);
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, from.getX(), from.getZ());
        BlockPos at = new BlockPos(from.getX(), y, from.getZ());
        if (level.getFluidState(at.below()).isEmpty() && standable(level, at)) return at;
        int sea = Math.max(level.getSeaLevel(), y);
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                level.setBlock(new BlockPos(from.getX() + dx, sea - 1, from.getZ() + dz), ModBlocks.COMPANY_ALLOY_BLOCK.get().defaultBlockState(), 3);
                for (int h = 0; h < 2; h++) level.setBlock(new BlockPos(from.getX() + dx, sea + h, from.getZ() + dz), Blocks.AIR.defaultBlockState(), 3);
            }
        }
        return new BlockPos(from.getX(), sea, from.getZ());
    }

    /** Leaving through an exit door: any Lost Interns following you come too, and that counts as getting them home. */
    public static void exit(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        for (LostInternEntity intern : level.getEntitiesOfClass(LostInternEntity.class, player.getBoundingBox().inflate(32), i -> i.following(player))) {
            intern.arrive(level, player);
        }
        player.getPersistentData().remove(RETURN);
        ServerLevel to = player.server.overworld();
        BlockPos at = null;
        // 1. their bed or anchor (not one down here)
        ServerLevel bedLevel = player.server.getLevel(player.getRespawnDimension());
        BlockPos bed = player.getRespawnPosition();
        if (bed != null && bedLevel != null && !Places.isPlace(bedLevel.dimension())) {
            bedLevel.getChunk(bed);
            BlockState st = bedLevel.getBlockState(bed);
            if (player.isRespawnForced() || st.getBlock() instanceof BedBlock || st.getBlock() instanceof RespawnAnchorBlock) {
                at = near(bedLevel, bed);
                if (at != null) to = bedLevel;
            }
        }
        // 2. their desk at their home tower
        CareerData data = CareerService.get(player);
        ServerLevel deskLevel = player.server.getLevel(data.towerDim);
        if (at == null && data.desk != null && deskLevel != null) {
            deskLevel.getChunk(data.desk);
            at = near(deskLevel, data.desk);
            if (at != null) to = deskLevel;
        }
        // 3. world spawn
        if (at == null) {
            BlockPos spawn = to.getSharedSpawnPos();
            to.getChunk(spawn);
            at = spawn.atY(to.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, spawn.getX(), spawn.getZ()));
        }
        player.teleportTo(to, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, player.getYRot(), player.getXRot());
        player.resetFallDistance();
        to.playSound(null, at, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 1.0F, 0.8F);
    }

    /** A spot to stand within two blocks of a bed or desk, or null. */
    @Nullable
    static BlockPos near(ServerLevel level, BlockPos c) {
        for (int dy = 0; dy <= 2; dy++) for (int r = 0; r <= 2; r++)
            for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
                if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                BlockPos p = c.offset(dx, dy, dz);
                if (standable(level, p)) return p;
            }
        return null;
    }

    /**
     * Dying in the Overtime happens back where you came in from instead (or world spawn), so the grave and drops
     * land somewhere you can walk back to. Same death, same killer, same message.
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.level().dimension() != Places.OVERTIME) return;
        player.setHealth(1.0F);
        leave(player);
        player.setHealth(0.0F);
        if (player.level().dimension() == Places.OVERTIME) return; // another mod blocked the trip: die here as before
        event.setCanceled(true);
        player.die(event.getSource()); // fires LivingDeathEvent again, now outside the Overtime, so this returns early
    }

    /** Get stuck in a wall for long enough and you may slip through it. */
    @SubscribeEvent
    static void onHurt(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !event.getSource().is(DamageTypes.IN_WALL)) return;
        if (player.isCreative() || player.isSpectator() || Places.isPlace(player.level().dimension())) return;
        if (player.getRandom().nextInt(NOCLIP_ODDS) != 0) return;
        player.server.execute(() -> {
            if (player.isAlive()) enter(player, Places.OVERTIME);
        });
    }
}
