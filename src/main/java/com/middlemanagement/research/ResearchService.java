package com.middlemanagement.research;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerLevels;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.gear.CompanyArmor;
import com.middlemanagement.gear.GearItems;
import com.middlemanagement.gear.Module;
import com.middlemanagement.network.Net;
import com.middlemanagement.network.OpenScreenPayload;
import com.middlemanagement.registry.ModEntities;
import com.middlemanagement.util.ItemMatch;
import com.middlemanagement.worldgen.TowerData;
import com.middlemanagement.worldgen.TowerService;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.List;

/**
 * The prototype program: five field tests, each unlocking at a level and each paying out a Synergy piece or module.
 * <ol>
 *   <li>Level 4: wear four pieces of company armor. Synergy Boots + Golden Parachute.</li>
 *   <li>Level 5: defeat 30 hostile creatures in the Synergy Boots. Synergy Leggings + Fast Track.</li>
 *   <li>Level 6: bring an Echo Shard and a Heart of the Sea. Synergy Helmet + Night Shift.</li>
 *   <li>Level 8: defeat an Elder Guardian wearing three Synergy pieces. Synergy Chestplate + Hazard Pay.</li>
 *   <li>Level 10: defeat the Wither in the full suit. Executive Flight.</li>
 *   <li>Level 10: bring a Hostile Takeover and a Mother Goop. Pike works the goop into the blade: +15 damage, and
 *       from then on you can do it yourself in an anvil for any other one.</li>
 * </ol>
 * Boss steps count for every employee on that step within 48 blocks, so a team can go together. After the boots,
 * spare modules and replacement pieces are for sale at the R&amp;D table.
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class ResearchService {
    public static final int STEPS = 6;
    public static final int[] GATE = {4, 5, 6, 8, 10, 10};
    public static final int KILLS = 30;
    public static final int CO_OP_RANGE = 48;
    /** Spare modules cost this many task pays at your level; a replacement piece costs one. */
    public static final int MODULE_TASK_PAYS = 3, REISSUE_TASK_PAYS = 1;
    /** Where Dr. Pike stands, relative to the tower origin: the cafeteria, by the east tables. */
    public static final BlockPos POST = new BlockPos(14, 1, 23);
    public static final float POST_YAW = 90.0F;   // facing west, toward the tables
    private static final double REACH_SQR = 10 * 10;

    public static final String STEP = "rdStep", KILLS_KEY = "rdKills", READY = "rdReady";
    public static final String CLAIM = "research_claim", BUY = "research_buy", REISSUE = "research_reissue";

    private ResearchService() {}

    // ---------------------------------------------------------------- state (shared with the client screen)

    /** Steps finished, 0 to 5. */
    public static int done(CareerData d) {
        return Math.max(0, Math.min(STEPS, d.extras.getInt(STEP)));
    }

    /** Progress toward the current step's objective, and how much it needs. */
    public static int[] progress(CareerData d, Player player) {
        int done = done(d);
        return switch (done) {
            case 0 -> new int[]{CompanyArmor.companyPiecesWorn(player), 4};
            case 1 -> new int[]{Math.min(KILLS, d.extras.getInt(KILLS_KEY)), KILLS};
            case 2 -> new int[]{(has(player, Items.ECHO_SHARD) ? 1 : 0) + (has(player, Items.HEART_OF_THE_SEA) ? 1 : 0), 2};
            case 3, 4 -> new int[]{d.extras.getBoolean(READY) ? 1 : 0, 1};
            case 5 -> new int[]{(unmotheredBlade(player) != null ? 1 : 0) + (has(player, com.middlemanagement.places.AfterHours.MOTHER_GOOP.get()) ? 1 : 0), 2};
            default -> new int[]{0, 0};
        };
    }

    public static boolean unlocked(CareerData d) {
        int done = done(d);
        return done < STEPS && d.hired && d.level >= GATE[done];
    }

    public static boolean ready(CareerData d, Player player) {
        if (!unlocked(d)) return false;
        int[] p = progress(d, player);
        return p[0] >= p[1];
    }

    /** The piece that goes in {@code slot} has been earned. */
    public static boolean earned(CareerData d, EquipmentSlot slot) {
        int done = done(d);
        return switch (slot) {
            case FEET -> done >= 1;
            case LEGS -> done >= 2;
            case HEAD -> done >= 3;
            case CHEST -> done >= 4;
            default -> false;
        };
    }

    /** Spare modules R&amp;D will sell: any module for a piece you've earned, except Executive Flight. */
    public static boolean forSale(CareerData d, Module m) {
        return m != Module.EXECUTIVE_FLIGHT && earned(d, m.slot);
    }

    public static long modulePrice(int level) {
        return MODULE_TASK_PAYS * CareerLevels.taskPay(Math.max(level, CareerLevels.CREDITS_LEVEL));
    }

    public static long reissuePrice(int level) {
        return REISSUE_TASK_PAYS * CareerLevels.taskPay(Math.max(level, CareerLevels.CREDITS_LEVEL));
    }

    /** A Hostile Takeover in the inventory that hasn't had Mother Goop yet (held first), or null. */
    @org.jetbrains.annotations.Nullable
    static ItemStack unmotheredBlade(Player player) {
        ItemStack held = player.getMainHandItem();
        if (held.getItem() instanceof com.middlemanagement.gear.HostileTakeover && !com.middlemanagement.gear.HostileTakeover.mothered(held)) return held;
        for (ItemStack s : player.getInventory().items) {
            if (s.getItem() instanceof com.middlemanagement.gear.HostileTakeover && !com.middlemanagement.gear.HostileTakeover.mothered(s)) return s;
        }
        return null;
    }

    private static boolean has(Player player, net.minecraft.world.item.Item item) {
        return ItemMatch.count(player, net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).toString()) > 0;
    }

    // ---------------------------------------------------------------- talking to Dr. Pike

    public static void open(ServerPlayer player, ResearcherEntity researcher) {
        CareerService.sync(player);
        Net.send(player, new OpenScreenPayload(OpenScreenPayload.RESEARCH, new BlockPos(researcher.getId(), 0, 0)));
    }

    private static boolean nearResearcher(ServerPlayer player) {
        return !player.level().getEntitiesOfClass(ResearcherEntity.class, player.getBoundingBox().inflate(10),
                e -> e.distanceToSqr(player) <= REACH_SQR).isEmpty();
    }

    public static boolean isResearchAction(String action) {
        return action.startsWith("research_");
    }

    public static void act(ServerPlayer player, String action, String arg) {
        if (!nearResearcher(player)) return;
        switch (action) {
            case CLAIM -> claim(player);
            case BottomDrawer.CLAIM -> BottomDrawer.claim(player);
            case BUY -> buy(player, Module.byId(arg));
            case REISSUE -> reissue(player, arg);
            default -> { }
        }
    }

    public static void claim(ServerPlayer player) {
        CareerData d = CareerService.get(player);
        if (!ready(d, player)) return;
        int done = done(d);
        if (done == 2) {
            ItemMatch.remove(player, "minecraft:echo_shard", 1);
            ItemMatch.remove(player, "minecraft:heart_of_the_sea", 1);
        }
        if (done == 5) {
            ItemStack blade = unmotheredBlade(player);
            if (blade == null) return;
            ItemMatch.remove(player, "middlemanagement:mother_goop", 1);
            com.middlemanagement.gear.HostileTakeover.mother(blade);
        }
        switch (done) {
            case 0 -> {
                // The first piece comes with the station that infuses, fits and fuels the suit.
                reward(player, GearItems.SYNERGY_BOOTS.get(), Module.GOLDEN_PARACHUTE);
                ItemMatch.give(player, new ItemStack(com.middlemanagement.registry.ModItems.ARMOR_STATION.get()), 1);
            }
            case 1 -> reward(player, GearItems.SYNERGY_LEGGINGS.get(), Module.FAST_TRACK);
            case 2 -> reward(player, GearItems.SYNERGY_HELMET.get(), Module.NIGHT_SHIFT);
            case 3 -> reward(player, GearItems.SYNERGY_CHESTPLATE.get(), Module.HAZARD_PAY);
            case 4 -> reward(player, null, Module.EXECUTIVE_FLIGHT);
            case 5 -> { }   // the reward is the blade itself
            default -> { }
        }
        d.extras.putInt(STEP, done + 1);
        d.extras.remove(KILLS_KEY);
        d.extras.remove(READY);
        player.sendSystemMessage(Component.translatable("middlemanagement.research.step_done", done + 1, STEPS).withStyle(ChatFormatting.AQUA));
        player.level().playSound(null, player.blockPosition(), SoundEvents.SMITHING_TABLE_USE, SoundSource.PLAYERS, 0.8F, 1.0F);
        CareerService.sync(player);
    }

    private static void reward(ServerPlayer player, net.minecraft.world.item.Item piece, Module module) {
        if (piece != null) {
            // Delivered fully charged, so the first module works straight away.
            ItemStack stack = new ItemStack(piece);
            com.middlemanagement.gear.SuitPower.setCharge(stack, com.middlemanagement.gear.SuitPower.PIECE_CAPACITY);
            ItemMatch.give(player, stack, 1);
        }
        ItemMatch.give(player, new ItemStack(GearItems.module(module)), 1);
    }

    private static void buy(ServerPlayer player, Module m) {
        CareerData d = CareerService.get(player);
        if (m == null || !forSale(d, m) || d.level < CareerLevels.CREDITS_LEVEL) return;
        long price = com.middlemanagement.department.DepartmentService.modulePrice(d, modulePrice(d.level));
        if (d.credits < price) {
            player.displayClientMessage(Component.translatable("middlemanagement.research.too_poor").withStyle(ChatFormatting.RED), true);
            return;
        }
        d.credits -= price;
        ItemMatch.give(player, new ItemStack(GearItems.module(m)), 1);
        CareerService.sync(player);
    }

    private static void reissue(ServerPlayer player, String slotName) {
        CareerData d = CareerService.get(player);
        EquipmentSlot slot;
        try {
            slot = EquipmentSlot.byName(slotName);
        } catch (IllegalArgumentException e) {
            return;
        }
        if (!earned(d, slot) || d.level < CareerLevels.CREDITS_LEVEL) return;
        long price = reissuePrice(d.level);
        if (d.credits < price) {
            player.displayClientMessage(Component.translatable("middlemanagement.research.too_poor").withStyle(ChatFormatting.RED), true);
            return;
        }
        d.credits -= price;
        ItemMatch.give(player, CompanyArmor.piece(CompanyArmor.Line.SYNERGY, slot), 1);
        CareerService.sync(player);
    }

    // ---------------------------------------------------------------- field tests

    @SubscribeEvent
    static void onDeath(LivingDeathEvent event) {
        LivingEntity victim = event.getEntity();
        if (!(victim.level() instanceof ServerLevel level)) return;
        if (event.getSource().getEntity() instanceof ServerPlayer killer && victim instanceof Enemy
                && !(victim instanceof com.middlemanagement.ending.LivingGoopEntity) && !com.middlemanagement.goopified.Goopified.summoned(victim)) {
            CareerData d = CareerService.get(killer);
            if (unlocked(d) && done(d) == 1 && killer.getItemBySlot(EquipmentSlot.FEET).is(GearItems.SYNERGY_BOOTS.get())) {
                int kills = Math.min(KILLS, d.extras.getInt(KILLS_KEY) + 1);
                d.extras.putInt(KILLS_KEY, kills);
                if (kills == KILLS) objectiveMet(killer);
                else if (kills % 5 == 0) killer.displayClientMessage(Component.translatable("middlemanagement.research.kills", kills, KILLS)
                        .withStyle(ChatFormatting.AQUA), true);
                CareerService.sync(killer);
            }
        }
        boolean elder = victim.getType() == EntityType.ELDER_GUARDIAN;
        boolean wither = victim.getType() == EntityType.WITHER;
        if (!elder && !wither) return;
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, victim.getBoundingBox().inflate(CO_OP_RANGE))) {
            CareerData d = CareerService.get(p);
            if (!unlocked(d) || d.extras.getBoolean(READY)) continue;
            int worn = CompanyArmor.synergyPiecesWorn(p);
            if ((elder && done(d) == 3 && worn >= 3) || (wither && done(d) == 4 && worn >= 4)) {
                d.extras.putBoolean(READY, true);
                objectiveMet(p);
                CareerService.sync(p);
            }
        }
    }

    private static void objectiveMet(ServerPlayer player) {
        player.sendSystemMessage(Component.translatable("middlemanagement.research.objective_met").withStyle(ChatFormatting.AQUA));
        player.level().playSound(null, player.blockPosition(), SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.PLAYERS, 0.8F, 1.4F);
    }

    // ---------------------------------------------------------------- staffing

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 200 != 100) return;
        for (ServerLevel level : event.getServer().getAllLevels()) {
            for (TowerData.Tower tower : TowerService.towers(level)) staff(level, tower);
        }
    }

    /** Makes sure the tower has its researcher. */
    public static void staff(ServerLevel level, TowerData.Tower tower) {
        BlockPos at = tower.origin.offset(com.middlemanagement.department.AnnexService.pikePost(tower));
        if (!level.isLoaded(at) || tower.builtFloors < 1) return;
        if (level.getNearestPlayer(at.getX(), at.getY(), at.getZ(), 96, false) == null) return;
        List<ResearcherEntity> staff = level.getEntitiesOfClass(ResearcherEntity.class, new AABB(tower.center()).inflate(64),
                r -> tower.origin.equals(r.towerOrigin()));
        if (!staff.isEmpty()) {
            // Round 18: once the R&D Annex opens, he moves into his new lab.
            float yaw = com.middlemanagement.department.AnnexService.pikeYaw(tower);
            for (ResearcherEntity r : staff) {
                if (!at.equals(r.home())) r.assign(tower.origin, at, yaw);
            }
            return;
        }
        spawn(level, tower);
    }

    /** Puts a researcher at the tower's cafeteria post. */
    public static ResearcherEntity spawn(ServerLevel level, TowerData.Tower tower) {
        BlockPos at = tower.origin.offset(com.middlemanagement.department.AnnexService.pikePost(tower));
        float POST_YAW = com.middlemanagement.department.AnnexService.pikeYaw(tower);
        ResearcherEntity r = ModEntities.RESEARCHER.get().create(level);
        if (r == null) return null;
        r.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, POST_YAW, 0);
        r.setYHeadRot(POST_YAW);
        r.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.EVENT, null);
        r.assign(tower.origin, at, POST_YAW);
        level.addFreshEntity(r);
        return r;
    }
}
