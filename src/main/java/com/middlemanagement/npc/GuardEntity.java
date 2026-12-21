package com.middlemanagement.npc;

import com.middlemanagement.worldgen.TowerData;
import com.middlemanagement.worldgen.TowerService;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RangedAttackGoal;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import org.jetbrains.annotations.Nullable;

/**
 * A company guard. Non-hostile to employees; fights hostile mobs near its tower and anyone who hurts an employee.
 * Guards are tied to a tower and stay within its protection radius. They shoot armor-piercing bolts
 * ({@link GuardBolt}): three of them take down a warden in about five seconds.
 */
public class GuardEntity extends PathfinderMob implements RangedAttackMob {
    @Nullable
    private BlockPos towerOrigin;
    /** Village guards: the bell they protect. Contract guards: their Guard Post. Null for tower guards. */
    @Nullable
    private BlockPos post;
    /** Contract guards: the player who pays for them, whom they defend. */
    @Nullable
    private java.util.UUID client;
    /** Tower guards: their fixed post (see {@link GuardStations}), which way they face there, and its index. */
    @Nullable
    private BlockPos station;
    private float stationYaw;
    private int stationIndex = -1;
    /**
     * Equipment tier, 0 to 3: what the branch (or the client paying for the guard) has unlocked. Tier 0 is a suit and a
     * crossbow; then Security Uniform (Level 3), Riot Gear (Level 5), Asset Protection (Level 8).
     */
    private int tier = -1;
    public static final double[] TIER_HEALTH = {30, 40, 50, 60};
    /**
     * Round 21 (the person): the village watch. The same guard as the company's, just as strong, in a villager's
     * kit: it guards a village that hasn't signed with the company. When the company takes the village over, it puts
     * on the company's suit (the flag goes off) and becomes a company guard.
     */
    private static final net.minecraft.network.syncher.EntityDataAccessor<Boolean> WATCH =
            net.minecraft.network.syncher.SynchedEntityData.defineId(GuardEntity.class, net.minecraft.network.syncher.EntityDataSerializers.BOOLEAN);
    public static final double[] TIER_BOLT = {0.3, 0.5, 0.75, 1.0};

    public GuardEntity(EntityType<? extends GuardEntity> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    @Override
    protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(WATCH, false);
    }

    public boolean isWatch() {
        return entityData.get(WATCH);
    }

