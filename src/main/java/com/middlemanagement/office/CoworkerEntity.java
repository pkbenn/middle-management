package com.middlemanagement.office;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * A coworker (round 18): one of the named staff on a tower's roster. Comes in at 8:30 through the security door,
 * sits at their desk, has lunch in the cafeteria at noon, and badges out at five. Talks to you (and remembers you),
 * takes interoffice packages, and can't be hurt. Not saved with the world: the roster brings them back in each day.
 */
public class CoworkerEntity extends PathfinderMob {
    private static final EntityDataAccessor<Boolean> SITTING = SynchedEntityData.defineId(CoworkerEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> SKIN = SynchedEntityData.defineId(CoworkerEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> RETURNED = SynchedEntityData.defineId(CoworkerEntity.class, EntityDataSerializers.BOOLEAN);

    /** How far below the chair block a sitting coworker's feet go, so they sit on the seat rather than hover. */
    static final double SIT_DROP = 0.125;
    /** How long to try walking somewhere before slipping there unseen (they took the stairs). */
    static final int WALK_PATIENCE = 600;

    private BlockPos tower = BlockPos.ZERO;
    @Nullable
    private CoworkerService.Spot spot;
    private int walkTicks;
    private int leaveTicks;
    private int chatCooldown;

    public CoworkerEntity(EntityType<? extends CoworkerEntity> type, Level level) {
        super(type, level);
        setCanPickUpLoot(false);
        setDropChance(EquipmentSlot.MAINHAND, 0.0F);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.FOLLOW_RANGE, 48.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SITTING, false);
        builder.define(SKIN, 0);
        builder.define(RETURNED, false);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 6.0F));
        goalSelector.addGoal(6, new RandomLookAroundGoal(this));
    }

    /** Who this is: their tower, skin and name from the roster. */
    public void setup(BlockPos tower, CoworkerData.Coworker c) {
        this.tower = tower.immutable();
        entityData.set(SKIN, Math.floorMod(c.skin, CoworkerService.SKINS));
        entityData.set(RETURNED, c.status == CoworkerData.RETURNED);
        setCustomName(Component.literal(c.fullName()));
        setItemSlot(EquipmentSlot.MAINHAND, (c.slot % 3 == 0) ? new ItemStack(com.middlemanagement.registry.ModItems.COFFEE.get()) : ItemStack.EMPTY);
    }

    public BlockPos tower() {
        return tower;
    }

    public int skin() {
        return Math.floorMod(entityData.get(SKIN), CoworkerService.SKINS);
    }

    public boolean returned() {
        return entityData.get(RETURNED);
    }

    public boolean sitting() {
        return entityData.get(SITTING);
    }

    @Nullable
    public CoworkerService.Spot spot() {
        return spot;
    }

    /** True at most every few seconds, so a flurry of clicks or hits gets one line. */
    boolean chatReady() {
        if (chatCooldown > 0) return false;
        chatCooldown = 40;
        return true;
    }

    // ---------------------------------------------------------------- moving about

    @Override
    public void tick() {
        super.tick();
        if (sitting() && spot != null) holdSeat();
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide()) return;
        if (chatCooldown > 0) chatCooldown--;
        if (tickCount % 10 == 0) steer();
    }

    private void steer() {
        if (level().getNearestPlayer(getX(), getY(), getZ(), 128, e -> true) == null) {
            discard();          // nobody about: the roster brings them back when someone is
            return;
        }
        CoworkerService.Spot want = CoworkerService.target(this);
        if (want == null) {
            leave();
            return;
        }
        leaveTicks = 0;
        if (!want.equals(spot)) {
            standUp();
            spot = want;
            walkTicks = 0;
        }
        if (sitting()) return;
        BlockPos a = spot.approach();
        double dx = getX() - (a.getX() + 0.5), dz = getZ() - (a.getZ() + 0.5);
        if (dx * dx + dz * dz < 1.0 && Math.abs(getY() - a.getY()) < 1.5) {
            sit();
            return;
        }
        walkTicks += 10;
        if (walkTicks > WALK_PATIENCE && level().getNearestPlayer(this, 8) == null) {
            sit();
            return;
        }
        if (getNavigation().isDone() || walkTicks % 60 == 0) {
            getNavigation().moveTo(a.getX() + 0.5, a.getY(), a.getZ() + 0.5, 0.6);
        }
    }

    /** Five o'clock (or they've stopped coming in): walk to the security door and badge out. */
    private void leave() {
        standUp();
        spot = null;
        BlockPos out = CoworkerService.entry(tower);
        double d = distanceToSqr(out.getX() + 0.5, out.getY(), out.getZ() + 0.5);
        leaveTicks += 10;
        if (d < 2.25 || (leaveTicks > WALK_PATIENCE && level().getNearestPlayer(this, 8) == null)) {
            discard();
            return;
        }
        if (getNavigation().isDone() || leaveTicks % 60 == 0) {
            getNavigation().moveTo(out.getX() + 0.5, out.getY(), out.getZ() + 0.5, 0.6);
        }
    }

    /** Puts them straight into a seat (screenshots, admin tools). */
    public void settle(CoworkerService.Spot at) {
        standUp();
        spot = at;
        sit();
    }

    void sit() {
        if (spot == null) return;
        getNavigation().stop();
        entityData.set(SITTING, true);
        setNoGravity(true);
        noPhysics = true;
        holdSeat();
    }

    void standUp() {
        if (!sitting()) return;
        entityData.set(SITTING, false);
        setNoGravity(false);
        noPhysics = false;
        if (spot != null) {
            BlockPos a = spot.approach();
            moveTo(a.getX() + 0.5, a.getY(), a.getZ() + 0.5, getYRot(), getXRot());
        }
    }

    private void holdSeat() {
        BlockPos c = spot.chair();
        setPos(c.getX() + 0.5, c.getY() - SIT_DROP, c.getZ() + 0.5);
        setDeltaMovement(Vec3.ZERO);
        setYRot(spot.yaw());
        yBodyRot = spot.yaw();
    }

    @Override
    protected float tickHeadTurn(float yRot, float animStep) {
        if (sitting()) {
            yBodyRot = getYRot();       // the body faces the desk; only the head turns to look at people
            return animStep;
        }
        return super.tickHeadTurn(yRot, animStep);
    }

    @Override
    public boolean isPushable() {
        return !sitting();
    }

    @Override
    protected void doPush(Entity entity) {
        if (!sitting()) super.doPush(entity);
    }

    // ---------------------------------------------------------------- people

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        // An interoffice package goes to the package's own handler, which checks who it's for.
        if (player.getItemInHand(hand).getItem() instanceof InterofficePackageItem) return InteractionResult.PASS;
        if (player.getItemInHand(hand).is(com.middlemanagement.registry.ModItems.COMPANY_GOOP.get())) {
            if (player instanceof ServerPlayer sp && chatReady()) CoworkerService.gift(sp, this, player.getItemInHand(hand));
            return InteractionResult.sidedSuccess(level().isClientSide());
        }
        if (player instanceof ServerPlayer sp && chatReady()) CoworkerService.talk(sp, this);
        return InteractionResult.sidedSuccess(level().isClientSide());
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(source, amount);
        if (!level().isClientSide() && source.getEntity() instanceof ServerPlayer sp) CoworkerService.hit(sp, this);
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }
}
