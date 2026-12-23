package com.middlemanagement.client;

import com.middlemanagement.places.LastShareholderEntity;
import com.middlemanagement.places.AfterHours;
import com.middlemanagement.places.Overtime;
import com.middlemanagement.places.Places;
import com.middlemanagement.places.RuinedBranchFeature;
import com.middlemanagement.places.Travel;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.client.screen.DeskScreen;
import com.middlemanagement.client.screen.HiringScreen;
import com.middlemanagement.registry.ModBlocks;
import com.middlemanagement.registry.ModEntities;
import com.middlemanagement.registry.ModItems;
import com.middlemanagement.transit.CargoShipEntity;
import com.middlemanagement.worldgen.TowerData;
import com.middlemanagement.worldgen.TowerLayout;
import com.middlemanagement.worldgen.TowerService;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.slf4j.Logger;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;

/**
 * Screenshot run, for checking the mod without launching the game by hand. Only active when the game is started
 * with -Dmiddlemanagement.screenshots=true (the runScreenshots Gradle task, used by the Screenshots workflow).
 *
 * It creates a flat creative world, builds a tower instantly, parks a cargo ship, lays out every block and item,
 * then flies a spectator camera to a list of spots, saves a screenshot at each, opens a couple of terminal screens,
 * and quits.
 */
@EventBusSubscriber(modid = MiddleManagement.MODID, value = Dist.CLIENT)
public final class ScreenshotDirector {
    private static final Logger LOG = LogUtils.getLogger();
    private static final boolean ENABLED = Boolean.getBoolean("middlemanagement.screenshots");
    private static final int SETTLE_TICKS = 80;
    private static final int TIMEOUT_TICKS = 20 * 60 * 15;

    /**
     * @param eye    camera spot, or null to leave the camera alone (remote view shots)
     * @param before server-thread setup run before the camera moves, or null
     * @param hud    show the HUD even without a screen
     * @param settle ticks to wait before grabbing
     */
    private record Shot(String name, @org.jetbrains.annotations.Nullable Vec3 eye, Vec3 look,
                        Supplier<net.minecraft.client.gui.screens.Screen> screen, int guiScale,
                        @org.jetbrains.annotations.Nullable java.util.function.Consumer<MinecraftServer> before, boolean hud, int settle) {
        Shot(String name, Vec3 eye, Vec3 look, Supplier<net.minecraft.client.gui.screens.Screen> screen, int guiScale) {
            this(name, eye, look, screen, guiScale, null, false, SETTLE_TICKS);
        }

        Shot(String name, Vec3 eye, Vec3 look, Supplier<net.minecraft.client.gui.screens.Screen> screen) {
            this(name, eye, look, screen, 2);
        }
    }

    /** The second player for the locator shots, and where they camp. */
    private static final String GARY = "Gary_from_Sales";
    private static ServerPlayer gary;
    private static int speederId = -1;
    private static int researcherId = -1;
    private static int mayorId = -1;
    private static int traderId = -1;
    private static int employeeId = -1;
    private static BlockPos vendingPos = BlockPos.ZERO;

    private static int stage;
    private static int wait;
    private static int index;
    private static int ticks;
    private static BlockPos origin = BlockPos.ZERO;
    private static final AtomicBoolean READY = new AtomicBoolean();
    private static List<Shot> shots = List.of();