    public void setWatch(boolean watch) {
        entityData.set(WATCH, watch);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 60.0)
                .add(Attributes.ATTACK_DAMAGE, 6.0)
                .add(Attributes.MOVEMENT_SPEED, 0.32)
                .add(Attributes.FOLLOW_RANGE, 32.0)
                .add(Attributes.ARMOR, 2.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.5);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        int interval = com.middlemanagement.OfficeConfig.guardFireTicks();
        // Crossbow bolts, or rifle lasers once the guard's tower has Company Alloy: one goal or the other runs.
        goalSelector.addGoal(1, new RangedAttackGoal(this, 1.0, interval, interval, 24.0F) {
            @Override
            public boolean canUse() {
                return !hasRifle() && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return !hasRifle() && super.canContinueToUse();
            }
        });
        goalSelector.addGoal(1, new RangedAttackGoal(this, 1.0, RIFLE_TICKS, RIFLE_TICKS, 24.0F) {
            @Override
            public boolean canUse() {
                return hasRifle() && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return hasRifle() && super.canContinueToUse();
            }
        });
        goalSelector.addGoal(2, new MoveTowardsRestrictionGoal(this, 1.0));
        goalSelector.addGoal(3, new RoundsGoal());   // same priority as the walk home, so it can't cut a round short
        goalSelector.addGoal(3, new ReturnToStationGoal());
        goalSelector.addGoal(4, new HoldStationGoal());
        goalSelector.addGoal(4, new VillageDutyGoal());
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.6) {
            @Override
            public boolean canUse() {
                return station == null && super.canUse();
            }
        });
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this) {
            @Override
            public boolean canUse() {
                return station == null && super.canUse();
            }
        });
        targetSelector.addGoal(1, new HurtByTargetGoal(this, GuardEntity.class));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, LivingEntity.class, 5, true, false,
                target -> target instanceof Enemy && !(target instanceof GuardEntity) && !truce(target)
                        && !(target instanceof com.middlemanagement.ending.LivingGoopEntity)
                        && !com.middlemanagement.goopified.Goopified.is(target) && isNearTower(target.blockPosition())));
        // The Union: rebels caught here (or who freed this guard's village) get shot on sight.
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false,
                target -> target instanceof Player p && !p.isCreative() && !p.isSpectator()
                        && com.middlemanagement.union.UnionService.huntedBy(this, p)));
        // The ending: once the takeover starts, tower guards clear animals off company turf too.
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, net.minecraft.world.entity.animal.Animal.class, 10, true, false,
                target -> huntsAnimals() && com.middlemanagement.ending.TakeoverService.isQuarry(target) && isNearTower(target.blockPosition())));
    }

    /** Ticks between rifle shots: about three a second. */
    public static final int RIFLE_TICKS = 7;

    public boolean hasRifle() {
        return getMainHandItem().is(com.middlemanagement.gear.GearItems.ALLOY_RIFLE.get());
    }

    /** Damage per rifle laser: the same damage per second as the guard's crossbow bolts. */
    public float laserDamage() {
        return (float) (com.middlemanagement.OfficeConfig.guardBoltDamage() * boltFactor() * RIFLE_TICKS
                / com.middlemanagement.OfficeConfig.guardFireTicks());
    }

    /**
     * Whether this guard is on {@code player}'s side (never shoots them): every employee, except a Union member wanted
     * where this guard works, or one whose village this guard guards and who freed it (see UnionService.huntedBy).
     */
    public boolean protects(Player player) {
        // The village watch shoots nobody who leaves the village alone.
        if (isWatch()) return getLastHurtByMob() != player && getTarget() != player;
        return TowerService.isEmployee(player) && !com.middlemanagement.union.UnionService.huntedBy(this, player);
    }

    @Override
    public void performRangedAttack(LivingEntity target, float power) {
        if (hasRifle()) {
            com.middlemanagement.gear.LaserBolt laser = com.middlemanagement.gear.LaserBolt.guard(level(), this, laserDamage());
            double lx = target.getX() - getX();
            double ly = target.getY(0.5) - laser.getY();
            double lz = target.getZ() - getZ();
            laser.shoot(lx, ly, lz, com.middlemanagement.gear.AlloyRifleItem.SPEED, 1.0F);
            level().addFreshEntity(laser);
            playSound(com.middlemanagement.registry.ModSounds.LASER_SHOT.get(), 0.6F, 0.8F + getRandom().nextFloat() * 0.2F);
            return;
        }
        GuardBolt bolt = new GuardBolt(level(), this);
        double dx = target.getX() - getX();
        double dy = target.getY(0.5) - bolt.getY();
        double dz = target.getZ() - getZ();
        bolt.shoot(dx, dy, dz, 2.5F, 0.5F);
        level().addFreshEntity(bolt);
        playSound(SoundEvents.CROSSBOW_SHOOT, 0.8F, 1.4F + getRandom().nextFloat() * 0.2F);
    }

    /** Village or contract duty: stay within {@code radius} of {@code post}; contract guards also defend {@code client}. */
    public void assignPost(BlockPos post, int radius, @Nullable java.util.UUID client) {
        this.post = post.immutable();
        this.client = client;
        restrictTo(post, radius);
    }

    @Nullable
    public BlockPos post() {
        return post;
    }

    @Nullable
    public java.util.UUID client() {
        return client;
    }

    public void assignStation(int index, BlockPos pos, float yaw) {
        stationIndex = index;
        station = pos.immutable();
        stationYaw = yaw;
    }

    public int stationIndex() {
        return stationIndex;
    }

    @Nullable
    public BlockPos station() {
        return station;
    }

    private boolean atStation() {
        return station != null && distanceToSqr(station.getX() + 0.5, station.getY(), station.getZ() + 0.5) <= 1.0;
    }

    /**
     * Walks back to the post whenever there's nothing to shoot. When the way is shut (keycard doors, a wall someone
     * built), the guard waits until nobody is looking and is simply back at its post. After half a minute it stops
     * waiting for privacy.
     */
    private class ReturnToStationGoal extends net.minecraft.world.entity.ai.goal.Goal {
        private int stuck;

        ReturnToStationGoal() {
            setFlags(java.util.EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return station != null && getTarget() == null && !atStation();
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
        }

        @Override
        public void start() {
            stuck = 0;
            walk();
        }

        private void walk() {
            net.minecraft.world.level.pathfinder.Path path = getNavigation().createPath(station, 0);
            if (path != null && path.canReach()) {
                getNavigation().moveTo(path, 0.8);
            } else {
                getNavigation().stop();
            }
        }

        @Override
        public void tick() {
            if (!getNavigation().isDone()) {
                stuck = 0;
                return;
            }
            stuck++;
            if (stuck >= SNAP_AFTER && (stuck >= SNAP_ANYWAY || !watched())) {
                snapToStation();
            } else if (stuck % SNAP_AFTER == 0) {
                walk();
            }
        }

        @Override
        public void stop() {
            getNavigation().stop();
        }
    }

    /**
     * Rounds: every few minutes a posted guard walks a short beat (up to 10 blocks out), stops to look about, then
     * the walk home brings it back. Never while it has a target, so a fight always comes first.
     */
    private class RoundsGoal extends net.minecraft.world.entity.ai.goal.Goal {
        private int cooldown = 1200 + random.nextInt(2400);
        private int linger;

        RoundsGoal() {
            setFlags(java.util.EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (station == null || getTarget() != null || !atStation() || --cooldown > 0) return false;
            cooldown = 2400 + random.nextInt(3600);   // 2 to 5 minutes between rounds (goals tick every other tick)
            net.minecraft.world.phys.Vec3 spot = net.minecraft.world.entity.ai.util.DefaultRandomPos.getPos(GuardEntity.this, 10, 2);
            return spot != null && getNavigation().moveTo(spot.x, spot.y, spot.z, 0.6);
        }

        @Override
        public boolean canContinueToUse() {
            return getTarget() == null && (!getNavigation().isDone() || linger > 0);
        }

        @Override
        public void start() {
            linger = 60 + random.nextInt(60);
        }

        @Override
        public void tick() {
            if (!getNavigation().isDone()) return;
            linger--;
            if (linger % 30 == 0) {
                getLookControl().setLookAt(getX() + random.nextGaussian() * 6, getEyeY(), getZ() + random.nextGaussian() * 6, 20F, 20F);
            }
        }
    }

    /** Goal ticks (every other game tick) before a guard that can't walk home gives up walking: about 2 s, then 30 s. */
    private static final int SNAP_AFTER = 20;
    private static final int SNAP_ANYWAY = 300;

    /** True if any player in survival or creative within 48 blocks is looking this way with a clear line of sight. */
    private boolean watched() {
        for (Player p : level().players()) {
            if (p.isSpectator() || p.distanceToSqr(this) > 48 * 48) continue;
            net.minecraft.world.phys.Vec3 to = getBoundingBox().getCenter().subtract(p.getEyePosition()).normalize();
            if (p.getViewVector(1.0F).dot(to) > 0.5 && p.hasLineOfSight(this)) return true;
        }
        return false;
    }

    /** Puts the guard straight back on its post, facing out. */
    public void snapToStation() {
        if (station == null) return;
        getNavigation().stop();
        teleportTo(station.getX() + 0.5, station.getY(), station.getZ() + 0.5);
        setYRot(stationYaw);
        yBodyRot = stationYaw;
        setYHeadRot(stationYaw);
    }

    /**
     * At the post: perfectly still, facing out. Anyone within 10 blocks gets watched until they leave, by every
     * guard at once.
     */
    private class HoldStationGoal extends net.minecraft.world.entity.ai.goal.Goal {
        HoldStationGoal() {
            setFlags(java.util.EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return station != null && getTarget() == null && atStation();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            getNavigation().stop();
            Player watched = level().getNearestPlayer(GuardEntity.this, 10.0);
            if (watched != null && !watched.isSpectator()) {
                getLookControl().setLookAt(watched, 30.0F, 30.0F);
            } else {
                double rad = Math.toRadians(stationYaw);
                getLookControl().setLookAt(getX() - Math.sin(rad) * 4, getEyeY(), getZ() + Math.cos(rad) * 4, 10.0F, 10.0F);
            }
            yBodyRot = stationYaw;
            setYRot(stationYaw);
        }
    }

    // ---------------------------------------------------------------- village duty (round 17)

    /** What a village guard is doing with one villager (see {@link com.middlemanagement.outreach.GuardDuty}). */
    public static final int DUTY_GREET = 1, DUTY_GOOP = 2, DUTY_SHADOW = 3, DUTY_CHECK = 4, DUTY_CURFEW = 5, DUTY_SHOVE = 6, DUTY_ESCORT = 7;
    @Nullable
    private net.minecraft.world.entity.npc.Villager dutyVillager;
    private int dutyKind, dutyTicks;
    @Nullable
    private BlockPos dutyToward;

    /** Sends this guard to {@code villager} for up to {@code ticks}. {@code toward} is where shoves push them. */
    public void giveDuty(net.minecraft.world.entity.npc.Villager villager, int kind, int ticks, @Nullable BlockPos toward) {
        dutyVillager = villager;
        dutyKind = kind;
        dutyTicks = ticks;
        dutyToward = toward;
    }

    public boolean onDuty() {
        return dutyVillager != null && dutyTicks > 0 && dutyVillager.isAlive() && dutyVillager.level() == level();
    }

    @Nullable
    public net.minecraft.world.entity.npc.Villager dutyVillager() {
        return onDuty() ? dutyVillager : null;
    }

    public int dutyKind() {
        return onDuty() ? dutyKind : 0;
    }

    public void clearDuty() {
        dutyVillager = null;
        dutyKind = 0;
        dutyTicks = 0;
        dutyToward = null;
    }

    /**
     * Village guards walk up to a villager and do one thing: say hello, hand over goop, follow them about, stop them for a
     * look, steer them home after dark, or push them back toward the bell. Never a blow: pushes do no damage, and the
     * villager is spared the fall if one goes wrong.
     */
    private class VillageDutyGoal extends net.minecraft.world.entity.ai.goal.Goal {
        private net.minecraft.world.entity.npc.Villager current;
        private int kind;
        private int at;

        VillageDutyGoal() {
            setFlags(java.util.EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return post != null && client == null && station == null && getTarget() == null && onDuty();
        }

        @Override
        public boolean canContinueToUse() {
            return canUse() && dutyVillager == current;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            current = dutyVillager;
            kind = dutyKind;
            at = 0;
            if (kind == DUTY_ESCORT && current != null) com.middlemanagement.outreach.GuardDuty.chatter(GuardEntity.this, current, "escort", 1.0F);
            if (kind == DUTY_GOOP) {
                setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(com.middlemanagement.registry.ModItems.COMPANY_GOOP.get()));
                setDropChance(EquipmentSlot.OFFHAND, 0.0F);
            }
        }

        @Override
        public void stop() {
            getNavigation().stop();
            if (getOffhandItem().is(com.middlemanagement.registry.ModItems.COMPANY_GOOP.get())) setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
            if (kind == DUTY_CHECK && current != null) com.middlemanagement.outreach.GuardDuty.hold(current, com.middlemanagement.outreach.GuardDuty.CHECK_HOLD, false);
            if (dutyVillager == current) clearDuty();
            current = null;
        }

        @Override
        public void tick() {
            net.minecraft.world.entity.npc.Villager v = current;
            if (v == null) return;
            if (--dutyTicks <= 0) {
                clearDuty();
                return;
            }
            getLookControl().setLookAt(v, 30.0F, 30.0F);
            double d2 = distanceToSqr(v);
            if (kind == DUTY_SHADOW || kind == DUTY_ESCORT) {
                double far = kind == DUTY_SHADOW ? 5 : 2.5;
                if (d2 > far * far) getNavigation().moveTo(v, kind == DUTY_SHADOW ? 0.6 : 0.75);
                else getNavigation().stop();
                if (kind == DUTY_SHADOW && dutyTicks % 120 == 0) com.middlemanagement.outreach.GuardDuty.glance(v, GuardEntity.this);
                return;
            }
            if (d2 > 2.4 * 2.4) {
                boolean brisk = kind == DUTY_SHOVE || kind == DUTY_CURFEW;
                if (getNavigation().isDone() || tickCount % 10 == 0) getNavigation().moveTo(v, brisk ? 0.9 : 0.7);
                return;
            }
            getNavigation().stop();
            at++;
            switch (kind) {
                case DUTY_GREET -> {
                    if (at == 1) com.middlemanagement.outreach.GuardDuty.greet(GuardEntity.this, v);
                    if (at >= 40) clearDuty();
                }
                case DUTY_GOOP -> {
                    if (at == 1) {
                        setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
                        swing(net.minecraft.world.InteractionHand.OFF_HAND);
                        com.middlemanagement.outreach.GuardDuty.handGoop(GuardEntity.this, v);
                    }
                    if (at >= 30) clearDuty();
                }
                case DUTY_CHECK -> {
                    if (at == 1) com.middlemanagement.outreach.GuardDuty.spotCheck(GuardEntity.this, v);
                    if (at >= 70) clearDuty();
                }
                case DUTY_CURFEW -> {
                    if (at == 1) com.middlemanagement.outreach.GuardDuty.chatter(GuardEntity.this, v, "curfew", 0.7F);
                    if (at % 20 == 1) com.middlemanagement.outreach.GuardDuty.steerHome(GuardEntity.this, v);
                    if (!com.middlemanagement.outreach.GuardDuty.outdoors(v) || at > 200) clearDuty();
                }
                case DUTY_SHOVE -> {
                    BlockPos to = dutyToward;
                    if (to == null || v.distanceToSqr(to.getX() + 0.5, v.getY(), to.getZ() + 0.5) <= 8 * 8 || at > 200) {
                        clearDuty();
                    } else if (at % 20 == 1) {
                        if (at == 1) com.middlemanagement.outreach.GuardDuty.chatter(GuardEntity.this, v, "shove", 0.7F);
                        swing(net.minecraft.world.InteractionHand.MAIN_HAND);
                        com.middlemanagement.outreach.GuardDuty.shove(GuardEntity.this, v, to);
                    }
                }
                default -> clearDuty();
            }
        }
    }

    /** Tier for a career level: the uniform at 3, riot gear at 5, asset protection at 8. */
    public static int tierFor(int level) {
        return level >= 8 ? 3 : level >= 5 ? 2 : level >= 3 ? 1 : 0;
    }

    public int tier() {
        return Math.max(0, tier);
    }

    public double boltFactor() {
        return TIER_BOLT[tier()];
    }

    /** Dresses the guard for {@code newTier} and sets its health to match. */
    public void setTier(int newTier) {
        newTier = Math.max(0, Math.min(3, newTier));
        if (newTier == tier) return;
        boolean up = newTier > tier;
        tier = newTier;
        com.middlemanagement.gear.CompanyArmor.Line line = com.middlemanagement.gear.CompanyArmor.Line.values()[newTier];
        for (EquipmentSlot slot : com.middlemanagement.gear.CompanyArmor.ARMOR_SLOTS) {
            setItemSlot(slot, com.middlemanagement.gear.CompanyArmor.piece(line, slot));
            setDropChance(slot, 0.0F);
        }
        var health = getAttribute(Attributes.MAX_HEALTH);
        if (health != null) health.setBaseValue(TIER_HEALTH[newTier]);
        if (up || getHealth() > getMaxHealth()) setHealth(getMaxHealth());
    }

    /** The career level this guard's equipment follows, or -1 if it can't be told right now (its client is offline). */
    private int followedLevel() {
        if (!(level() instanceof net.minecraft.server.level.ServerLevel server)) return -1;
        if (towerOrigin != null) {
            for (TowerData.Tower t : TowerService.towers(server)) {
                if (t.origin.equals(towerOrigin)) return t.highestLevel();
            }
            return -1;
        }
        if (isWatch() && post != null) {
            // The watch is as well kitted out as its village can afford: the uniform, riot gear from Thriving, the best at Grand.
            var town = com.middlemanagement.town.TownData.get(server.getServer()).townAt(server.dimension(), post);
            int t = town == null ? 1 : Math.max(1, com.middlemanagement.town.TownService.tier(town.prosperity));
            return t == 1 ? 3 : t == 2 ? 5 : 8;
        }
        java.util.UUID who = client;
        if (who == null && post != null) {
            var village = com.middlemanagement.outreach.TerritoryData.get(server.getServer()).villageAt(server.dimension(), post);
            if (village != null) who = village.by;
        }
        if (who == null) return -1;
        net.minecraft.server.level.ServerPlayer player = server.getServer().getPlayerList().getPlayer(who);
        return player == null ? -1 : com.middlemanagement.career.CareerService.get(player).level;
    }

    /** Synced to clients as the "aggressive" flag, so the renderer can raise the gun when the guard has a target. */
    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        LivingEntity target = getTarget();
        setAggressive(target != null && target.isAlive());
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!level().isClientSide() && (tier < 0 || (tickCount + getId()) % 100 == 0)) {
            int lvl = followedLevel();
            if (lvl >= 0) setTier(tierFor(lvl));
            else if (tier < 0) setTier(0);
            Boolean rifle = com.middlemanagement.gear.AlloyGearEvents.rifleFor(this);
            if (rifle != null && rifle != hasRifle()) {
                setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(rifle ? com.middlemanagement.gear.GearItems.ALLOY_RIFLE.get() : Items.CROSSBOW));
                setDropChance(EquipmentSlot.MAINHAND, 0.0F);
            }
        }
    }

    /** JJK curses: guards leave them alone, and the server add-on makes curses leave guards and villagers alone. By class name, as JJK is optional. */
    public static boolean truce(net.minecraft.world.entity.Entity e) {
        for (Class<?> c = e.getClass(); c != null; c = c.getSuperclass()) {
            if (c.getName().equals("com.jacob.jjk.curse.CurseEntity")) return true;
        }
        return false;
    }

    public void assignTower(TowerData.Tower tower, int radius) {
        towerOrigin = tower.origin;
        restrictTo(tower.center(), radius);
    }

    @Nullable
    public BlockPos towerOrigin() {
        return towerOrigin;
    }

    /** Tower guards during the takeover. Village and contract guards keep their old manners. */
    public boolean huntsAnimals() {
        return towerOrigin != null && com.middlemanagement.ending.TakeoverService.active(level());
    }

    private boolean isNearTower(BlockPos pos) {
        return !hasRestriction() || getRestrictCenter().distSqr(pos) <= (double) getRestrictRadius() * getRestrictRadius();
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        // Never turn on an employee of our tower, even if they hit us by accident.
        if (target instanceof Player player && protects(player)) {
            return false;
        }
        // Never on villagers or their golems: company villages are company property.
        if (target instanceof net.minecraft.world.entity.npc.AbstractVillager || target instanceof net.minecraft.world.entity.animal.IronGolem) {
            return false;
        }
        if (client != null && target.getUUID().equals(client)) return false;
        return !(target instanceof GuardEntity) && !truce(target) && super.canAttack(target);
    }

    @Nullable
    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType spawnType,
                                        @Nullable SpawnGroupData spawnData) {
        setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.CROSSBOW));
        setDropChance(EquipmentSlot.MAINHAND, 0.0F);
        return super.finalizeSpawn(level, difficulty, spawnType, spawnData);
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (towerOrigin != null) {
            tag.put("tower", NbtUtils.writeBlockPos(towerOrigin));
            tag.putInt("radius", (int) getRestrictRadius());
        }
        if (post != null) {
            tag.put("post", NbtUtils.writeBlockPos(post));
            tag.putInt("radius", (int) getRestrictRadius());
        }
        if (client != null) tag.putUUID("client", client);
        tag.putInt("tier", tier);
        tag.putBoolean("watch", isWatch());
        if (station != null) {
            tag.put("station", NbtUtils.writeBlockPos(station));
            tag.putFloat("stationYaw", stationYaw);
            tag.putInt("stationIndex", stationIndex);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        towerOrigin = NbtUtils.readBlockPos(tag, "tower").orElse(null);
        if (towerOrigin != null) {
            int radius = tag.contains("radius") ? tag.getInt("radius") : 48;
            restrictTo(towerOrigin.offset(20, 1, 20), radius);
        }
        post = NbtUtils.readBlockPos(tag, "post").orElse(null);
        client = tag.hasUUID("client") ? tag.getUUID("client") : null;
        if (post != null) restrictTo(post, tag.contains("radius") ? tag.getInt("radius") : 32);
        station = NbtUtils.readBlockPos(tag, "station").orElse(null);
        stationYaw = tag.getFloat("stationYaw");
        stationIndex = station == null ? -1 : tag.getInt("stationIndex");
        tier = tag.contains("tier") ? tag.getInt("tier") : -1;
        setWatch(tag.getBoolean("watch"));
    }
}
