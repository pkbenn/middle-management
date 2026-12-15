package com.middlemanagement.desert;

import com.middlemanagement.registry.ModDamageTypes;
import com.middlemanagement.registry.ModEntities;
import com.middlemanagement.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The Elder Worm: a desert boss some 90 blocks long with an 8 by 8 mouth, called up by a {@link ThumperBlock}.
 * It swims through the ground without breaking a block (sand sprays where it passes) and bursts up to swallow
 * whatever is standing over it. Built to be a real threat to a player in full enchanted diamond.
 * <ul>
 *   <li><b>Phase 1</b> (full to 2/3 health): it hunts underground. Ripples and a rising rumble give about a second and a
 *       half of warning, then it breaches straight up under its target.</li>
 *   <li><b>Phase 2</b> (2/3 to 1/3): it leaps in long arcs over the sand, spits sand at anyone in front of its mouth and
 *       sheds Sandbiters wherever it dives back in.</li>
 *   <li><b>Phase 3</b> (last third): faster, harder bites, a sandstorm that darkens the sky for everyone nearby, and it
 *       jumps for fliers and riders too.</li>
 * </ul>
 * It never heals. Only the surfaced worm can be hurt (digging down to it doesn't work), no hit counts for more than
 * {@link #HIT_CAP}, and each attacker lands at most one hit every {@link #HIT_GATE} ticks. A running Thumper draws it:
 * it bursts up through the Thumper, eats it and is stunned with its head out of the sand for {@link #STUN_TICKS}.
 * That is the damage window. If it hears nobody on the ground for {@link #GIVE_UP_TICKS} it sinks away and the fight resets.
 */
public class ElderWormEntity extends Monster {
    public static final float MAX_HEALTH = 1000.0F, HIT_CAP = 40.0F;
    public static final int HIT_GATE = 10;
    public static final int SEGMENTS = 14;
    public static final double SEGMENT_LENGTH = 6.0;
    public static final float HEAD_SIZE = 8.0F;
    public static final float BITE = 40.0F, FRENZY_BITE = 45.0F, DIGEST = 2.0F, BLAST = 10.0F;
    public static final int SWALLOW_TICKS = 40, WARNING_TICKS = 30, STUN_TICKS = 100, LURE_RANGE = 64, HUNT_RANGE = 96;
    public static final int GIVE_UP_TICKS = 300;   // 15 s with nothing heard on the ground: it sinks away (no circling overhead)
    /** Worms are blind: they hear footsteps within 4 blocks of the ground; sneaking is heard only this close. */
    public static final double SNEAK_HEARING = 8, GROUND_HEARING = 4;
    /** Damage (before the team split) that cuts a swallowed fighter free. */
    public static final float RESCUE = 40.0F;
    /** Each extra fighter nearby makes it take this much less from every hit (two fighters: 1/1.5, four: 1/2.5). */
    public static final float TEAM_TOUGHNESS = 0.5F;
    private static final UUID NO_ATTACKER = new UUID(0, 0);
    static final double GRAVITY = 0.08;

    public enum State { UNDER, RISING, BREACH, STUNNED }

    private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(ElderWormEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> PHASE = SynchedEntityData.defineId(ElderWormEntity.class, EntityDataSerializers.INT);

    private final ElderWormPart[] parts = new ElderWormPart[SEGMENTS];
    /** Where the head has been, newest first: the body follows it. Kept on both sides. */
    private final ArrayDeque<Vec3> trail = new ArrayDeque<>();
    private final ServerBossEvent boss = new ServerBossEvent(Component.translatable("entity.middlemanagement.elder_worm"),
            BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.NOTCHED_10);
    private final Map<UUID, Integer> lastHitBy = new HashMap<>();
    private final Map<Integer, Integer> swallowed = new HashMap<>();
    private final Set<Integer> bitten = new HashSet<>();
    private final Set<UUID> fighters = new HashSet<>();
    private float rescueDamage;
    private int stateTicks, lonelyTicks, cooldown;
    @Nullable
    private Entity target;
    @Nullable
    private BlockPos lure;

    public ElderWormEntity(EntityType<? extends ElderWormEntity> type, Level level) {
        super(type, level);
        for (int i = 0; i < SEGMENTS; i++) parts[i] = new ElderWormPart(this, segmentSize(i));
        noPhysics = true;
        setNoGravity(true);
        xpReward = 500;
        setPersistenceRequired();
        setId(ENTITY_COUNTER.getAndAdd(parts.length + 1) + 1);
    }

    /** Body segments taper from 7 blocks across behind the head to about 3 at the tail. */
    public static float segmentSize(int i) {
        return 7.0F - 4.0F * i / (SEGMENTS - 1);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, MAX_HEALTH)
                .add(Attributes.ARMOR, 10.0)
                .add(Attributes.ARMOR_TOUGHNESS, 4.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.ATTACK_DAMAGE, BITE)
                .add(Attributes.FOLLOW_RANGE, HUNT_RANGE);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(STATE, State.UNDER.ordinal());
        builder.define(PHASE, 1);
    }

    public State state() {
        return State.values()[entityData.get(STATE)];
    }

    private void setState(State state) {
        entityData.set(STATE, state.ordinal());
        stateTicks = 0;
        if (state == State.BREACH) bitten.clear();
    }

    public int phase() {
        return entityData.get(PHASE);
    }

    /** Jaws open while it's breaching, warning or stunned. */
    public boolean jawsOpen() {
        return state() != State.UNDER;
    }

    // ---------------------------------------------------------------- parts and trail

    @Override
    public void setId(int id) {
        super.setId(id);
        for (int i = 0; i < parts.length; i++) parts[i].setId(id + i + 1);
    }

    @Override
    public boolean isMultipartEntity() {
        return true;
    }

    @Override
    public PartEntity<?>[] getParts() {
        return parts;
    }

    /** Where segment {@code i} sits (its bottom centre), walking back along the trail. */
    public Vec3 segment(int i) {
        return along((i + 1) * SEGMENT_LENGTH);
    }

    /** The point {@code distance} blocks back along the trail from the head. */
    public Vec3 along(double distance) {
        if (trail.isEmpty()) return position().subtract(0, distance, 0);
        double left = distance;
        Vec3 prev = position();
        for (Vec3 p : trail) {
            double d = p.distanceTo(prev);
            if (d >= left && d > 0) return prev.add(p.subtract(prev).scale(left / d));
            left -= d;
            prev = p;
        }
        return prev.subtract(0, left, 0);   // the trail ran out: the rest of the body hangs straight down
    }

    private void recordTrail() {
        Vec3 here = position();
        if (trail.isEmpty() || trail.peekFirst().distanceToSqr(here) > 0.01) trail.addFirst(here);
        double length = 0;
        Vec3 prev = here;
        Iterator<Vec3> it = trail.iterator();
        while (it.hasNext()) {
            Vec3 p = it.next();
            if (length > (SEGMENTS + 2) * SEGMENT_LENGTH) it.remove();
            else length += p.distanceTo(prev);
            prev = p;
        }
        for (int i = 0; i < parts.length; i++) {
            Vec3 at = segment(i);
            float s = segmentSize(i);
            parts[i].setPos(at.x, at.y + (HEAD_SIZE - s) / 2, at.z);
            parts[i].xo = parts[i].xOld = at.x;
            parts[i].yo = parts[i].yOld = at.y + (HEAD_SIZE - s) / 2;
            parts[i].zo = parts[i].zOld = at.z;
        }
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(SEGMENTS * SEGMENT_LENGTH);
    }

    // ---------------------------------------------------------------- ticking

    @Override
    public void tick() {
        super.tick();
        recordTrail();
        if (tickCount % 40 == 0) WormAlarm.sound(this);   // villagers run indoors
    }

    @Override
    public void travel(Vec3 input) {
        move(MoverType.SELF, getDeltaMovement());   // it swims through everything: no drag, no gravity but its own
    }

    @Override
    public boolean isInWall() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void pushEntities() {}

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public void heal(float amount) {
        // Never heals: whatever it loses stays lost.
    }

    int surface(double x, double z) {
        return level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(x), (int) Math.floor(z));
    }

    @Override
    protected void customServerAiStep() {
        if (!(level() instanceof ServerLevel level)) return;
        boss.setProgress(getHealth() / getMaxHealth());
        int phase = getHealth() > MAX_HEALTH * 2 / 3 ? 1 : getHealth() > MAX_HEALTH / 3 ? 2 : 3;
        if (phase != phase()) {
            entityData.set(PHASE, phase);
            boss.setColor(phase == 2 ? BossEvent.BossBarColor.RED : BossEvent.BossBarColor.PURPLE);
            level.playSound(null, blockPosition(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 8.0F, 0.4F);
            if (phase > 1) enrage(level);
        }
        stateTicks++;
        if (cooldown > 0) cooldown--;
        tickSwallowed(level);
        if (tickCount % 10 == 0 || target == null || !target.isAlive()) pickTarget(level);
        Vec3 aim = aim();
        if (aim == null) {
            if (++lonelyTicks > GIVE_UP_TICKS) {
                level.playSound(null, blockPosition(), SoundEvents.WARDEN_DIG, SoundSource.HOSTILE, 6.0F, 0.4F);
                for (Player p : level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(HUNT_RANGE))) {
                    p.displayClientMessage(net.minecraft.network.chat.Component.translatable("middlemanagement.elder_worm.leaves"), true);
                }
                discard();   // sinks away: the fight resets
                return;
            }
        } else {
            lonelyTicks = 0;
        }
        if (phase == 3 && tickCount % 40 == 0) sandstorm(level);
        Vec3 head = position();
        int ground = surface(head.x, head.z);
        switch (state()) {
            case UNDER -> {
                double speed = phase == 3 ? 0.85 : 0.6;
                Vec3 to = aim == null ? Vec3.ZERO : aim.subtract(head).multiply(1, 0, 1);
                double dist = to.length();
                Vec3 flat = dist > 0.01 ? to.scale(1 / dist) : Vec3.ZERO;
                double depth = (ground - 14) - head.y;
                Vec3 want = new Vec3(flat.x * speed, Math.max(-0.8, Math.min(0.8, depth * 0.1)), flat.z * speed);
                setDeltaMovement(getDeltaMovement().lerp(want, 0.15));
                if (tickCount % 4 == 0) ripple(level, head.x, ground, head.z, 2.5, 12);
                if (tickCount % 20 == 0) level.playSound(null, BlockPos.containing(head.x, ground, head.z), SoundEvents.WARDEN_DIG, SoundSource.HOSTILE, 3.0F, 0.5F);
                double reach = phase == 2 ? 16 : 5;
                if (aim != null && cooldown == 0 && dist < reach && head.y < ground - 6) setState(State.RISING);
            }
            case RISING -> {
                setDeltaMovement(getDeltaMovement().scale(0.5));
                ripple(level, head.x, ground, head.z, 4.5, 30);
                if (stateTicks % 6 == 0) level.playSound(null, BlockPos.containing(head.x, ground, head.z), SoundEvents.WARDEN_EMERGE, SoundSource.HOSTILE, 4.0F, 0.5F);
                if (stateTicks >= WARNING_TICKS) breach(level, ground);
            }
            case BREACH -> {
                setDeltaMovement(getDeltaMovement().add(0, -GRAVITY, 0));
                if (head.y + HEAD_SIZE > ground) {
                    bite(level);
                    if (phase >= 2 && stateTicks % 20 == 10) sandBlast(level);
                    if (lure != null && head.distanceToSqr(Vec3.atBottomCenterOf(lure)) < 64) eatThumper(level);
                }
                if (stateTicks == 1) ripple(level, head.x, ground, head.z, 5, 80);
                if (getDeltaMovement().y < 0 && head.y < ground - 6) {
                    if (phase >= 2) ThumperBlock.shedSandbiters(level, BlockPos.containing(head.x, ground, head.z), 2);
                    ripple(level, head.x, ground, head.z, 5, 60);
                    cooldown = phase == 1 ? 60 : 40;
                    setState(State.UNDER);
                }
            }
            case STUNNED -> {
                setDeltaMovement(Vec3.ZERO);
                bite(level);
                if (stateTicks % 20 == 0) level.sendParticles(ParticleTypes.CLOUD, head.x, head.y + HEAD_SIZE, head.z, 12, 3, 1, 3, 0.02);
                if (stateTicks >= STUN_TICKS) {
                    setDeltaMovement(new Vec3(0, -0.4, 0));
                    setState(State.BREACH);
                    stateTicks = 2;
                }
            }
        }
        Vec3 v = getDeltaMovement();
        if (v.horizontalDistanceSqr() > 0.0004) setYRot((float) Math.toDegrees(Math.atan2(-v.x, v.z)));
    }

    /** A new phase: it comes straight up at once (after the usual warning) and the sand around its prey boils with Sandbiters. */
    private void enrage(ServerLevel level) {
        cooldown = 0;
        if (state() == State.UNDER) setState(State.RISING);
        if (target != null) ThumperBlock.shedSandbiters(level, target.blockPosition(), 4);
    }

    private void breach(ServerLevel level, int ground) {
        Vec3 head = position();
        Vec3 aim = aim();
        if (aim == null) aim = head.add(0, 30, 0);
        Vec3 flat = aim.subtract(head).multiply(1, 0, 1);
        double dist = flat.length();
        Vec3 dir = dist > 0.01 ? flat.scale(1 / dist) : Vec3.ZERO;
        double rise = Math.max(18, (aim.y + 6) - head.y);
        if (phase() == 3 && target instanceof LivingEntity t && (t.isPassenger() || t.isFallFlying()
                || (t instanceof Player p && p.getAbilities().flying))) rise = Math.min(60, Math.max(rise, aim.y + 8 - head.y));
        double vy = Math.sqrt(2 * GRAVITY * rise);
        double horizontal = phase() == 2 ? Math.min(1.4, dist / (2 * vy / GRAVITY) * 1.6 + 0.4) : Math.min(0.5, dist / 20);
        setDeltaMovement(dir.x * horizontal, vy, dir.z * horizontal);
        level.playSound(null, BlockPos.containing(head.x, ground, head.z), SoundEvents.WARDEN_EMERGE, SoundSource.HOSTILE, 8.0F, 0.35F);
        level.playSound(null, BlockPos.containing(head.x, ground, head.z), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 6.0F, 0.5F);
        setState(State.BREACH);
    }

    private void pickTarget(ServerLevel level) {
        lure = ThumperBlockEntity.nearest(level, blockPosition(), LURE_RANGE);
        lureTarget = lure == null ? null : Vec3.atBottomCenterOf(lure);   // a running thumper outranks any player
        Player best = null;
        double bestD = HUNT_RANGE * HUNT_RANGE;
        for (Player p : level.players()) {
            if (!hears(this, p, HUNT_RANGE)) continue;
            double d = p.distanceToSqr(this);
            if (d < bestD) {
                bestD = d;
                best = p;
            }
        }
        target = best;
    }

    @Nullable
    private Vec3 lureTarget;

    /** What it's going for: a thumper if one is running nearby, else its prey. */
    @Nullable
    private Vec3 aim() {
        return lureTarget != null ? lureTarget : target != null ? target.position() : null;
    }

    /**
     * Worms hunt by sound alone: {@code listener} hears {@code p} if they're targetable, within {@code range}
     * ({@link #SNEAK_HEARING} if sneaking), and on or near the ground (riders on a grounded mount count; fliers don't).
     */
    public static boolean hears(Entity listener, Player p, double range) {
        if (!targetable(p) || p.getAbilities().flying || p.isFallFlying()) return false;
        double r = p.isShiftKeyDown() ? Math.min(range, SNEAK_HEARING) : range;
        if (p.distanceToSqr(listener) > r * r) return false;
        Entity feet = p.getRootVehicle();
        int ground = p.level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, feet.getBlockX(), feet.getBlockZ());
        return feet.onGround() || feet.getY() - ground < GROUND_HEARING;
    }

    /** Players it hunts: anyone but spectators and creative players. */
    public static boolean targetable(Player p) {
        return p.isAlive() && !p.isSpectator() && !p.getAbilities().instabuild;
    }

    private void ripple(ServerLevel level, double x, int ground, double z, double radius, int count) {
        BlockState top = level.getBlockState(BlockPos.containing(x, ground - 1, z));
        if (top.isAir()) top = Blocks.SAND.defaultBlockState();
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, top), x, ground + 0.2, z, count, radius, 0.4, radius, 0.15);
    }

    // ---------------------------------------------------------------- attacks

    private void bite(ServerLevel level) {
        AABB mouth = getBoundingBox().inflate(1.0);
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, mouth, e -> e != this && !(e instanceof ElderWormEntity)
                && e.isAlive() && !(e instanceof Player p && !targetable(p)))) {
            if (!bitten.add(victim.getId())) continue;
            bite(victim);
        }
    }

    /** One bite: a heavy hit through armour, then two seconds in the gullet. Public for the game tests. */
    public void bite(LivingEntity victim) {
        victim.stopRiding();
        victim.invulnerableTime = 0;
        victim.hurt(damageSources().mobAttack(this), phase() == 3 ? FRENZY_BITE : BITE);
        if (victim.isAlive()) swallowed.put(victim.getId(), SWALLOW_TICKS);
        level().playSound(null, victim.blockPosition(), SoundEvents.EVOKER_FANGS_ATTACK, SoundSource.HOSTILE, 4.0F, 0.4F);
    }

    private void tickSwallowed(ServerLevel level) {
        Iterator<Map.Entry<Integer, Integer>> it = swallowed.entrySet().iterator();
        Vec3 gullet = position().add(0, HEAD_SIZE / 2, 0);
        while (it.hasNext()) {
            Map.Entry<Integer, Integer> e = it.next();
            Entity victim = level.getEntity(e.getKey());
            int left = e.getValue() - 1;
            if (!(victim instanceof LivingEntity living) || !living.isAlive() || victim.distanceToSqr(gullet) > 30 * 30) {
                it.remove();
                continue;
            }
            if (left <= 0) {
                it.remove();
                spitOut(living);
                continue;
            }
            e.setValue(left);
            if (victim instanceof ServerPlayer sp) sp.teleportTo(gullet.x, gullet.y - 1, gullet.z);
            else victim.setPos(gullet.x, gullet.y - 1, gullet.z);
            living.setDeltaMovement(Vec3.ZERO);
            if (left % 10 == 0) {
                living.invulnerableTime = 0;
                living.hurt(ModDamageTypes.wormDigest(level, this), DIGEST);
            }
        }
    }

    /** Throws a swallowed victim out on top of the sand, never buried in it (it may have dived with them inside). */
    private void spitOut(LivingEntity victim) {
        double x = getX(), z = getZ(), y = Math.max(surface(x, z), getY() + HEAD_SIZE) + 1;
        if (victim instanceof ServerPlayer sp) sp.teleportTo(x, y, z);
        else victim.setPos(x, y, z);
        victim.setDeltaMovement(random.nextGaussian() * 0.4, 1.3, random.nextGaussian() * 0.4);
        victim.hurtMarked = true;
    }

    /** True while {@code victim} is in its gullet. For the game tests. */
    public boolean holds(LivingEntity victim) {
        return swallowed.containsKey(victim.getId());
    }

    /** Spits sand at everyone in front of its mouth: damage and a few seconds of blindness. */
    private void sandBlast(ServerLevel level) {
        Vec3 mouth = position().add(0, HEAD_SIZE / 2, 0);
        Vec3 facing = mouth.subtract(along(SEGMENT_LENGTH).add(0, HEAD_SIZE / 2, 0)).normalize();
        for (Player p : level.players()) {
            if (!targetable(p)) continue;
            Vec3 to = p.getEyePosition().subtract(mouth);
            double d = to.length();
            if (d > 28 || d < 1 || to.scale(1 / d).dot(facing) < 0.7) continue;
            p.hurt(damageSources().mobAttack(this), BLAST);
            p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 60));
            for (int i = 0; i < 12; i++) {
                Vec3 at = mouth.add(to.scale(i / 12.0));
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState()), at.x, at.y, at.z, 6, 0.4, 0.4, 0.4, 0.05);
            }
        }
        level.playSound(null, blockPosition(), SoundEvents.SAND_BREAK, SoundSource.HOSTILE, 6.0F, 0.5F);
    }

    private void sandstorm(ServerLevel level) {
        for (Player p : level.players()) {
            if (!targetable(p) || p.distanceToSqr(this) > 64 * 64) continue;
            p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60, 0, false, false));
            level.sendParticles(new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.SAND.defaultBlockState()),
                    p.getX(), p.getY() + 3, p.getZ(), 40, 8, 3, 8, 0.02);
        }
    }

    private void eatThumper(ServerLevel level) {
        if (lure == null || !(level.getBlockEntity(lure) instanceof ThumperBlockEntity)) return;
        level.destroyBlock(lure, false);
        level.playSound(null, lure, SoundEvents.ANVIL_DESTROY, SoundSource.BLOCKS, 3.0F, 0.5F);
        lure = null;
        lureTarget = null;
        setState(State.STUNNED);
    }

    // ---------------------------------------------------------------- taking hits

    /** Segments pass their hits here; they count for a little less than hits on the head. */
    public boolean hurtSegment(DamageSource source, float amount) {
        return hurt(source, amount * 0.75F);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide() || isDeadOrDying()) return false;
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(source, amount);
        if (isInvulnerableTo(source) || source.is(DamageTypeTags.IS_FALL) || source.is(DamageTypeTags.IS_DROWNING)) return false;
        // Buried: digging down to it doesn't work. Only the surfaced worm (or a blast) can be hurt.
        if (state() == State.UNDER && !source.is(DamageTypeTags.IS_EXPLOSION)) return false;
        Entity attacker = source.getEntity();
        // Hits with no attacker (TNT, cannons) share one gate, so a stack of explosives can't skip it.
        UUID key = attacker != null ? attacker.getUUID() : NO_ATTACKER;
        Integer last = lastHitBy.get(key);
        if (last != null && tickCount - last < HIT_GATE) return false;
        lastHitBy.put(key, tickCount);
        if (attacker instanceof Player p) fighters.add(p.getUUID());
        float capped = Math.min(amount, HIT_CAP);
        boolean hit = super.hurt(source, capped / (1 + TEAM_TOUGHNESS * Math.max(0, nearbyFighters() - 1)));
        invulnerableTime = 0;   // a whole team can hit it at once; the gate above stops spam
        if (hit && !swallowed.isEmpty() && (rescueDamage += capped) >= RESCUE) {
            // Hit it hard enough and it gags: everyone in the gullet is thrown free.
            rescueDamage = 0;
            for (Integer id : swallowed.keySet()) if (level().getEntity(id) instanceof LivingEntity v) spitOut(v);
            swallowed.clear();
            level().playSound(null, blockPosition(), SoundEvents.RAVAGER_STUNNED, SoundSource.HOSTILE, 6.0F, 0.5F);
        }
        return hit;
    }

    /** Players who have hit it and are still in the fight (alive, within 64): each one past the first makes it tougher. */
    private int nearbyFighters() {
        int n = 0;
        for (UUID id : fighters) if (level().getPlayerByUUID(id) instanceof Player p && targetable(p) && p.distanceToSqr(this) < 64 * 64) n++;
        return n;
    }

    @Override
    public void die(DamageSource source) {
        // Drop the loot on the sand, not inside the dune.
        setPos(getX(), surface(getX(), getZ()) + 1, getZ());
        if (level() instanceof ServerLevel level) {
            for (int i = 0; i < SEGMENTS; i += 2) ripple(level, segment(i).x, surface(segment(i).x, segment(i).z), segment(i).z, 4, 60);
            level.playSound(null, blockPosition(), SoundEvents.ENDER_DRAGON_DEATH, SoundSource.HOSTILE, 6.0F, 0.5F);
            for (Integer id : swallowed.keySet()) if (level.getEntity(id) instanceof LivingEntity v) spitOut(v);
            swallowed.clear();
            // The kill drops the full loot; every other fighter who landed a hit gets their own charm and teeth.
            Entity killer = source.getEntity();
            var feat = level.getServer().getAdvancements().get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("middlemanagement", "elder_worm"));
            for (UUID id : fighters) {
                // Everyone who hit it gets the achievement (and so the Special Project), not just the killer.
                if (feat != null && level.getPlayerByUUID(id) instanceof ServerPlayer sp && sp.distanceToSqr(this) < 128 * 128) sp.getAdvancements().award(feat, "killed");
            }
            for (UUID id : fighters) {
                if (killer != null && id.equals(killer.getUUID())) continue;
                if (!(level.getPlayerByUUID(id) instanceof Player p) || p.distanceToSqr(this) > 128 * 128) continue;
                p.getInventory().placeItemBackInInventory(new ItemStack(ModItems.SANDWALKER_CHARM.get()));
                p.getInventory().placeItemBackInInventory(new ItemStack(ModItems.ELDER_WORM_TOOTH.get(), 2));
            }
        }
        super.die(source);
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        boss.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        boss.removePlayer(player);
    }

    // ---------------------------------------------------------------- spawning

    /** Brings a worm up from deep under {@code near}, about 40 blocks off, aimed at nothing yet. */
    @Nullable
    public static ElderWormEntity summon(ServerLevel level, BlockPos near) {
        ElderWormEntity worm = ModEntities.ELDER_WORM.get().create(level);
        if (worm == null) return null;
        double a = level.random.nextDouble() * Math.PI * 2;
        double x = near.getX() + 0.5 + Math.cos(a) * 40, z = near.getZ() + 0.5 + Math.sin(a) * 40;
        worm.moveTo(x, worm.surface(x, z) - 20, z, 0, 0);
        level.addFreshEntity(worm);
        return worm;
    }

    /** Test and screenshot helper: freeze it mid-breach with its jaws open. */
    public void pose() {
        setState(State.STUNNED);
        stateTicks = -1_000_000;
    }
}
