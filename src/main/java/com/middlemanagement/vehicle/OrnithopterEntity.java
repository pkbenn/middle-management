package com.middlemanagement.vehicle;

import com.middlemanagement.npc.GuardEntity;
import com.middlemanagement.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The ornithopter: a two-seat flapping-wing flier between the speeder and the carrier (clearance 4, same fuels).
 * The company also flies them as patrols ({@link #isPatrol()}): a guard in the gunner's seat, circling the tower,
 * diving on any monster within {@link #HUNT_RANGE} blocks and firing until it drops. Patrols can't be boarded or picked
 * up, burn no fuel, and fly home and vanish after {@link #PATROL_TICKS} once nobody is around to see them.
 */
public class OrnithopterEntity extends SpeederEntity {
    public static final int CLEARANCE = 4;
    public static final int HUNT_RANGE = 40;
    public static final int ROAM = 96;
    public static final int PATROL_TICKS = 20 * 60 * 8;
    public static final int FIRE_TICKS = 20;
    private static final Vec3[] SEATS = {new Vec3(0, 0.45, 0.45), new Vec3(0, 0.45, -0.55)};

    private boolean patrol;
    private BlockPos home = BlockPos.ZERO;
    @Nullable
    private Vec3 waypoint;
    @Nullable
    private LivingEntity prey;

    public OrnithopterEntity(EntityType<? extends OrnithopterEntity> type, Level level) {
        super(type, level);
    }

    public boolean isPatrol() {
        return patrol;
    }

    public void startPatrol(BlockPos home) {
        this.patrol = true;
        this.home = home;
    }

    @Nullable
    public LivingEntity prey() {
        return prey;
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
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (!patrol) return super.interact(player, hand);
        if (!level().isClientSide()) {
            player.displayClientMessage(Component.translatable("middlemanagement.ornithopter.patrol").withStyle(ChatFormatting.GRAY), true);
        }
        return InteractionResult.sidedSuccess(level().isClientSide());
    }

    @Nullable
    private GuardEntity gunner() {
        for (Entity e : getPassengers()) if (e instanceof GuardEntity g && g.isAlive()) return g;
        return null;
    }

    @Override
    protected Vec3 drift(Vec3 velocity, @Nullable LivingEntity rider) {
        if (!patrol || level().isClientSide()) return super.drift(velocity, rider);
        GuardEntity gunner = gunner();
        if (gunner == null || (tickCount > PATROL_TICKS && level().getNearestPlayer(this, 64) == null)) {
            getPassengers().forEach(Entity::discard);
            discard();
            return Vec3.ZERO;
        }
        if (tickCount % 20 == 0 && (prey == null || !prey.isAlive() || prey.distanceToSqr(this) > HUNT_RANGE * HUNT_RANGE * 2)) {
            prey = level().getNearestEntity(level().getEntitiesOfClass(Mob.class, getBoundingBox().inflate(HUNT_RANGE),
                    m -> m instanceof Enemy && m.isAlive() && !(m instanceof GuardEntity)), net.minecraft.world.entity.ai.targeting.TargetingConditions.forCombat(),
                    null, getX(), getY(), getZ());
        }
        Vec3 goal;
        if (prey != null) {
            double a = tickCount * 0.04;
            goal = prey.position().add(Math.cos(a) * 7, 8, Math.sin(a) * 7);   // circle above it, gun facing in
            if (tickCount % FIRE_TICKS == 0 && gunner.hasLineOfSight(prey)) gunner.performRangedAttack(prey, 1.0F);
        } else {
            if (waypoint == null || waypoint.distanceToSqr(position()) < 16) waypoint = pickWaypoint();
            goal = waypoint;
        }
        Vec3 to = goal.subtract(position());
        double d = to.length();
        Vec3 want = d < 0.5 ? Vec3.ZERO : to.scale(Math.min(0.7, d * 0.08) / d);
        if (want.horizontalDistanceSqr() > 0.01) setYRot((float) Math.toDegrees(Math.atan2(-want.x, want.z)));
        return velocity.lerp(want, 0.08);
    }

    private Vec3 pickWaypoint() {
        int x = home.getX() + random.nextInt(ROAM * 2) - ROAM;
        int z = home.getZ() + random.nextInt(ROAM * 2) - ROAM;
        int ground = level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        return new Vec3(x + 0.5, Math.max(ground, home.getY()) + 22 + random.nextInt(10), z + 0.5);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        patrol = tag.getBoolean("patrol");
        home = BlockPos.of(tag.getLong("home"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("patrol", patrol);
        tag.putLong("home", home.asLong());
    }
}
