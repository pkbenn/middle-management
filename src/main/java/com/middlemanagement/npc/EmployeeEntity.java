package com.middlemanagement.npc;

import com.middlemanagement.registry.ModItems;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.util.EnumSet;

/**
 * A company employee out on assignment within a thousand blocks of an office tower. Between 9 and 5 (Minecraft time)
 * they're busy and say so. After 5 they trade like a villager, for Goop, and will tell you where their branch is if
 * you ask. They wander, and head back to the branch after a day and a half out, once nobody is close enough to watch.
 *
 * <p>After dark they head for company property and sleep in the Company Barracks, or stay close by (see
 * {@link EmployeeNights}).
 *
 * <p>They can be hurt, and they hit back: about a Level 1 guard (30 health, light armor, 5 damage a swing), and their
 * coworkers nearby join in. They never start a fight. Someone who hits them gets nothing more from them that shift.
 */
public class EmployeeEntity extends PathfinderMob implements Merchant {
    private static final Logger LOGGER = com.mojang.logging.LogUtils.getLogger();
    private static final EntityDataAccessor<Integer> VARIANT = SynchedEntityData.defineId(EmployeeEntity.class, EntityDataSerializers.INT);

    /** Skins in textures/entity/employee_N.png. */
    public static final int VARIANTS = 4;
    /** Office hours in day ticks: 0 is 6 AM, so 9 AM is 3000 and 5 PM is 11000. */
    public static final int WORK_START = 3000;
    public static final int WORK_END = 11000;
    /** One and a half Minecraft days on assignment. */
    public static final int SHIFT_TICKS = 36_000;

    /** How many lines of each kind the lang file has (middlemanagement.employee.KIND.N). */
    public static final int BUSY_LINES = 12;
    public static final int AFTER_LINES = 12;
    public static final int HURT_LINES = 6;
    public static final int GRUDGE_LINES = 6;
    public static final int OFFICE_LINES = 4;
    public static final String[] FIRST_NAMES = {
            "Dale", "Karen", "Gary", "Linda", "Todd", "Brenda", "Doug", "Sheila", "Phil", "Janet", "Ron", "Denise",
            "Stan", "Marcy", "Earl", "Pam", "Bob", "Deb", "Wes", "Trudy", "Glen", "Ruth", "Hal", "Bev", "Kip",
            "Lorraine", "Norm", "Gail", "Vern", "Joyce", "Merle", "Darlene"};

    private EmployeeTrades.Department department = EmployeeTrades.Department.SURVEYING;
    private String firstName = FIRST_NAMES[0];
    @Nullable
    private BlockPos branch;
    private int shiftLeft = SHIFT_TICKS;
    private boolean wasWorking;
    @Nullable
    private Player tradingPlayer;
    @Nullable
    private MerchantOffers offers;
    private int chatCooldown;
    /** After dark: where they're spending the night, the bunk they're heading for, and how long they've been at it. */
    @Nullable
    private EmployeeNights.Rest rest;
    @Nullable
    private BlockPos bedTarget;
    private int restAge, bedTicks;
    /** Players who hit this employee. They get no trades and no directions until the employee clocks out. */
    private final java.util.Set<java.util.UUID> grudges = new java.util.HashSet<>();

