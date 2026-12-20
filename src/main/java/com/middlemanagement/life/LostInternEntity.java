package com.middlemanagement.life;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerLevels;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.registry.ModEntities;
import com.middlemanagement.worldgen.TowerData;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * A Lost Intern: a new hire who wandered off on their first day, found now and then far from any tower. Talk to one
 * and they follow you (and catch up if you get far ahead); bring them within {@link #HOME} blocks of any branch and
 * they thank you and head inside, for one assignment's pay. Nothing hurts them, so it's an errand, never a fight.
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public class LostInternEntity extends PathfinderMob {
    public static final int VARIANTS = 5, HOME = 24, PAY_TASKS = 1;
    /** The spawner: every {@link #INTERVAL} ticks, a one in {@link #ODDS} chance per player far from towers. */
    static final int INTERVAL = 1200, ODDS = 12, FAR = 160;
    private static final EntityDataAccessor<Integer> VARIANT = SynchedEntityData.defineId(LostInternEntity.class, EntityDataSerializers.INT);
    @Nullable
    private UUID leader;
    /** The player who found them, while they're loaded (saves a lookup; also lets test players lead). */
    @Nullable
    private ServerPlayer leaderRef;
    private int life;

    public LostInternEntity(EntityType<? extends LostInternEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 20.0).add(Attributes.MOVEMENT_SPEED, 0.3);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(VARIANT, 0);
    }

    public int variant() {
        return entityData.get(VARIANT);
    }

    public void setVariant(int variant) {
        entityData.set(VARIANT, Math.floorMod(variant, VARIANTS));
    }

    /** Whether this intern is following {@code player}. */
    public boolean following(Player player) {
        return player.getUUID().equals(leader);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.6) {
            @Override
            public boolean canUse() {
                return leader == null && super.canUse();
            }
        });
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (!level().isClientSide() && leader == null) {
            leader = player.getUUID();
            if (player instanceof ServerPlayer sp) leaderRef = sp;
            player.sendSystemMessage(Component.translatable("middlemanagement.intern.found").withStyle(ChatFormatting.WHITE));
            if (level() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD) {
                BlockPos hint = roughBranch(level, blockPosition(), random);
                player.sendSystemMessage((hint == null ? Component.translatable("middlemanagement.intern.no_directions")
                        : Component.translatable("middlemanagement.intern.directions", hint.getX(), hint.getZ())).withStyle(ChatFormatting.GRAY));
            }
        }
        return InteractionResult.sidedSuccess(level().isClientSide());
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        life++;
        if (leader == null) {
            if (life > 24000) discard();   // wandered off again
            return;
        }
        ServerPlayer player = leaderRef != null && !leaderRef.isRemoved() ? leaderRef
                : level.getPlayerByUUID(leader) instanceof ServerPlayer sp ? sp : null;
        if (player == null || player.level() != level) return;
        leaderRef = player;
        double d = distanceToSqr(player);
        if (d > 32 * 32) {
            BlockPos at = player.blockPosition().offset(random.nextInt(5) - 2, 0, random.nextInt(5) - 2);
            // The Overtime has a ceiling: the heightmap would put them on the roof.
            int y = level.dimension() == com.middlemanagement.places.Places.OVERTIME ? player.getBlockY()
                    : level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ());
            teleportTo(at.getX() + 0.5, y, at.getZ() + 0.5);
            getNavigation().stop();
        } else if (d > 9 && tickCount % 10 == 0) {
            getNavigation().moveTo(player, 1.1);
        }
        if (tickCount % 20 == 0 && home(level, blockPosition())) arrive(level, player);
    }

    /** How far off an intern's directions can be on each axis: the branch is inside a 700 x 700 block square around the hint. */
    public static final int HINT_SPREAD = 350;

    /**
     * Where the intern thinks the nearest branch was: a known tower or the nearest office tower the world will generate
     * (the same search as /locate), nudged up to {@link #HINT_SPREAD} blocks each way and rounded to 50. Null if none.
     */
    @Nullable
    public static BlockPos roughBranch(ServerLevel level, BlockPos from, net.minecraft.util.RandomSource random) {
        BlockPos best = null;
        for (TowerData.Tower t : TowerData.get(level).towers().values()) {
            if (best == null || t.center().distSqr(from) < best.distSqr(from)) best = t.center();
        }
        var structure = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).getHolder(
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "office_tower"));
        if (structure.isPresent()) {
            var found = level.getChunkSource().getGenerator().findNearestMapStructure(level,
                    net.minecraft.core.HolderSet.direct(structure.get()), from, 100, false);
            if (found != null && (best == null || found.getFirst().distSqr(from) < best.distSqr(from))) best = found.getFirst();
        }
        if (best == null) return null;
        int x = best.getX() + random.nextInt(HINT_SPREAD * 2 + 1) - HINT_SPREAD;
        int z = best.getZ() + random.nextInt(HINT_SPREAD * 2 + 1) - HINT_SPREAD;
        return new BlockPos(Math.round(x / 50f) * 50, 0, Math.round(z / 50f) * 50);
    }

    /** Within {@link #HOME} blocks of any branch's centre. */
    public static boolean home(ServerLevel level, BlockPos pos) {
        return TowerData.get(level).towers().values().stream().anyMatch(t -> t.center().closerThan(pos, HOME));
    }

    /** Home at last: pays the player who brought them and goes inside. */
    public void arrive(ServerLevel level, ServerPlayer player) {
        CareerData data = CareerService.get(player);
        if (data.hired) {
            long pay = CareerLevels.taskPay(Math.max(CareerLevels.CREDITS_LEVEL, data.level)) * PAY_TASKS;
            data.credits += pay;
            CareerService.sync(player);
            player.sendSystemMessage(Component.translatable("middlemanagement.intern.home", String.format("%,d", pay)).withStyle(ChatFormatting.GREEN));
        } else {
            player.sendSystemMessage(Component.translatable("middlemanagement.intern.home_thanks").withStyle(ChatFormatting.WHITE));
        }
        level.playSound(null, blockPosition(), SoundEvents.VILLAGER_CELEBRATE, SoundSource.NEUTRAL, 1.0F, 1.2F);
        discard();
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("variant", variant());
        tag.putInt("life", life);
        if (leader != null) tag.putUUID("leader", leader);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(VARIANT, tag.getInt("variant"));
        life = tag.getInt("life");
        leader = tag.hasUUID("leader") ? tag.getUUID("leader") : null;
    }

    @SubscribeEvent
    static void onTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % INTERVAL != 117) return;
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            ServerLevel level = player.serverLevel();
            if (level.dimension() != Level.OVERWORLD || player.isSpectator() || player.getRandom().nextInt(ODDS) != 0) continue;
            if (!level.getEntitiesOfClass(LostInternEntity.class, player.getBoundingBox().inflate(256)).isEmpty()) continue;
            if (TowerData.get(level).towers().values().stream().anyMatch(t -> t.center().closerThan(player.blockPosition(), FAR))) continue;
            double a = player.getRandom().nextDouble() * Math.PI * 2;
            int x = (int) (player.getX() + Math.cos(a) * 32), z = (int) (player.getZ() + Math.sin(a) * 32);
            if (!level.hasChunk(x >> 4, z >> 4)) continue;
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            if (!level.getBlockState(new BlockPos(x, y - 1, z)).isSolid()) continue;
            LostInternEntity intern = ModEntities.LOST_INTERN.get().create(level);
            if (intern == null) continue;
            intern.entityData.set(VARIANT, player.getRandom().nextInt(VARIANTS));
            intern.moveTo(x + 0.5, y, z + 0.5, player.getRandom().nextFloat() * 360, 0);
            level.addFreshEntity(intern);
        }
    }
}