    private ScreenshotDirector() {}

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        if (!ENABLED) return;
        Minecraft mc = Minecraft.getInstance();
        if (++ticks > TIMEOUT_TICKS) {
            LOG.error("[screenshots] timed out at stage {} shot {}", stage, index);
            mc.stop();
            return;
        }
        if (wait > 0) {
            wait--;
            return;
        }
        switch (stage) {
            case 0 -> {
                if (mc.screen instanceof TitleScreen && mc.getOverlay() == null) {
                    LOG.info("[screenshots] creating world");
                    createWorld(mc);
                    stage = 1;
                }
            }
            case 1 -> {
                MinecraftServer server = mc.getSingleplayerServer();
                if (mc.player != null && mc.level != null && mc.screen == null && server != null) {
                    LOG.info("[screenshots] in world, setting the scene");
                    mc.options.hideGui = true;
                    server.execute(() -> setScene(server));
                    stage = 2;
                }
            }
            case 2 -> {
                if (READY.get()) {
                    shots = shotList();
                    // SHOTS_ONLY=r21,r19 takes only the shots whose names start with one of those (the workflow's "only" input).
                    String only = System.getenv("SHOTS_ONLY");
                    if (only != null && !only.isBlank()) {
                        List<String> prefixes = java.util.Arrays.stream(only.split(",")).map(String::trim).filter(x -> !x.isEmpty()).toList();
                        shots = shots.stream().filter(sh -> prefixes.stream().anyMatch(sh.name()::startsWith)).toList();
                    }
                    stage = 3;
                    wait = 60;
                }
            }
            case 3 -> {
                if (index >= shots.size()) {
                    LOG.info("[screenshots] done, {} shots; flying everything for the QA pass", shots.size());
                    FlightQa.start(origin, ScreenshotDirector::viewer, () -> gary);
                    mc.options.hideGui = false;
                    stage = 10;
                    return;
                }
                Shot shot = shots.get(index);
                MinecraftServer server = mc.getSingleplayerServer();
                if (server == null) return;
                mc.setScreen(null);
                mc.options.hideGui = shot.screen() == null && !shot.hud();
                if (mc.options.guiScale().get() != shot.guiScale()) {
                    mc.options.guiScale().set(shot.guiScale());
                    mc.resizeDisplay();
                }
                server.execute(() -> {
                    try {
                        if (shot.before() != null) shot.before().accept(server);
                    } catch (Exception e) {
                        LOG.error("[screenshots] setup for {} failed", shot.name(), e);
                    }
                    if (shot.eye() != null) moveCamera(server, shot);
                });
                stage = 4;
                wait = shot.settle();
            }
            case 4 -> {
                Shot shot = shots.get(index);
                if (shot.screen() != null && mc.screen == null) {
                    mc.setScreen(shot.screen().get());
                    wait = 100; // let the terminal finish typing
                    return;
                }
                Screenshot.grab(mc.gameDirectory, shot.name() + ".png", mc.getMainRenderTarget(),
                        msg -> LOG.info("[screenshots] {}", msg.getString()));
                index++;
                stage = 3;
                wait = 5;
            }
            case 10 -> {
                if (FlightQa.tick(mc)) {
                    LOG.info("[screenshots] QA finished");
                    mc.stop();
                }
            }
            default -> {}
        }
    }

    private static void createWorld(Minecraft mc) {
        GameRules rules = new GameRules();
        rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
        rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
        rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
        LevelSettings settings = new LevelSettings("mm-screenshots", GameType.CREATIVE, false, Difficulty.PEACEFUL, true,
                rules, WorldDataConfiguration.DEFAULT);
        mc.createWorldOpenFlows().createFreshLevel("mm-screenshots", settings, new WorldOptions(20261205L, false, false),
                registries -> registries.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value()
                        .createWorldDimensions(),
                new TitleScreen());
    }

    /** Server thread: build the tower and everything the shots look at. */
    private static void setScene(MinecraftServer server) {
        try {
            ServerLevel level = server.overworld();
            level.setDayTime(6000);
            level.setWeatherParameters(20 * 60 * 60, 0, false, false);
            int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, 0, 0);
            origin = new BlockPos(0, y, 0);
            TowerData.Tower tower = TowerService.buildNow(level, origin, TowerLayout.START_FLOORS);
            ServerPlayer player = viewer(server);
            CareerService.setLevel(player, 9);
            // Level 9 would start the early goop grass stages; keep the scene's lawns green for the other shots.
            com.middlemanagement.ending.TakeoverData.get(server).halted = true;
            CareerService.get(player).credits = 5_000_000;
            CareerService.sync(player);

            // One ship parked on the deck, one coming in to land.
            double cruise = origin.getY() + TowerLayout.height(tower.builtFloors) + CargoShipEntity.CRUISE_CLEARANCE;
            Vec3 pad0 = Vec3.atBottomCenterOf(origin.offset(TowerLayout.LANDING_PADS.get(0)));
            Vec3 pad2 = Vec3.atBottomCenterOf(origin.offset(TowerLayout.LANDING_PADS.get(2)));
            CargoShipEntity docked = ModEntities.CARGO_SHIP.get().create(level);
            docked.dockAt(pad0, new Vec3(1, 0, 0), cruise, 20 * 60 * 30);
            docked.setYRot(-90);
            level.addFreshEntity(docked);
            CargoShipEntity arriving = ModEntities.CARGO_SHIP.get().create(level);
            arriving.dockAt(pad2, new Vec3(1, 0, 0), cruise, 20 * 60 * 30);
            arriving.setPos(pad2.x + 2, pad2.y + 9, pad2.z);
            arriving.setYRot(-90);
            level.addFreshEntity(arriving);

            // Guards in the lobby.
            for (int i = 0; i < 2; i++) {
                var guard = ModEntities.GUARD.get().create(level);
                BlockPos at = origin.offset(18 + i * 4, 1, 34);
                guard.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 180, 0);
                guard.setPersistenceRequired();
                level.addFreshEntity(guard);
            }

            // Showroom: every block on a quartz plinth, items in frames on a wall behind, a speeder in front.
            Block[] blocks = {ModBlocks.HIRING_TERMINAL.get(), ModBlocks.DESK_COMPUTER.get(), ModBlocks.GOOP_DISPENSER.get(),
                    ModBlocks.FILING_CABINET.get(), ModBlocks.KEYCARD_READER.get(), ModBlocks.INBOX_CHUTE.get(),
                    ModBlocks.RECLAMATION_UNIT.get(), ModBlocks.SYNTHESIZER.get(), ModBlocks.COMPANY_SCANNER.get(),
                    ModBlocks.ELEVATOR.get(), ModBlocks.TRANSIT_PAD.get(), ModBlocks.DESK_PAD.get(), ModBlocks.GOOP_BLOCK.get(), ModBlocks.SIGNAL_JAMMER.get()};
            BlockPos show = origin.offset(4, 0, 64);
            for (int x = -1; x <= blocks.length * 2; x++) {
                for (int z = -1; z <= 4; z++) {
                    level.setBlock(show.offset(x, 0, z), Blocks.SMOOTH_QUARTZ.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
                for (int dy = 1; dy <= 3; dy++) {
                    level.setBlock(show.offset(x, dy, -1), Blocks.WHITE_CONCRETE.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
            for (int i = 0; i < blocks.length; i++) {
                BlockState state = blocks[i].defaultBlockState();
                if (state.hasProperty(HorizontalDirectionalBlock.FACING)) {
                    state = state.setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH);
                }
                level.setBlock(show.offset(i * 2, 1, 1), state, Block.UPDATE_CLIENTS);
            }
            ItemStack[] items = {ModItems.COMPANY_GOOP.get().getDefaultInstance(), ModItems.GOOP_BLOB.get().getDefaultInstance(),
                    ModItems.COMPANY_PAGER.get().getDefaultInstance(), ModItems.KEYCARD.get().getDefaultInstance(),
                    ModItems.POCKET_COMPUTER.get().getDefaultInstance(), ModItems.POCKET_SCANNER.get().getDefaultInstance(),
                    ModItems.SPEEDER.get().getDefaultInstance(), ModItems.GUARD_BOLT.get().getDefaultInstance(),
                    ModItems.DETECTOR_MODULE.get().getDefaultInstance(), ModItems.ENRICHED_GOOP.get().getDefaultInstance()};
            for (int i = 0; i < items.length; i++) {
                ItemFrame frame = new ItemFrame(level, show.offset(2 + i * 3, 2, 0), Direction.SOUTH);
                frame.setItem(items[i]);
                level.addFreshEntity(frame);
            }
            var speeder = ModEntities.SPEEDER.get().create(level);
            speeder.moveTo(show.getX() + 12.5, show.getY() + 1.2, show.getZ() + 3.5, 60, 0);
            level.addFreshEntity(speeder);
            speeder.setFuel(com.middlemanagement.vehicle.SpeederEntity.MAX_FUEL * 3 / 5);
            speederId = speeder.getId();

            buildCamp(level);
            gary = spawnGary(server, level);
            buildShowroom2(level);
            buildVillage(level, player);
            buildStation(level, player);
            buildVehicles(level);
            buildGearShowroom(level);
            spawnEmployees(level);
            var researcher = com.middlemanagement.research.ResearchService.spawn(level, tower);
            if (researcher != null) researcherId = researcher.getId();
            placeCamera(level, player, camp().offset(0, 0, -5), Direction.SOUTH, false);
            player.getInventory().add(new ItemStack(ModItems.COMPANY_GOOP.get(), 24));
            player.getInventory().add(new ItemStack(ModItems.ENRICHED_GOOP.get(), 3));
            player.getInventory().add(new ItemStack(ModItems.COMPANY_ALLOY.get(), 2));   // opens the alloy page in the handbook
            com.middlemanagement.career.Discoveries.scan(player);
            CareerService.sync(player);

            player.setGameMode(GameType.SPECTATOR);
            LOG.info("[screenshots] scene ready at {}", origin);
        } catch (Exception e) {
            LOG.error("[screenshots] could not set the scene", e);
        }
        READY.set(true);
    }

    /** Round 6 showroom: the new blocks on a plinth, the new items in frames, a drone and a guard. */
    private static BlockPos show2() {
        return origin.offset(4, 0, 84);
    }

    private static void buildShowroom2(ServerLevel level) {
        Block[] blocks = {ModBlocks.COMPANY_CAMERA.get(), ModBlocks.COMPANY_BOOKSHELF.get(), ModBlocks.GOOP_ENRICHER.get(),
                ModBlocks.TERRITORY_TERMINAL.get(), ModBlocks.GUARD_POST.get(), ModBlocks.VENDING_MACHINE.get()};
        BlockPos show = show2();
        for (int x = -1; x <= blocks.length * 2; x++) {
            for (int z = -1; z <= 4; z++) {
                level.setBlock(show.offset(x, 0, z), Blocks.SMOOTH_QUARTZ.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            for (int dy = 1; dy <= 4; dy++) {
                level.setBlock(show.offset(x, dy, -1), Blocks.WHITE_CONCRETE.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        for (int i = 0; i < blocks.length; i++) {
            BlockState state = blocks[i].defaultBlockState();
            if (state.hasProperty(HorizontalDirectionalBlock.FACING)) {
                state = state.setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH);
            }
            level.setBlock(show.offset(i * 2, 1, 1), state, Block.UPDATE_CLIENTS);
        }
        vendingPos = show.offset(10, 1, 1);
        List<Supplier<? extends net.minecraft.world.item.Item>> items = List.of(ModItems.PARTNERSHIP_CHARTER, ModItems.KEY_TO_THE_VILLAGE, ModItems.BRANCH_CHARTER, ModItems.GUARD_CONTRACT,
                ModItems.FIELD_DRONE, ModItems.EOTM_PLAQUE, ModItems.COFFEE, ModItems.ENERGY_BAR, ModItems.GOOP_GUMMIES,
                ModItems.MYSTERY_MEAT, ModItems.GOOP_SUSHI, ModItems.GOOP_PIE);
        for (int i = 0; i < items.size(); i++) {
            ItemFrame frame = new ItemFrame(level, show.offset((i % 6) * 2, i < 6 ? 3 : 2, 0), Direction.SOUTH);
            frame.setItem(new ItemStack(items.get(i).get()));
            level.addFreshEntity(frame);
        }
        var guard = ModEntities.GUARD.get().create(level);
        guard.moveTo(show.getX() + 8.5, show.getY() + 1, show.getZ() + 2.6, 180, 0);
        guard.setPersistenceRequired();
        level.addFreshEntity(guard);
    }

    /** Round 10: guards in each armor tier, the Synergy Suit on a stand, badges and modules in frames. */
    private static BlockPos gear() {
        return origin.offset(-26, 0, 64);
    }

    private static void buildGearShowroom(ServerLevel level) {
        BlockPos g = gear();
        for (int x = -1; x <= 20; x++) {
            for (int z = -1; z <= 4; z++) {
                level.setBlock(g.offset(x, 0, z), Blocks.SMOOTH_QUARTZ.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            for (int dy = 1; dy <= 4; dy++) {
                level.setBlock(g.offset(x, dy, -1), Blocks.WHITE_CONCRETE.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        for (int tier = 0; tier <= 3; tier++) {
            var guard = ModEntities.GUARD.get().create(level);
            guard.moveTo(g.getX() + 1.5 + tier * 3, g.getY() + 1, g.getZ() + 2.5, 0, 0);
            guard.setYHeadRot(0);
            guard.setYBodyRot(0);
            guard.setNoAi(true);
            guard.setPersistenceRequired();
            guard.setTier(tier);
            guard.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new ItemStack(Items.CROSSBOW));
            level.addFreshEntity(guard);
        }
        var stand = new net.minecraft.world.entity.decoration.ArmorStand(level, g.getX() + 14.5, g.getY() + 1, g.getZ() + 2.5);
        stand.setYRot(0);
        stand.setShowArms(true);
        for (var slot : com.middlemanagement.gear.CompanyArmor.ARMOR_SLOTS) {
            stand.setItemSlot(slot, com.middlemanagement.gear.CompanyArmor.piece(com.middlemanagement.gear.CompanyArmor.Line.SYNERGY, slot));
        }
        level.addFreshEntity(stand);
        // Round 11: an Armor Station beside the suit, mid-job.
        BlockPos stationPos = g.offset(17, 1, 2);
        level.setBlock(stationPos, ModBlocks.ARMOR_STATION.get().defaultBlockState()
                .setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
        if (level.getBlockEntity(stationPos) instanceof com.middlemanagement.gear.ArmorStationBlockEntity station) {
            ItemStack chest = com.middlemanagement.gear.CompanyArmor.piece(com.middlemanagement.gear.CompanyArmor.Line.SYNERGY,
                    net.minecraft.world.entity.EquipmentSlot.CHEST);
            com.middlemanagement.gear.Infusion.of(new ItemStack(Items.NETHERITE_CHESTPLATE), net.minecraft.world.entity.EquipmentSlot.CHEST).applyTo(chest);
            com.middlemanagement.gear.SynergyArmorItem.setModules(chest, List.of(com.middlemanagement.gear.Module.HAZARD_PAY,
                    com.middlemanagement.gear.Module.LIABILITY_SHIELD));
            com.middlemanagement.gear.SuitPower.setCharge(chest, 150 * com.middlemanagement.gear.SuitPower.UNITS);
            station.items.setStackInSlot(com.middlemanagement.gear.ArmorStationBlockEntity.SUIT, chest);
            station.items.setStackInSlot(com.middlemanagement.gear.ArmorStationBlockEntity.DONOR, new ItemStack(Items.DIAMOND_CHESTPLATE));
            station.items.setStackInSlot(com.middlemanagement.gear.ArmorStationBlockEntity.MODULE,
                    new ItemStack(com.middlemanagement.gear.GearItems.module(com.middlemanagement.gear.Module.EXECUTIVE_FLIGHT)));
            station.setTank(1_200 * com.middlemanagement.gear.SuitPower.UNITS);
        }
        int i = 0;
        for (var badge : com.middlemanagement.gear.GearItems.BADGES.values()) {
            ItemFrame frame = new ItemFrame(level, g.offset(1 + i * 2, 4, 0), Direction.SOUTH);
            frame.setItem(new ItemStack(badge.get()));
            level.addFreshEntity(frame);
            i++;
        }
        i = 0;
        for (var module : com.middlemanagement.gear.GearItems.MODULES.values()) {
            ItemFrame frame = new ItemFrame(level, g.offset(i * 2, 3, 0), Direction.SOUTH);
            frame.setItem(new ItemStack(module.get()));
            level.addFreshEntity(frame);
            i++;
        }
    }

    /** Phase 7 transit station: a public pad and a private pad, each with a Goop Canister, and the new items in frames. */
    private static BlockPos station() {
        return origin.offset(4, 0, 96);
    }

    private static BlockPos accessPos = BlockPos.ZERO;
    private static int freighterId = -1;

    /** Round 8: the carrier and the freighter, parked side by side. */
    private static BlockPos vehicles() {
        return origin.offset(40, 0, 70);
    }

    private static void buildVehicles(ServerLevel level) {
        BlockPos v = vehicles();
        for (int x = -3; x <= 11; x++) {
            for (int z = -3; z <= 3; z++) {
                level.setBlock(v.offset(x, 0, z), (x + z) % 4 == 0 ? Blocks.YELLOW_CONCRETE.defaultBlockState()
                        : Blocks.GRAY_CONCRETE.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        var carrier = ModEntities.CARRIER.get().create(level);
        carrier.moveTo(v.getX() + 0.5, v.getY() + 1.3, v.getZ() + 0.5, 200, 0);
        carrier.setFuel(com.middlemanagement.vehicle.SpeederEntity.MAX_FUEL / 2);
        level.addFreshEntity(carrier);
        var freighter = ModEntities.FREIGHTER.get().create(level);
        freighter.moveTo(v.getX() + 7.5, v.getY() + 1.3, v.getZ() + 0.5, 160, 0);
        freighter.setFuel(com.middlemanagement.vehicle.SpeederEntity.MAX_FUEL);
        level.addFreshEntity(freighter);
        freighter.cargo().addItem(new ItemStack(Items.IRON_BLOCK, 64));
        freighter.cargo().addItem(new ItemStack(Items.OAK_LOG, 64));
        freighter.cargo().addItem(new ItemStack(Items.OAK_LOG, 64));
        freighter.cargo().addItem(new ItemStack(ModItems.GOOP_BLOCK.get(), 32));
        freighter.cargo().addItem(new ItemStack(Items.DIAMOND, 18));
        freighter.cargo().addItem(new ItemStack(Items.WHEAT, 40));
        freighterId = freighter.getId();
    }

    /** Four tower guards placed straight onto their posts. */
    /** The first four guard posts manned: guards already on staff go straight to theirs, missing ones are hired. */
    private static void stationGuards(ServerLevel level) {
        TowerData.Tower tower = TowerService.towers(level).iterator().next();
        var existing = level.getEntitiesOfClass(com.middlemanagement.npc.GuardEntity.class,
                new net.minecraft.world.phys.AABB(tower.center()).inflate(96), g -> tower.origin.equals(g.towerOrigin()));
        java.util.Set<Integer> manned = new java.util.HashSet<>();
        for (var g : existing) {
            if (g.stationIndex() < 0) continue;
            g.snapToStation();
            manned.add(g.stationIndex());
        }
        for (int i = 0; i < 4; i++) {
            if (manned.contains(i)) continue;
            var s = com.middlemanagement.npc.GuardStations.STATIONS.get(i);
            level.getChunk(tower.origin.offset(s.local()));
            BlockPos at = com.middlemanagement.npc.GuardStations.resolve(level, tower.origin, s);
            if (at == null) {
                LOG.warn("[screenshots] no room for guard post {}", i);
                continue;
            }
            var guard = ModEntities.GUARD.get().create(level);
            guard.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, s.facing().toYRot(), 0);
            guard.finalizeSpawn(level, level.getCurrentDifficultyAt(at), net.minecraft.world.entity.MobSpawnType.EVENT, null);
            guard.assignTower(tower, com.middlemanagement.OfficeConfig.guardRadius());
            guard.assignStation(i, at, s.facing().toYRot());
            level.addFreshEntity(guard);
            LOG.info("[screenshots] hired a guard for post {} at {}", i, at);
        }
        LOG.info("[screenshots] {} guards on staff, posts already manned: {}", existing.size(), manned);
    }

    private static BlockPos publicPad = BlockPos.ZERO;
    private static BlockPos privatePad = BlockPos.ZERO;
    private static final String STATION_CODE = "WATERCOOLER";

    private static void buildStation(ServerLevel level, ServerPlayer player) {
        BlockPos st = station();
        for (int x = -1; x <= 9; x++) {
            for (int z = -1; z <= 4; z++) {
                level.setBlock(st.offset(x, 0, z), Blocks.SMOOTH_QUARTZ.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            for (int dy = 1; dy <= 4; dy++) {
                level.setBlock(st.offset(x, dy, -1), Blocks.LIGHT_BLUE_CONCRETE.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        var territory = com.middlemanagement.outreach.TerritoryData.get(level.getServer());
        publicPad = st.offset(2, 1, 1);
        privatePad = st.offset(6, 1, 1);
        level.setBlock(publicPad, ModBlocks.TRANSIT_PAD.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(privatePad, ModBlocks.TRANSIT_PAD.get().defaultBlockState()
                .setValue(com.middlemanagement.machine.TransitPadBlock.PRIVATE, true), Block.UPDATE_ALL);
        territory.addPad(new com.middlemanagement.outreach.TerritoryData.Pad(player.getUUID(), "Central Station", level.dimension(),
                publicPad, false, null));
        territory.addPad(new com.middlemanagement.outreach.TerritoryData.Pad(player.getUUID(), "Executive Lounge", level.dimension(),
                privatePad, false, STATION_CODE));
        int[] fills = {200, 520};
        BlockPos[] tanks = {publicPad.east(), privatePad.east()};
        for (int i = 0; i < tanks.length; i++) {
            level.setBlock(tanks[i], ModBlocks.GOOP_CANISTER.get().defaultBlockState(), Block.UPDATE_ALL);
            if (level.getBlockEntity(tanks[i]) instanceof com.middlemanagement.machine.GoopCanisterBlockEntity c) c.setGoop(fills[i]);
        }
        // An empty canister on show too, so all the gauge textures get a look.
        level.setBlock(st.offset(0, 1, 1), ModBlocks.GOOP_CANISTER.get().defaultBlockState(), Block.UPDATE_ALL);
        // More pads elsewhere, so the lists have something in them: one public by Gary's camp, one private in the village.
        BlockPos campPad = camp().offset(3, 0, -3);
        level.setBlock(campPad, ModBlocks.TRANSIT_PAD.get().defaultBlockState(), Block.UPDATE_ALL);
        territory.addPad(new com.middlemanagement.outreach.TerritoryData.Pad(gary != null ? gary.getUUID() : java.util.UUID.randomUUID(),
                "Gary's Camping Spot", level.dimension(), campPad, false, null));
        BlockPos villagePad = village().offset(-6, 0, 6);
        level.setBlock(villagePad, ModBlocks.TRANSIT_PAD.get().defaultBlockState()
                .setValue(com.middlemanagement.machine.TransitPadBlock.PRIVATE, true), Block.UPDATE_ALL);
        territory.addPad(new com.middlemanagement.outreach.TerritoryData.Pad(player.getUUID(), "Lakeside Retreat", level.dimension(),
                villagePad, false, STATION_CODE));
        List<Supplier<? extends net.minecraft.world.item.Item>> items = List.of(ModItems.TEMPORAL_REASSEMBLER, ModItems.PRIVACY_MODULE);
        for (int i = 0; i < items.size(); i++) {
            ItemFrame frame = new ItemFrame(level, st.offset(3 + i * 2, 3, 0), Direction.SOUTH);
            frame.setItem(new ItemStack(items.get(i).get()));
            level.addFreshEntity(frame);
        }
        // Saved Reassembler spots for the Reassembler screen.
        com.middlemanagement.career.CareerData data = CareerService.get(player);
        net.minecraft.nbt.ListTag spots = new net.minecraft.nbt.ListTag();
        Object[][] saved = {{"Lobby", origin.offset(23, 1, 38)}, {"Village square", village().offset(2, 0, 2)},
                {"Gary's camp (don't ask)", camp().offset(2, 0, -6)}, {"Diamond cave", origin.offset(-900, -40, 1400)}};
        for (Object[] row : saved) {
            net.minecraft.nbt.CompoundTag t = new net.minecraft.nbt.CompoundTag();
            t.putString("name", (String) row[0]);
            t.putString("dim", "minecraft:overworld");
            t.putLong("pos", ((BlockPos) row[1]).asLong());
            t.putFloat("yaw", 0);
            spots.add(t);
        }
        net.minecraft.nbt.CompoundTag nether = new net.minecraft.nbt.CompoundTag();
        nether.putString("name", "Nether outpost");
        nether.putString("dim", "minecraft:the_nether");
        nether.putLong("pos", new BlockPos(origin.getX() / 8 + 40, 70, origin.getZ() / 8 - 25).asLong());
        nether.putFloat("yaw", 0);
        spots.add(nether);
        data.extras.put("tpLocations", spots);
        // Somewhere to have died, for the Reassembler's Last Known Position row.
        player.setLastDeathLocation(java.util.Optional.of(net.minecraft.core.GlobalPos.of(level.dimension(), origin.offset(-640, -30, 905))));
        // Round 9 upkeep blocks: Maintenance Desk, and a Drop Box under a hopper, with Tenure Goop framed between them.
        var facing = net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING;
        level.setBlock(st.offset(1, 1, 3), ModBlocks.MAINTENANCE_DESK.get().defaultBlockState().setValue(facing, Direction.SOUTH), Block.UPDATE_ALL);
        level.setBlock(st.offset(4, 1, 3), ModBlocks.DROP_BOX.get().defaultBlockState().setValue(facing, Direction.SOUTH), Block.UPDATE_ALL);
        level.setBlock(st.offset(4, 2, 3), Blocks.HOPPER.defaultBlockState(), Block.UPDATE_ALL);
        if (level.getBlockEntity(st.offset(4, 1, 3)) instanceof com.middlemanagement.upkeep.DropBoxBlockEntity box) box.setOwner(player);
        ItemFrame tenure = new ItemFrame(level, st.offset(7, 3, 0), Direction.SOUTH);
        tenure.setItem(new ItemStack(ModItems.TENURE_GOOP.get()));
        level.addFreshEntity(tenure);
    }

    /** A small village with three Company Cameras and a Company Bookshelf, then signed up with a Partnership Charter. */
    private static BlockPos village() {
        // East of the tower and more than a jammer's reach (120) from Gary's camp, so its cameras stay live.
        return origin.offset(110, 0, 70);
    }

    /** A cleared patch of grass south-west of the village, away from every other set. */
    private static BlockPos fieldSite() {
        return origin.offset(66, 0, 104);
    }

    /** Four company employees on open grass, one of each look, standing still for the camera. */
    private static void spawnEmployees(ServerLevel level) {
        BlockPos f = fieldSite();
        for (int dx = -3; dx <= 13; dx++) {
            for (int dz = -3; dz <= 11; dz++) {
                level.setBlock(f.offset(dx, -1, dz), Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
                for (int dy = 0; dy <= 6; dy++) level.setBlock(f.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        com.middlemanagement.npc.EmployeeTrades.Department[] depts = {
                com.middlemanagement.npc.EmployeeTrades.Department.FACILITIES, com.middlemanagement.npc.EmployeeTrades.Department.SURVEYING,
                com.middlemanagement.npc.EmployeeTrades.Department.CATERING, com.middlemanagement.npc.EmployeeTrades.Department.RECORDS};
        for (int i = 0; i < 4; i++) {
            BlockPos at = f.offset(2 + i * 2, 0, 2);
            var e = com.middlemanagement.registry.ModEntities.EMPLOYEE.get().create(level);
            if (e == null) continue;
            e.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0.0F, 0.0F);
            e.hire(origin.offset(TowerLayout.SIZE / 2, 1, TowerLayout.SIZE / 2), level.random);
            e.setDepartment(depts[i]);
            e.setVariant(i);
            e.setYHeadRot(0.0F);
            e.setYBodyRot(0.0F);
            e.setNoAi(true);
            e.setPersistenceRequired();
            level.addFreshEntity(e);
            if (employeeId < 0) employeeId = e.getId();
        }
    }

    /** Open grass well away from every other set, where the shots watch the Goop Grass front arrive. */
    private static BlockPos turfSite() {
        return origin.offset(-70, 0, 130);
    }

    /**
     * A meadow, then the takeover front run over it from a pretend tower 60 blocks east: the near half stays green, the
     * far half has turned, and the edge between them is ragged the way it is in the game.
     */
    private static void buildTurf(ServerLevel level) {
        BlockPos t = turfSite();
        net.minecraft.util.RandomSource random = net.minecraft.util.RandomSource.create(1206L);
        for (int dx = -30; dx <= 50; dx++) {
            for (int dz = -40; dz <= 40; dz++) {
                level.setBlock(t.offset(dx, -1, dz), Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
                for (int dy = 0; dy <= 6; dy++) level.setBlock(t.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                int roll = random.nextInt(100);
                BlockState plant = roll < 28 ? Blocks.SHORT_GRASS.defaultBlockState()
                        : roll < 31 ? Blocks.POPPY.defaultBlockState()
                        : roll < 34 ? Blocks.DANDELION.defaultBlockState()
                        : roll < 35 ? Blocks.OXEYE_DAISY.defaultBlockState() : null;
                if (plant != null) level.setBlock(t.offset(dx, 0, dz), plant, Block.UPDATE_CLIENTS);
            }
        }
        List<BlockPos> tower = List.of(t.offset(60, 0, 0));
        for (int dx = -30; dx <= 50; dx++) {
            for (int dz = -40; dz <= 40; dz++) {
                com.middlemanagement.ending.TakeoverService.creepColumn(level, t.getX() + dx, t.getZ() + dz, 60, tower, random, false);
            }
        }
        // Two cows on the green side, not yet noticed by anyone.
        for (int i = 0; i < 2; i++) {
            var cow = net.minecraft.world.entity.EntityType.COW.create(level);
            if (cow == null) continue;
            cow.moveTo(t.getX() - 10.5 + i * 3, t.getY(), t.getZ() - 4.5 + i * 7, 60 + i * 50, 0);
            cow.setNoAi(true);
            cow.setPersistenceRequired();
            level.addFreshEntity(cow);
        }
    }

    /** Midnight, and the Founder standing on his grass, nine blocks out, looking back. */
    private static void summonFounder(ServerLevel level) {
        level.setDayTime(18000);
        BlockPos t = turfSite();
        BlockPos feet = new BlockPos(t.getX() + 11, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, t.getX() + 11, t.getZ()), t.getZ());
        if (!level.getBlockState(feet.below()).is(ModBlocks.GOOP_GRASS.get())) {
            level.setBlock(feet.below(), ModBlocks.GOOP_GRASS.get().defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        var founder = ModEntities.FOUNDER.get().create(level);
        if (founder == null) return;
        founder.moveTo(feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5, 90.0F, 0.0F);
        founder.setYHeadRot(90.0F);
        founder.setYBodyRot(90.0F);
        founder.setNoAi(true);
        level.addFreshEntity(founder);
    }

    private static void buildVillage(ServerLevel level, ServerPlayer player) {
        BlockPos v = village();
        BlockState path = Blocks.DIRT_PATH.defaultBlockState();
        for (int i = -13; i <= 13; i++) {
            level.setBlock(v.offset(i, -1, 0), path, Block.UPDATE_CLIENTS);
            level.setBlock(v.offset(0, -1, i), path, Block.UPDATE_CLIENTS);
        }
        house(level, v.offset(-10, 0, -9), Direction.SOUTH);
        house(level, v.offset(4, 0, -10), Direction.SOUTH);
        house(level, v.offset(-11, 0, 4), Direction.EAST);
        // Wheat field with a water channel.
        for (int x = 4; x <= 10; x++) {
            for (int z = 3; z <= 8; z++) {
                BlockPos ground = v.offset(x, -1, z);
                if (z == 5) {
                    level.setBlock(ground, Blocks.WATER.defaultBlockState(), Block.UPDATE_CLIENTS);
                } else {
                    level.setBlock(ground, Blocks.FARMLAND.defaultBlockState().setValue(net.minecraft.world.level.block.FarmBlock.MOISTURE, 7), Block.UPDATE_CLIENTS);
                    level.setBlock(ground.above(), Blocks.WHEAT.defaultBlockState().setValue(net.minecraft.world.level.block.CropBlock.AGE, 7), Block.UPDATE_CLIENTS);
                }
            }
        }
        // Reading corner: a lectern and the company's bookshelf.
        level.setBlock(v.offset(-3, 0, -4), ModBlocks.COMPANY_BOOKSHELF.get().defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(v.offset(-4, 0, -4), ModBlocks.COMPANY_BOOKSHELF.get().defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(v.offset(-3, 0, -3), Blocks.LECTERN.defaultBlockState(), Block.UPDATE_CLIENTS);
        // The bell on a stone post.
        BlockPos bell = v.above();
        level.setBlock(v, Blocks.COBBLESTONE.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(bell, Blocks.BELL.defaultBlockState(), Block.UPDATE_ALL);
        // Three cameras on posts, all looking at the square.
        placeCamera(level, player, v.offset(2, 0, 9), Direction.NORTH, true);
        placeCamera(level, player, v.offset(9, 0, -2), Direction.WEST, true);
        placeCamera(level, player, v.offset(-9, 0, -2), Direction.EAST, true);
        for (var prof : List.of(net.minecraft.world.entity.npc.VillagerProfession.FARMER, net.minecraft.world.entity.npc.VillagerProfession.LIBRARIAN,
                net.minecraft.world.entity.npc.VillagerProfession.ARMORER)) {
            var villager = EntityType.VILLAGER.create(level);
            BlockPos at = v.offset(-2 + level.random.nextInt(5), 0, 2 + level.random.nextInt(3));
            villager.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, level.random.nextFloat() * 360F, 0);
            villager.setVillagerData(villager.getVillagerData().setProfession(prof).setLevel(2));
            villager.setPersistenceRequired();
            level.addFreshEntity(villager);
            if (traderId < 0) traderId = villager.getId();
        }
        // Put the village on file with a Company Access Terminal first, the way a player would.
        accessPos = v.offset(3, 0, -3);
        level.setBlock(accessPos, ModBlocks.ACCESS_TERMINAL.get().defaultBlockState()
                .setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
        var claim = new com.middlemanagement.outreach.TerritoryData.Claim();
        claim.owner = player.getUUID();
        claim.ownerName = player.getGameProfile().getName();
        claim.name = "Willowbrook";
        claim.dim = level.dimension();
        claim.pos = accessPos;
        com.middlemanagement.outreach.TerritoryData.get(level.getServer()).addClaim(claim);
        com.middlemanagement.outreach.VillageService.acquire(player, bell, new ItemStack(ModItems.PARTNERSHIP_CHARTER.get()));
        for (var e : level.getEntitiesOfClass(net.minecraft.world.entity.npc.Villager.class, new net.minecraft.world.phys.AABB(v).inflate(16))) {
            if (com.middlemanagement.outreach.VillageService.isMayor(e)) mayorId = e.getId();
        }
        // The field drone, parked over the square.
        var drone = ModEntities.DRONE.get().create(level);
        drone.moveTo(v.getX() + 3.5, v.getY() + 3.5, v.getZ() + 2.5, 200, 0);
        drone.setOwner(player);
        drone.setFuel(com.middlemanagement.company.DroneEntity.TICKS_PER_GOOP * 4);
        level.addFreshEntity(drone);
        var data = CareerService.get(player);
        data.extras.putUUID("droneId", drone.getUUID());
        data.extras.putString("droneDim", level.dimension().location().toString());
    }

    /** A 5x5 plank house with log corners, windows, a door and a slab roof. */
    private static void house(ServerLevel level, BlockPos corner, Direction door) {
        for (int x = 0; x < 5; x++) {
            for (int z = 0; z < 5; z++) {
                level.setBlock(corner.offset(x, -1, z), Blocks.COBBLESTONE.defaultBlockState(), Block.UPDATE_CLIENTS);
                boolean edgeX = x == 0 || x == 4, edgeZ = z == 0 || z == 4;
                for (int y = 0; y < 3; y++) {
                    BlockState s = Blocks.AIR.defaultBlockState();
                    if (edgeX && edgeZ) s = Blocks.OAK_LOG.defaultBlockState();
                    else if (edgeX || edgeZ) s = (y == 1 && (x == 2 || z == 2)) ? Blocks.GLASS_PANE.defaultBlockState() : Blocks.OAK_PLANKS.defaultBlockState();
                    level.setBlock(corner.offset(x, y, z), s, Block.UPDATE_CLIENTS);
                }
                level.setBlock(corner.offset(x, 3, z), Blocks.SPRUCE_SLAB.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        BlockPos d = door == Direction.SOUTH ? corner.offset(2, 0, 4) : corner.offset(4, 0, 2);
        BlockState lower = Blocks.OAK_DOOR.defaultBlockState().setValue(net.minecraft.world.level.block.DoorBlock.FACING, door);
        level.setBlock(d, lower, Block.UPDATE_CLIENTS);
        level.setBlock(d.above(), lower.setValue(net.minecraft.world.level.block.DoorBlock.HALF,
                net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER), Block.UPDATE_CLIENTS);
        level.setBlock(d.relative(door).above(2), Blocks.LANTERN.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(d.relative(door).above(), Blocks.OAK_FENCE.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(d.relative(door), Blocks.OAK_FENCE.defaultBlockState(), Block.UPDATE_CLIENTS);
    }

    /** A Company Camera on a two-block fence post, registered to the player the way placing one by hand does. */
    private static void placeCamera(ServerLevel level, ServerPlayer player, BlockPos post, Direction facing, boolean village) {
        level.setBlock(post, Blocks.OAK_FENCE.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(post.above(), Blocks.OAK_FENCE.defaultBlockState(), Block.UPDATE_CLIENTS);
        BlockPos at = post.above(2);
        level.setBlock(at, ModBlocks.COMPANY_CAMERA.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, facing), Block.UPDATE_ALL);
        com.middlemanagement.outreach.CameraData.get(level.getServer()).add(player.getUUID(), player.getGameProfile().getName(),
                level.dimension(), at, facing, village);
    }

    /** Where Gary is camping: west of the tower, close enough that the locator map shows the tower's corner. */
    private static BlockPos camp() {
        return origin.offset(-38, 0, 48);
    }

    /** A small camp: a tent, chests, a furnace, a campfire and Gary's hard-won diamonds. */
    private static void buildCamp(ServerLevel level) {
        BlockPos c = camp();
        for (int x = -5; x <= 5; x++) {
            for (int z = -5; z <= 5; z++) {
                if (Math.abs(x) + Math.abs(z) < 8) level.setBlock(c.offset(x, -1, z), Blocks.COARSE_DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        // Wool tent behind him.
        for (int x = -2; x <= 2; x++) {
            for (int z = 2; z <= 4; z++) {
                level.setBlock(c.offset(x, 0, z), (Math.abs(x) == 2 ? Blocks.RED_WOOL : Blocks.WHITE_WOOL).defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            level.setBlock(c.offset(x, 1, 3), Blocks.RED_WOOL.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        level.setBlock(c.offset(0, 0, 2), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(c.offset(-3, 0, 1), Blocks.CHEST.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(c.offset(-3, 0, 0), Blocks.CHEST.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(c.offset(-3, 0, -1), Blocks.CRAFTING_TABLE.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(c.offset(-3, 0, -2), Blocks.FURNACE.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(c.offset(0, 0, -2), Blocks.CAMPFIRE.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(c.offset(-4, 0, 3), Blocks.DIAMOND_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(c.offset(-4, 0, 4), Blocks.DIAMOND_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(c.offset(-4, 1, 3), Blocks.DIAMOND_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(c.offset(-2, 0, -4), Blocks.OAK_LOG.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(c.offset(2, 0, -4), Blocks.HAY_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
    }

    /** A second, fake player (no real client), the same way Minecraft's own game tests make one. */
    private static ServerPlayer spawnGary(MinecraftServer server, ServerLevel level) {
        com.mojang.authlib.GameProfile profile = new com.mojang.authlib.GameProfile(
                java.util.UUID.nameUUIDFromBytes(GARY.getBytes(java.nio.charset.StandardCharsets.UTF_8)), GARY);
        net.minecraft.server.network.CommonListenerCookie cookie = net.minecraft.server.network.CommonListenerCookie.createInitial(profile, false);
        ServerPlayer p = new ServerPlayer(server, level, profile, cookie.clientInformation());
        BlockPos c = camp();
        // Facing the tower, looking a little up at it.
        Vec3 from = Vec3.atBottomCenterOf(c);
        Vec3 to = at(24, 14, 18);
        Vec3 d = to.subtract(from.add(0, 1.62, 0));
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)));
        p.moveTo(from.x, from.y, from.z, yaw, pitch);
        p.setYHeadRot(yaw);
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.DIAMOND_PICKAXE));
        net.minecraft.network.Connection connection = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        new io.netty.channel.embedded.EmbeddedChannel(connection);
        // Accept every mod's packets, or the first one sent at login (other mods send them too) aborts Gary's login.
        net.neoforged.neoforge.network.registration.NetworkRegistry.configureMockConnection(connection);
        server.getPlayerList().placeNewPlayer(connection, p, cookie);
        p.setGameMode(GameType.SURVIVAL);
        p.teleportTo(level, from.x, from.y, from.z, yaw, pitch);
        p.setYHeadRot(yaw);
        p.setHealth(14);
        level.getChunkSource().broadcast(p, new net.minecraft.network.protocol.game.ClientboundSetEquipmentPacket(p.getId(),
                List.of(com.mojang.datafixers.util.Pair.of(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new ItemStack(net.minecraft.world.item.Items.DIAMOND_PICKAXE)))));
        return p;
    }

    private static ServerPlayer viewer(MinecraftServer server) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p != gary) return p;
        }
        return server.getPlayerList().getPlayers().get(0);
    }

    private static Vec3 at(double x, double y, double z) {
        return new Vec3(origin.getX() + x, origin.getY() + y, origin.getZ() + z);
    }

    private static List<Shot> shotList() {
        int f2 = TowerLayout.floorBaseY(2), f3 = TowerLayout.floorBaseY(3);
        return List.of(
                new Shot("01_exterior_southeast", at(82, 30, 78), at(28, 10, 20), null),
                new Shot("02_front_entrance", at(20, 4.5, 60), at(20, 3, 40), null),
                new Shot("03_dockyard", at(70, 20, -6), at(48, 6, 20), null),
                new Shot("04_fire_escape", at(-6, 14, -16), at(6, 10, -1), null),
                new Shot("05_lobby_security_line", at(20, 2.7, 39), at(20, 2, 28), null),
                new Shot("06_lobby_fountain", at(30, 2.9, 37), at(8, 1.5, 35), null),
                new Shot("07_cafeteria", at(15, 2.9, 27.5), at(5, 1.5, 17), null),
                new Shot("08_office_floor_meeting_room", at(24, f2 + 2.9, 15), at(36, f2 + 1.5, 5), null),
                new Shot("09_kitchenette_lounge", at(30, f3 + 2.9, 19.5), at(39, f3 + 1.5, 19.5), null),
                new Shot("10_core_and_desk_pad", at(23, f3 + 2.9, 30), at(21, f3 + 1.5, 21), null),
                new Shot("11_showroom", at(17, 3.2, 74), at(17, 1.5, 64), null),
                new Shot("12_hiring_terminal", at(20, 2.7, 36), at(20, 2, 31), () -> new HiringScreen(origin.offset(TowerLayout.TERMINAL))),
                new Shot("13_desk_tasks", at(20, 2.7, 36), at(20, 2, 31), () -> new DeskScreen(BlockPos.ZERO, false)),
                new Shot("14_desk_shop", at(20, 2.7, 36), at(20, 2, 31),
                        () -> new DeskScreen(BlockPos.ZERO, false).withTab(DeskScreen.Tab.SHOP)),
                // The tightest layout players will see: big GUI scale on a small window.
                new Shot("15_desk_tasks_gui3", at(20, 2.7, 36), at(20, 2, 31), () -> new DeskScreen(BlockPos.ZERO, false), 3),
                new Shot("16_desk_shop_gui3", at(20, 2.7, 36), at(20, 2, 31),
                        () -> new DeskScreen(BlockPos.ZERO, false).withTab(DeskScreen.Tab.SHOP), 3),
                new Shot("17_hiring_gui3", at(20, 2.7, 36), at(20, 2, 31), () -> new HiringScreen(origin.offset(TowerLayout.TERMINAL)), 3),
                // Taken here, with the camera already at the tower, so the guards on staff are loaded.
                new Shot("48_guard_posts", at(20, 4.5, 58), at(20, 2, 40), null, 2,
                        server -> stationGuards(server.overworld()), false, 120),
                // Locator and Signal Jammer.
                new Shot("18_locator_list", at(20, 2.7, 36), at(20, 2, 31),
                        () -> new DeskScreen(BlockPos.ZERO, false).withTab(DeskScreen.Tab.LOCATE), 2, null, false, SETTLE_TICKS),
                new Shot("19_locator_tracking_gary", at(20, 2.7, 36), at(20, 2, 31),
                        () -> new DeskScreen(BlockPos.ZERO, false).withTab(DeskScreen.Tab.LOCATE), 2,
                        server -> com.middlemanagement.tracking.LocatorService.locate(viewer(server), gary), false, SETTLE_TICKS),
                new Shot("20_through_garys_eyes", null, at(0, 0, 0), null, 2,
                        server -> com.middlemanagement.tracking.LocatorService.startView(viewer(server), gary), true, 120),
                new Shot("21_jammer_at_camp", camp().getCenter().add(5.0, 1.3, -2.5), camp().getCenter().add(-1.0, 0.0, 1.5), null, 2,
                        server -> {
                            com.middlemanagement.tracking.LocatorService.endView(viewer(server), null);
                            placeJammer(server.overworld());
                        }, false, SETTLE_TICKS),
                new Shot("22_locator_jammed", at(20, 2.7, 36), at(20, 2, 31),
                        () -> new DeskScreen(BlockPos.ZERO, false).withTab(DeskScreen.Tab.LOCATE), 2,
                        server -> com.middlemanagement.tracking.LocatorService.locate(viewer(server), gary), false, SETTLE_TICKS),
                new Shot("23_view_refused", at(20, 2.7, 36), at(20, 2, 31), null, 2,
                        server -> com.middlemanagement.tracking.LocatorService.startView(viewer(server), gary), true, 25),
                new Shot("24_locator_jammed_gui3", at(20, 2.7, 36), at(20, 2, 31),
                        () -> new DeskScreen(BlockPos.ZERO, false).withTab(DeskScreen.Tab.LOCATE), 3, null, false, SETTLE_TICKS),
                // Round 6: company outreach, power, benefits, break room.
                new Shot("25_showroom_round6", Vec3.atLowerCornerOf(show2()).add(6, 3.0, 9.5), Vec3.atLowerCornerOf(show2()).add(6, 2.0, 0), null),
                new Shot("26_company_village", Vec3.atLowerCornerOf(village()).add(15, 9, 17), Vec3.atLowerCornerOf(village()).add(0, 1, 0), null),
                new Shot("27_village_square", Vec3.atLowerCornerOf(village()).add(6, 2.6, 7), Vec3.atLowerCornerOf(village()).add(-1, 1, -1), null, 2,
                        server -> {
                            // The mayor's screen closes past 10 blocks and mayors wander, so park him now: the client
                            // needs a moment to hear about the move before the next shot opens his screen.
                            if (server.overworld().getEntity(mayorId) instanceof net.minecraft.world.entity.npc.Villager mayor) {
                                Vec3 stand = Vec3.atBottomCenterOf(village().offset(3, 0, 4));
                                mayor.setNoAi(true);
                                mayor.teleportTo(stand.x, stand.y, stand.z);
                            }
                        }, false, SETTLE_TICKS),
                new Shot("28_mayor", Vec3.atLowerCornerOf(village()).add(6, 2.6, 7), Vec3.atLowerCornerOf(village()).add(-1, 1, -1), null, 2,
                        server -> {
                            if (server.overworld().getEntity(mayorId) instanceof net.minecraft.world.entity.npc.Villager mayor) {
                                // Three errands done here: 18% off this village's trades.
                                var data = CareerService.get(viewer(server));
                                var v = com.middlemanagement.outreach.TerritoryData.get(server).villageAt(server.overworld().dimension(), mayor.blockPosition());
                                if (v != null) {
                                    net.minecraft.nbt.CompoundTag all = data.extras.getCompound("mayorVillages");
                                    net.minecraft.nbt.CompoundTag chain = new net.minecraft.nbt.CompoundTag();
                                    chain.putInt("step", 3);
                                    all.put(Integer.toString(v.id), chain);
                                    data.extras.put("mayorVillages", all);
                                }
                                com.middlemanagement.outreach.MayorService.open(viewer(server), mayor);
                            }
                        }, true, SETTLE_TICKS),
                new Shot("29_village_trades_goop", Vec3.atLowerCornerOf(village()).add(6, 2.6, 7), Vec3.atLowerCornerOf(village()).add(-1, 1, -1), null, 2,
                        server -> {
                            if (server.overworld().getEntity(traderId) instanceof net.minecraft.world.entity.npc.Villager trader) {
                                com.middlemanagement.outreach.VillageService.goopTrades(trader);
                                ServerPlayer p = viewer(server);
                                trader.setTradingPlayer(p);
                                trader.openTradingScreen(p, trader.getDisplayName(), trader.getVillagerData().getLevel());
                            }
                        }, true, SETTLE_TICKS),
                new Shot("30_desk_cameras", at(20, 2.7, 36), at(20, 2, 31),
                        () -> new DeskScreen(BlockPos.ZERO, false).withTab(DeskScreen.Tab.CAMERAS), 2,
                        server -> CareerService.sync(viewer(server)), false, SETTLE_TICKS),
                new Shot("31_camera_feed", null, at(0, 0, 0), null, 2,
                        server -> com.middlemanagement.outreach.CameraService.view(viewer(server), 1), true, 120),
                new Shot("32_territory_pads", at(20, 2.7, 36), at(20, 2, 31),
                        () -> new com.middlemanagement.client.screen.TerritoryScreen(BlockPos.ZERO), 2,
                        server -> {
                            com.middlemanagement.tracking.LocatorService.endView(viewer(server), null);
                            CareerService.sync(viewer(server));
                        }, false, SETTLE_TICKS),
                new Shot("33_territory_villages", at(20, 2.7, 36), at(20, 2, 31),
                        () -> new com.middlemanagement.client.screen.TerritoryScreen(BlockPos.ZERO).withPage(1), 2, null, false, SETTLE_TICKS),
                new Shot("34_desk_benefits", at(20, 2.7, 36), at(20, 2, 31),
                        () -> new DeskScreen(BlockPos.ZERO, false).withTab(DeskScreen.Tab.BENEFITS), 2, null, false, SETTLE_TICKS),
                new Shot("35_fuel_tank", at(17, 3.2, 74), at(17, 1.5, 64),
                        () -> new com.middlemanagement.client.screen.FuelTankScreen(speederId), 2, null, false, SETTLE_TICKS),
                new Shot("36_vending_machine", Vec3.atLowerCornerOf(show2()).add(6, 3.0, 9.5), Vec3.atLowerCornerOf(show2()).add(6, 2.0, 0),
                        () -> new com.middlemanagement.client.screen.VendingScreen(vendingPos), 2, null, false, SETTLE_TICKS),
                new Shot("37_desk_cameras_gui3", at(20, 2.7, 36), at(20, 2, 31),
                        () -> new DeskScreen(BlockPos.ZERO, false).withTab(DeskScreen.Tab.CAMERAS), 3, null, false, SETTLE_TICKS),
                new Shot("38_transit_station", Vec3.atLowerCornerOf(station()).add(4.5, 3.0, 8.5), Vec3.atLowerCornerOf(station()).add(4.5, 1.2, 0), null),
                new Shot("39_public_pad", Vec3.atLowerCornerOf(station()).add(4.5, 3.0, 8.5), Vec3.atLowerCornerOf(station()).add(4.5, 1.2, 0),
                        () -> new com.middlemanagement.client.screen.TransitScreen(publicPad), 2,
                        server -> com.middlemanagement.transit.PadService.select(viewer(server), publicPad), false, SETTLE_TICKS),
                new Shot("40_private_pad_locked", Vec3.atLowerCornerOf(station()).add(4.5, 3.0, 8.5), Vec3.atLowerCornerOf(station()).add(4.5, 1.2, 0),
                        () -> new com.middlemanagement.client.screen.TransitScreen(privatePad), 2,
                        server -> com.middlemanagement.transit.PadService.select(viewer(server), privatePad), false, SETTLE_TICKS),
                new Shot("41_private_pad_unlocked", Vec3.atLowerCornerOf(station()).add(4.5, 3.0, 8.5), Vec3.atLowerCornerOf(station()).add(4.5, 1.2, 0),
                        () -> new com.middlemanagement.client.screen.TransitScreen(privatePad), 2,
                        server -> com.middlemanagement.transit.PadService.enterCode(viewer(server), privatePad, STATION_CODE), false, SETTLE_TICKS),
                new Shot("42_reassembler", Vec3.atLowerCornerOf(station()).add(4.5, 3.0, 8.5), Vec3.atLowerCornerOf(station()).add(4.5, 1.2, 0),
                        com.middlemanagement.client.screen.ReassemblerScreen::new, 2,
                        server -> {
                            ServerPlayer p = viewer(server);
                            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(ModItems.TEMPORAL_REASSEMBLER.get()));
                            CareerService.sync(p);
                        }, false, SETTLE_TICKS),
                new Shot("43_territory_pads_with_code", at(20, 2.7, 36), at(20, 2, 31),
                        () -> new com.middlemanagement.client.screen.TerritoryScreen(BlockPos.ZERO), 2,
                        server -> CareerService.sync(viewer(server)), false, SETTLE_TICKS),
                new Shot("44_public_pad_gui3", Vec3.atLowerCornerOf(station()).add(4.5, 3.0, 8.5), Vec3.atLowerCornerOf(station()).add(4.5, 1.2, 0),
                        () -> new com.middlemanagement.client.screen.TransitScreen(publicPad), 3,
                        server -> com.middlemanagement.transit.PadService.select(viewer(server), publicPad), false, SETTLE_TICKS),
                // Round 8: village claims, static, guard posts, carrier and freighter.
                new Shot("45_access_terminal", Vec3.atLowerCornerOf(village()).add(6, 2.6, 4), Vec3.atLowerCornerOf(village()).add(3, 1, -3), null, 2,
                        server -> com.middlemanagement.outreach.AccessService.open(viewer(server), accessPos), true, SETTLE_TICKS),
                new Shot("46_access_terminal_block", Vec3.atLowerCornerOf(village()).add(5.5, 2.2, 0.5), Vec3.atLowerCornerOf(village()).add(3.5, 1, -2.5), null),
                new Shot("47_camera_static", null, at(0, 0, 0), null, 2,
                        server -> com.middlemanagement.outreach.CameraService.view(viewer(server), 4), true, 40),
                new Shot("49_carrier_and_freighter", Vec3.atLowerCornerOf(vehicles()).add(3.5, 4.0, 10), Vec3.atLowerCornerOf(vehicles()).add(3.5, 1, 0), null),
                // Within the hold's 8-block reach, or the menu closes on the next tick.
                new Shot("50_freighter_hold", Vec3.atLowerCornerOf(vehicles()).add(7.5, 3.5, 5.5), Vec3.atLowerCornerOf(vehicles()).add(7.5, 1, 0), null, 2,
                        server -> {
                            if (server.overworld().getEntity(freighterId) instanceof com.middlemanagement.vehicle.FreighterEntity f) {
                                viewer(server).openMenu(new net.minecraft.world.SimpleMenuProvider((id, inv, pl) ->
                                        net.minecraft.world.inventory.ChestMenu.sixRows(id, inv, f.cargo()),
                                        net.minecraft.network.chat.Component.translatable("middlemanagement.freighter.hold")));
                            }
                        }, true, SETTLE_TICKS),
                new Shot("51_access_terminal_gui3", Vec3.atLowerCornerOf(village()).add(6, 2.6, 4), Vec3.atLowerCornerOf(village()).add(3, 1, -3), null, 3,
                        server -> {
                            // Close the freighter hold first: it would shut on the next tick, taking this screen with it.
                            viewer(server).closeContainer();
                            com.middlemanagement.outreach.AccessService.open(viewer(server), accessPos);
                        }, true, SETTLE_TICKS),
                // Round 9: the Enchantment Catalog and the upkeep blocks.
                new Shot("52_enchantment_catalog", at(20, 2.7, 36), at(20, 2, 31),
                        () -> new DeskScreen(BlockPos.ZERO, false).withCatalog(), 2,
                        server -> viewer(server).closeContainer(), false, SETTLE_TICKS),
                new Shot("53_enchantment_catalog_gui3", at(20, 2.7, 36), at(20, 2, 31),
                        () -> new DeskScreen(BlockPos.ZERO, false).withCatalog(), 3, null, false, SETTLE_TICKS),
                new Shot("54_upkeep_blocks", Vec3.atLowerCornerOf(station()).add(4.0, 2.8, 7.5), Vec3.atLowerCornerOf(station()).add(4.0, 1.2, 2.0), null),
                // Round 10: memos with a P.S., the handbook, Special Projects, R&D, company gear.
                // Only the early, Human Resources memos are shot: the person wants the later ones to be a surprise.
                new Shot("55_memo_ps_and_unlocks", at(20, 2.7, 36), at(20, 2, 31),
                        () -> new DeskScreen(BlockPos.ZERO, false).withMemo(2, 999), 2, null, false, SETTLE_TICKS),
                new Shot("58_handbook_cover", at(20, 2.7, 36), at(20, 2, 31),
                        com.middlemanagement.client.screen.HandbookBook::screen, 2, null, false, SETTLE_TICKS),
                new Shot("59_handbook_scanning", at(20, 2.7, 36), at(20, 2, 31), () -> {
                    var pages = com.middlemanagement.client.screen.HandbookBook.pages(Math.max(1, com.middlemanagement.client.ClientCareer.get().level));
                    for (int p = 0; p < pages.size(); p++) {
                        if (pages.get(p).getString().contains("credit store")) {
                            return com.middlemanagement.client.screen.HandbookBook.screenAt(p);
                        }
                    }
                    return com.middlemanagement.client.screen.HandbookBook.screen();
                }, 2, null, false, SETTLE_TICKS),
                new Shot("60_special_projects", at(20, 2.7, 36), at(20, 2, 31),
                        () -> new DeskScreen(BlockPos.ZERO, false).withTab(DeskScreen.Tab.SPECIAL), 2,
                        server -> {
                            ServerPlayer p = viewer(server);
                            for (String id : new String[] {"dragon", "elytra", "bastion"}) {
                                com.middlemanagement.research.SpecialProjects.complete(p, com.middlemanagement.research.SpecialProjects.byId(id));
                            }
                        }, false, SETTLE_TICKS),
                new Shot("61_research_screen", at(15.5, 2.6, 26.5), at(14.5, 1.6, 23.5),
                        () -> new com.middlemanagement.client.screen.ResearchScreen(researcherId), 2,
                        server -> {
                            com.middlemanagement.career.CareerData d = CareerService.get(viewer(server));
                            // Test 3: two of its three Elder Guardians, none of its Withers.
                            d.extras.putInt(com.middlemanagement.research.ResearchService.STEP, 2);
                            d.extras.putInt(com.middlemanagement.research.ResearchService.NAMED + 0, 2);
                            com.middlemanagement.research.ResearchService.fileStore(d);
                            CareerService.sync(viewer(server));
                        }, false, SETTLE_TICKS),
                // 0.9.7: Dr. Pike's filing cabinet project, the opened-up drawer and standing orders.
                new Shot("61j_tooling", at(15.5, 2.6, 26.5), at(14.5, 1.6, 23.5),
                        () -> new com.middlemanagement.client.screen.ResearchScreen(researcherId).withTooling(), 2,
                        server -> {
                            CareerService.get(viewer(server)).extras.putInt(com.middlemanagement.research.Tooling.STEP, 1);
                            CareerService.sync(viewer(server));
                        }, false, SETTLE_TICKS),
                new Shot("61b_bottom_drawer", at(15.5, 2.6, 26.5), at(14.5, 1.6, 23.5),
                        () -> new com.middlemanagement.client.screen.ResearchScreen(researcherId).withDrawer(), 2,
                        server -> {
                            CareerService.get(viewer(server)).extras.putInt(com.middlemanagement.research.BottomDrawer.STEP, 0);
                            CareerService.sync(viewer(server));
                        }, false, SETTLE_TICKS),
                new Shot("61c_upgraded_cabinet", at(20, 2.7, 36), at(20, 2, 31), null, 2,
                        server -> {
                            ServerPlayer p = viewer(server);
                            CareerService.get(p).extras.putInt(com.middlemanagement.research.BottomDrawer.STEP, 3);
                            var drawer = p.getData(com.middlemanagement.registry.ModAttachments.FILING_CABINET.get());
                            drawer.items.setItem(0, new ItemStack(net.minecraft.world.item.Items.PAPER, 64));
                            drawer.lower.setItem(26, new ItemStack(net.minecraft.world.item.Items.ENDER_PEARL, 16));
                            com.middlemanagement.keycard.KeycardService.openCabinet(p);
                        }, false, SETTLE_TICKS),
                new Shot("61d_shop_daily_button", at(20, 2.7, 36), at(20, 2, 31),
                        () -> new DeskScreen(BlockPos.ZERO, false).withTab(DeskScreen.Tab.SHOP), 2,
                        server -> {
                            viewer(server).closeContainer();
                            com.middlemanagement.economy.StandingOrders.add(viewer(server), "minecraft:torch", 64);
                            com.middlemanagement.economy.StandingOrders.add(viewer(server), "minecraft:iron_ingot", 32);
                        }, false, SETTLE_TICKS),
                new Shot("61e_standing_orders", at(20, 2.7, 36), at(20, 2, 31),
                        () -> new DeskScreen(BlockPos.ZERO, false).withOrders(), 2, null, false, SETTLE_TICKS),
                // 0.10.0: locked items stay on the store's list, greyed out, with the level that opens them.
                new Shot("61h_shop_locked", at(20, 2.7, 36), at(20, 2, 31),
                        () -> new DeskScreen(BlockPos.ZERO, false).withSearch("diamond"), 2,
                        server -> CareerService.setLevel(viewer(server), 5), false, SETTLE_TICKS),
                new Shot("61i_shop_synergy", at(20, 2.7, 36), at(20, 2, 31),
                        () -> new DeskScreen(BlockPos.ZERO, false).withSearch("synergy"), 2,
                        server -> CareerService.setLevel(viewer(server), 9), false, SETTLE_TICKS),
                new Shot("62_research_cafeteria", at(15.5, 2.8, 27.5), at(12, 1.4, 22), null),
                new Shot("63_gear_showroom", Vec3.atLowerCornerOf(gear()).add(9.5, 3.2, 11), Vec3.atLowerCornerOf(gear()).add(9.5, 2.0, 0), null),
                // Round 11: the Armor Station, the illustrated handbook, former employees' notes.
                new Shot("64_armor_station", Vec3.atLowerCornerOf(gear()).add(17.5, 2.8, 5.5), Vec3.atLowerCornerOf(gear()).add(17.5, 1.5, 2.5), null, 2,
                        server -> {
                            BlockPos pos = gear().offset(17, 1, 2);
                            if (server.overworld().getBlockEntity(pos) instanceof com.middlemanagement.gear.ArmorStationBlockEntity station) {
                                viewer(server).openMenu(new net.minecraft.world.SimpleMenuProvider((id, inv, pl) ->
                                        new com.middlemanagement.gear.ArmorStationMenu(id, inv, station),
                                        net.minecraft.network.chat.Component.translatable("block.middlemanagement.armor_station")), pos);
                            }
                        }, true, SETTLE_TICKS),
                new Shot("65_armor_station_block", Vec3.atLowerCornerOf(gear()).add(16.5, 2.6, 6.0), Vec3.atLowerCornerOf(gear()).add(15.5, 1.4, 2.5), null, 2,
                        server -> viewer(server).closeContainer(), false, SETTLE_TICKS),
                new Shot("66_handbook_index", at(20, 2.7, 36), at(20, 2, 31), () -> guidePage("index.md"), 2, null, false, SETTLE_TICKS),
                new Shot("67_handbook_armor_station", at(20, 2.7, 36), at(20, 2, 31), () -> guidePage("armor_station.md"), 2, null, false, SETTLE_TICKS),
                new Shot("68_handbook_suit_power", at(20, 2.7, 36), at(20, 2, 31), () -> guidePage("suit_power.md"), 2, null, false, SETTLE_TICKS),
                new Shot("69_handbook_scanning", at(20, 2.7, 36), at(20, 2, 31), () -> guidePage("scanning.md"), 2, null, false, SETTLE_TICKS),
                new Shot("72_note_desk_14", at(20, 2.7, 36), at(20, 2, 31), () -> noteScreen("desk_14"), 2, null, false, SETTLE_TICKS),
                new Shot("73_note_interview", at(20, 2.7, 36), at(20, 2, 31), () -> noteScreen("interview"), 2, null, false, SETTLE_TICKS),
                new Shot("74_lectern_lounge", at(5.5, 7.4, 20.5), at(1.5, 6.4, 20.5), null),
                new Shot("75_lectern_cafeteria", at(8.5, 2.8, 24.0), at(8.5, 1.4, 28.5), null),
                // Round 12: company employees out in the world.
                new Shot("76_company_employees", Vec3.atLowerCornerOf(fieldSite()).add(5.5, 2.4, 8.5), Vec3.atLowerCornerOf(fieldSite()).add(5.5, 1.3, 2.5), null),
                new Shot("77_employee_trades", Vec3.atLowerCornerOf(fieldSite()).add(5.5, 2.4, 8.5), Vec3.atLowerCornerOf(fieldSite()).add(5.5, 1.3, 2.5), null, 2,
                        server -> {
                            if (server.overworld().getEntity(employeeId) instanceof com.middlemanagement.npc.EmployeeEntity e) {
                                ServerPlayer p = viewer(server);
                                e.setTradingPlayer(p);
                                e.openTradingScreen(p, e.getDisplayName(), 1);
                            }
                        }, true, SETTLE_TICKS),
                // Round 12b: asking for directions, then the ending.
                new Shot("79_ask_office", Vec3.atLowerCornerOf(fieldSite()).add(5.5, 2.4, 8.5), Vec3.atLowerCornerOf(fieldSite()).add(5.5, 1.3, 2.5), null, 2,
                        server -> {
                            if (server.overworld().getEntity(employeeId) instanceof com.middlemanagement.npc.EmployeeEntity e) {
                                ServerPlayer p = viewer(server);
                                // Shot 77's trade window is still open on the server: close it first, or opening the
                                // new one closes it and clears the employee's customer, and the window shuts at once.
                                p.closeContainer();
                                e.setTradingPlayer(p);
                                e.openTradingScreen(p, e.getDisplayName(), 1);
                                com.middlemanagement.npc.EmployeeEntity.tellOffice(p);
                            }
                        }, true, SETTLE_TICKS),
                new Shot("78_handbook_field_staff", at(20, 2.7, 36), at(20, 2, 31), () -> guidePage("field_staff.md"), 2,
                        server -> viewer(server).closeContainer(), false, SETTLE_TICKS),
                new Shot("80_goop_grass_front", Vec3.atLowerCornerOf(turfSite()).add(-22, 5.5, 0.5), Vec3.atLowerCornerOf(turfSite()).add(8, 0, 0.5), null, 2,
                        server -> buildTurf(server.overworld()), false, SETTLE_TICKS),
                new Shot("81_goop_grass_close", Vec3.atLowerCornerOf(turfSite()).add(-3, 1.6, 6.5), Vec3.atLowerCornerOf(turfSite()).add(3, 0, 0.5), null),
                new Shot("82_founder_sighting", Vec3.atLowerCornerOf(turfSite()).add(2.5, 1.6, 0.5), Vec3.atLowerCornerOf(turfSite()).add(11.5, 1.5, 0.5), null, 2,
                        server -> summonFounder(server.overworld()), false, SETTLE_TICKS),
                new Shot("83_handbook_grounds", at(20, 2.7, 36), at(20, 2, 31), () -> guidePage("grounds.md"), 2,
                        server -> {
                            server.overworld().setDayTime(6000);
                            viewer(server).setGameMode(GameType.CREATIVE);   // a Level 12 entry; creative reads every page
                        }, false, SETTLE_TICKS),
                new Shot("86_liquid_goop_and_tanks", Vec3.atLowerCornerOf(tankSite()).add(3.5, 3.2, -5.5), Vec3.atLowerCornerOf(tankSite()).add(3.5, 1, 1.5), null, 2,
                        server -> {
                            viewer(server).closeContainer();
                            viewer(server).setGameMode(GameType.SPECTATOR);
                            buildTankSite(server.overworld());
                        }, false, SETTLE_TICKS + 40),
                new Shot("96_goop_blocks_close", Vec3.atLowerCornerOf(goopSite()).add(2.5, 2.4, 5.2), Vec3.atLowerCornerOf(goopSite()).add(2.5, 0.6, 0.5), null, 2,
                        server -> {
                            server.overworld().setDayTime(6000);
                            buildGoopSite(server.overworld());
                        }, false, SETTLE_TICKS + 20),
                new Shot("98_alloy_gear", Vec3.atLowerCornerOf(goopSite()).add(6.0, 1.8, 4.6), Vec3.atLowerCornerOf(goopSite()).add(8.5, 1.1, 1.5), null),
                new Shot("98b_guard_rifles", Vec3.atLowerCornerOf(goopSite()).add(1.6, 1.7, 10.6), Vec3.atLowerCornerOf(goopSite()).add(0.0, 1.15, 6.5), null),
                new Shot("100_goop_portal", Vec3.atLowerCornerOf(portalSite()).add(4.2, 2.3, 4.8), Vec3.atLowerCornerOf(portalSite()).add(0.5, 0.5, 0.5), null, 2,
                        server -> buildPortalSite(server.overworld()), false, SETTLE_TICKS + 20),
                new Shot("99_handbook_alloy_gear", at(20, 2.7, 36), at(20, 2, 31), () -> guidePage("alloy_gear.md"), 2,
                        server -> server.overworld().setDayTime(6000), false, SETTLE_TICKS),
                // Botania-style unlocks: a Level 12 entry seen by the Level 9 viewer.
                new Shot("101_handbook_locked_entry", at(20, 2.7, 36), at(20, 2, 31), () -> guidePage("shareholders.md"), 2,
                        server -> viewer(server).setGameMode(GameType.SPECTATOR), false, SETTLE_TICKS),
                new Shot("97_goop_pyramid_brian", Vec3.atLowerCornerOf(pyramidSite()).add(0.5, 3.2, 9.5), Vec3.atLowerCornerOf(pyramidSite()).add(0.5, 2.6, 0.5), null, 2,
                        server -> {
                            server.overworld().setDayTime(9000);
                            buildPyramidSite(server.overworld());
                        }, true, SETTLE_TICKS + 40),   // HUD on: the boss bar is part of it
                new Shot("97c_living_goop", Vec3.atLowerCornerOf(pyramidSite()).add(0.5, 1.5, 12.5), Vec3.atLowerCornerOf(pyramidSite()).add(-0.5, 1.0, 4.0), null, 2,
                        null, false, SETTLE_TICKS),
                new Shot("97b_herobrine_phase_two", Vec3.atLowerCornerOf(pyramidSite()).add(-3.5, 3.0, 7.5), Vec3.atLowerCornerOf(pyramidSite()).add(0.5, 3.4, 0.5), null, 2,
                        server -> pyramidPhaseTwo(server.overworld()), true, SETTLE_TICKS + 20),
                // Round 16: his shell, the four cores that feed it, and both boss bars.
                new Shot("97d_herobrine_shell_and_cores", Vec3.atLowerCornerOf(pyramidSite()).add(0.5, 9.0, 24.0), Vec3.atLowerCornerOf(pyramidSite()).add(0.5, 4.0, 0.5), null, 2,
                        null, true, SETTLE_TICKS),
                new Shot("97e_goop_barrage", Vec3.atLowerCornerOf(pyramidSite()).add(4.5, 2.6, 11.5), Vec3.atLowerCornerOf(pyramidSite()).add(0.5, 4.5, 0.5), null, 2,
                        server -> goopBarrage(server.overworld()), true, 6),
                // Round 18: goop wildlife, the auditor, coworkers, the Staff Directory and the R&D Annex.
                new Shot("r18a_goop_wildlife", Vec3.atLowerCornerOf(wildSite()).add(0.5, 2.4, 8.5), Vec3.atLowerCornerOf(wildSite()).add(0.5, 0.9, 0.5), null, 2,
                        server -> buildWildSite(server.overworld()), false, SETTLE_TICKS),
                new Shot("r18b_goop_nest_drifters", Vec3.atLowerCornerOf(wildSite()).add(1.5, 4.5, 5.5), Vec3.atLowerCornerOf(wildSite()).add(6.5, 5.5, -2.5), null),
                new Shot("r18c_auditor_and_residue", at(20.5, 2.6, 37.5), at(20.5, 1.6, 32.5), null, 2,
                        server -> auditorScene(server.overworld()), false, SETTLE_TICKS),
                new Shot("r18d_coworkers_at_desks", at(38.5, 3.2, 17.5), at(33, 1.3, 12), null, 2,
                        server -> coworkerScene(server.overworld()), false, SETTLE_TICKS),
                new Shot("r18e_staff_directory", at(15.5, 2.6, 33.5), at(15.5, 2.3, 30.5), null, 2,
                        server -> directoryScene(server), true, SETTLE_TICKS),
                new Shot("r18f_annex_outside", at(-36, 18, 50), at(-10, 6, 20), null, 2,
                        server -> annexScene(server.overworld()), false, SETTLE_TICKS),
                new Shot("r18g_sky_bridge", at(5.5, f3 + 2.6, 20.5), at(-9, f3 + 1.8, 20.5), null),
                new Shot("r18h_annex_lab", at(-8.5, f3 + 2.6, 26.5), at(-12, f3 + 1.4, 20.5), null),
                // 0.6.0 review: the Company Barracks, outside by day and its bunks at night.
                new Shot("r18i_barracks_outside", at(-31, 9, -15), at(-14, 2, 3), null, 2,
                        server -> barracksScene(server.overworld(), false), false, SETTLE_TICKS),
                new Shot("r18j_barracks_bunks", at(-9.5, 2.7, 3.5), at(-19, 1.0, 3.5), null, 2,
                        server -> barracksScene(server.overworld(), true), false, SETTLE_TICKS),
                // Round 19: goopified monsters on the goop lawn by day and by night (eyes lit), and company posters.
                new Shot("r19a_goopified_day", Vec3.atLowerCornerOf(wildSite()).add(1.0, 2.0, 11.5), Vec3.atLowerCornerOf(wildSite()).add(1.0, 1.5, 6.5), null, 2,
                        server -> goopifiedScene(server.overworld(), 6000), false, SETTLE_TICKS),
                new Shot("r19b_goopified_night", Vec3.atLowerCornerOf(wildSite()).add(1.0, 2.0, 11.5), Vec3.atLowerCornerOf(wildSite()).add(1.0, 1.5, 6.5), null, 2,
                        server -> server.overworld().setDayTime(18000), false, SETTLE_TICKS),
                new Shot("r19c_company_posters", Vec3.atLowerCornerOf(posterSite()).add(0.5, 2.4, 9.5), Vec3.atLowerCornerOf(posterSite()).add(0.5, 2.0, 0.5), null, 2,
                        server -> posterScene(server.overworld()), false, SETTLE_TICKS),
                // Round 21: the market square, the notice board, market day and a festival at night.
                new Shot("r21a_market_square", sq(6.5, 7.5, -10.5), sq(6.5, 0.5, 5.5), null, 2,
                        server -> marketScene(server.overworld()), false, SETTLE_TICKS + 20),
                new Shot("r21b_market_stalls", sq(3.8, 2.1, 7.4), sq(7.0, 1.3, 9.6), null),
                new Shot("r21c_notice_board", sq(10.5, 1.6, 4.5), sq(12.5, 1.2, 4.5), null, 2,
                        server -> boardScene(server), true, SETTLE_TICKS),
                new Shot("r21d_market_day", sq(6.5, 6.5, -9.5), sq(6.5, 0.5, 4.5), null, 2,
                        server -> {
                            viewer(server).closeContainer();
                            com.middlemanagement.town.TownData data = com.middlemanagement.town.TownData.get(server);
                            com.middlemanagement.town.MarketDayService.openMarket(server.overworld(), data, squareTown(server));
                        }, false, SETTLE_TICKS),
                new Shot("r21e_market_day_close", sq(9.5, 2.0, 0.6), sq(5.0, 1.0, 7.5), null),
                new Shot("r21g_names", sq(6.5, 1.9, -4.5), sq(6.5, 1.2, 2.0), null, 2,
                        server -> {
                            for (var e : server.overworld().getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class,
                                    new net.minecraft.world.phys.AABB(squareSite()).inflate(20), e -> e.hasCustomName())) {
                                e.setCustomNameVisible(true);
                            }
                        }, true, SETTLE_TICKS),
                new Shot("r21f_festival_night", sq(6.5, 3.2, -6.5), sq(6.5, 6.5, 5.5), null, 2,
                        server -> festivalScene(server), false, 30),   // short: catch the rockets as they burst
                // Round 22: the vehicles' new thrusters from behind in daylight, and the speeder up close.
                new Shot("r22a_vehicles_thrusters", Vec3.atLowerCornerOf(vehicles()).add(11.0, 3.2, 7.5), Vec3.atLowerCornerOf(vehicles()).add(4.0, 1.4, 0.5), null, 2,
                        server -> server.overworld().setDayTime(6000), false, SETTLE_TICKS),
                new Shot("r22d_speeder_close", Vec3.atLowerCornerOf(vehicles()).add(7.0, 2.6, 11.5), Vec3.atLowerCornerOf(vehicles()).add(3.5, 1.3, 7.5), null, 2,
                        server -> {
                            var speeder = ModEntities.SPEEDER.get().create(server.overworld());
                            BlockPos v = vehicles();
                            speeder.moveTo(v.getX() + 3.5, v.getY() + 1.2, v.getZ() + 7.5, 120, 0);
                            speeder.setFuel(com.middlemanagement.vehicle.SpeederEntity.MAX_FUEL);
                            server.overworld().addFreshEntity(speeder);
                        }, false, SETTLE_TICKS),
                // Round 23: an ornithopter hovering in the open with a full crew of four guards.
                new Shot("r23a_ornithopter", Vec3.atLowerCornerOf(vehicles()).add(15.0, 7.0, 13.0), Vec3.atLowerCornerOf(vehicles()).add(10.0, 5.0, 8.0), null, 2,
                        server -> {
                            var level = server.overworld();
                            level.setDayTime(6000);
                            BlockPos v = vehicles();
                            var thopter = ModEntities.ORNITHOPTER.get().create(level);
                            thopter.moveTo(v.getX() + 10.0, v.getY() + 4.0, v.getZ() + 8.0, 150, 0);
                            thopter.setFuel(com.middlemanagement.vehicle.SpeederEntity.MAX_FUEL);
                            level.addFreshEntity(thopter);
                            for (int seat = 0; seat < 4; seat++) {
                                var guard = com.middlemanagement.npc.GuardService.spawnPostGuard(level, thopter.blockPosition(), thopter.blockPosition(), 8, null);
                                if (guard != null) guard.startRiding(thopter, true);
                            }
                        }, false, SETTLE_TICKS),
                // Round 24: the Elder Worm reared up out of the ground, jaws open, with a Sandbiter in front of it.
                new Shot("r24a_elder_worm", Vec3.atLowerCornerOf(vehicles()).add(46.0, 16.0, 30.0), Vec3.atLowerCornerOf(vehicles()).add(14.0, 22.0, -6.0), null, 2,
                        server -> {
                            var level = server.overworld();
                            level.setDayTime(6000);
                            server.setDifficulty(Difficulty.EASY, true);   // peaceful deletes monsters; this is the last shot
                            BlockPos v = vehicles();
                            var worm = ModEntities.ELDER_WORM.get().create(level);
                            worm.moveTo(v.getX() + 14.0, v.getY() + 30.0, v.getZ() - 6.0, 0, 0);   // reared high: most of the body shows
                            worm.pose();
                            level.addFreshEntity(worm);
                            var biter = ModEntities.SANDBITER.get().create(level);
                            biter.moveTo(v.getX() + 26.0, v.getY() + 1.0, v.getZ() + 10.0, 200, 0);
                            biter.setPersistenceRequired();
                            biter.setNoAi(true);
                            level.addFreshEntity(biter);
                        }, false, SETTLE_TICKS),
                // Round 25: the new creatures side by side, and the Nest Queen with her sacs.
                new Shot("r25a_creatures", Vec3.atLowerCornerOf(vehicles()).add(160.0, 3.5, 10.0), Vec3.atLowerCornerOf(vehicles()).add(160.0, 1.5, 0.0), null, 2,
                        server -> {
                            var level = server.overworld();
                            level.setDayTime(6000);
                            server.setDifficulty(Difficulty.EASY, true);   // peaceful deletes monsters
                            BlockPos v = vehicles().offset(160, 0, 0);   // away from the village guards
                            java.util.List<net.minecraft.world.entity.Mob> mobs = new java.util.ArrayList<>();
                            mobs.add(ModEntities.DUNE_STRIDER.get().create(level));
                            mobs.add(ModEntities.VEINWORM.get().create(level));
                            mobs.add(ModEntities.LOST_INTERN.get().create(level));
                            mobs.add(ModEntities.COURIER_DRONE.get().create(level));
                            mobs.add(ModEntities.GOOP_MOTH.get().create(level));
                            double[][] at = {{-5, 1, 0}, {-1, 1, 1}, {2.5, 1, 0}, {5, 4, 0}, {1, 3.5, 3}};
                            for (int i = 0; i < mobs.size(); i++) {
                                var m = mobs.get(i);
                                float yaw = i == 1 ? 60 : 0;      // the Veinworm side-on so its length shows
                                m.moveTo(v.getX() + at[i][0], v.getY() + at[i][1], v.getZ() + at[i][2], yaw, 0);
                                m.setYBodyRot(yaw);
                                m.setYHeadRot(yaw);
                                m.setNoAi(true);
                                m.setInvulnerable(true);
                                m.setPersistenceRequired();
                                level.addFreshEntity(m);
                            }
                        }, false, SETTLE_TICKS),
                new Shot("r25b_nest_queen", Vec3.atLowerCornerOf(vehicles()).add(120.0, 7.0, 16.0), Vec3.atLowerCornerOf(vehicles()).add(120.0, 2.0, 0.0), null, 2,
                        server -> {
                            var level = server.overworld();
                            server.setDifficulty(Difficulty.EASY, true);
                            BlockPos v = vehicles().offset(120, 1, 0);
                            var queen = ModEntities.NEST_QUEEN.get().create(level);
                            queen.moveTo(v.getX() + 0.5, v.getY(), v.getZ() + 0.5, 180, 0);
                            queen.setNoAi(true);
                            level.addFreshEntity(queen);
                            for (int i = 0; i < 3; i++) {
                                var sac = ModEntities.EGG_SAC.get().create(level);
                                sac.moveTo(v.getX() - 5 + i * 5, v.getY(), v.getZ() + 5, 0, 0);
                                sac.setNoAi(true);
                                level.addFreshEntity(sac);
                            }
                        }, false, SETTLE_TICKS),
                // Round 27: one shot per Overtime zone, an exit, the custodian, then Home and a ruined branch's vault.
                placeShot("r27a_open_plan", Places.OVERTIME, l -> zoneSpot(l, Overtime.Zone.OPEN_PLAN)),
                placeShot("r27b_cubicles", Places.OVERTIME, l -> zoneSpot(l, Overtime.Zone.CUBICLES)),
                placeShot("r27c_pool_rooms", Places.OVERTIME, l -> zoneSpot(l, Overtime.Zone.POOL_ROOMS)),
                placeShot("r27d_pasture", Places.OVERTIME, l -> zoneSpot(l, Overtime.Zone.PASTURE)),
                placeShot("r27e_parking", Places.OVERTIME, l -> zoneSpot(l, Overtime.Zone.PARKING)),
                placeShot("r27f_flooded", Places.OVERTIME, l -> zoneSpot(l, Overtime.Zone.FLOODED)),
                placeShot("r27g_records", Places.OVERTIME, l -> zoneSpot(l, Overtime.Zone.RECORDS)),
                placeShot("r27h_stairwells", Places.OVERTIME, l -> zoneSpot(l, Overtime.Zone.STAIRWELLS)),
                placeShot("r27i_housing", Places.OVERTIME, l -> zoneSpot(l, Overtime.Zone.HOUSING)),
                placeShot("r27j_overgrowth", Places.OVERTIME, l -> zoneSpot(l, Overtime.Zone.OVERGROWTH)),
                placeShot("r27k_exit_door", Places.OVERTIME, l -> {
                    BlockPos door = Overtime.nearestExit(new BlockPos(200, Overtime.FLOOR + 1, 200), 48);
                    l.getChunk(door);
                    return new Vec3[] {new Vec3(door.getX() + 0.5, door.getY() + 1.7, door.getZ() + 4.5), new Vec3(door.getX() + 0.5, door.getY() + 1.2, door.getZ() + 0.5)};
                }),
                placeShot("r27l_custodian", Places.OVERTIME, l -> {
                    l.getServer().setDifficulty(Difficulty.EASY, true);
                    Vec3[] v = zoneSpot(l, Overtime.Zone.OPEN_PLAN);
                    var c = Places.NIGHT_CUSTODIAN.get().create(l);
                    Vec3 at = v[0].add(v[1].subtract(v[0]).normalize().scale(3.5)).subtract(0, 1.62, 0);
                    c.moveTo(at.x, Math.floor(v[0].y - 1.62), at.z, 0, 0);
                    c.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, v[0]);
                    c.setYHeadRot(c.getYRot());
                    c.setYBodyRot(c.getYRot());
                    c.setNoAi(true);
                    c.setInvulnerable(true); // no red hurt flash if it clips a wall
                    l.addFreshEntity(c);
                    return v;
                }),
                placeShot("r29a_lab", Places.OVERTIME, l -> {
                    BlockPos c = labCorner(l);
                    return new Vec3[] {Vec3.atLowerCornerOf(c).add(4.5, 2.6, 5.5), Vec3.atLowerCornerOf(c).add(13, 1.2, 12)};
                }),
                placeShot("r29b_lab_breach", Places.OVERTIME, l -> {
                    BlockPos c = labCorner(l);
                    return new Vec3[] {Vec3.atLowerCornerOf(c).add(21.5, 2.6, 16.5), Vec3.atLowerCornerOf(c).add(15.5, 1.2, 12)};
                }),
                placeShot("r29c_break_room", Places.OVERTIME, l -> {
                    for (int r = 0; r < 60; r++) {
                        for (int gx = 25 - r; gx <= 25 + r; gx++) {
                            for (int gz = 25 - r; gz <= 25 + r; gz++) {
                                if (Math.max(Math.abs(gx - 25), Math.abs(gz - 25)) != r || !Overtime.breakRoom(gx, gz)) continue;
                                double x = gx * Overtime.CELL, z = gz * Overtime.CELL;
                                l.getChunk(new BlockPos((int) x, 0, (int) z));
                                return new Vec3[] {new Vec3(x + 4.5, Overtime.FLOOR + 2.62, z + 6.5), new Vec3(x + 4.5, Overtime.FLOOR + 1.8, z + 1.5)};
                            }
                        }
                    }
                    return zoneSpot(l, Overtime.Zone.OPEN_PLAN);
                }),
                placeShot("r29d_grinner", Places.OVERTIME, l -> {
                    Vec3[] v = zoneSpot(l, Overtime.Zone.CUBICLES);
                    // Lights out round the spot: a Grinner only ever shows itself in the dark.
                    BlockPos eye = BlockPos.containing(v[0]);
                    for (BlockPos p : BlockPos.betweenClosed(eye.offset(-16, -2, -16), eye.offset(16, 8, 16))) {
                        if (l.getBlockState(p).getLightEmission(l, p) > 0) l.setBlock(p.immutable(), l.getBlockState(p.above()), 2);
                    }
                    pose(l, AfterHours.GRINNER.get().create(l), v, 3.0);
                    return v;
                }, 600),   // light takes a while to settle once the panels go
                placeShot("r29e_strays", Places.OVERTIME, l -> {
                    Vec3[] v = zoneSpot(l, Overtime.Zone.PASTURE);
                    for (int i = 0; i < 3; i++) {
                        var stray = AfterHours.STRAY.get().create(l);
                        Vec3 d = v[1].subtract(v[0]).normalize();
                        pose(l, stray, new Vec3[] {v[0].add(d.z * (i - 1) * 2.2, 0, -d.x * (i - 1) * 2.2), v[1]}, 4.5 + i);
                        float side = stray.getYRot() + (i % 2 == 0 ? 75 : -75);   // side on, so they read as animals
                        stray.setYRot(side);
                        stray.setYHeadRot(side);
                        stray.setYBodyRot(side);
                    }
                    return v;
                }),
                placeShot("r29f_team_builder", Places.OVERTIME, l -> {
                    Vec3[] v = zoneSpot(l, Overtime.Zone.OPEN_PLAN);
                    pose(l, AfterHours.TEAM_BUILDER.get().create(l), v, 3.5);
                    return v;
                }),
                placeShot("r27m_home", Places.HOME, l -> {
                    BlockPos land = Travel.homeLanding(l, new BlockPos(300, 0, 300));
                    return new Vec3[] {Vec3.atCenterOf(land).add(0, 14, 0), Vec3.atCenterOf(land).add(60, 0, 40)};
                }),
                placeShot("r27n_home_branch", Places.HOME, l -> homeBranch(l, false)),
                placeShot("r27o_home_vault", Places.HOME, l -> homeBranch(l, true)),
                placeShot("r28a_hamlet", Places.HOME, l -> {
                    BlockPos c = homeBuilt(l, -40, 30, (lv, at) -> com.middlemanagement.places.GoopHamletFeature.build(lv, at, lv.getRandom(), true));
                    return new Vec3[] {Vec3.atCenterOf(c).add(13, 7, 13), Vec3.atCenterOf(c).add(0, -1, 0)};
                }),
                placeShot("r28k_pale_field", Places.HOME, l -> {
                    BlockPos c = homeBuilt(l, -40, 30, (lv, at) -> com.middlemanagement.places.GoopHamletFeature.build(lv, at, lv.getRandom(), true));
                    var crops = BlockPos.betweenClosedStream(new net.minecraft.world.phys.AABB(c).inflate(16))
                            .filter(p -> l.getBlockState(p).is(Places.PALE_CROP.get())).map(BlockPos::immutable).toList();
                    Vec3 mid = crops.isEmpty() ? Vec3.atCenterOf(c) : crops.stream().map(Vec3::atCenterOf).reduce(Vec3.ZERO, Vec3::add).scale(1.0 / crops.size());
                    // from outside the hamlet, looking back in and down at the field
                    Vec3 out = mid.subtract(Vec3.atCenterOf(c)).multiply(1, 0, 1);
                    out = out.lengthSqr() < 1 ? new Vec3(1, 0, 0) : out.normalize();
                    return new Vec3[] {mid.add(out.scale(6)).add(0, 5, 0), mid.add(0, -0.5, 0)};
                }),
                placeShot("r28b_goop_villager", Places.HOME, l -> {
                    BlockPos c = homeBuilt(l, -40, 30, (lv, at) -> com.middlemanagement.places.GoopHamletFeature.build(lv, at, lv.getRandom(), true));
                    var folk = l.getEntitiesOfClass(com.middlemanagement.places.GoopVillagerEntity.class, new net.minecraft.world.phys.AABB(c).inflate(20));
                    if (folk.isEmpty()) return new Vec3[] {Vec3.atCenterOf(c).add(4, 3, 4), Vec3.atCenterOf(c)};
                    var v = folk.get(0);
                    v.setNoAi(true);
                    Vec3 eye = v.position().add(0, 1.6, 2.6);
                    v.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, eye);
                    v.setYHeadRot(v.getYRot());
                    v.setYBodyRot(v.getYRot());
                    return new Vec3[] {eye, v.position().add(0, 1.3, 0)};
                }),
                placeShot("r28c_cabin", Places.HOME, l -> {
                    BlockPos c = landmark(l, com.middlemanagement.places.HomeLandmarks.cabin(l.getSeed()), 2);
                    return new Vec3[] {Vec3.atCenterOf(c).add(9, 6, 11), Vec3.atCenterOf(c).add(0, 1, -4)};
                }),
                placeShot("r28d_portal", Places.HOME, l -> {
                    BlockPos c = landmark(l, com.middlemanagement.places.HomeLandmarks.cabin(l.getSeed()), 2);
                    return new Vec3[] {Vec3.atCenterOf(c).add(8.5, 3, 4), Vec3.atCenterOf(c).add(8.5, 2, -5)};
                }),
                placeShot("r28e_shrine", Places.HOME, l -> {
                    BlockPos c = landmark(l, com.middlemanagement.places.HomeLandmarks.cabin(l.getSeed()), 2);
                    BlockPos s = new BlockPos(c.getX() - 7, l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, c.getX() - 7, c.getZ() - 3), c.getZ() - 3);
                    return new Vec3[] {Vec3.atCenterOf(s).add(3, 2.5, 4), Vec3.atCenterOf(s)};
                }),
                placeShot("r28f_front", Places.HOME, l -> {
                    int x = (int) com.middlemanagement.places.HomeLandmarks.frontX(l.getSeed(), 0);
                    BlockPos c = landmark(l, new BlockPos(x, 0, 0), 3);
                    return new Vec3[] {Vec3.atCenterOf(c).add(-10, 9, -14), Vec3.atCenterOf(c).add(4, -2, 12)};
                }),
                placeShot("r28g_hall", Places.HOME, l -> {
                    BlockPos b = homeBuilt(l, 30, -60, (lv, at) -> com.middlemanagement.places.RecruitmentHallFeature.build(lv, at, lv.getRandom()));
                    return new Vec3[] {Vec3.atCenterOf(b).add(7, 1.6, 9), Vec3.atCenterOf(b).add(7, 1.2, 1)};
                }),
                placeShot("r28i_breach", Places.HOME, l -> {
                    BlockPos b = com.middlemanagement.places.HomeLandmarks.breach(l.getSeed());
                    BlockPos c = landmark(l, b, 4);
                    return new Vec3[] {Vec3.atCenterOf(c).add(-62, 34, -20), Vec3.atCenterOf(c)};
                }),
                placeShot("r28j_breach_heart", Places.HOME, l -> {
                    BlockPos b = landmark(l, com.middlemanagement.places.HomeLandmarks.breach(l.getSeed()), 2);
                    Vec3 pool = new Vec3(b.getX() + 0.5, l.getSeaLevel() + 18 - com.middlemanagement.places.HomeLandmarks.BREACH_DEPTH + 1, b.getZ() + 0.5);
                    return new Vec3[] {pool.add(13, 9, 13), pool.add(0, 2, 0)};
                }),
                new Shot("r27z_back", null, Vec3.ZERO, null, 2, server -> viewer(server).teleportTo(server.overworld(),
                        origin.getX() + 0.5, origin.getY() + 30, origin.getZ() + 0.5, 0, 0), false, 20),
                // Last, since the armor would be in every later picture of the tower.
                new Shot("61f_fortified_tower", at(82, 30, 78), at(28, 10, 20), null, 2,
                        server -> armorTower(server), false, SETTLE_TICKS),
                new Shot("61g_fortified_entrance", at(20, 4.5, 66), at(20, 10, 40), null));
    }

    private static final java.util.Map<String, BlockPos> HOME_BUILT = new java.util.HashMap<>();

    /** Builds something once, {@code dx, dz} from the Home landing spot, on the ground; returns where. */
    private static BlockPos homeBuilt(net.minecraft.server.level.ServerLevel level, int dx, int dz,
            java.util.function.BiConsumer<net.minecraft.server.level.ServerLevel, BlockPos> build) {
        return HOME_BUILT.computeIfAbsent(dx + "," + dz, k -> {
            BlockPos land = Travel.homeLanding(level, new BlockPos(300, 0, 300));
            int x = land.getX() + dx, z = land.getZ() + dz;
            for (int cx = -2; cx <= 2; cx++) for (int cz = -2; cz <= 2; cz++) level.getChunk((x >> 4) + cx, (z >> 4) + cz);
            BlockPos at = new BlockPos(x, level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, x, z), z);
            build.accept(level, at);
            return at;
        });
    }

    /** Generates the chunks around a landmark (so the world builds it) and returns the ground at x, z. */
    private static BlockPos landmark(net.minecraft.server.level.ServerLevel level, BlockPos p, int chunks) {
        level.getServer().setDifficulty(Difficulty.EASY, true);
        for (int cx = -chunks; cx <= chunks; cx++) for (int cz = -chunks; cz <= chunks; cz++) level.getChunk((p.getX() >> 4) + cx, (p.getZ() >> 4) + cz);
        return new BlockPos(p.getX(), level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.getX(), p.getZ()), p.getZ());
    }

    /** A shot in another dimension: {@code spot} gives {eye, look at}. */
    private static Shot placeShot(String name, net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dim,
            java.util.function.Function<net.minecraft.server.level.ServerLevel, Vec3[]> spot) {
        return placeShot(name, dim, spot, 240);
    }

    private static Shot placeShot(String name, net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dim,
            java.util.function.Function<net.minecraft.server.level.ServerLevel, Vec3[]> spot, int wait) {
        return new Shot(name, null, Vec3.ZERO, null, 2, server -> {
            var level = server.getLevel(dim);
            if (level == null) {
                LOG.error("[screenshots] no level {}", dim.location());
                return;
            }
            Vec3[] v = spot.apply(level);
            ServerPlayer p = viewer(server);
            Vec3 d = v[1].subtract(v[0]);
            float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
            float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)));
            p.teleportTo(level, v[0].x, v[0].y - p.getEyeHeight(), v[0].z, yaw, pitch);
        }, false, wait);
    }

    /** The nearest old lab to the shots' Overtime spot, its chunks loaded. */
    private static BlockPos labCorner(net.minecraft.server.level.ServerLevel level) {
        BlockPos c = Overtime.nearestLab(new BlockPos(200, Overtime.FLOOR + 1, 200), 40);
        if (c == null) c = new BlockPos(0, Overtime.FLOOR + 1, 0);
        for (int dx = 0; dx <= 24; dx += 16) for (int dz = 0; dz <= 24; dz += 16) level.getChunk(c.offset(dx, 0, dz));
        return c;
    }

    /** Stands a mob {@code ahead} blocks in front of the camera, still and facing it. */
    private static void pose(net.minecraft.server.level.ServerLevel level, net.minecraft.world.entity.Mob mob, Vec3[] v, double ahead) {
        level.getServer().setDifficulty(Difficulty.EASY, true);
        Vec3 dir = v[1].subtract(v[0]);
        dir = new Vec3(dir.x, 0, dir.z).normalize();
        Vec3 at = v[0].add(dir.scale(ahead));
        // Step back toward the camera until it stands in open air, not half in a wall.
        for (int i = 0; i < 8 && !(level.getBlockState(BlockPos.containing(at.x, v[0].y - 1.6, at.z)).isAir()
                && level.getBlockState(BlockPos.containing(at.x, v[0].y - 0.6, at.z)).isAir()); i++) at = at.subtract(dir.scale(0.5));
        mob.moveTo(at.x, Math.floor(v[0].y - 1.62), at.z, 0, 0);
        mob.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, v[0]);
        mob.setYHeadRot(mob.getYRot());
        mob.setYBodyRot(mob.getYRot());
        mob.setNoAi(true);
        mob.setInvulnerable(true);
        mob.setPersistenceRequired();
        level.addFreshEntity(mob);
    }

    /** Eye and look-at for a room in the nearest stretch of {@code zone}. */
    private static Vec3[] zoneSpot(net.minecraft.server.level.ServerLevel level, Overtime.Zone zone) {
        for (int r = 0; r < 40; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                    if (Overtime.zone(dx * Overtime.ZONE + 48, dz * Overtime.ZONE + 48) != zone) continue;
                    BlockPos land = Travel.overtimeLanding(level, new BlockPos(dx * Overtime.ZONE + 44, 0, dz * Overtime.ZONE + 44));
                    double lift = zone.indoor ? 1.62 : 4.0;
                    Vec3 eye = new Vec3(land.getX() + 0.5, land.getY() + lift, land.getZ() + 0.5);
                    return new Vec3[] {eye, eye.add(10, zone.indoor ? -0.4 : -2.5, 4)};
                }
            }
        }
        return new Vec3[] {new Vec3(0.5, Overtime.FLOOR + 2.6, 0.5), new Vec3(10, Overtime.FLOOR + 2, 4)};
    }

    private static BlockPos homeBranchBase;

    /** Builds one ruined branch near the Home landing (once) and frames it from outside or inside its vault. */
    private static Vec3[] homeBranch(net.minecraft.server.level.ServerLevel level, boolean vault) {
        level.getServer().setDifficulty(Difficulty.EASY, true);   // or the vault's guard is gone before the shot
        if (homeBranchBase == null) {
            BlockPos land = Travel.homeLanding(level, new BlockPos(300, 0, 300));
            int x = land.getX() + 20, z = land.getZ() - 5;
            level.getChunk(new BlockPos(x, 0, z));
            level.getChunk(new BlockPos(x + 16, 0, z + 16));
            int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, x + 5, z + 5);
            homeBranchBase = new BlockPos(x, y, z);
            RuinedBranchFeature.build(level, homeBranchBase, level.getRandom(), true);
            for (var boss : level.getEntitiesOfClass(LastShareholderEntity.class, new net.minecraft.world.phys.AABB(homeBranchBase).inflate(16))) {
                boss.setNoAi(true);
                boss.setYRot(180);
                boss.setYHeadRot(180);
                boss.setYBodyRot(180);
            }
        }
        BlockPos b = homeBranchBase;
        if (vault) {
            return new Vec3[] {new Vec3(b.getX() + 5.5, b.getY() - 4.3, b.getZ() + 2.6), new Vec3(b.getX() + 5.5, b.getY() - 4.8, b.getZ() + 8)};
        }
        return new Vec3[] {new Vec3(b.getX() - 9, b.getY() + 9, b.getZ() - 14), new Vec3(b.getX() + 5.5, b.getY() + 12, b.getZ() + 5.5)};
    }

    // ---------------------------------------------------------------- round 21 scenes

    private static BlockPos squareSite() {
        BlockPos base = origin.offset(190, 0, 170);
        return new BlockPos(base.getX(), origin.getY(), base.getZ());
    }

    private static Vec3 sq(double x, double y, double z) {
        return Vec3.atLowerCornerOf(squareSite()).add(x, y, z);
    }

    private static com.middlemanagement.town.TownData.Town squareTown(MinecraftServer server) {
        com.middlemanagement.town.TownData data = com.middlemanagement.town.TownData.get(server);
        BlockPos bell = squareSite().offset(6, 0, -5);
        var town = data.townAt(server.overworld().dimension(), bell);
        return town != null ? town : data.addTown(server.overworld().dimension(), bell, 0);
    }

    /** A market square built from the crews' own plan in front of a bell, with its traders at their stalls and a few shoppers. */
    private static void marketScene(ServerLevel level) {
        level.setDayTime(6000);
        BlockPos o = squareSite();
        for (int x = -12; x <= 26; x++) {
            for (int z = -14; z <= 22; z++) {
                level.setBlock(o.offset(x, -2, z), Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
                level.setBlock(o.offset(x, -1, z), Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
                for (int y = 0; y <= 10; y++) level.setBlock(o.offset(x, y, z), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        for (int z = -12; z <= 0; z++) for (int x = 5; x <= 7; x++) level.setBlock(o.offset(x, -1, z), Blocks.DIRT_PATH.defaultBlockState(), Block.UPDATE_CLIENTS);
        BlockPos bell = o.offset(6, 0, -5);
        level.setBlock(bell.below(), Blocks.STONE_BRICKS.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(bell, Blocks.BELL.defaultBlockState(), Block.UPDATE_ALL);
        for (com.middlemanagement.town.Builds.Place p : com.middlemanagement.town.Builds.plan(com.middlemanagement.town.Builds.MARKET, o, Direction.NORTH, "oak", 21L)) {
            level.setBlock(p.pos(), p.state(), Block.UPDATE_ALL);
        }
        var town = squareTown(level.getServer());
        town.market = true;
        town.marketAt = o;
        town.marketFacing = Direction.NORTH;
        town.prosperity = 62;
        com.middlemanagement.town.TownData.get(level.getServer()).setDirty();
        // Traders behind their counters, facing the square.
        Object[][] keepers = {{com.middlemanagement.town.MarketProfessions.STALLKEEPER.get(), 2.5, 9.5},
                {com.middlemanagement.town.MarketProfessions.GROCER.get(), 6.5, 9.5},
                {com.middlemanagement.town.MarketProfessions.BROKER.get(), 10.5, 9.5}};
        for (Object[] k : keepers) villagerAt(level, (net.minecraft.world.entity.npc.VillagerProfession) k[0], (double) k[1], (double) k[2], 180F);
        if (com.middlemanagement.town.MarketProfessions.MEKANISM_TRADER != null) {
            villagerAt(level, com.middlemanagement.town.MarketProfessions.MEKANISM_TRADER.get(), 1.5, 4.5, 90F);
        }
        villagerAt(level, net.minecraft.world.entity.npc.VillagerProfession.FARMER, 5.5, 7.2, 0F);
        villagerAt(level, net.minecraft.world.entity.npc.VillagerProfession.NONE, 9.6, 6.9, 20F);
        villagerAt(level, net.minecraft.world.entity.npc.VillagerProfession.LIBRARIAN, 3.3, 1.5, 230F);
        // Two of the village's own watch at the entrance.
        for (double x : new double[]{4.5, 8.5}) {
            var guard = ModEntities.GUARD.get().create(level);
            if (guard == null) continue;
            Vec3 at = sq(x, 0, -1.5);
            guard.moveTo(at.x, at.y, at.z, 180F, 0);
            guard.setYHeadRot(180F);
            guard.setYBodyRot(180F);
            guard.finalizeSpawn(level, level.getCurrentDifficultyAt(BlockPos.containing(at)), net.minecraft.world.entity.MobSpawnType.EVENT, null);
            guard.setWatch(true);
            guard.setTier(2);
            com.middlemanagement.town.TownWatch.label(guard);
            guard.setNoAi(true);
            level.addFreshEntity(guard);
        }
    }

    private static void villagerAt(ServerLevel level, net.minecraft.world.entity.npc.VillagerProfession job, double x, double z, float yaw) {
        net.minecraft.world.entity.npc.Villager v = EntityType.VILLAGER.create(level);
        if (v == null) return;
        Vec3 at = sq(x, 0, z);
        v.moveTo(at.x, at.y, at.z, yaw, 0);
        v.setYHeadRot(yaw);
        v.setYBodyRot(yaw);
        v.setVillagerData(v.getVillagerData().setProfession(job).setLevel(3));
        v.setNoAi(true);
        v.setPersistenceRequired();
        level.addFreshEntity(v);
    }

    /** The board with three notes: a delivery half done, a hunt under way, and lights already put up. */
    private static void boardScene(MinecraftServer server) {
        var town = squareTown(server);
        var notes = com.middlemanagement.town.RequestService.notes(town);
        notes.clear();
        net.minecraft.nbt.CompoundTag bread = new net.minecraft.nbt.CompoundTag();
        bread.putInt("id", 1);
        bread.putString("kind", "deliver");
        bread.putString("item", "minecraft:bread");
        bread.putInt("need", 12);
        bread.putInt("progress", 5);
        bread.putInt("emeralds", 4);
        bread.putInt("variant", 0);
        bread.putString("from", "baker");
        bread.putLong("posted", com.middlemanagement.util.Days.gameDay(server));
        net.minecraft.nbt.CompoundTag hunt = new net.minecraft.nbt.CompoundTag();
        hunt.putInt("id", 2);
        hunt.putString("kind", "hunt");
        hunt.putInt("need", 10);
        hunt.putInt("progress", 3);
        hunt.putInt("emeralds", 7);
        hunt.putInt("variant", 1);
        hunt.putString("from", "shepherd");
        hunt.putLong("posted", com.middlemanagement.util.Days.gameDay(server));
        net.minecraft.nbt.CompoundTag light = new net.minecraft.nbt.CompoundTag();
        light.putInt("id", 3);
        light.putString("kind", "light");
        light.putInt("need", 10);
        light.putInt("progress", 10);
        light.putInt("emeralds", 3);
        light.putInt("variant", 2);
        light.putString("from", "elder");
        light.putBoolean("done", true);
        net.minecraft.nbt.CompoundTag names = new net.minecraft.nbt.CompoundTag();
        names.putString("00000000-0000-0000-0000-000000000001", GARY);
        light.put("names", names);
        light.putLong("posted", com.middlemanagement.util.Days.gameDay(server));
        notes.add(bread);
        notes.add(hunt);
        notes.add(light);
        town.extra.putLong("reqDay", com.middlemanagement.util.Days.gameDay(server));
        ServerPlayer p = viewer(server);
        p.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BREAD, 4));
        com.middlemanagement.town.RequestService.open(p, squareSite().offset(12, 0, 4));
    }

    /** Big news reached the village: feast tables, banners, and fireworks over the square after dark. */
    private static void festivalScene(MinecraftServer server) {
        ServerLevel level = server.overworld();
        viewer(server).closeContainer();
        level.setDayTime(13800);   // just after sunset: dark enough for fireworks, light enough to see the feast
        var data = com.middlemanagement.town.TownData.get(server);
        var town = squareTown(server);
        com.middlemanagement.town.MarketDayService.startFestival(level, data, town, "dragon", GARY, com.middlemanagement.town.NewsService.now(server));
        net.minecraft.util.RandomSource r = level.getRandom();
        for (int i = 0; i < 8; i++) {   // flight 1 bursts about 20 to 30 ticks up, about 12 blocks over the square
            com.middlemanagement.town.MarketDayService.firework(level, squareSite().offset(1 + r.nextInt(11), 1, 3 + r.nextInt(8)), r, 1);
        }
    }

    // ---------------------------------------------------------------- round 19 scenes

    /** The five goopified monsters in a row on the wild site's goop lawn, facing the camera. */
    private static void goopifiedScene(ServerLevel level, long time) {
        level.setDayTime(time);
        BlockPos w = wildSite();
        List<EntityType<? extends net.minecraft.world.entity.Mob>> kinds = com.middlemanagement.goopified.Goopified.kinds();
        for (int i = 0; i < kinds.size(); i++) {
            var e = kinds.get(i).create(level);
            if (e == null) continue;
            e.moveTo(w.getX() - 4.0 + i * 2.5, w.getY(), w.getZ() + 6.5, 0, 0);   // yaw 0 faces south, toward the camera
            e.setYHeadRot(0);
            e.setYBodyRot(0);
            if (e instanceof com.middlemanagement.goopified.GoopifiedMob g) g.goopEquip();
            e.setNoAi(true);
            e.setPersistenceRequired();
            level.addFreshEntity(e);
        }
    }

    private static BlockPos posterSite() {
        BlockPos base = origin.offset(150, 0, 170);
        return new BlockPos(base.getX(), origin.getY(), base.getZ());
    }

    /** A plank house front in a partner village, with company posters hung the way the company hangs them. */
    private static void posterScene(ServerLevel level) {
        level.setDayTime(6000);
        BlockPos p = posterSite();
        for (int x = -6; x <= 6; x++) {
            for (int z = -2; z <= 10; z++) {
                level.setBlock(p.offset(x, -1, z), Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
                for (int y = 0; y <= 8; y++) level.setBlock(p.offset(x, y, z), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        for (int x = -6; x <= 6; x++) {
            for (int y = 0; y <= 4; y++) {
                boolean post = x == -6 || x == 6 || x == 0;
                level.setBlock(p.offset(x, y, -1), (post ? Blocks.OAK_LOG : Blocks.OAK_PLANKS).defaultBlockState(), Block.UPDATE_ALL);
            }
            level.setBlock(p.offset(x, 5, -1), Blocks.COBBLESTONE.defaultBlockState(), Block.UPDATE_ALL);
        }
        com.middlemanagement.outreach.PosterService.tryHang(level, p.offset(-3, 2, 0), Direction.SOUTH, List.of("we_want_you"));
        com.middlemanagement.outreach.PosterService.tryHang(level, p.offset(3, 2, 0), Direction.SOUTH, List.of("goop_is_good"));
        com.middlemanagement.outreach.PosterService.tryHang(level, p.offset(0, 2, 0), Direction.SOUTH, List.of("smile"));
    }

    // ---------------------------------------------------------------- round 18 scenes

    private static BlockPos wildSite() {
        BlockPos base = origin.offset(110, 0, 170);
        return new BlockPos(base.getX(), origin.getY(), base.getZ());
    }

    /** Goop grass with a rotted husk tree and a nest, four goop animals in a row, and drifters round the nest. */
    private static void buildWildSite(ServerLevel level) {
        BlockPos w = wildSite();
        for (int x = -10; x <= 12; x++) {
            for (int z = -8; z <= 12; z++) {
                level.setBlock(w.offset(x, -1, z), (x + z * 3) % 7 == 0 ? Blocks.GRASS_BLOCK.defaultBlockState()
                        : ModBlocks.GOOP_GRASS.get().defaultBlockState(), Block.UPDATE_ALL);
                for (int y = 0; y <= 12; y++) level.setBlock(w.offset(x, y, z), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        BlockPos trunk = w.offset(6, 0, -3);
        for (int y = 0; y <= 4; y++) level.setBlock(trunk.above(y), ModBlocks.GOOP_HUSK.get().defaultBlockState(), Block.UPDATE_ALL);
        for (Direction d : Direction.Plane.HORIZONTAL) level.setBlock(trunk.above(4).relative(d), ModBlocks.GOOP_HUSK.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(trunk.above(5), ModBlocks.GOOP_NEST.get().defaultBlockState(), Block.UPDATE_ALL);
        List<EntityType<? extends net.minecraft.world.entity.Mob>> types = List.of(ModEntities.GOOP_COW.get(), ModEntities.GOOP_PIG.get(),
                ModEntities.GOOP_SHEEP.get(), ModEntities.GOOP_CHICKEN.get());
        for (int i = 0; i < types.size(); i++) {
            var e = types.get(i).create(level);
            if (e == null) continue;
            e.moveTo(w.getX() - 3.5 + i * 2.4, w.getY(), w.getZ() + 0.5 + (i % 2), 10 - i * 8, 0);
            e.setYHeadRot(10 - i * 8);
            e.setNoAi(true);
            e.setPersistenceRequired();
            level.addFreshEntity(e);
        }
        double[][] drift = {{5.5, 6.2, -1.5}, {7.8, 6.8, -2.0}, {6.4, 7.4, -0.4}};
        for (double[] p : drift) {
            var d = ModEntities.GOOP_DRIFTER.get().create(level);
            if (d == null) continue;
            d.moveTo(w.getX() + p[0], w.getY() + p[1], w.getZ() + p[2], 200, 0);
            d.setNoAi(true);
            d.setPersistenceRequired();
            level.addFreshEntity(d);
        }
    }

    @org.jetbrains.annotations.Nullable
    private static TowerData.Tower shotTower(ServerLevel level) {
        return TowerData.get(level).towers().get(origin);
    }

    /** A surprise audit at reception, and a little residue on the lobby floor from a breach that got away. */
    private static void auditorScene(ServerLevel level) {
        level.setDayTime(4000);
        var auditor = ModEntities.AUDITOR.get().create(level);
        if (auditor != null) {
            auditor.post(origin.offset(20, 1, 32), 0.0F, level.getGameTime() + 20 * 60 * 5);
            level.addFreshEntity(auditor);
        }
        for (int[] p : new int[][] {{23, 34}, {24, 35}, {17, 35}}) {
            BlockPos at = origin.offset(p[0], 1, p[1]);
            if (level.getBlockState(at).isAir()) level.setBlock(at, ModBlocks.GOOP_RESIDUE.get().defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    /** The roster in at their desks at ten in the morning. */
    private static void coworkerScene(ServerLevel level) {
        level.setDayTime(4000);
        TowerData.Tower tower = shotTower(level);
        if (tower == null) return;
        var roster = com.middlemanagement.office.CoworkerService.rosterFor(level, tower);
        for (var c : roster.staff) {
            if (!c.in() || c.desk == null) continue;
            var spot = com.middlemanagement.office.CoworkerService.deskSpot(c.desk);
            var e = com.middlemanagement.office.CoworkerService.spawn(level, roster, c, spot.approach());
            if (e != null) e.settle(spot);
        }
    }

    /** Two names crossed off the board, and the directory read out in chat. */
    private static void directoryScene(MinecraftServer server) {
        ServerLevel level = server.overworld();
        TowerData.Tower tower = shotTower(level);
        if (tower == null) return;
        com.middlemanagement.office.CoworkerService.forceVanish(level, tower);
        com.middlemanagement.office.CoworkerService.forceVanish(level, tower);
        ServerPlayer viewer = viewer(server);
        for (var line : com.middlemanagement.office.CoworkerService.directory(com.middlemanagement.office.CoworkerService.rosterFor(level, tower))) {
            viewer.sendSystemMessage(line);
        }
    }

    /** The annex, built in one go, Dr. Pike moved in, and both bridge doors propped open for the camera. */
    /** Builds the barracks at the shot tower; at night, puts three employees to bed in it. */
    private static void barracksScene(ServerLevel level, boolean night) {
        level.setDayTime(night ? 18000 : 5000);
        TowerData.Tower tower = shotTower(level);
        if (tower == null) return;
        if (!com.middlemanagement.department.BarracksService.done(tower)) {
            com.middlemanagement.department.BarracksService.begin(level, tower, true);
            for (int guard = 0; guard < 50 && !com.middlemanagement.department.BarracksService.done(tower); guard++) {
                com.middlemanagement.department.BarracksService.buildSome(level, tower, Integer.MAX_VALUE);
            }
        }
        if (!night) return;
        java.util.List<BlockPos> beds = com.middlemanagement.department.BarracksService.beds(tower);
        for (int i = 0; i < 3 && i < beds.size(); i++) {
            BlockPos head = beds.get(i * 2 + 1 < beds.size() ? i * 2 + 1 : i);
            var e = com.middlemanagement.registry.ModEntities.EMPLOYEE.get().create(level);
            if (e == null) continue;
            e.hire(tower.origin, level.getRandom());
            e.moveTo(head.getX() + 0.5, head.getY(), head.getZ() + 0.5, 0, 0);
            level.addFreshEntity(e);
            e.startSleeping(head);
        }
    }

    private static void annexScene(ServerLevel level) {
        level.setDayTime(5000);
        TowerData.Tower tower = shotTower(level);
        if (tower == null) return;
        if (tower.annexState != com.middlemanagement.department.AnnexService.DONE) {
            com.middlemanagement.department.AnnexService.begin(level, tower, true);
            for (int guard = 0; guard < 50 && tower.annexState != com.middlemanagement.department.AnnexService.DONE; guard++) {
                com.middlemanagement.department.AnnexService.buildSome(level, tower, Integer.MAX_VALUE);
            }
        }
        com.middlemanagement.research.ResearchService.staff(level, tower);
        int y = TowerLayout.floorBaseY(com.middlemanagement.department.AnnexLayout.BRIDGE_FLOOR) + 1;
        for (int x : new int[] {0, com.middlemanagement.department.AnnexLayout.MAX_X}) {
            BlockPos door = origin.offset(x, y, com.middlemanagement.department.AnnexLayout.BRIDGE_DOOR_Z);
            BlockState s = level.getBlockState(door);
            if (s.getBlock() instanceof net.minecraft.world.level.block.DoorBlock db) db.setOpen(null, level, s, door, true);
        }
    }

    /** Round 15: the goop pyramid on an all-goop arena, and Herobrine standing on it with his boss bar up. */
    private static BlockPos pyramidSite() {
        BlockPos base = origin.offset(-110, 0, 170);   // clear of the goop grass turf site
        return new BlockPos(base.getX(), origin.getY(), base.getZ());
    }

    private static void buildPyramidSite(ServerLevel level) {
        BlockPos b = pyramidSite();
        for (int x = -10; x <= 10; x++) {
            for (int z = -10; z <= 14; z++) {
                level.setBlock(b.offset(x, -1, z), (Math.abs(x) + Math.abs(z)) % 5 == 0 ? ModBlocks.GOOP_GRASS.get().defaultBlockState()
                        : Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
                for (int y = 0; y <= 8; y++) level.setBlock(b.offset(x, y, z), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        BlockPos crown = b.offset(0, 2, 0);
        com.middlemanagement.union.Pyramid.build(level, crown);
        com.middlemanagement.ending.BrianEntity brian = ModEntities.BRIAN.get().create(level);
        if (brian != null) {
            brian.moveTo(crown.getX() + 0.5, crown.getY() + 1, crown.getZ() + 0.5, 0F, 0);   // facing south, at the camera
            brian.setYHeadRot(0F);
            brian.setYBodyRot(0F);
            brian.setNoAi(true);
            brian.setup(crown, 1);
            brian.setHealth(brian.getMaxHealth() * 0.7F);
            level.addFreshEntity(brian);
            // The arrival, all at once: the arena's ground goes to goop and the suit comes off.
            int r = com.middlemanagement.ending.BrianEntity.ARENA;
            for (int cx = (crown.getX() - r) >> 4; cx <= (crown.getX() + r) >> 4; cx++) {
                for (int cz = (crown.getZ() - r) >> 4; cz <= (crown.getZ() + r) >> 4; cz++) level.getChunk(cx, cz);
            }
            brian.finishArrival(level);
        }
        // Living goop up and about on the arena, facing the camera.
        int[][] goops = {{-6, 2, 4}, {4, 4, 2}, {2, 7, 1}, {-3, 7, 2}};
        for (int[] g : goops) {
            com.middlemanagement.ending.LivingGoopEntity goop = ModEntities.LIVING_GOOP.get().create(level);
            if (goop == null) continue;
            goop.setSize(g[2], true);
            goop.moveTo(b.getX() + g[0] + 0.5, b.getY(), b.getZ() + g[1] + 0.5, 0F, 0);
            goop.setYHeadRot(0F);
            goop.setYBodyRot(0F);
            goop.setNoAi(true);
            goop.setPersistenceRequired();   // the screenshot world is on Peaceful, where slimes leave
            level.addFreshEntity(goop);
        }
    }

    /** The second phase on the same pyramid: a third of his health left and the goop showing. */
    private static void pyramidPhaseTwo(ServerLevel level) {
        for (com.middlemanagement.ending.BrianEntity brian : level.getEntitiesOfClass(com.middlemanagement.ending.BrianEntity.class,
                new net.minecraft.world.phys.AABB(pyramidSite()).inflate(16))) {
            brian.enterPhaseTwo(level, false);
            brian.setHealth(brian.getMaxHealth() * 0.35F);
        }
    }

    /** Round 16: globs of goop hanging in the air over the arena, as if mid-barrage. */
    private static void goopBarrage(ServerLevel level) {
        BlockPos crown = pyramidSite().offset(0, 2, 0);
        for (com.middlemanagement.ending.BrianEntity brian : level.getEntitiesOfClass(com.middlemanagement.ending.BrianEntity.class,
                new net.minecraft.world.phys.AABB(pyramidSite()).inflate(16))) {
            double[][] at = {{-1.5, 6.5, 3.0}, {1.0, 7.5, 4.5}, {3.0, 5.5, 6.0}, {-3.0, 4.5, 6.5}, {0.5, 3.5, 8.0}, {2.5, 8.5, 2.0}};
            for (double[] a : at) {
                var glob = new com.middlemanagement.ending.GoopBoltEntity(level, brian, 6.0F, com.middlemanagement.ending.GoopBoltEntity.GLOB, true);
                glob.moveTo(crown.getX() + 0.5 + a[0], crown.getY() + a[1], crown.getZ() + 0.5 + a[2]);
                glob.setNoGravity(true);
                glob.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
                level.addFreshEntity(glob);
            }
            break;
        }
    }

    /** Round 16: the Goop Portal powering an Armor Station and a Synthesizer on either side. */
    private static BlockPos portalSite() {
        BlockPos base = origin.offset(-64, 0, 130);
        return new BlockPos(base.getX(), origin.getY(), base.getZ());
    }

    private static void buildPortalSite(ServerLevel level) {
        BlockPos b = portalSite();
        level.setDayTime(6000);
        for (int x = -5; x <= 6; x++) {
            for (int z = -5; z <= 7; z++) {
                level.setBlock(b.offset(x, -1, z), Blocks.SMOOTH_STONE.defaultBlockState(), Block.UPDATE_ALL);
                for (int y = 0; y <= 4; y++) level.setBlock(b.offset(x, y, z), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        level.setBlock(b, ModBlocks.GOOP_PORTAL.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(b.west(), ModBlocks.ARMOR_STATION.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(b.east(), ModBlocks.SYNTHESIZER.get().defaultBlockState(), Block.UPDATE_ALL);
    }

    /** Round 15: the slime-style Goop Block and Enriched Goop Block up close, alone and in clumps, on grass. */
    private static BlockPos goopSite() {
        BlockPos base = origin.offset(-64, 0, 100);
        return new BlockPos(base.getX(), origin.getY(), base.getZ());
    }

    private static void buildGoopSite(ServerLevel level) {
        BlockPos b = goopSite();
        for (int x = -4; x <= 9; x++) {
            for (int z = -4; z <= 8; z++) {
                level.setBlock(b.offset(x, -1, z), Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
                for (int y = 0; y <= 5; y++) level.setBlock(b.offset(x, y, z), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        BlockState goop = ModBlocks.GOOP_BLOCK.get().defaultBlockState();
        BlockState enriched = ModBlocks.ENRICHED_GOOP_BLOCK.get().defaultBlockState();
        // A 2x2x2 clump of goop on the left, one block of each in the middle, enriched clump on the right.
        for (int x = -1; x <= 0; x++) for (int y = 0; y <= 1; y++) for (int z = 0; z <= 1; z++) level.setBlock(b.offset(x, y, z), goop, Block.UPDATE_ALL);
        level.setBlock(b.offset(2, 0, 1), goop, Block.UPDATE_ALL);
        level.setBlock(b.offset(3, 0, 1), enriched, Block.UPDATE_ALL);
        for (int x = 5; x <= 6; x++) for (int z = 0; z <= 1; z++) level.setBlock(b.offset(x, 0, z), enriched, Block.UPDATE_ALL);
        level.setBlock(b.offset(5, 1, 0), enriched, Block.UPDATE_ALL);
        level.setBlock(b.offset(2, 0, -1), Blocks.OAK_PLANKS.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(b.offset(3, 0, -1), Blocks.OAK_PLANKS.defaultBlockState(), Block.UPDATE_ALL);
        // Round 15 alloy gear, on a stand behind the goop: armor, the rifle and the shield.
        var stand = new net.minecraft.world.entity.decoration.ArmorStand(level, b.getX() + 8.5, b.getY(), b.getZ() + 1.5);
        stand.setYRot(39);          // facing the camera
        stand.setYBodyRot(39);
        stand.setYHeadRot(39);
        stand.setShowArms(true);
        stand.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(com.middlemanagement.gear.GearItems.ALLOY_HELMET.get()));
        stand.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new ItemStack(com.middlemanagement.gear.GearItems.ALLOY_CHESTPLATE.get()));
        stand.setItemSlot(net.minecraft.world.entity.EquipmentSlot.LEGS, new ItemStack(com.middlemanagement.gear.GearItems.ALLOY_LEGGINGS.get()));
        stand.setItemSlot(net.minecraft.world.entity.EquipmentSlot.FEET, new ItemStack(com.middlemanagement.gear.GearItems.ALLOY_BOOTS.get()));
        stand.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new ItemStack(com.middlemanagement.gear.GearItems.ALLOY_RIFLE.get()));
        stand.setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND, new ItemStack(com.middlemanagement.gear.GearItems.ALLOY_SHIELD.get()));
        level.addFreshEntity(stand);
        // Two guards with rifles, out of the other shots' view: one at low ready on post, one aiming.
        for (int k = 0; k < 2; k++) {
            var guard = ModEntities.GUARD.get().create(level);
            float yaw = k == 0 ? -20.0F : 35.0F;
            guard.moveTo(b.getX() - 1.5 + k * 2.8, b.getY(), b.getZ() + 6.5, yaw, 0);
            guard.setYHeadRot(yaw);
            guard.setYBodyRot(yaw);
            guard.setNoAi(true);
            guard.setPersistenceRequired();
            guard.setTier(k == 0 ? 1 : 3);
            guard.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new ItemStack(com.middlemanagement.gear.GearItems.ALLOY_RIFLE.get()));
            guard.setAggressive(k == 1);
            level.addFreshEntity(guard);
        }
    }

    /** Round 13: Liquid Goop in Mekanism's tanks (when it's loaded), a canister, the enricher, a pool and the new block. */
    private static BlockPos tankSite() {
        BlockPos base = origin.offset(-40, 0, 100);
        return new BlockPos(base.getX(), origin.getY(), base.getZ());
    }

    private static void buildTankSite(ServerLevel level) {
        BlockPos b = tankSite();
        for (int x = -3; x <= 10; x++) {
            for (int z = -8; z <= 6; z++) {
                level.setBlock(b.offset(x, -1, z), Blocks.SMOOTH_STONE.defaultBlockState(), Block.UPDATE_ALL);
                for (int y = 0; y <= 5; y++) level.setBlock(b.offset(x, y, z), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        net.minecraft.world.level.block.Block tank = net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("mekanism", "basic_fluid_tank"));
        if (tank != Blocks.AIR) {
            fillTank(level, b.offset(0, 0, 2), tank, com.middlemanagement.goop.GoopFluids.goop(256));
            fillTank(level, b.offset(2, 0, 2), tank, com.middlemanagement.goop.GoopFluids.enriched(128));
            fillTank(level, b.offset(0, 1, 2), tank, com.middlemanagement.goop.GoopFluids.goop(160));
        }
        level.setBlock(b.offset(4, 0, 2), ModBlocks.GOOP_CANISTER.get().defaultBlockState(), Block.UPDATE_ALL);
        if (level.getBlockEntity(b.offset(4, 0, 2)) instanceof com.middlemanagement.machine.GoopCanisterBlockEntity c) c.setGoop(400);
        level.setBlock(b.offset(5, 0, 2), ModBlocks.GOOP_ENRICHER.get().defaultBlockState()
                .setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH), Block.UPDATE_ALL);
        level.setBlock(b.offset(7, 0, 2), ModBlocks.ENRICHED_GOOP_BLOCK.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(b.offset(7, 1, 2), ModBlocks.ENRICHED_GOOP_BLOCK.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(b.offset(8, 0, 2), ModBlocks.GOOP_BLOCK.get().defaultBlockState(), Block.UPDATE_ALL);
        // A little pool: Liquid Goop in a stone-lined dip, and a puddle of the enriched kind beside it.
        for (int x = 1; x <= 3; x++) {
            for (int z = -2; z <= -1; z++) {
                level.setBlock(b.offset(x, -1, z), ModBlocks.LIQUID_GOOP.get().defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(b.offset(x, -2, z), Blocks.SMOOTH_STONE.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        level.setBlock(b.offset(5, -1, -2), ModBlocks.LIQUID_ENRICHED_GOOP.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(b.offset(5, -2, -2), Blocks.SMOOTH_STONE.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(b.offset(6, -1, -2), ModBlocks.LIQUID_ENRICHED_GOOP.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(b.offset(6, -2, -2), Blocks.SMOOTH_STONE.defaultBlockState(), Block.UPDATE_ALL);
        int i = 0;
        for (var item : List.of(ModItems.GOOP_BUCKET, ModItems.ENRICHED_GOOP_BUCKET)) {
            level.setBlock(b.offset(9 + i, 0, 3), Blocks.SMOOTH_STONE.defaultBlockState(), Block.UPDATE_ALL);
            ItemFrame frame = new ItemFrame(level, b.offset(9 + i, 0, 2), Direction.NORTH);
            frame.setItem(new ItemStack(item.get()));
            level.addFreshEntity(frame);
            i++;
        }
    }

    private static void fillTank(ServerLevel level, BlockPos at, net.minecraft.world.level.block.Block tank, net.neoforged.neoforge.fluids.FluidStack fluid) {
        level.setBlock(at, tank.defaultBlockState(), Block.UPDATE_ALL);
        var handler = level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.BLOCK, at, Direction.UP);
        if (handler != null) handler.fill(fluid, net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
    }

    /** A handbook page in GuideME, or the plain book if GuideME can't open it. */
    private static net.minecraft.client.gui.screens.Screen guidePage(String page) {
        net.minecraft.client.gui.screens.Screen s = GuideMeShots.page(page);
        return s != null ? s : com.middlemanagement.client.screen.HandbookBook.screen();
    }

    /** Puts a fortified tower's armor on all at once. */
    private static void armorTower(MinecraftServer server) {
        ServerLevel level = server.overworld();
        TowerData.Tower tower = shotTower(level);
        for (int dy = 0; dy < TowerLayout.height(tower.builtFloors); dy++) {
            com.middlemanagement.fortify.FortificationService.armorLayer(level, tower, dy);
        }
    }

    /** A former employee's note, as the lectern shows it. */
    private static net.minecraft.client.gui.screens.Screen noteScreen(String id) {
        List<net.minecraft.network.chat.Component> pages = new java.util.ArrayList<>();
        for (var note : com.middlemanagement.worldgen.EmployeeNotes.NOTES) {
            if (!note.id().equals(id)) continue;
            for (int i = 0; i < note.pages(); i++) pages.add(net.minecraft.network.chat.Component.translatable("middlemanagement.note." + id + "." + i));
        }
        return new net.minecraft.client.gui.screens.inventory.BookViewScreen(
                new net.minecraft.client.gui.screens.inventory.BookViewScreen.BookAccess(pages));
    }

    /** A charged Signal Jammer next to Gary's tent. */
    private static void placeJammer(ServerLevel level) {
        BlockPos at = camp().offset(1, 0, 1);
        level.setBlock(at, ModBlocks.SIGNAL_JAMMER.get().defaultBlockState(), Block.UPDATE_ALL);
        if (level.getBlockEntity(at) instanceof com.middlemanagement.tracking.SignalJammerBlockEntity jammer) {
            jammer.addGoop(16);
        }
    }

    /** Server thread: put the spectator camera at {@code shot.eye} looking at {@code shot.look}. */
    private static void moveCamera(MinecraftServer server, Shot shot) {
        ServerPlayer player = viewer(server);
        Vec3 d = shot.look().subtract(shot.eye());
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)));
        player.teleportTo(server.overworld(), shot.eye().x, shot.eye().y - player.getEyeHeight(), shot.eye().z, yaw, pitch);
    }
}
