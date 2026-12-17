package com.middlemanagement.gametest;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.middlemanagement.MiddleManagement;
import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerLevels;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.career.Shares;
import com.middlemanagement.company.TeamGoalData;
import com.middlemanagement.company.TeamGoals;
import com.middlemanagement.company.WaypointService;
import com.middlemanagement.compat.jade.MiddleManagementJadePlugin;
import com.middlemanagement.ending.TakeoverData;
import com.middlemanagement.ending.TakeoverService;
import com.middlemanagement.gear.ArmorStationBlockEntity;
import com.middlemanagement.gear.ArmorStationMenu;
import com.middlemanagement.gear.GearItems;
import com.middlemanagement.gear.SuitPower;
import com.middlemanagement.machine.GoopCanisterBlockEntity;
import com.middlemanagement.registry.ModBlocks;
import com.middlemanagement.registry.ModItems;
import com.middlemanagement.registry.ModSounds;
import com.middlemanagement.worldgen.TowerData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Round 14: takeover undo, sounds, machine overlay, map waypoints, Battery Pack, Goop in Mekanism. */
@GameTestHolder(MiddleManagement.MODID)
@PrefixGameTestTemplate(false)
public final class Round14GameTests {
    private Round14GameTests() {}

    private static ResourceLocation rl(String ns, String path) {
        return ResourceLocation.fromNamespaceAndPath(ns, path);
    }

