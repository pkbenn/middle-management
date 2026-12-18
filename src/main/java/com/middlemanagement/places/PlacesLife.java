package com.middlemanagement.places;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerLevels;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.goopified.GoopifiedMob;
import com.middlemanagement.life.LostInternEntity;
import com.middlemanagement.registry.ModEntities;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Who turns up in the two places, and what the Home Office pays for its own old bonds.
 * <ul>
 * <li>Overtime: a Night Custodian somewhere on your floor now and then, Lost Interns who need walking out, and the
 * things from the dark rooms (Grinners where the lights are out, packs of Strays out in the open, Team Builders in the
 * offices, and goopified staff). Break rooms stay clear.</li>
 * <li>Home: goopified staff wandering the ash, hostile on sight (they're tagged {@link #HOME_TAG}).</li>
 * </ul>
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class PlacesLife {
    /** Goop at Home doesn't wait to be provoked. */
    public static final String HOME_TAG = "middlemanagement_home";
    public static final int INTERVAL = 200, BOND_PAY = 3, WEEKLY_BONDS = 8, FRONT_REACH = 24;

    private PlacesLife() {}

    /** Most of a player's health one monster may take in one hit in the Overtime: at least four hits from full, never a one-shot. */
    public static final float OVERTIME_HIT_CAP = 0.3F;

    @SubscribeEvent
    static void onOvertimeHit(LivingDamageEvent.Pre event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            event.setNewDamage(overtimeHit(player.level().dimension(), event.getSource().getEntity(), event.getNewDamage(), player.getMaxHealth()));
        }
    }

    /** The damage a player really takes from one hit: monsters in the Overtime can't take more than {@link #OVERTIME_HIT_CAP}. */
    public static float overtimeHit(net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dim, @Nullable net.minecraft.world.entity.Entity attacker, float damage, float maxHealth) {
        if (!dim.equals(Places.OVERTIME) || !(attacker instanceof Mob)) return damage;
        return Math.min(damage, maxHealth * OVERTIME_HIT_CAP);
    }

    @SubscribeEvent
    static void onTick(ServerTickEvent.Post event) {
        int t = event.getServer().getTickCount();
        if (t % INTERVAL != 53) return;
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            if (player.isSpectator()) continue;
            ServerLevel level = player.serverLevel();
            if (level.dimension() == Places.OVERTIME) overtime(level, player);
            else if (level.dimension() == Places.HOME) home(level, player);
        }
    }

    private static void overtime(ServerLevel level, ServerPlayer player) {
        var r = player.getRandom();
        overtimeMonsters(level, player);
        if (r.nextInt(3) == 0 && level.getEntitiesOfClass(NightCustodianEntity.class, player.getBoundingBox().inflate(96)).isEmpty()) {
            BlockPos at = roomNear(level, player, 28, 48);
            if (at != null) spawn(level, Places.NIGHT_CUSTODIAN.get(), at, false);
        }
        if (r.nextInt(8) == 0 && level.getEntitiesOfClass(LostInternEntity.class, player.getBoundingBox().inflate(160)).isEmpty()) {
            BlockPos at = roomNear(level, player, 20, 40);
            if (at != null) {
                LostInternEntity intern = ModEntities.LOST_INTERN.get().create(level);
                if (intern != null) {
                    intern.setVariant(r.nextInt(LostInternEntity.VARIANTS));
                    intern.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, r.nextFloat() * 360, 0);
                    level.addFreshEntity(intern);
                }
            }
        }
    }

    /** Monsters the Overtime keeps near each player, at most. */
    public static final int OVERTIME_CROWD = 6;

    /** Something from the dark rooms, now and then: what turns up depends on where you are. */
    private static void overtimeMonsters(ServerLevel level, ServerPlayer player) {
        var r = player.getRandom();
        if (r.nextInt(2) != 0) return;
        if (level.getEntitiesOfClass(net.minecraft.world.entity.monster.Monster.class, player.getBoundingBox().inflate(48),
                m -> !(m instanceof NightCustodianEntity)).size() >= OVERTIME_CROWD) return;
        BlockPos at = roomNear(level, player, 18, 40);
        if (at == null || Overtime.breakRoom(Math.floorDiv(at.getX(), Overtime.CELL), Math.floorDiv(at.getZ(), Overtime.CELL))) return;
        boolean dark = level.getMaxLocalRawBrightness(at) <= GrinnerEntity.DARK;
        Overtime.Zone zone = Overtime.zone(at.getX(), at.getZ());
        if (dark && r.nextInt(2) == 0) {
            spawn(level, AfterHours.GRINNER.get(), at, false);
            return;
        }
        switch (zone) {
            case PASTURE, PARKING, HOUSING -> {
                for (int i = 0, n = 2 + r.nextInt(2); i < n; i++) spawn(level, AfterHours.STRAY.get(), at, false);   // a pack
            }
            case OPEN_PLAN, CUBICLES, RECORDS -> {
                boolean party = r.nextInt(3) == 0;
                spawn(level, party ? AfterHours.TEAM_BUILDER.get() : goopified(r), at, !party);   // tagged: hostile on sight
            }
            default -> spawn(level, goopified(r), at, true);
        }
    }

    private static EntityType<? extends Mob> goopified(net.minecraft.util.RandomSource r) {
        return switch (r.nextInt(4)) {
            case 0 -> ModEntities.GOOPIFIED_SKELETON.get();
            case 1 -> ModEntities.GOOPIFIED_SPIDER.get();
            default -> ModEntities.GOOPIFIED_ZOMBIE.get();
        };
    }

    private static void home(ServerLevel level, ServerPlayer player) {
        var r = player.getRandom();
        List<Mob> near = level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(48), m -> m instanceof GoopifiedMob);
        if (near.size() >= 8) return;
        for (int i = 0, n = 1 + r.nextInt(2); i < n; i++) {
            double a = r.nextDouble() * Math.PI * 2, d = 20 + r.nextInt(20);
            int x = (int) (player.getX() + Math.cos(a) * d), z = (int) (player.getZ() + Math.sin(a) * d);
            if (!level.hasChunk(x >> 4, z >> 4)) continue;
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            BlockPos at = new BlockPos(x, y, z);
            if (!level.getFluidState(at.below()).isEmpty() || !Travel.standable(level, at)) continue;
            EntityType<? extends Mob> type = switch (r.nextInt(5)) {
                case 0 -> ModEntities.GOOPIFIED_SKELETON.get();
                case 1 -> ModEntities.GOOPIFIED_SPIDER.get();
                case 2 -> ModEntities.LIVING_GOOP.get();
                default -> ModEntities.GOOPIFIED_ZOMBIE.get();
            };
            boolean front = Math.abs(HomeLandmarks.fromFront(level.getSeed(), x, z)) < FRONT_REACH;
            if (front) type = ModEntities.GOOPIFIED_ZOMBIE.get();
            Mob mob = spawn(level, type, at, true);
            if (front && mob != null) {   // the volunteers, still in their issue kit
                mob.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new net.minecraft.world.item.ItemStack(com.middlemanagement.gear.GearItems.SECURITY_HELMET.get()));
                mob.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new net.minecraft.world.item.ItemStack(com.middlemanagement.gear.GearItems.SECURITY_CHESTPLATE.get()));
                mob.setDropChance(net.minecraft.world.entity.EquipmentSlot.HEAD, 0.05F);
                mob.setDropChance(net.minecraft.world.entity.EquipmentSlot.CHEST, 0.05F);
                mob.setCustomName(net.minecraft.network.chat.Component.translatable("middlemanagement.home.soldier"));
            }
        }
    }

    @Nullable
    private static Mob spawn(ServerLevel level, EntityType<? extends Mob> type, BlockPos at, boolean home) {
        Mob mob = type.create(level);
        if (mob == null) return null;
        mob.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, level.random.nextFloat() * 360, 0);
        if (home) mob.addTag(HOME_TAG);
        level.addFreshEntity(mob);
        return mob;
    }

    /** A clear spot in some room {@code min} to {@code max} blocks from the player, on their floor. */
    @Nullable
    private static BlockPos roomNear(ServerLevel level, ServerPlayer player, int min, int max) {
        var r = player.getRandom();
        for (int tries = 0; tries < 6; tries++) {
            double a = r.nextDouble() * Math.PI * 2, d = min + r.nextInt(max - min);
            int x = Math.floorDiv((int) (player.getX() + Math.cos(a) * d), Overtime.CELL) * Overtime.CELL + 2 + r.nextInt(4);
            int z = Math.floorDiv((int) (player.getZ() + Math.sin(a) * d), Overtime.CELL) * Overtime.CELL + 2 + r.nextInt(4);
            if (!level.hasChunk(x >> 4, z >> 4)) continue;
            for (int y = Overtime.FLOOR - 1; y <= Overtime.FLOOR + 2; y++) {
                BlockPos p = new BlockPos(x, y, z);
                if (Travel.standable(level, p)) return p;
            }
        }
        return null;
    }

    /** A Home Office Bond on the desk computer: three assignments' pay, up to {@link #WEEKLY_BONDS} a week. */
    public static boolean handInBond(ServerPlayer player) {
        ItemStack held = player.getMainHandItem();
        if (!held.is(Places.HOME_OFFICE_BOND.get())) return false;
        CareerData data = CareerService.get(player);
        if (!data.hired) return false;
        long week = com.middlemanagement.util.Days.realWeek();
        if (data.extras.getLong("bondWeek") != week) {
            data.extras.putLong("bondWeek", week);
            data.extras.putInt("bondCount", 0);
        }
        int count = data.extras.getInt("bondCount");
        if (count >= WEEKLY_BONDS) {
            player.sendSystemMessage(Component.translatable("middlemanagement.bond.quota", WEEKLY_BONDS).withStyle(ChatFormatting.YELLOW));
            return true;
        }
        data.extras.putInt("bondCount", count + 1);
        if (!player.getAbilities().instabuild) held.shrink(1);
        long pay = CareerLevels.taskPay(Math.max(CareerLevels.CREDITS_LEVEL, data.level)) * BOND_PAY;
        data.credits += pay;
        CareerService.sync(player);
        player.sendSystemMessage(Component.translatable("middlemanagement.bond.paid", String.format("%,d", pay)).withStyle(ChatFormatting.GREEN));
        player.level().playSound(null, player.blockPosition(), SoundEvents.VILLAGER_WORK_CARTOGRAPHER, SoundSource.PLAYERS, 1.0F, 0.9F);
        return true;
    }
}