    public EmployeeEntity(EntityType<? extends EmployeeEntity> type, Level level) {
        super(type, level);
        setCanPickUpLoot(false);
        xpReward = 5;
        setDropChance(EquipmentSlot.MAINHAND, 0.0F);          // the scanner and the coffee are company property
        if (getNavigation() instanceof net.minecraft.world.entity.ai.navigation.GroundPathNavigation ground) {
            ground.setCanOpenDoors(true);                      // the barracks has a door
        }
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 30.0)          // a Level 1 guard: 30 health, armor 2
                .add(Attributes.ARMOR, 2.0)
                .add(Attributes.ATTACK_DAMAGE, 5.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.5)
                .add(Attributes.FOLLOW_RANGE, 16.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(VARIANT, 0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new SleepGoal());
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.0, true));
        goalSelector.addGoal(2, new FaceCustomerGoal());
        goalSelector.addGoal(3, new net.minecraft.world.entity.ai.goal.OpenDoorGoal(this, true));
        goalSelector.addGoal(3, new net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal(this, 0.6));
        goalSelector.addGoal(4, new WaterAvoidingRandomStrollGoal(this, 0.6));
        goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 8.0F));
        goalSelector.addGoal(6, new RandomLookAroundGoal(this));
        // Only ever hits back. Never at guards or other employees (a stray bolt is not a reason), and the coworkers
        // within earshot join in.
        targetSelector.addGoal(1, new HurtByTargetGoal(this, GuardEntity.class, EmployeeEntity.class).setAlertOthers());
    }

    /** Fills in who this is and where they work, when they first turn up. */
    public void hire(@Nullable BlockPos branch, RandomSource random) {
        this.branch = branch == null ? null : branch.immutable();
        this.department = EmployeeTrades.Department.values()[random.nextInt(EmployeeTrades.Department.values().length)];
        this.firstName = FIRST_NAMES[random.nextInt(FIRST_NAMES.length)];
        entityData.set(VARIANT, random.nextInt(VARIANTS));
        this.shiftLeft = SHIFT_TICKS;
        this.offers = null;
        refreshName();
    }

    public void setDepartment(EmployeeTrades.Department department) {
        this.department = department;
        this.offers = null;
        refreshName();
    }

    private void refreshName() {
        setCustomName(Component.translatable("middlemanagement.employee.name", firstName, department.title()));
    }

    public EmployeeTrades.Department department() {
        return department;
    }

    @Nullable
    public BlockPos branch() {
        return branch;
    }

    public void setVariant(int variant) {
        entityData.set(VARIANT, Math.floorMod(variant, VARIANTS));
    }

    public int variant() {
        return Math.floorMod(entityData.get(VARIANT), VARIANTS);
    }

    /** 9 to 5, Minecraft time. The company keeps Home Office hours in every dimension. */
    public static boolean officeHours(Level level) {
        long t = Math.floorMod(level.getDayTime(), 24000L);
        return t >= WORK_START && t < WORK_END;
    }

    // ---------------------------------------------------------------- ticking

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide()) return;
        if (chatCooldown > 0) chatCooldown--;
        if (tradingPlayer != null && (!tradingPlayer.isAlive() || !(tradingPlayer.containerMenu instanceof MerchantMenu)
                || tradingPlayer.distanceToSqr(this) > 256)) {
            if (tradingPlayer.containerMenu instanceof MerchantMenu) tradingPlayer.closeContainer();
            tradingPlayer = null;
        }
        if (tickCount % 20 == 0) {
            boolean working = officeHours(level());
            if (wasWorking && !working && offers != null) {
                for (MerchantOffer o : offers) o.resetUses();          // restocked at five o'clock
            }
            wasWorking = working;
            ItemStack want = working ? new ItemStack(ModItems.POCKET_SCANNER.get()) : new ItemStack(ModItems.COFFEE.get());
            if (!ItemStack.isSameItem(getMainHandItem(), want)) setItemSlot(EquipmentSlot.MAINHAND, want);
            if (level() instanceof ServerLevel server) nights(server);
        }
        if (shiftLeft > 0) shiftLeft--;
        if (shiftLeft <= 0 && tradingPlayer == null && tickCount % 20 == 0 && level().getNearestPlayer(this, 24) == null) {
            clockOut();
        }
    }

    // ---------------------------------------------------------------- after dark

    /** Once a second: off to company property after dark, into a bunk if there's one going, and up again at dawn. */
    private void nights(ServerLevel server) {
        if (!EmployeeNights.night(server)) {
            if (isSleeping()) stopSleeping();
            if (rest != null || bedTarget != null) {
                rest = null;
                bedTarget = null;
                clearRestriction();
            }
            return;
        }
        if (isSleeping()) {
            BlockPos bed = getSleepingPos().orElse(null);
            if (bed == null || !(server.getBlockState(bed).getBlock() instanceof net.minecraft.world.level.block.BedBlock)) stopSleeping();
            return;
        }
        if (tradingPlayer != null || getTarget() != null) return;
        if (rest == null || ++restAge > 15) {
            rest = EmployeeNights.nearest(server, blockPosition());
            restAge = 0;
        }
        boolean watched = server.getNearestPlayer(this, 24) != null;
        if (rest == null) {
            if (!watched) clockOut();              // no company property near: home for the night
            return;
        }
        if (rest.barracks() && bedTarget == null) {
            bedTarget = com.middlemanagement.department.BarracksService.freeBed(server, rest.tower(), this::bedTaken);
            bedTicks = 0;
        }
        BlockPos goal = bedTarget != null ? bedTarget : rest.centre();
        double d = distanceToSqr(goal.getX() + 0.5, goal.getY(), goal.getZ() + 0.5);
        if (d > 32 * 32) {
            if (!watched && server.isLoaded(goal)) {
                BlockPos arrive = bedTarget != null ? com.middlemanagement.department.BarracksService.inside(rest.tower()) : standNear(server, goal);
                if (arrive == null) clockOut();
                else hop(server, arrive);
            } else if (getNavigation().isDone()) {
                walkToward(server, goal);
            }
            return;
        }
        if (bedTarget != null) {
            bedTicks++;
            if (d < 9 || (bedTicks > 30 && !watched)) {
                getNavigation().stop();
                clearRestriction();
                startSleeping(bedTarget);
            } else if (getNavigation().isDone()) {
                var path = getNavigation().createPath(bedTarget, 1);
                if (path != null) getNavigation().moveTo(path, 0.6);
            }
            return;
        }
        if (!hasRestriction() || !getRestrictCenter().equals(rest.centre())) restrictTo(rest.centre(), EmployeeNights.LINGER);
        if (d > (EmployeeNights.LINGER + 4) * (EmployeeNights.LINGER + 4) && getNavigation().isDone()) walkToward(server, goal);
    }

    /** Whether another employee is already heading for that bunk. */
    private boolean bedTaken(BlockPos head) {
        return !level().getEntitiesOfClass(EmployeeEntity.class, new net.minecraft.world.phys.AABB(head).inflate(48),
                e -> e != this && head.equals(e.bedTarget)).isEmpty();
    }

    /** Walks toward somewhere, a dozen blocks at a time (they can't plan a path much further than that). */
    private void walkToward(ServerLevel server, BlockPos goal) {
        double dx = goal.getX() + 0.5 - getX(), dz = goal.getZ() + 0.5 - getZ();
        double len = Math.sqrt(dx * dx + dz * dz);
        if (len <= 14) {
            getNavigation().moveTo(goal.getX() + 0.5, goal.getY(), goal.getZ() + 0.5, 0.6);
            return;
        }
        int x = (int) Math.floor(getX() + dx / len * 12), z = (int) Math.floor(getZ() + dz / len * 12);
        int y = server.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        getNavigation().moveTo(x + 0.5, y, z + 0.5, 0.6);
    }

    /** Somewhere to stand within a few blocks of {@code centre}, or null. */
    @Nullable
    private BlockPos standNear(ServerLevel server, BlockPos centre) {
        for (int i = 0; i < 12; i++) {
            int x = centre.getX() + random.nextInt(9) - 4, z = centre.getZ() + random.nextInt(9) - 4;
            int y = server.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            BlockPos feet = new BlockPos(x, y, z);
            if (Math.abs(y - centre.getY()) > 6) continue;
            if (!server.getBlockState(feet.below()).isFaceSturdy(server, feet.below(), net.minecraft.core.Direction.UP)) continue;
            if (!server.getBlockState(feet).getFluidState().isEmpty()) continue;
            if (server.getBlockState(feet).getCollisionShape(server, feet).isEmpty()
                    && server.getBlockState(feet.above()).getCollisionShape(server, feet.above()).isEmpty()) {
                return feet;
            }
        }
        return null;
    }

    /** Gone from here and there in an instant, with nobody watching: a puff of purple at both ends. */
    private void hop(ServerLevel server, BlockPos to) {
        server.sendParticles(ParticleTypes.PORTAL, getX(), getY() + 1.0, getZ(), 30, 0.3, 0.6, 0.3, 0.2);
        getNavigation().stop();
        moveTo(to.getX() + 0.5, to.getY(), to.getZ() + 0.5, getYRot(), getXRot());
        server.sendParticles(ParticleTypes.PORTAL, getX(), getY() + 1.0, getZ(), 30, 0.3, 0.6, 0.3, 0.2);
    }

    @Nullable
    public BlockPos bedTarget() {
        return bedTarget;
    }

    @Override
    public void remove(RemovalReason reason) {
        // Leaving for good while asleep: give the bunk back.
        if (reason.shouldDestroy() && isSleeping() && !level().isClientSide()) stopSleeping();
        super.remove(reason);
    }

    /** Off back to the branch: gone in a puff of purple, if anyone had been looking. */
    public void clockOut() {
        if (level() instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.PORTAL, getX(), getY() + 1.0, getZ(), 30, 0.3, 0.6, 0.3, 0.2);
        }
        discard();
    }

    // ---------------------------------------------------------------- talking and trading

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || !isAlive()) return InteractionResult.PASS;
        if (level().isClientSide()) return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.PASS;
        if (isSleeping()) {
            sp.displayClientMessage(Component.translatable("middlemanagement.employee.asleep", getName()), true);
            return InteractionResult.CONSUME;
        }
        if (holdsGrudge(player) || getTarget() == player) {
            say(sp, "grudge", GRUDGE_LINES);
            return InteractionResult.CONSUME;
        }
        if (officeHours(level())) {
            say(sp, "busy", BUSY_LINES);
            getNavigation().stop();
            getLookControl().setLookAt(player);
            return InteractionResult.CONSUME;
        }
        if (tradingPlayer != null && tradingPlayer != player) {
            sayLine(sp, Component.translatable("middlemanagement.employee.occupied"));
            return InteractionResult.CONSUME;
        }
        if (getOffers().isEmpty()) return InteractionResult.CONSUME;
        if (random.nextInt(3) == 0) say(sp, "after", AFTER_LINES);
        setTradingPlayer(player);
        openTradingScreen(player, getDisplayName(), 1);
        return InteractionResult.CONSUME;
    }

    /** Whether this player is trading with a company employee right now (set before the trade screen opens). */
    public static boolean tradingWith(Player player) {
        return !player.level().getEntitiesOfClass(EmployeeEntity.class, player.getBoundingBox().inflate(16.0),
                e -> e.getTradingPlayer() == player).isEmpty();
    }

    /** A random line of one kind, in chat, the way a person would say it. No voice: just words. */
    public void say(ServerPlayer player, String kind, int lines) {
        sayLine(player, Component.translatable("middlemanagement.employee." + kind + "." + random.nextInt(lines)));
    }

    private void sayLine(ServerPlayer player, Component line) {
        if (chatCooldown > 0) return;
        chatCooldown = 30;
        player.sendSystemMessage(Component.translatable("middlemanagement.employee.says", getDisplayName(), line));
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        if (hurt && !level().isClientSide() && source.getEntity() instanceof Player attacker) {
            if (tradingPlayer != null) {
                if (tradingPlayer.containerMenu instanceof MerchantMenu) tradingPlayer.closeContainer();
                tradingPlayer = null;
            }
            boolean first = grudges.add(attacker.getUUID());
            if (first && isAlive() && attacker instanceof ServerPlayer sp) say(sp, "hurt", HURT_LINES);
        }
        return hurt;
    }

    public boolean holdsGrudge(Player player) {
        return grudges.contains(player.getUUID());
    }

    /** A couple of Goop if a player did it. No scanner, no coffee: those go back to the company. */
    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
        super.dropCustomDeathLoot(level, source, recentlyHit);
        if (recentlyHit) spawnAtLocation(new ItemStack(ModItems.COMPANY_GOOP.get(), random.nextInt(3)));
    }

    // ---------------------------------------------------------------- directions

    /**
     * The "Where's your office?" button on the trade screen. The employee says where their branch is, how far, and
     * which way. Only to the player they're trading with, so nobody can ask from across a field.
     */
    public static void tellOffice(ServerPlayer player) {
        for (EmployeeEntity e : player.level().getEntitiesOfClass(EmployeeEntity.class, player.getBoundingBox().inflate(16.0),
                e -> e.getTradingPlayer() == player)) {
            e.answerOffice(player);
            return;
        }
    }

    void answerOffice(ServerPlayer player) {
        Component line;
        if (branch == null) {
            line = Component.translatable("middlemanagement.employee.office.none");
        } else {
            double dx = branch.getX() + 0.5 - getX();
            double dz = branch.getZ() + 0.5 - getZ();
            int distance = (int) Math.round(Math.sqrt(dx * dx + dz * dz));
            line = Component.translatable("middlemanagement.employee.office." + random.nextInt(OFFICE_LINES),
                    branch.getX(), branch.getZ(), distance, Component.translatable("middlemanagement.compass." + compass(dx, dz)));
        }
        chatCooldown = 0;
        sayLine(player, line);
    }

    /** One of eight compass points for a direction in world space (north is -Z). */
    public static String compass(double dx, double dz) {
        String[] points = {"south", "southwest", "west", "northwest", "north", "northeast", "east", "southeast"};
        double angle = Math.toDegrees(Math.atan2(-dx, dz));          // 0 = south, 90 = west, matching Minecraft yaw
        int index = (int) Math.round(Math.floorMod((long) Math.round(angle), 360L) / 45.0) % 8;
        return points[index];
    }

    @Override
    public void setTradingPlayer(@Nullable Player player) {
        this.tradingPlayer = player;
    }

    @Nullable
    @Override
    public Player getTradingPlayer() {
        return tradingPlayer;
    }

    @Override
    public MerchantOffers getOffers() {
        if (offers == null) {
            offers = level().isClientSide() ? new MerchantOffers() : EmployeeTrades.build(department);
        }
        return offers;
    }

    @Override
    public void overrideOffers(MerchantOffers offers) {
        // Client side only; the server's list is the real one.
    }

    @Override
    public void notifyTrade(MerchantOffer offer) {
        offer.increaseUses();
    }

    @Override
    public void notifyTradeUpdated(ItemStack stack) {}

    @Override
    public int getVillagerXp() {
        return 0;
    }

    @Override
    public void overrideXp(int xp) {}

    @Override
    public boolean showProgressBar() {
        return false;
    }

    /** Paperwork, not a voice. */
    @Override
    public SoundEvent getNotifyTradeSound() {
        return SoundEvents.BOOK_PAGE_TURN;
    }

    /** Trading stops if the customer wanders off (declared without @Override: older Merchant versions lack it). */
    public boolean stillValid(Player player) {
        return tradingPlayer == player && isAlive() && distanceToSqr(player) < 64.0;
    }

    @Override
    public boolean isClientSide() {
        return level().isClientSide();
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return null;
    }

    // ---------------------------------------------------------------- saving

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("Department", department.id());
        tag.putString("FirstName", firstName);
        tag.putInt("Variant", entityData.get(VARIANT));
        tag.putInt("ShiftLeft", shiftLeft);
        if (branch != null) tag.put("Branch", NbtUtils.writeBlockPos(branch));
        if (!grudges.isEmpty()) {
            net.minecraft.nbt.ListTag list = new net.minecraft.nbt.ListTag();
            for (java.util.UUID id : grudges) list.add(NbtUtils.createUUID(id));
            tag.put("Grudges", list);
        }
        if (offers != null && !offers.isEmpty()) {
            tag.put("Offers", MerchantOffers.CODEC.encodeStart(registryAccess().createSerializationContext(NbtOps.INSTANCE), offers).getOrThrow());
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        department = EmployeeTrades.Department.byId(tag.getString("Department"));
        if (tag.contains("FirstName")) firstName = tag.getString("FirstName");
        entityData.set(VARIANT, tag.getInt("Variant"));
        if (tag.contains("ShiftLeft")) shiftLeft = tag.getInt("ShiftLeft");
        branch = NbtUtils.readBlockPos(tag, "Branch").orElse(null);
        grudges.clear();
        for (net.minecraft.nbt.Tag t : tag.getList("Grudges", net.minecraft.nbt.Tag.TAG_INT_ARRAY)) {
            grudges.add(NbtUtils.loadUUID(t));
        }
        if (tag.contains("Offers")) {
            MerchantOffers.CODEC.parse(registryAccess().createSerializationContext(NbtOps.INSTANCE), tag.get("Offers"))
                    .resultOrPartial(Util.prefix("Failed to load employee offers: ", LOGGER::warn))
                    .ifPresent(o -> {
                        o.removeIf(offer -> offer.getResult().is(net.minecraft.world.item.Items.FILLED_MAP));   // old paper-for-map trade
                        offers = o;
                    });
        }
    }

    /** Asleep in a bunk: no walking, looking about or hopping until they're up. */
    private final class SleepGoal extends Goal {
        SleepGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            return isSleeping();
        }

        @Override
        public void start() {
            getNavigation().stop();
        }
    }

    /** Stops walking and faces whoever is trading. */
    private final class FaceCustomerGoal extends Goal {
        FaceCustomerGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            return tradingPlayer != null && isAlive() && !isInWater();
        }

        @Override
        public void start() {
            getNavigation().stop();
        }

        @Override
        public void tick() {
            if (tradingPlayer != null) getLookControl().setLookAt(tradingPlayer, 30.0F, 30.0F);
        }
    }
}