    @GameTest(template = "test_pad", batch = "takeover_undo")
    public static void undoTurnsGoopGrassBack(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos abs = helper.absolutePos(new BlockPos(1, 1, 1));
        BlockPos at = new BlockPos(abs.getX(), level.getHeight(Heightmap.Types.WORLD_SURFACE, abs.getX(), abs.getZ()), abs.getZ());
        level.setBlock(at, ModBlocks.GOOP_GRASS.get().defaultBlockState(), 3);
        TakeoverData data = TakeoverData.get(level.getServer());
        boolean wasActive = data.active, wasReverting = data.reverting;
        long ticks = data.ticks;
        try {
            TakeoverService.undo(level.getServer());
            helper.assertTrue(!data.active && data.reverting, "undo stops the takeover and starts putting things back");
            int changed = TakeoverService.revertChunk(level, level.getChunkAt(at));
            helper.assertTrue(changed >= 1, "the sweep found the Goop Grass");
            helper.assertTrue(level.getBlockState(at).is(Blocks.GRASS_BLOCK), "Goop Grass is grass again");
        } finally {
            data.active = wasActive;
            data.reverting = wasReverting;
            data.ticks = ticks;
            data.setDirty();
            level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
        }
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void everySoundHasItsFile(GameTestHelper helper) throws Exception {
        var file = ModList.get().getModFileById(MiddleManagement.MODID).getFile();
        Path index = file.findResource("assets", MiddleManagement.MODID, "sounds.json");
        helper.assertTrue(Files.exists(index), "sounds.json exists");
        JsonObject json;
        try (Reader r = Files.newBufferedReader(index)) {
            json = JsonParser.parseReader(r).getAsJsonObject();
        }
        helper.assertTrue(ModSounds.all().size() >= 11, "the company's sounds are registered");
        for (var holder : ModSounds.all()) {
            String name = holder.getId().getPath();
            helper.assertTrue(json.has(name), "sounds.json lists " + name);
            JsonObject entry = json.getAsJsonObject(name);
            helper.assertTrue(entry.has("subtitle"), name + " has a subtitle");
            for (JsonElement s : entry.getAsJsonArray("sounds")) {
                String id = s.isJsonObject() ? s.getAsJsonObject().get("name").getAsString() : s.getAsString();
                String path = ResourceLocation.parse(id).getPath();
                helper.assertTrue(Files.exists(file.findResource("assets", MiddleManagement.MODID, "sounds", path + ".ogg")),
                        name + " has its .ogg file (" + path + ")");
            }
        }
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void machineOverlayReadsTheMachine(GameTestHelper helper) {
        BlockPos rel = new BlockPos(1, 1, 1);
        helper.setBlock(rel, ModBlocks.GOOP_CANISTER.get());
        GoopCanisterBlockEntity canister = (GoopCanisterBlockEntity) helper.getBlockEntity(rel);
        canister.input.insertItem(0, new ItemStack(ModItems.COMPANY_GOOP.get(), 12), false);
        CompoundTag data = new CompoundTag();
        MiddleManagementJadePlugin.MachineInfo.write(data, canister);
        List<Component> lines = MiddleManagementJadePlugin.MachineInfo.lines(data);
        helper.assertValueEqual(lines.size(), 1, "one line for a canister");
        helper.assertTrue(lines.get(0).getString().contains("12") && lines.get(0).getString().contains("576"),
                "it shows the Goop inside and the capacity: " + lines.get(0).getString());
        helper.succeed();
    }

    @GameTest(template = "test_pad", batch = "waypoints")
    public static void waypointsShowYourOffice(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.mock(helper);
        helper.assertTrue(WaypointService.marksFor(player).isEmpty(), "nothing on the map before you're hired");
        TowerData towers = TowerData.get(helper.getLevel());
        BlockPos origin = helper.absolutePos(BlockPos.ZERO).offset(-20, -1, -20);
        boolean existed = towers.at(origin) != null;
        if (!existed) towers.register(origin, 1);
        try {
            CareerData data = CareerService.get(player);
            data.hired = true;
            data.level = 1;
            data.tower = origin;
            data.towerDim = helper.getLevel().dimension();
            List<WaypointService.Mark> marks = WaypointService.marksFor(player);
            List<WaypointService.Mark> office = marks.stream().filter(m -> m.kind() == WaypointService.OFFICE).toList();
            helper.assertValueEqual(office.size(), 1, "exactly one office");
            helper.assertTrue(office.get(0).pos().equals(towers.at(origin).center()), "marked at the tower's middle");
            helper.assertTrue(WaypointService.load(WaypointService.save(marks)).equals(marks), "the list survives the trip to the client");
            helper.assertTrue(WaypointService.list(player) == marks.size(), "the chat list shows every place");
        } finally {
            if (!existed) towers.towers().remove(origin);
        }
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void batteryPackDoublesCharge(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.mock(helper);
        player.setGameMode(GameType.SURVIVAL);
        BlockPos rel = new BlockPos(1, 1, 1);
        helper.setBlock(rel, ModBlocks.ARMOR_STATION.get());
        ArmorStationBlockEntity be = (ArmorStationBlockEntity) helper.getBlockEntity(rel);
        ArmorStationMenu menu = new ArmorStationMenu(1, player.getInventory(), be);
        ItemStack suit = new ItemStack(GearItems.SYNERGY_CHESTPLATE.get());
        SuitPower.setCharge(suit, SuitPower.PIECE_CAPACITY * 2);
        helper.assertValueEqual(SuitPower.charge(suit), SuitPower.PIECE_CAPACITY, "without a battery a piece holds 240 charge");
        be.items.setStackInSlot(ArmorStationBlockEntity.SUIT, suit);
        be.items.setStackInSlot(ArmorStationBlockEntity.MODULE, new ItemStack(ModItems.SYNERGY_BATTERY.get()));
        menu.clickMenuButton(player, ArmorStationMenu.BUTTON_INSTALL);
        ItemStack fitted = be.items.getStackInSlot(ArmorStationBlockEntity.SUIT);
        helper.assertTrue(SuitPower.hasBattery(fitted), "the station fits the Battery Pack");
        helper.assertTrue(be.items.getStackInSlot(ArmorStationBlockEntity.MODULE).isEmpty(), "and uses it up");
        helper.assertValueEqual(SuitPower.capacity(fitted), SuitPower.PIECE_CAPACITY * 2, "double capacity");
        be.setTank(ArmorStationBlockEntity.TANK_CAPACITY);
        for (int i = 0; i < 200; i++) be.serverTick();
        helper.assertValueEqual(SuitPower.charge(be.items.getStackInSlot(ArmorStationBlockEntity.SUIT)), SuitPower.PIECE_CAPACITY * 2,
                "the station fills it to 480 charge");
        be.items.setStackInSlot(ArmorStationBlockEntity.MODULE, new ItemStack(ModItems.SYNERGY_BATTERY.get()));
        menu.clickMenuButton(player, ArmorStationMenu.BUTTON_INSTALL);
        helper.assertTrue(be.items.getStackInSlot(ArmorStationBlockEntity.MODULE).isEmpty(), "a second pack fits too (no cap)");
        helper.assertValueEqual(SuitPower.capacity(be.items.getStackInSlot(ArmorStationBlockEntity.SUIT)), SuitPower.PIECE_CAPACITY * 3, "triple capacity");
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void goopIsAnInfusionTypeWithMekanism(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        boolean alloyCraft = server.getRecipeManager().byKey(rl(MiddleManagement.MODID, "company_alloy")).isPresent();
        helper.assertTrue(alloyCraft, "Company Alloy can always be crafted");
        if (!ModList.get().isLoaded("mekanism")) {
            helper.succeed();
            return;
        }
        var chemicals = BuiltInRegistries.REGISTRY.get(rl("mekanism", "chemical"));
        helper.assertTrue(chemicals != null && chemicals.containsKey(rl(MiddleManagement.MODID, "goop")), "Goop is registered as a chemical");
        for (String id : List.of("compat/mekanism/metallurgic_infusing/company_alloy",
                "compat/mekanism/chemical_conversion/goop_from_company_goop",
                "compat/mekanism/chemical_conversion/goop_from_goop_block",
                "compat/mekanism/chemical_conversion/goop_from_enriched_goop",
                "compat/mekanism/chemical_conversion/goop_from_goop_blob")) {
            helper.assertTrue(server.getRecipeManager().byKey(rl(MiddleManagement.MODID, id)).isPresent(), "recipe loads: " + id);
        }
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void teamDirectiveRotationFitsTheTower(GameTestHelper helper) {
        Set<String> newTower = new HashSet<>(), bigTower = new HashSet<>();
        for (long week = 0; week < 60; week++) {
            TeamGoalData.Goal small = TeamGoals.roll("t|1", week, 1, 1);
            newTower.add(small.kind);
            helper.assertTrue(small.target > 0, "a goal always has a target");
            bigTower.add(TeamGoals.roll("t|2", week, 12, 4).kind);
        }
        helper.assertTrue(newTower.equals(Set.of(TeamGoals.HOSTILES, TeamGoals.TASKS)), "a brand-new tower only gets kills and assignments: " + newTower);
        helper.assertTrue(bigTower.contains(TeamGoals.BOSSES) && bigTower.contains(TeamGoals.SCANS), "a senior tower gets bosses and scans too: " + bigTower);
        int solo = TeamGoals.roll("t|3", 0, 1, 1).target, six = TeamGoals.roll("t|3", 0, 1, 6).target, sixty = TeamGoals.roll("t|3", 0, 1, 60).target;
        helper.assertTrue(six > solo && six < solo * 6, "a bigger team needs more, but not six times more");
        helper.assertValueEqual(sixty, six, "and it stops growing at six people");
        helper.succeed();
    }

    @GameTest(template = "test_pad", batch = "team_goals")
    public static void teamDirectivePaysEveryoneWhoHelped(GameTestHelper helper) {
        TowerData towers = TowerData.get(helper.getLevel());
        BlockPos origin = helper.absolutePos(BlockPos.ZERO).offset(-20, -1, -20);
        boolean existed = towers.at(origin) != null;
        if (!existed) towers.register(origin, 1);
        ServerPlayer a = TestPlayers.mock(helper), b = TestPlayers.mock(helper), idle = TestPlayers.mock(helper);
        try {
            for (ServerPlayer p : List.of(a, b, idle)) {
                CareerData d = CareerService.get(p);
                d.hired = true;
                d.level = 5;
                d.tower = origin;
                d.towerDim = helper.getLevel().dimension();
            }
            TeamGoalData.Goal goal = TeamGoals.goalFor(a);
            helper.assertTrue(goal != null && goal == TeamGoals.goalFor(b), "people at one tower share one goal");
            goal.kind = TeamGoals.TASKS;
            goal.target = 2;
            goal.progress = 0;
            goal.done = false;
            goal.contributors.clear();
            long ca = CareerService.get(a).credits, cb = CareerService.get(b).credits, ci = CareerService.get(idle).credits;
            TeamGoals.onTask(a, false);
            helper.assertTrue(goal.progress == 1 && !goal.done, "one assignment moves it along");
            TeamGoals.onTask(b, true);
            helper.assertTrue(goal.done, "the second finishes it");
            long pay = CareerLevels.directivePay(5);
            helper.assertValueEqual(CareerService.get(a).credits - ca, pay, "the first helper gets a directive's pay");
            helper.assertValueEqual(CareerService.get(b).credits - cb, pay, "so does the second");
            helper.assertValueEqual(CareerService.get(idle).credits, ci, "someone who didn't help gets nothing");
            TeamGoals.onTask(idle, false);
            helper.assertValueEqual(goal.progress, 2, "a finished goal stops counting");
            helper.assertTrue(TeamGoals.clientInfo(a, CareerService.get(a), towers.at(origin)).getBoolean("done"), "the desk shows it done");
        } finally {
            TeamGoalData.get(helper.getLevel().getServer()).goals.keySet().removeIf(k -> k.endsWith("|" + origin.asLong()));
            if (!existed) towers.towers().remove(origin);
        }
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void shareholdersEarnTitlesAfterLevelTwelve(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.mock(helper);
        CareerData data = CareerService.get(player);
        data.hired = true;
        data.level = 11;
        Shares.add(player, 5);
        helper.assertValueEqual(Shares.get(data), 0, "no shares before Level 12");
        // Set directly: setLevel(12) would start the takeover for the whole test server.
        data.level = 12;
        player.getInventory().clearContent();
        Shares.add(player, 9);
        helper.assertValueEqual(Shares.tier(data), -1, "no title at 9 shares");
        Shares.add(player, 1);
        helper.assertValueEqual(Shares.tier(data), 0, "10 shares makes you a Shareholder");
        helper.assertValueEqual(player.getInventory().countItem(ModItems.ENRICHED_GOOP.get()), 16, "with a grant of Enriched Goop");
        helper.assertTrue(player.getDisplayName().getString().contains("Shareholder"), "the title shows with your name: " + player.getDisplayName().getString());
        helper.assertValueEqual(Shares.dividendPercent(data), 1, "and a 1% dividend");
        helper.assertValueEqual(Shares.next(data), 25, "next milestone 25");
        helper.succeed();
    }
}
