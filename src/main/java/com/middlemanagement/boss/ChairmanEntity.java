package com.middlemanagement.boss;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.registry.ModEntities;
import com.middlemanagement.util.Days;
import com.middlemanagement.worldgen.TowerData;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.Vindicator;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The Chairman: an executive from another branch world, come for a hostile takeover of a branch that's grown too big
 * (a staff member at Level {@link #LEVEL} or more). The late boss before Brian. 600 health, a cane that hits hard,
 * {@link #DETAIL} Rival Security at his side, and {@link #DETAIL} more at half health. Every {@link #DECISION_TICKS}
 * the board makes a decision: he yanks his target to him, weakens everyone near, or steps up behind them.
 * Comes to each branch at most once a real week. Drops the Chairman's Signet.
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public class ChairmanEntity extends Monster {
    public static final float MAX_HEALTH = 600;
    public static final int DETAIL = 4, DECISION_TICKS = 160, LEVEL = 10;
    static final int CHECK_TICKS = 1200, ODDS = 8;
    private final ServerBossEvent boss = new ServerBossEvent(Component.translatable("entity.middlemanagement.chairman"),
            BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.NOTCHED_10);
    private boolean reinforced, arrived;

    public ChairmanEntity(EntityType<? extends ChairmanEntity> type, Level level) {
        super(type, level);
        xpReward = 300;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, MAX_HEALTH)
                .add(Attributes.ATTACK_DAMAGE, 16.0)
                .add(Attributes.ARMOR, 16.0)
                .add(Attributes.ARMOR_TOUGHNESS, 8.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.8)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.FOLLOW_RANGE, 48.0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.1, true));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 16.0F));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    protected void populateDefaultEquipmentSlots(net.minecraft.util.RandomSource random, DifficultyInstance difficulty) {
        setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.GOLDEN_SWORD));   // shortcut: a golden sword stands in for his cane
    }

    /** Brings in {@link #DETAIL} Rival Security round him. */
    public int callSecurity(ServerLevel level) {
        int n = 0;
        for (int i = 0; i < DETAIL; i++) {
            Vindicator guard = EntityType.VINDICATOR.create(level);
            if (guard == null) continue;
            double a = Math.PI * 2 * i / DETAIL;
            double x = getX() + Math.cos(a) * 3, z = getZ() + Math.sin(a) * 3;
            guard.moveTo(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(x), (int) Math.floor(z)), z, getYRot(), 0);
            guard.setCustomName(Component.translatable("middlemanagement.chairman.security"));
            guard.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_AXE));
            guard.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
            guard.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
            guard.setPersistenceRequired();
            if (getTarget() != null) guard.setTarget(getTarget());
            level.addFreshEntity(guard);
            n++;
        }
        return n;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        if (!arrived) {
            arrived = true;
            populateDefaultEquipmentSlots(random, level.getCurrentDifficultyAt(blockPosition()));
            callSecurity(level);
        }
        float frac = getHealth() / getMaxHealth();
        boss.setProgress(frac);
        if (!reinforced && frac <= 0.5F) {
            reinforced = true;
            callSecurity(level);
            addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 20 * 60 * 10, 1));
            announce(level, "middlemanagement.chairman.half");
        }
        LivingEntity target = getTarget();
        if (target != null && tickCount % DECISION_TICKS == 0) decide(level, target);
    }

    /** The board's decision. */
    void decide(ServerLevel level, LivingEntity target) {
        switch (random.nextInt(3)) {
            case 0 -> {   // "We'd like a word." The target is pulled to him.
                Vec3 pull = position().subtract(target.position()).normalize().scale(1.6).add(0, 0.5, 0);
                target.setDeltaMovement(pull);
                target.hurtMarked = true;
                level.playSound(null, blockPosition(), SoundEvents.EVOKER_CAST_SPELL, SoundSource.HOSTILE, 1.5F, 0.8F);
            }
            case 1 -> {   // Restructuring: everyone near is weakened.
                for (Player p : level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(12))) {
                    p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 1));
                    p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 0));
                }
                level.playSound(null, blockPosition(), SoundEvents.EVOKER_PREPARE_WOLOLO, SoundSource.HOSTILE, 1.5F, 0.7F);
            }
            default -> {  // He steps up behind them.
                Vec3 behind = target.position().subtract(target.getLookAngle().multiply(2, 0, 2));
                teleportTo(behind.x, target.getY(), behind.z);
                level.playSound(null, blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 1.0F, 0.6F);
            }
        }
    }

    void announce(ServerLevel level, String key) {
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(64))) {
            p.sendSystemMessage(Component.translatable(key).withStyle(ChatFormatting.GOLD));
        }
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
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

    @Override
    public void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("reinforced", reinforced);
        tag.putBoolean("arrived", arrived);
    }

    @Override
    public void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        reinforced = tag.getBoolean("reinforced");
        arrived = tag.getBoolean("arrived");
    }

    // ---------------------------------------------------------------- arrival

    @SubscribeEvent
    static void onTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % CHECK_TICKS != 571) return;
        for (ServerLevel level : event.getServer().getAllLevels()) {
            for (TowerData.Tower tower : TowerData.get(level).towers().values()) {
                if (tower.highestLevel() < LEVEL || tower.projectProgress.getOrDefault("chairman_week", -1) == (int) Days.realWeek()) continue;
                BlockPos c = tower.center();
                Player near = level.getNearestPlayer(c.getX(), c.getY(), c.getZ(), 64, false);
                if (near == null || near.isCreative() || level.random.nextInt(ODDS) != 0) continue;
                tower.projectProgress.put("chairman_week", (int) Days.realWeek());
                TowerData.get(level).setDirty();
                arrive(level, c.offset(0, 0, -28));
            }
        }
    }

    /** The Chairman lands at {@code near} (on the ground there) with his security detail. */
    public static ChairmanEntity arrive(ServerLevel level, BlockPos near) {
        ChairmanEntity chairman = ModEntities.CHAIRMAN.get().create(level);
        if (chairman == null) return null;
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, near.getX(), near.getZ());
        chairman.moveTo(near.getX() + 0.5, y, near.getZ() + 0.5, 180, 0);
        level.addFreshEntity(chairman);
        chairman.announce(level, "middlemanagement.chairman.arrives");
        level.playSound(null, near, SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 4.0F, 0.9F);
        return chairman;
    }
}
