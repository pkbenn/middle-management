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
    public static final double[] TIER_BOLT = {0.3, 0.5, 0.75, 1.0};

    public GuardEntity(EntityType<? extends GuardEntity> type, Level level) {
        super(type, level);
        setPersistenceRequired();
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
        goalSelector.addGoal(3, new ReturnToStationGoal());
        goalSelector.addGoal(4, new HoldStationGoal());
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
                target -> target instanceof Enemy && !(target instanceof GuardEntity)
                        && !(target instanceof com.middlemanagement.ending.LivingGoopEntity) && isNearTower(target.blockPosition())));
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
        return !(target instanceof GuardEntity) && super.canAttack(target);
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
    }
}
