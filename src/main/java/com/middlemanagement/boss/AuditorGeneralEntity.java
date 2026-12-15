package com.middlemanagement.boss;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.registry.ModEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.List;

/**
 * The Auditor General: called by filing a Falsified Expense Report at a desk computer. Everyone hired within
 * {@link #SUMMONS} blocks of the desk is taken up to Floor 13, a yellow room built above the desk just under the build limit,
 * with a maze of filing walls that rearranges at two-thirds and one-third health (and brings Red Tape with it).
 * Every {@link #FREEZE_TICKS} he freezes the hotbar slot each player is holding: they can't select it for
 * {@link #FREEZE_LENGTH} ticks. Items are never taken. Win or lose, the room is torn down and everyone is sent back.
 * Everyone who fought gets Audit Clearance on their keycard: 5% off the company store, for good.
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public class AuditorGeneralEntity extends Monster {
    public static final float MAX_HEALTH = 450;
    public static final int R = 11, HEIGHT = 5, SUMMONS = 12, FREEZE_TICKS = 200, FREEZE_LENGTH = 160, ABANDON_TICKS = 600;
    public static final int REPORT_LEVEL = 6;
    public static final String CLEARANCE = "audit_clearance", FROZEN = "mmFrozenSlot", FROZEN_UNTIL = "mmFrozenUntil";
    private static final BlockState WALL = Blocks.YELLOW_TERRACOTTA.defaultBlockState(), FLOOR = Blocks.BROWN_WOOL.defaultBlockState(),
            CEILING = Blocks.SMOOTH_STONE.defaultBlockState(), LIGHT = Blocks.SEA_LANTERN.defaultBlockState(), FILING = Blocks.BIRCH_PLANKS.defaultBlockState();
    private final ServerBossEvent boss = new ServerBossEvent(Component.translatable("entity.middlemanagement.auditor_general"),
            BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_6);
    private BlockPos centre, home;
    private int phase, lonely;

    public AuditorGeneralEntity(EntityType<? extends AuditorGeneralEntity> type, Level level) {
        super(type, level);
        xpReward = 250;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, MAX_HEALTH)
                .add(Attributes.ATTACK_DAMAGE, 12.0)
                .add(Attributes.ARMOR, 12.0)
                .add(Attributes.ARMOR_TOUGHNESS, 6.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.7)
                .add(Attributes.MOVEMENT_SPEED, 0.32)
                .add(Attributes.FOLLOW_RANGE, 32.0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.1, true));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 16.0F));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    // ---------------------------------------------------------------- the summons

    /** Files the report: builds Floor 13 above {@code desk}, takes the staff within {@link #SUMMONS} there, and the Auditor General with them. */
    public static AuditorGeneralEntity summon(ServerLevel level, BlockPos desk) {
        BlockPos c = new BlockPos(desk.getX(), floor13(level), desk.getZ());
        AuditorGeneralEntity auditor = ModEntities.AUDITOR_GENERAL.get().create(level);
        if (auditor == null) return null;
        auditor.centre = c;
        auditor.home = desk.above();
        buildRoom(level, c);
        auditor.reshuffle(level);
        auditor.moveTo(c.getX() + 0.5, c.getY() + 1, c.getZ() - R + 2.5, 0, 0);
        level.addFreshEntity(auditor);
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, new AABB(desk).inflate(SUMMONS))) {
            if (!CareerService.get(p).hired || p.isSpectator()) continue;
            p.teleportTo(c.getX() + 0.5, c.getY() + 1, c.getZ() + R - 1.5);
            p.sendSystemMessage(Component.translatable("middlemanagement.auditor_general.summons").withStyle(ChatFormatting.RED));
        }
        level.playSound(null, c, SoundEvents.ELDER_GUARDIAN_CURSE, SoundSource.HOSTILE, 1.5F, 0.6F);
        return auditor;
    }

    /** A Falsified Expense Report used on a desk computer. Returns true if the report was handled (filed or refused). */
    public static boolean file(ServerPlayer player, BlockPos desk) {
        if (!player.getMainHandItem().is(com.middlemanagement.registry.ModItems.FALSIFIED_EXPENSE_REPORT.get())) return false;
        ServerLevel level = player.serverLevel();
        CareerData data = CareerService.get(player);
        String refused = !data.hired || data.level < REPORT_LEVEL ? "middlemanagement.auditor_general.too_junior"
                : !level.getEntitiesOfClass(AuditorGeneralEntity.class, new AABB(desk.getX(), floor13(level) - 4, desk.getZ(), desk.getX() + 1, floor13(level) + HEIGHT + 4, desk.getZ() + 1).inflate(R * 3, 0, R * 3)).isEmpty() ? "middlemanagement.auditor_general.busy"
                : null;
        if (refused != null) {
            player.displayClientMessage(Component.translatable(refused, REPORT_LEVEL).withStyle(ChatFormatting.RED), true);
            return true;
        }
        if (!player.getAbilities().instabuild) player.getMainHandItem().shrink(1);
        summon(level, desk);
        return true;
    }

    /** Floor 13 sits just under the build limit, so it never cuts into a tower or a player's build (it is cleared afterwards). */
    public static int floor13(ServerLevel level) {
        return level.getMaxBuildHeight() - HEIGHT - 8;
    }

    static void buildRoom(ServerLevel level, BlockPos c) {
        for (int x = -R; x <= R; x++) {
            for (int z = -R; z <= R; z++) {
                boolean edge = Math.abs(x) == R || Math.abs(z) == R;
                level.setBlock(c.offset(x, 0, z), FLOOR, 2);
                level.setBlock(c.offset(x, HEIGHT, z), (x % 4 == 0 && z % 4 == 0 && !edge) ? LIGHT : CEILING, 2);
                for (int y = 1; y < HEIGHT; y++) level.setBlock(c.offset(x, y, z), edge ? WALL : Blocks.AIR.defaultBlockState(), 2);
            }
        }
    }

    /** Clears the old filing walls and stands up new ones: short runs on a 4-block grid, never across the doorways at the ends. */
    void reshuffle(ServerLevel level) {
        if (centre == null) return;
        for (int x = -R + 1; x < R; x++) {
            for (int z = -R + 1; z < R; z++) {
                for (int y = 1; y < HEIGHT; y++) {
                    if (level.getBlockState(centre.offset(x, y, z)).is(Blocks.BIRCH_PLANKS)) level.setBlock(centre.offset(x, y, z), Blocks.AIR.defaultBlockState(), 2);
                }
            }
        }
        for (int gx = -R + 3; gx < R - 2; gx += 4) {
            for (int gz = -R + 4; gz < R - 3; gz += 4) {
                if (random.nextInt(3) == 0) continue;
                boolean alongX = random.nextBoolean();
                for (int i = -2; i <= 2; i++) {
                    for (int y = 1; y < HEIGHT; y++) {
                        BlockPos p = centre.offset(gx + (alongX ? i : 0), y, gz + (alongX ? 0 : i));
                        if (level.getBlockState(p).isAir() && level.getEntitiesOfClass(LivingEntity.class, new AABB(p)).isEmpty()) level.setBlock(p, FILING, 2);
                    }
                }
            }
        }
    }

    /** True if {@code pos} is inside this audit's room. */
    boolean inRoom(BlockPos pos) {
        return centre != null && Math.abs(pos.getX() - centre.getX()) < R && Math.abs(pos.getZ() - centre.getZ()) < R
                && pos.getY() > centre.getY() - 2 && pos.getY() < centre.getY() + HEIGHT + 2;
    }

    List<ServerPlayer> inRoom(ServerLevel level) {
        if (centre == null) return List.of();
        return level.getEntitiesOfClass(ServerPlayer.class, new AABB(centre).inflate(R, HEIGHT + 2, R), p -> inRoom(p.blockPosition()));
    }

    // ---------------------------------------------------------------- the fight

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        float frac = getHealth() / getMaxHealth();
        boss.setProgress(frac);
        int now = frac <= 1F / 3 ? 2 : frac <= 2F / 3 ? 1 : 0;
        if (now > phase) {
            phase = now;
            reshuffle(level);
            redTape(level, 2 * phase);
            announce(level, "middlemanagement.auditor_general.phase" + phase);
        }
        List<ServerPlayer> staff = inRoom(level);
        if (tickCount % FREEZE_TICKS == 0) {
            for (ServerPlayer p : staff) freeze(p, level.getGameTime());
        }
        LivingEntity target = getTarget();
        if (target != null && tickCount % 100 == 50 && distanceToSqr(target) > 64) {   // he finds you in the stacks
            teleportTo(target.getX() + random.nextInt(3) - 1, target.getY(), target.getZ() + random.nextInt(3) - 1);
            level.playSound(null, blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.HOSTILE, 2.0F, 0.5F);
        }
        if (centre != null && tickCount > 40) {
            lonely = staff.isEmpty() ? lonely + 1 : 0;
            if (lonely > ABANDON_TICKS) {   // everyone left or died: the audit is adjourned
                announce(level, "middlemanagement.auditor_general.adjourned");
                close(level);
                discard();
            }
        }
    }

    /** Freezes the slot {@code player} is holding: the next {@link #FREEZE_LENGTH} ticks they can't select it. */
    public static void freeze(ServerPlayer player, long now) {
        player.getPersistentData().putInt(FROZEN, player.getInventory().selected);
        player.getPersistentData().putLong(FROZEN_UNTIL, now + FREEZE_LENGTH);
        player.displayClientMessage(Component.translatable("middlemanagement.auditor_general.frozen").withStyle(ChatFormatting.RED), true);
        nudge(player);
    }

    static void nudge(ServerPlayer player) {
        int slot = (player.getInventory().selected + 1) % 9;
        player.getInventory().selected = slot;
        player.connection.send(new ClientboundSetCarriedItemPacket(slot));
    }

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !p.getPersistentData().contains(FROZEN_UNTIL)) return;
        CompoundTag tag = p.getPersistentData();
        if (p.level().getGameTime() >= tag.getLong(FROZEN_UNTIL)) {
            tag.remove(FROZEN);
            tag.remove(FROZEN_UNTIL);
        } else if (p.getInventory().selected == tag.getInt(FROZEN)) {
            nudge(p);
        }
    }

    void redTape(ServerLevel level, int n) {
        for (int i = 0; i < n; i++) {
            Vex vex = EntityType.VEX.create(level);
            if (vex == null) continue;
            vex.moveTo(getX(), getY() + 2, getZ(), 0, 0);
            vex.setCustomName(Component.translatable("middlemanagement.auditor_general.red_tape"));
            vex.setLimitedLife(20 * 60);
            if (getTarget() != null) vex.setTarget(getTarget());
            level.addFreshEntity(vex);
        }
    }

    @Override
    public void die(DamageSource source) {
        if (level() instanceof ServerLevel level) {
            for (ServerPlayer p : inRoom(level)) {
                CareerData data = CareerService.get(p);
                if (!data.extras.getBoolean(CLEARANCE)) {
                    data.extras.putBoolean(CLEARANCE, true);
                    p.sendSystemMessage(Component.translatable("middlemanagement.auditor_general.cleared").withStyle(ChatFormatting.GOLD));
                    CareerService.sync(p);
                }
            }
            close(level);
        }
        super.die(source);
    }

    /** Sends everyone in the room home and takes the room down. */
    void close(ServerLevel level) {
        if (centre == null) return;
        BlockPos back = home != null ? home : level.getSharedSpawnPos();
        for (ServerPlayer p : inRoom(level)) {
            p.teleportTo(back.getX() + 0.5, back.getY(), back.getZ() + 0.5);
            p.resetFallDistance();
        }
        for (Vex vex : level.getEntitiesOfClass(Vex.class, new AABB(centre).inflate(R + 4, HEIGHT + 4, R + 4))) vex.discard();
        for (BlockPos p : BlockPos.betweenClosed(centre.offset(-R, 0, -R), centre.offset(R, HEIGHT, R))) {
            level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
        }
        centre = null;
    }

    /** Audit Clearance: 5% off the company store, for good. */
    public static long cleared(CareerData data, long price) {
        return data.extras.getBoolean(CLEARANCE) ? price - price / 20 : price;
    }

    void announce(ServerLevel level, String key) {
        for (ServerPlayer p : inRoom(level)) p.sendSystemMessage(Component.translatable(key).withStyle(ChatFormatting.RED));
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
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("phase", phase);
        if (centre != null) tag.put("centre", NbtUtils.writeBlockPos(centre));
        if (home != null) tag.put("home", NbtUtils.writeBlockPos(home));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        phase = tag.getInt("phase");
        centre = NbtUtils.readBlockPos(tag, "centre").orElse(null);
        home = NbtUtils.readBlockPos(tag, "home").orElse(null);
    }
}
