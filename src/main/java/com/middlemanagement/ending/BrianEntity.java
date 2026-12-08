package com.middlemanagement.ending;

import com.middlemanagement.goopified.Goopified;
import net.minecraft.world.entity.Mob;

import com.middlemanagement.registry.ModDamageTypes;
import com.middlemanagement.registry.ModEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PowerableMob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForgeMod;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Brian, in person, who is Herobrine (round 15, made much harder in round 16). Called up by the Pink Slip on the goop
 * pyramid's crown (see union/Pyramid). He fights every player in a 64 by 64 arena around the pyramid until he dies or
 * nobody is left standing in it, and goop grass spreads wherever he walks.
 *
 * <p>Round 16 aims at a big modded boss fight (the person's reference: a fight you prepare for, with gear, a plan and
 * cover). What protects him:
 * <ul>
 *   <li><b>Goop shell</b>: a second bar. Damage hits the shell first. Four goop cores float over the arena, and each one
 *       standing regrows the shell ({@link #CORE_REGEN} a second each), so the cores come first. A broken shell stays
 *       down for {@link #SHELL_DOWN_TICKS}. At half health he raises four new cores and a full shell.</li>
 *   <li><b>Hit cap</b>: no single hit takes more than {@link #HIT_CAP}, and each attacker lands at most one hit every
 *       {@link #HIT_GATE} ticks, so one-shot weapons and invulnerability-skipping weapons don't end the fight.</li>
 *   <li>1000 health (the game won't go higher), regrowing {@link #REGEN} a second, and each extra player at the start makes every hit count for a bit less
 *       ({@link #toughness()}) and the shell and cores bigger.</li>
 * </ul>
 * What he throws (every attack is goop, and none goes through blocks):
 * <ul>
 *   <li>Goop bolt: fast, slows; in bursts of three in the second phase.</li>
 *   <li>Goop spray: a cone of pellets up close.</li>
 *   <li>Goop glob: lobbed over walls, splashes; only hits people with a clear line to the splash.</li>
 *   <li>Goop beam: he roots himself and charges for two seconds, the aim locks half a second before it fires, and it
 *       stops at the first block.</li>
 *   <li>Barrage: globs rain on everyone for three seconds.</li>
 *   <li>Undertow: for eight seconds nobody in the arena can fly, and anyone high up drifts down (slow falling).</li>
 *   <li>Anyone he can't see for five seconds finds him standing next to them.</li>
 *   <li>Goopified monsters every 30 seconds (zombies, skeletons and spiders; creepers and endermen join in the second
 *       phase); in the second phase he absorbs nearby ones to heal, and lightning finds anyone under open sky.</li>
 * </ul>
 * Second phase (half health): every hit of his ignores armor and protection enchantments (see ModDamageTypes.GOOP_RUIN)
 * but is capped at {@link #RUIN_CAP} damage, so nothing he does is a one-hit kill. Shields and blocks still stop it.
 */
public class BrianEntity extends Monster implements PowerableMob {
    /** Half the arena's width: he fights anyone within 32 blocks (x and z) of the pyramid. */
    public static final int ARENA = 32;
    /** His health. Minecraft caps max health at 1024, so more players means toughness, not health. */
    public static final double BASE_HEALTH = 1000;
    public static final int MAX_PLAYERS = 8;
    /** Each extra player at the start: every hit on him counts this much less (1 + 0.25 per extra player). */
    public static final float TOUGHNESS_PER_PLAYER = 0.25F;
    /** The most any one hit can do to him (before toughness), and how often one attacker can land a hit. */
    public static final float HIT_CAP = 40.0F;
    public static final int HIT_GATE = 10;
    /** The goop shell: its size, and how long it stays down once broken. */
    public static final float SHELL_BASE = 1400.0F, SHELL_PER_PLAYER = 450.0F;
    public static final int SHELL_DOWN_TICKS = 300;
    /** Goop cores: how many, their health, how far out and how high they float, and how much shell each regrows a second. */
    public static final int CORES = 4;
    public static final float CORE_HEALTH = 250.0F, CORE_PER_PLAYER = 75.0F, CORE_REGEN = 35.0F;
    static final int CORE_OFFSET = 12, CORE_HEIGHT = 5;
    /** Second phase: no hit of his does more than this, since it ignores armor. */
    public static final float RUIN_CAP = 3.0F;
    /**
     * First-phase damage (armor applies). 0.7.1 (the person, after a playtest in full top-tier armor): every number
     * halved, with a bigger shell, tougher cores and his own regeneration making up the difference. The target is a fight
     * well beyond Botania's Gaia Guardian and short of Draconic Evolution's Chaos Guardian.
     */
    static final float BOLT_DAMAGE = 3.5F, PELLET_DAMAGE = 2.5F, GLOB_DAMAGE = 4.5F, BEAM_DAMAGE = 7.0F, RAIN_DAMAGE = 3.5F;
    static final float BOLT_RUIN = 2.5F, PELLET_RUIN = 2.0F, RAIN_RUIN = 2.5F;
    /** His fists, first phase (armor applies). Second phase they hit for {@link #RUIN_CAP}. */
    static final double PUNCH = 5.0;
    /** He regrows this much health every second, in both phases. */
    public static final float REGEN = 3.0F;
    static final int BEAM_CHARGE = 40, BEAM_LOCK = 10, BEAM_RANGE = 48, BEAM_COOLDOWN = 140;
    static final int BARRAGE_TICKS = 60, UNDERTOW_TICKS = 160, UNSEEN_TICKS = 100;
    /** Seconds with nobody to fight before he leaves. */
    static final int LEAVE_TICKS = 100;
    static final int SUMMON_TICKS = 600, MAX_SUMMONED = 6;
    /** How long the arrival lasts: five seconds of Brian before Herobrine. */
    public static final int ARRIVAL_TICKS = 100;
    /** Second phase: he absorbs his goopified within this many blocks every {@link #ABSORB_TICKS}, healing for each. */
    static final int ABSORB_TICKS = 300, ABSORB_RANGE = 12;
    static final float ABSORB_HEAL = 40.0F;
    /** The undertow's hold on flight: a temporary modifier that zeroes the creative-flight attribute. */
    public static final ResourceLocation UNDERTOW = ResourceLocation.fromNamespaceAndPath("middlemanagement", "herobrine_undertow");
    private static final UUID NOBODY = new UUID(0L, 0L);
    /** What he looks like: the suit, his own face, and his own face with the goop showing. */
    public static final byte BRIAN = 0, HEROBRINE = 1, GOOP = 2;
    private static final EntityDataAccessor<Byte> FORM = SynchedEntityData.defineId(BrianEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean> SHELLED = SynchedEntityData.defineId(BrianEntity.class, EntityDataSerializers.BOOLEAN);

    private final ServerBossEvent boss = new ServerBossEvent(Component.translatable("entity.middlemanagement.brian"),
            BossEvent.BossBarColor.WHITE, BossEvent.BossBarOverlay.NOTCHED_10);
    private final ServerBossEvent shellBar = new ServerBossEvent(Component.translatable("entity.middlemanagement.brian.shell"),
            BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.PROGRESS);
    @Nullable
    private BlockPos center;
    private int arrival = ARRIVAL_TICKS, ring;
    private int alone;
    private boolean rematch;
    private int players = 1;
    private float toughness = 1.0F, shell, shellMax = SHELL_BASE;
    private int shellDown;
    private final List<UUID> cores = new ArrayList<>();
    private final Map<UUID, Integer> lastHitBy = new HashMap<>();
    private int attackCooldown = 40, burstLeft, beamCharge, beamCooldown = 100, unseen;
    private Vec3 beamAim = Vec3.ZERO;
    private int barrageLeft, barrageCooldown = 400, undertowLeft, undertowCooldown = 500;
    private final Set<UUID> grounded = new HashSet<>();
    private int summonCooldown = SUMMON_TICKS, teleportCooldown, lightningCooldown = 200, absorbCooldown = ABSORB_TICKS;
    private final Set<UUID> fighters = new HashSet<>();

    public BrianEntity(EntityType<? extends BrianEntity> type, Level level) {
        super(type, level);
        xpReward = 0;
        setPersistenceRequired();
        boss.setDarkenScreen(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, BASE_HEALTH)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, PUNCH)
                .add(Attributes.ARMOR, 10.0)
                .add(Attributes.FOLLOW_RANGE, 64.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.STEP_HEIGHT, 1.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(FORM, BRIAN);
        builder.define(SHELLED, false);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new RootedGoal());
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.15, true));
        goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 32.0F));
    }

    /** While he charges the beam he stands still and stares (and doesn't punch). */
    private class RootedGoal extends Goal {
        RootedGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return beamCharge > 0;
        }

        @Override
        public void start() {
            getNavigation().stop();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            getNavigation().stop();
            setDeltaMovement(0, getDeltaMovement().y, 0);
            getLookControl().setLookAt(beamAim.x, beamAim.y, beamAim.z, 90F, 90F);
        }
    }

    /** Called when the pyramid brings him: where the arena is and how many came to meet him. */
    public void setup(BlockPos crown, int players) {
        center = crown.immutable();
        restrictTo(center, ARENA - 2);
        this.players = Math.max(1, Math.min(MAX_PLAYERS, players));
        toughness = 1.0F + TOUGHNESS_PER_PLAYER * (this.players - 1);
        shellMax = SHELL_BASE + SHELL_PER_PLAYER * (this.players - 1);
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(BASE_HEALTH);
        setHealth(getMaxHealth());
    }

    /** A rematch: he's been sent home before, and says so when he arrives. */
    public void setRematch(boolean rematch) {
        this.rematch = rematch;
    }

    public boolean rematch() {
        return rematch;
    }

    public BlockPos center() {
        return center != null ? center : blockPosition();
    }

    public byte form() {
        return entityData.get(FORM);
    }

    /** Past the arrival: the suit is off and the bar says Herobrine. */
    public boolean herobrine() {
        return form() >= HEROBRINE;
    }

    /** Second phase: half health, the goop showing. */
    public boolean phaseTwo() {
        return form() == GOOP;
    }

    public boolean arriving() {
        return arrival > 0;
    }

    /** The goop shell is up (synced, for the swirl drawn over him). */
    public boolean shelled() {
        return entityData.get(SHELLED);
    }

    @Override
    public boolean isPowered() {
        return shelled();
    }

    public float shell() {
        return shell;
    }

    public float shellMax() {
        return shellMax;
    }

    /** Sets the shell (for tests and admins); zero counts as broken, with the usual wait before it regrows. */
    public void setShell(float value) {
        shell = Math.max(0, Math.min(shellMax, value));
        if (shell <= 0) shellDown = SHELL_DOWN_TICKS;
        entityData.set(SHELLED, shell > 0);
    }

    public float toughness() {
        return toughness;
    }

    public float coreHealth() {
        return CORE_HEALTH + CORE_PER_PLAYER * (players - 1);
    }

    /** Once the suit is off, death messages and the like say Herobrine too. */
    @Override
    protected Component getTypeName() {
        return herobrine() ? Component.translatable("entity.middlemanagement.brian.revealed") : super.getTypeName();
    }

    public Component bossName() {
        return boss.getName();
    }

    public Set<UUID> fighters() {
        return fighters;
    }

    public boolean inArena(Player p) {
        return p.level() == level() && inArena(p.position());
    }

    boolean inArena(Vec3 at) {
        BlockPos c = center();
        return Math.abs(at.x - (c.getX() + 0.5)) <= ARENA && Math.abs(at.z - (c.getZ() + 0.5)) <= ARENA && Math.abs(at.y - c.getY()) <= 48;
    }

    /** Someone he'll fight: alive, in the arena, and not in creative or spectator mode. */
    public boolean fighter(Player p) {
        return p.isAlive() && !p.isSpectator() && !p.isCreative() && inArena(p);
    }

    public List<ServerPlayer> fightersHere() {
        List<ServerPlayer> list = new ArrayList<>();
        if (level() instanceof ServerLevel server) {
            for (ServerPlayer p : server.players()) if (fighter(p)) list.add(p);
        }
        return list;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel server)) return;
        if (tickCount % 10 == 0 || arriving()) {
            // The bar fills while he arrives, like any proper entrance.
            boss.setProgress(arriving() ? 1.0F - (float) arrival / ARRIVAL_TICKS : getHealth() / getMaxHealth());
            shellBar.setProgress(shellMax > 0 ? Math.max(0, Math.min(1, shell / shellMax)) : 0);
            for (ServerPlayer p : server.players()) {
                boolean here = inArena(p) && isAlive();
                if (here) boss.addPlayer(p);
                else boss.removePlayer(p);
                if (here && shell > 0 && !arriving()) shellBar.addPlayer(p);
                else shellBar.removePlayer(p);
            }
        }
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        ServerLevel level = (ServerLevel) level();
        if (center == null) setup(blockPosition(), 1);
        if (arriving()) {
            arrive(level);
            return;
        }
        if (teleportCooldown > 0) teleportCooldown--;
        if (beamCooldown > 0) beamCooldown--;

        if (tickCount % 20 == 0) {
            List<ServerPlayer> here = fightersHere();
            if (here.isEmpty()) {
                alone += 20;
                if (alone >= LEAVE_TICKS) {
                    leave(level);
                    return;
                }
                setTarget(null);
            } else {
                alone = 0;
                ServerPlayer nearest = null;
                for (ServerPlayer p : here) {
                    fighters.add(p.getUUID());
                    if (nearest == null || p.distanceToSqr(this) < nearest.distanceToSqr(this)) nearest = p;
                }
                if (!(getTarget() instanceof Player t) || !fighter(t)) setTarget(nearest);
            }
            // Wandered (or was pushed) out of his arena: back to the pyramid.
            BlockPos c = center();
            if (Math.abs(getX() - c.getX()) > ARENA || Math.abs(getZ() - c.getZ()) > ARENA) blink(level, Vec3.atBottomCenterOf(c.above()));
        }

        if (!phaseTwo() && getHealth() <= getMaxHealth() / 2) enterPhaseTwo(level, true);
        if (phaseTwo() && --absorbCooldown <= 0) {
            absorbCooldown = ABSORB_TICKS;
            absorbGoopified(level);
        }
        if (tickCount % 10 == 0) tendShell(level);
        if (tickCount % 20 == 0 && getHealth() < getMaxHealth()) heal(REGEN);
        if (undertowLeft > 0) tickUndertow(level);

        // Goop grass where he walks.
        if (tickCount % 5 == 0) {
            for (int i = 0; i < 4; i++) {
                int x = getBlockX() + random.nextInt(7) - 3;
                int z = getBlockZ() + random.nextInt(7) - 3;
                if (!level.hasChunk(x >> 4, z >> 4)) continue;
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
                if (Math.abs(y - getBlockY()) > 3) continue;
                TakeoverService.take(level, new BlockPos(x, y, z), random, i == 0 && random.nextInt(4) == 0);
            }
        }

        if (!(getTarget() instanceof Player target) || !fighter(target)) {
            beamCharge = 0;
            return;
        }
        unseen = hasLineOfSight(target) ? 0 : unseen + 1;
        if (beamCharge > 0) {
            chargeBeam(level, target);
            return;
        }
        if (unseen >= UNSEEN_TICKS && teleportCooldown <= 0) {
            unseen = seekOut(level, target) ? 0 : UNSEEN_TICKS / 2;
        }
        if (--barrageCooldown <= 0) startBarrage(level);
        if (barrageLeft > 0) tickBarrage(level);
        if (--undertowCooldown <= 0) startUndertow(level);

        if (burstLeft > 0) {
            if (tickCount % 5 == 0) {
                shootBolt(level, target);
                burstLeft--;
            }
        } else if (--attackCooldown <= 0) {
            chooseAttack(level, target);
        }
        if (phaseTwo() && --lightningCooldown <= 0) {
            // Lightning needs open sky over its target; anyone under a roof is spared (and it tries again soon).
            if (level.canSeeSky(target.blockPosition())) {
                lightningCooldown = 200;
                smite(level, target);
            } else {
                lightningCooldown = 40;
            }
        }
        if (--summonCooldown <= 0) {
            summonCooldown = SUMMON_TICKS;
            summonGoopified(level, target);
        }
    }

    // ---------------------------------------------------------------- attacks

    /** Picks the next attack by range and sight. */
    private void chooseAttack(ServerLevel level, Player target) {
        double d = distanceTo(target);
        attackCooldown = phaseTwo() ? 22 : 32;
        if (!hasLineOfSight(target)) {
            lobGlob(level, target);   // over the wall
            return;
        }
        if (d < 3.5) {
            attackCooldown = 10;   // close enough to punch; sometimes sprays anyway
            if (random.nextInt(3) == 0) spray(level, target);
            return;
        }
        boolean beamOk = barrageLeft <= 0 && beamCooldown <= 0;
        int roll = random.nextInt(100);
        if (d < 12) {
            if (roll < 40) spray(level, target);
            else if (roll < 70) bolt(level, target);
            else if (roll < 85 || !beamOk) lobGlob(level, target);
            else startBeam(level, target);
        } else {
            if (roll < 40) bolt(level, target);
            else if (roll < 70 || !beamOk) lobGlob(level, target);
            else startBeam(level, target);
        }
    }

    private static Vec3 body(Entity e) {
        return e.position().add(0, e.getBbHeight() * 0.5, 0);
    }

    private void bolt(ServerLevel level, Player target) {
        if (phaseTwo()) {
            burstLeft = 3;
        } else {
            shootBolt(level, target);
        }
    }

    private void shootBolt(ServerLevel level, Player target) {
        GoopBoltEntity bolt = new GoopBoltEntity(level, this, phaseTwo() ? BOLT_RUIN : BOLT_DAMAGE, GoopBoltEntity.BOLT, phaseTwo());
        Vec3 to = body(target).subtract(bolt.position());
        bolt.shoot(to.x, to.y, to.z, 1.8F, phaseTwo() ? 2.0F : 1.0F);
        level.addFreshEntity(bolt);
        playSound(SoundEvents.SLIME_SQUISH, 1.0F, 0.5F);
    }

    /** Goop spray: seven pellets in a cone. Short-lived, so it's an up-close attack. */
    private void spray(ServerLevel level, Player target) {
        for (int i = 0; i < 7; i++) {
            GoopBoltEntity pellet = new GoopBoltEntity(level, this, phaseTwo() ? PELLET_RUIN : PELLET_DAMAGE, GoopBoltEntity.PELLET, phaseTwo());
            Vec3 to = body(target).subtract(pellet.position());
            pellet.shoot(to.x, to.y, to.z, 1.5F, 12.0F);
            level.addFreshEntity(pellet);
        }
        playSound(SoundEvents.SLIME_BLOCK_BREAK, 1.5F, 1.4F);
    }

    /** Goop glob: lobbed in an arc to land where the target stands, so walls don't stop it, though cover still does. */
    public GoopBoltEntity lobGlob(ServerLevel level, Entity target) {
        GoopBoltEntity glob = new GoopBoltEntity(level, this, phaseTwo() ? RUIN_CAP : GLOB_DAMAGE, GoopBoltEntity.GLOB, phaseTwo());
        Vec3 from = new Vec3(getX(), getY() + getBbHeight() + 0.6, getZ());
        glob.setPos(from);
        Vec3 aim = target.position().subtract(from);
        double flat = Math.sqrt(aim.x * aim.x + aim.z * aim.z);
        int t = (int) Math.max(20, Math.min(50, flat / 0.7));
        // The glob loses 1% of its speed a tick and falls 0.05 a tick faster: solve for the throw that lands on time.
        double reach = (1 - Math.pow(0.99, t)) / 0.01;
        double fall = 0, v = 0;
        for (int i = 0; i < t; i++) {
            fall += v;
            v = v * 0.99 - 0.05;
        }
        glob.setDeltaMovement(aim.x / reach, (aim.y - fall) / reach, aim.z / reach);
        level.addFreshEntity(glob);
        playSound(SoundEvents.SLIME_JUMP, 1.5F, 0.5F);
        return glob;
    }

    private void startBeam(ServerLevel level, Player target) {
        beamCharge = BEAM_CHARGE;
        beamAim = body(target);
        getNavigation().stop();
        level.playSound(null, blockPosition(), SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.HOSTILE, 3.0F, 0.6F);
    }

    /** One tick of the charge: he tracks the target until the aim locks, then fires down the locked line. */
    private void chargeBeam(ServerLevel level, Player target) {
        beamCharge--;
        if (beamCharge > BEAM_LOCK) beamAim = body(target);
        if (beamCharge == BEAM_LOCK) level.playSound(null, blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.HOSTILE, 2.0F, 1.8F);
        if (beamCharge % 2 == 0) line(level, getEyePosition(), beamAim, beamCharge > BEAM_LOCK ? ParticleTypes.WHITE_ASH : ParticleTypes.END_ROD, 1.5);
        if (beamCharge <= 0) {
            fireBeam(level, beamAim);
            beamCooldown = BEAM_COOLDOWN;
            attackCooldown = 20;
        }
    }

    /**
     * The beam: from his eyes toward {@code aim}, out to {@link #BEAM_RANGE} blocks or the first block in the way. Hits
     * every fighter on the line. Returns how many it hurt. Public for tests.
     */
    public int fireBeam(ServerLevel level, Vec3 aim) {
        Vec3 from = getEyePosition();
        Vec3 dir = aim.subtract(from);
        if (dir.lengthSqr() < 1.0E-6) return 0;
        dir = dir.normalize();
        Vec3 to = from.add(dir.scale(BEAM_RANGE));
        HitResult wall = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        if (wall.getType() == HitResult.Type.BLOCK) to = wall.getLocation();
        int hit = 0;
        for (Player p : level.getEntitiesOfClass(Player.class, new AABB(from, to).inflate(1.0))) {
            if (!fighter(p) || p.getBoundingBox().inflate(0.3).clip(from, to).isEmpty()) continue;
            DamageSource source = phaseTwo() ? ModDamageTypes.goopRuin(level, this, this) : damageSources().mobAttack(this);
            if (p.hurt(source, phaseTwo() ? RUIN_CAP : BEAM_DAMAGE)) {
                hit++;
                p.knockback(0.8, -dir.x, -dir.z);
            }
        }
        line(level, from, to, ParticleTypes.END_ROD, 0.4);
        line(level, from, to, ParticleTypes.WHITE_ASH, 0.8);
        level.playSound(null, blockPosition(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.HOSTILE, 3.0F, 0.6F);
        return hit;
    }

    private static void line(ServerLevel level, Vec3 from, Vec3 to, ParticleOptions particle, double step) {
        Vec3 d = to.subtract(from);
        double len = d.length();
        if (len < 1.0E-3) return;
        Vec3 u = d.scale(1 / len);
        for (double s = 0; s <= len; s += step) {
            level.sendParticles(particle, from.x + u.x * s, from.y + u.y * s, from.z + u.z * s, 1, 0, 0, 0, 0);
        }
    }

    /** Barrage: three seconds of globs falling on everyone in the arena. */
    private void startBarrage(ServerLevel level) {
        barrageCooldown = phaseTwo() ? 300 : 500;
        barrageLeft = BARRAGE_TICKS;
        level.playSound(null, blockPosition(), SoundEvents.ELDER_GUARDIAN_CURSE, SoundSource.HOSTILE, 1.5F, 0.6F);
        Component warn = Component.translatable("middlemanagement.brian.barrage").withStyle(ChatFormatting.RED);
        for (ServerPlayer p : fightersHere()) p.displayClientMessage(warn, true);
    }

    private void tickBarrage(ServerLevel level) {
        barrageLeft--;
        if (barrageLeft % 6 != 0) return;
        for (ServerPlayer p : fightersHere()) rain(level, p);
    }

    /** One glob dropped from fourteen blocks over a spot near {@code p} (one in three right on them). Public for tests. */
    public GoopBoltEntity rain(ServerLevel level, Player p) {
        double ox = 0, oz = 0;
        if (random.nextInt(3) != 0) {
            double a = random.nextDouble() * Math.PI * 2, r = 1.0 + random.nextDouble() * 2.5;
            ox = Math.cos(a) * r;
            oz = Math.sin(a) * r;
        }
        Vec3 spot = p.position().add(ox, 0, oz);
        Vec3 drop = spot.add(0, 14, 0);
        // Dropped from under a roof, never inside one: the glob starts at the last open block above the spot.
        HitResult roof = level.clip(new ClipContext(spot.add(0, 1, 0), drop, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        if (roof.getType() == HitResult.Type.BLOCK) drop = roof.getLocation().subtract(0, 0.6, 0);
        GoopBoltEntity glob = new GoopBoltEntity(level, this, phaseTwo() ? RAIN_RUIN : RAIN_DAMAGE, GoopBoltEntity.GLOB, phaseTwo());
        glob.setPos(drop);
        glob.setDeltaMovement(0, -0.4, 0);
        level.addFreshEntity(glob);
        level.sendParticles(ParticleTypes.WHITE_ASH, spot.x, spot.y + 0.1, spot.z, 6, 0.4, 0.0, 0.4, 0.0);
        return glob;
    }

    /** Undertow: for eight seconds nobody in the arena can fly, and anyone high up drifts down. */
    private void startUndertow(ServerLevel level) {
        undertowCooldown = phaseTwo() ? 400 : 600;
        undertowLeft = UNDERTOW_TICKS;
        level.playSound(null, blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.HOSTILE, 2.0F, 0.5F);
        Component warn = Component.translatable("middlemanagement.brian.undertow").withStyle(ChatFormatting.RED);
        for (ServerPlayer p : fightersHere()) p.displayClientMessage(warn, true);
    }

    private void tickUndertow(ServerLevel level) {
        undertowLeft--;
        if (tickCount % 5 == 0) for (ServerPlayer p : fightersHere()) ground(level, p);
        if (undertowLeft <= 0) endUndertow(level.getServer());
    }

    /** The undertow takes hold of one player: no flight, no gliding, and a slow drift down from anywhere high. */
    public void ground(ServerLevel level, Player p) {
        AttributeInstance flight = p.getAttribute(NeoForgeMod.CREATIVE_FLIGHT);
        if (flight != null && !flight.hasModifier(UNDERTOW)) {
            flight.addTransientModifier(new AttributeModifier(UNDERTOW, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            grounded.add(p.getUUID());
        }
        if (p.isFallFlying()) p.stopFallFlying();
        int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING, p.getBlockX(), p.getBlockZ());
        if (!p.onGround() && p.getY() - ground > 3) {
            p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 40, 0, false, false, true));
            Vec3 v = p.getDeltaMovement();
            if (v.y > -0.3) {
                p.setDeltaMovement(v.x, -0.3, v.z);
                p.hurtMarked = true;   // jetpacks too: the goop pulls you down
            }
            level.sendParticles(ParticleTypes.WHITE_ASH, p.getX(), p.getY(), p.getZ(), 4, 0.3, 0.2, 0.3, 0.0);
        }
    }

    /** Lets go of everyone the undertow grounded (also when he dies, leaves or unloads). */
    public void endUndertow(@Nullable net.minecraft.server.MinecraftServer server) {
        undertowLeft = 0;
        if (server != null) {
            for (UUID id : grounded) {
                ServerPlayer p = server.getPlayerList().getPlayer(id);
                AttributeInstance flight = p == null ? null : p.getAttribute(NeoForgeMod.CREATIVE_FLIGHT);
                if (flight != null) flight.removeModifier(UNDERTOW);
            }
        }
        grounded.clear();
    }

    /** Somewhere he can't see: he steps out next to them, on their side of the wall. */
    private boolean seekOut(ServerLevel level, Player target) {
        for (int i = 0; i < 16; i++) {
            double a = random.nextDouble() * Math.PI * 2, r = 1.5 + random.nextDouble() * 2.0;
            BlockPos spot = BlockPos.containing(target.getX() + Math.cos(a) * r, target.getY(), target.getZ() + Math.sin(a) * r);
            for (int dy : new int[] {0, 1, -1}) {
                BlockPos feet = spot.above(dy);
                if (!level.getBlockState(feet.below()).isFaceSturdy(level, feet.below(), Direction.UP)) continue;
                Vec3 to = Vec3.atBottomCenterOf(feet);
                if (!inArena(to) || !level.noCollision(this, getBoundingBox().move(to.subtract(position())))) continue;
                if (level.clip(new ClipContext(to.add(0, 1.6, 0), target.getEyePosition(), ClipContext.Block.COLLIDER,
                        ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.BLOCK) continue;
                blink(level, to);
                teleportCooldown = 100;
                level.playSound(null, feet, SoundEvents.WARDEN_NEARBY_CLOSEST, SoundSource.HOSTILE, 1.5F, 0.6F);
                return true;
            }
        }
        return false;
    }

    /** Second phase: punches ignore armor too, at the ruin cap. */
    @Override
    public boolean doHurtTarget(Entity target) {
        if (!phaseTwo() || !(level() instanceof ServerLevel level)) return super.doHurtTarget(target);
        boolean hurt = target.hurt(ModDamageTypes.goopRuin(level, this, this), RUIN_CAP);
        if (hurt && target instanceof LivingEntity living) {
            living.knockback(0.6, getX() - target.getX(), getZ() - target.getZ());
            setLastHurtMob(target);
        }
        swing(net.minecraft.world.InteractionHand.MAIN_HAND);
        return hurt;
    }

    // ---------------------------------------------------------------- shell and cores

    /** Every half second: standing cores regrow the shell; a broken shell waits out its time first. Public for tests. */
    public void tendShell(ServerLevel level) {
        int alive = coresAlive(level);
        if (shellDown > 0) {
            shellDown -= 10;
        } else if (alive > 0 && shell < shellMax) {
            boolean was = shell > 0;
            shell = Math.min(shellMax, shell + CORE_REGEN / 2 * alive);
            if (!was) {
                entityData.set(SHELLED, true);
                level.playSound(null, blockPosition(), SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.HOSTILE, 1.5F, 0.6F);
            }
        }
        // A thread of goop from each standing core to him.
        for (UUID id : cores) {
            if (level.getEntity(id) instanceof GoopCoreEntity core && core.isAlive()) {
                line(level, core.position().add(0, 0.5, 0), getEyePosition(), ParticleTypes.WHITE_ASH, 2.5);
            }
        }
    }

    /** How many of his cores still stand (forgetting the broken ones). */
    public int coresAlive(ServerLevel level) {
        cores.removeIf(id -> !(level.getEntity(id) instanceof GoopCoreEntity c) || !c.isAlive());
        return cores.size();
    }

    public List<GoopCoreEntity> coreEntities(ServerLevel level) {
        List<GoopCoreEntity> list = new ArrayList<>();
        for (UUID id : cores) if (level.getEntity(id) instanceof GoopCoreEntity c && c.isAlive()) list.add(c);
        return list;
    }

    /** Four cores float up at the arena's corners (no blocks placed), and the shell comes up full. */
    public void raiseCores(ServerLevel level) {
        dropCores(level);
        BlockPos c = center();
        int[][] corners = {{1, 1}, {-1, 1}, {1, -1}, {-1, -1}};
        for (int i = 0; i < CORES; i++) {
            // A core 12 blocks off can land in a chunk whose entities aren't loaded (the edge of a game test, or a
            // player's view distance), and then the level never sees it. Load the chunk, and if the core still isn't
            // there, bring it in closer: halfway, then right beside him.
            for (int reach : new int[]{CORE_OFFSET, CORE_OFFSET / 2, 2}) {
                int x = c.getX() + corners[i][0] * reach, z = c.getZ() + corners[i][1] * reach;
                level.getChunk(x >> 4, z >> 4);
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                if (Math.abs(y - c.getY()) > 16) y = c.getY();
                GoopCoreEntity core = ModEntities.GOOP_CORE.get().create(level);
                if (core == null) break;
                core.setup(getUUID(), coreHealth());
                core.moveTo(x + 0.5, y + CORE_HEIGHT, z + 0.5, 0, 0);
                if (!level.addFreshEntity(core) || level.getEntity(core.getUUID()) != core) {
                    core.discard();
                    continue;
                }
                cores.add(core.getUUID());
                level.sendParticles(ParticleTypes.WHITE_ASH, x + 0.5, y + CORE_HEIGHT, z + 0.5, 40, 0.4, 0.4, 0.4, 0.05);
                break;
            }
        }
        shell = shellMax;
        shellDown = 0;
        entityData.set(SHELLED, true);
        level.playSound(null, blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 2.0F, 0.5F);
        Component msg = Component.translatable("middlemanagement.brian.cores").withStyle(ChatFormatting.AQUA);
        for (ServerPlayer p : fightersHere()) p.displayClientMessage(msg, true);
    }

    void dropCores(ServerLevel level) {
        for (UUID id : cores) if (level.getEntity(id) instanceof GoopCoreEntity c) c.shatter(level);
        cores.clear();
    }

    private void hitShell(ServerLevel level, float amount) {
        shell = Math.max(0, shell - amount);
        level.sendParticles(ParticleTypes.WHITE_ASH, getX(), getY(1.0), getZ(), 10, 0.5, 0.8, 0.5, 0.05);
        level.playSound(null, blockPosition(), SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.HOSTILE, 1.2F, 0.5F);
        if (shell <= 0) {
            shellDown = SHELL_DOWN_TICKS;
            entityData.set(SHELLED, false);
            level.playSound(null, blockPosition(), SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 2.0F, 0.5F);
            level.sendParticles(ParticleTypes.WHITE_ASH, getX(), getY(1.0), getZ(), 120, 0.8, 1.2, 0.8, 0.1);
            Component msg = Component.translatable("middlemanagement.brian.shell_broken").withStyle(ChatFormatting.GOLD);
            for (ServerPlayer p : fightersHere()) p.displayClientMessage(msg, true);
        }
    }

    // ---------------------------------------------------------------- arrival

    /** One tick of the arrival: the goop rolls out to the arena's edge, he talks, and at the end the suit comes off. */
    private void arrive(ServerLevel level) {
        setTarget(null);
        getNavigation().stop();
        arrival--;
        int elapsed = ARRIVAL_TICKS - arrival;
        // The ring reaches the edge ten ticks before he changes, so the ground is all goop when he does.
        int reach = Math.min(ARENA, elapsed * (ARENA + 1) / (ARRIVAL_TICKS - 10));
        while (ring <= reach) goopRing(level, ring++);
        String lines = rematch ? "middlemanagement.brian.again." : "middlemanagement.brian.arrive.";
        if (elapsed == 10) say(level, lines + "1");
        if (elapsed == 40) say(level, lines + "2");
        if (elapsed == 75) say(level, lines + "3");
        if (elapsed % 4 == 0) level.sendParticles(ParticleTypes.WHITE_ASH, getX(), getY(1.0), getZ(), 12, 0.35, 0.9, 0.35, 0.01);
        if (arrival <= 0) becomeHerobrine(level, true);
    }

    /** The arrival all at once: every ring of goop and the change. For tests, and for the screenshot. */
    public void finishArrival(ServerLevel level) {
        finishArrival(level, true);
    }

    /** The arrival all at once, with or without turning the arena's ground (tests that share the world skip it). */
    public void finishArrival(ServerLevel level, boolean goop) {
        if (goop) while (ring <= ARENA) goopRing(level, ring++);
        arrival = 0;
        becomeHerobrine(level, false);
    }

    /** The square ring {@code k} blocks out from the pyramid: its ground turns to goop grass. */
    private void goopRing(ServerLevel level, int k) {
        BlockPos c = center();
        int turned = 0;
        for (int dx = -k; dx <= k; dx++) {
            for (int dz = -k; dz <= k; dz++) {
                if (Math.max(Math.abs(dx), Math.abs(dz)) != k) continue;
                int x = c.getX() + dx, z = c.getZ() + dz;
                if (!level.hasChunk(x >> 4, z >> 4)) continue;
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
                if (Math.abs(y - c.getY()) > 16) continue;
                BlockPos pos = new BlockPos(x, y, z);
                if (TakeoverService.takeQuietly(level, pos)) {
                    turned++;
                    if (random.nextInt(3) == 0) {
                        level.sendParticles(ParticleTypes.WHITE_ASH, x + 0.5, y + 1.05, z + 0.5, 3, 0.4, 0.05, 0.4, 0.0);
                    }
                    if (turned % 24 == 1) level.playSound(null, pos, SoundEvents.SCULK_BLOCK_SPREAD, SoundSource.BLOCKS, 0.8F, 0.6F + random.nextFloat() * 0.3F);
                }
            }
        }
    }

    /** The suit comes off, and the cores and shell go up. */
    public void becomeHerobrine(ServerLevel level, boolean announce) {
        if (herobrine()) return;
        entityData.set(FORM, HEROBRINE);
        boss.setName(Component.translatable("entity.middlemanagement.brian.revealed"));
        boss.setColor(BossEvent.BossBarColor.WHITE);
        boss.setProgress(getHealth() / getMaxHealth());
        raiseCores(level);
        if (!announce) return;
        level.playSound(null, blockPosition(), SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 2.0F, 0.7F);
        level.sendParticles(ParticleTypes.WHITE_ASH, getX(), getY(1.0), getZ(), 160, 0.6, 1.2, 0.6, 0.05);
        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY(0.5), getZ(), 40, 0.5, 1.0, 0.5, 0.02);
        strike(level, position());
        for (int i = 0; i < 3; i++) strike(level, position().add(random.nextGaussian() * 4, 0, random.nextGaussian() * 4));
        Component msg = Component.translatable("middlemanagement.brian.transformed").withStyle(ChatFormatting.DARK_RED, ChatFormatting.ITALIC);
        for (ServerPlayer p : level.players()) if (inArena(p)) p.sendSystemMessage(msg);
    }

    /** A line of his, in chat, to everyone in the arena: as Brian while he wears the suit, as Herobrine after. */
    private void say(ServerLevel level, String key) {
        Component line = Component.translatable(herobrine() ? "middlemanagement.brian.says_hero" : "middlemanagement.brian.says",
                Component.translatable(key)).withStyle(herobrine() ? ChatFormatting.RED : ChatFormatting.WHITE);
        for (ServerPlayer p : level.players()) if (inArena(p)) p.sendSystemMessage(line);
    }

    // ---------------------------------------------------------------- second phase

    /** Half health: the goop in him stops hiding, and four new cores bring the shell back. */
    public void enterPhaseTwo(ServerLevel level, boolean announce) {
        becomeHerobrine(level, false);
        entityData.set(FORM, GOOP);
        boss.setColor(BossEvent.BossBarColor.RED);
        boss.setCreateWorldFog(true);
        getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.38);
        beamCharge = 0;
        burstLeft = 0;
        raiseCores(level);
        if (!announce) return;
        level.playSound(null, blockPosition(), SoundEvents.WARDEN_ROAR, SoundSource.HOSTILE, 2.0F, 0.6F);
        level.sendParticles(ParticleTypes.WHITE_ASH, getX(), getY(1.0), getZ(), 120, 0.6, 1.2, 0.6, 0.05);
        say(level, "middlemanagement.brian.phase_two");
        for (int i = 0; i < 3; i++) strike(level, position().add(random.nextGaussian() * 3, 0, random.nextGaussian() * 3));
    }

    /** Second phase: any of his goopified close by goes back into him, and he heals for each. */
    public int absorbGoopified(ServerLevel level) {
        List<Mob> near = level.getEntitiesOfClass(Mob.class, getBoundingBox().inflate(ABSORB_RANGE),
                t -> t.isAlive() && Goopified.is(t) && Goopified.summoned(t));
        if (near.isEmpty()) return 0;
        for (Mob t : near) {
            level.sendParticles(ParticleTypes.WHITE_ASH, t.getX(), t.getY(1.0), t.getZ(), 30, 0.3, 0.6, 0.3, 0.02);
            t.discard();
            heal(ABSORB_HEAL);
        }
        level.sendParticles(ParticleTypes.WHITE_ASH, getX(), getY(1.0), getZ(), 60, 0.4, 1.0, 0.4, 0.03);
        level.playSound(null, blockPosition(), SoundEvents.SLIME_BLOCK_BREAK, SoundSource.HOSTILE, 1.5F, 0.5F);
        return near.size();
    }

    /** Lightning at the target's feet: a flash, and six damage to anyone standing within three blocks under open sky. */
    private void smite(ServerLevel level, Player target) {
        Vec3 at = target.position();
        strike(level, at);
        for (Player p : level.getEntitiesOfClass(Player.class, new AABB(at, at).inflate(3))) {
            if (fighter(p) && level.canSeeSky(p.blockPosition())) p.hurt(damageSources().indirectMagic(this, this), RUIN_CAP);
        }
    }

    static void strike(ServerLevel level, Vec3 at) {
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
        if (bolt == null) return;
        bolt.moveTo(at);
        bolt.setVisualOnly(true);
        level.addFreshEntity(bolt);
    }

    /** Two goopified monsters at his feet (see {@link Goopified#pickForFight}), up to six of his at once. Public for the game tests. */
    public void summonGoopified(ServerLevel level, Player target) {
        int alive = level.getEntitiesOfClass(Mob.class, getBoundingBox().inflate(ARENA * 2), t -> Goopified.is(t) && Goopified.summoned(t)).size();
        for (int i = 0; i < 2 && alive < MAX_SUMMONED; i++, alive++) {
            double x = getX() + random.nextGaussian() * 2.5, z = getZ() + random.nextGaussian() * 2.5;
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(x), (int) Math.floor(z));
            Mob m = Goopified.summon(level, Goopified.pickForFight(random, phaseTwo()), x, y, z, target);
            if (m == null) return;
            level.sendParticles(ParticleTypes.WHITE_ASH, x, y + 1, z, 30, 0.4, 0.8, 0.4, 0.02);
        }
        level.playSound(null, blockPosition(), SoundEvents.SCULK_SHRIEKER_SHRIEK, SoundSource.HOSTILE, 1.0F, 0.5F);
    }

    // ---------------------------------------------------------------- taking hits

    /**
     * Every hit is capped at {@link #HIT_CAP}, divided by his toughness, and limited to one per attacker per
     * {@link #HIT_GATE} ticks. The shell takes it first. Only damage that skips invulnerability (/kill, the void) gets
     * past all of that.
     */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide() || isInvulnerableTo(source) || isDeadOrDying()) return false;
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(source, amount);
        // His own goopified can't hurt him (a stray arrow, a creeper's burst).
        if (Goopified.is(source.getEntity()) || Goopified.is(source.getDirectEntity())) return false;
        ServerLevel server = (ServerLevel) level();
        Entity by = source.getEntity();
        UUID key = by != null ? by.getUUID() : NOBODY;
        Integer last = lastHitBy.get(key);
        if (last != null && tickCount >= last && tickCount - last < HIT_GATE) return false;
        float dealt = Math.min(amount, HIT_CAP) / toughness;
        if (!(dealt > 0)) return false;
        lastHitBy.put(key, tickCount);
        if (shell > 0) {
            hitShell(server, dealt);
            react(server, source);
            return true;
        }
        boolean hurt = super.hurt(source, dealt);
        if (hurt) react(server, source);
        return hurt;
    }

    /** Hit from range (or one time in five up close): he steps behind whoever did it. */
    private void react(ServerLevel server, DamageSource source) {
        if (!(source.getEntity() instanceof Player p) || !fighter(p) || teleportCooldown > 0 || beamCharge > 0) return;
        if (!(source.getDirectEntity() instanceof Projectile) && random.nextFloat() >= 0.2F) return;
        Vec3 back = p.getLookAngle().multiply(1, 0, 1);
        if (back.lengthSqr() <= 1.0E-4) return;
        Vec3 to = p.position().add(back.normalize().scale(-2.5));
        if (server.noCollision(this, getBoundingBox().move(to.subtract(position())))) {
            blink(server, to);
            teleportCooldown = 100;
            setTarget(p);
        }
    }

    private void blink(ServerLevel level, Vec3 to) {
        level.sendParticles(ParticleTypes.WHITE_ASH, getX(), getY(1.0), getZ(), 40, 0.3, 0.9, 0.3, 0.02);
        teleportTo(to.x, to.y, to.z);
        level.playSound(null, blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 1.0F, 0.4F);
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        if (arriving() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return true;   // let the man finish
        return source.is(DamageTypeTags.IS_FALL) || source.is(DamageTypeTags.IS_DROWNING) || source.is(DamageTypes.IN_WALL)
                || source.is(DamageTypes.CACTUS) || source.is(DamageTypes.SWEET_BERRY_BUSH) || super.isInvulnerableTo(source);
    }

    // ---------------------------------------------------------------- leaving

    /** Nobody left to fight: he goes, and so do his goopified and cores. */
    private void leave(ServerLevel level) {
        Component msg = Component.translatable(herobrine() ? "middlemanagement.brian.left_hero" : "middlemanagement.brian.left")
                .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC);
        for (ServerPlayer p : boss.getPlayers()) p.sendSystemMessage(msg);
        cleanUp(level);
        level.sendParticles(ParticleTypes.WHITE_ASH, getX(), getY(1.0), getZ(), 80, 0.4, 1.0, 0.4, 0.02);
        discard();
    }

    /** Takes back everything the fight put in the world: his goopified, cores, the undertow, the bars. No blocks to undo. */
    private void cleanUp(ServerLevel level) {
        clearGoopified(level);
        dropCores(level);
        endUndertow(level.getServer());
        boss.removeAllPlayers();
        shellBar.removeAllPlayers();
    }

    void clearGoopified(ServerLevel level) {
        for (Mob t : level.getEntitiesOfClass(Mob.class, new AABB(center()).inflate(ARENA * 2, 64, ARENA * 2),
                t -> Goopified.is(t) && Goopified.summoned(t))) {
            level.sendParticles(ParticleTypes.WHITE_ASH, t.getX(), t.getY(1.0), t.getZ(), 20, 0.3, 0.6, 0.3, 0.02);
            t.discard();
        }
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel server) {
            for (ServerPlayer p : server.players()) if (fighter(p)) fighters.add(p.getUUID());
            say(server, "middlemanagement.brian.defeated");
            cleanUp(server);
            server.playSound(null, blockPosition(), SoundEvents.ENDER_DRAGON_DEATH, SoundSource.HOSTILE, 2.0F, 0.7F);
            server.sendParticles(ParticleTypes.WHITE_ASH, getX(), getY(1.0), getZ(), 200, 1.0, 1.5, 1.0, 0.05);
            com.middlemanagement.union.UnionService.brianDefeated(server, this);
            net.minecraft.world.entity.ExperienceOrb.award(server, position(), 1000);
        }
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        boss.removePlayer(player);
        shellBar.removePlayer(player);
    }

    @Override
    public void remove(RemovalReason reason) {
        boss.removeAllPlayers();
        shellBar.removeAllPlayers();
        if (level() instanceof ServerLevel server) {
            endUndertow(server.getServer());
            if (reason.shouldDestroy()) dropCores(server);   // gone for good (not just unloaded): so are his cores
        }
        super.remove(reason);
    }

    @Override
    public void checkDespawn() {
        // He leaves when there's nobody to fight, not when nobody's near.
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public boolean canUsePortal(boolean allowPassengers) {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (center != null) tag.put("arena", NbtUtils.writeBlockPos(center));
        tag.putByte("form", form());
        tag.putInt("arrival", arrival);
        tag.putInt("ring", ring);
        tag.putBoolean("rematch", rematch);
        tag.putInt("players", players);
        tag.putFloat("shell", shell);
        tag.putInt("shellDown", shellDown);
        ListTag list = new ListTag();
        for (UUID id : cores) list.add(NbtUtils.createUUID(id));
        tag.put("cores", list);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        center = NbtUtils.readBlockPos(tag, "arena").orElse(null);
        if (center != null) restrictTo(center, ARENA - 2);
        arrival = tag.contains("arrival") ? tag.getInt("arrival") : 0;
        ring = tag.getInt("ring");
        rematch = tag.getBoolean("rematch");
        players = Math.max(1, Math.min(MAX_PLAYERS, tag.contains("players") ? tag.getInt("players") : 1));
        toughness = 1.0F + TOUGHNESS_PER_PLAYER * (players - 1);
        shellMax = SHELL_BASE + SHELL_PER_PLAYER * (players - 1);
        shell = tag.getFloat("shell");
        shellDown = tag.getInt("shellDown");
        entityData.set(SHELLED, shell > 0);
        cores.clear();
        for (Tag t : tag.getList("cores", Tag.TAG_INT_ARRAY)) cores.add(NbtUtils.loadUUID(t));
        byte form = tag.contains("form") ? tag.getByte("form") : tag.getBoolean("revealed") ? GOOP : HEROBRINE;
        if (form >= HEROBRINE) {
            entityData.set(FORM, HEROBRINE);
            boss.setName(Component.translatable("entity.middlemanagement.brian.revealed"));
        }
        if (form == GOOP) {
            entityData.set(FORM, GOOP);
            boss.setColor(BossEvent.BossBarColor.RED);
            boss.setCreateWorldFog(true);
        }
    }
}
