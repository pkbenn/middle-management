package com.middlemanagement.gametest;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.middlemanagement.MiddleManagement;
import com.middlemanagement.career.CareerService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Round 13 quality pass: every block, item and entity the mod adds, run through the basics a player would do to it.
 * Each test collects every problem it finds and fails once with the whole list, so one run shows everything.
 * Each runs in its own batch, so the things they spawn can't bump into the feature tests.
 */
@GameTestHolder(MiddleManagement.MODID)
@PrefixGameTestTemplate(false)
public final class QaGameTests {
    private QaGameTests() {}

    /** The pack this is made for has over 20,000 items on sale; the table has to survive the trip at login. */
    @GameTest(template = "test_pad", batch = "qa_values_sync")
    public static void priceTableFitsABigPack(GameTestHelper helper) {
        CompoundTag shop = new CompoundTag();
        for (int i = 0; i < 50_000; i++) shop.putLongArray("some_other_mod:quite_a_long_item_name_" + i, new long[]{i, 8, 0});
        var sent = new com.middlemanagement.network.ValuesSyncPayload(shop, new CompoundTag(), shop);
        var buf = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), helper.getLevel().registryAccess(),
                net.neoforged.neoforge.network.connection.ConnectionType.NEOFORGE);
        com.middlemanagement.network.ValuesSyncPayload.STREAM_CODEC.encode(buf, sent);
        var got = com.middlemanagement.network.ValuesSyncPayload.STREAM_CODEC.decode(buf);
        helper.assertValueEqual(got.shop().size(), 50_000, "every item arrives");
        boolean refused = false;
        try {
            net.minecraft.network.codec.ByteBufCodecs.COMPOUND_TAG.encode(buf, shop);
            net.minecraft.network.codec.ByteBufCodecs.COMPOUND_TAG.decode(buf);
        } catch (RuntimeException e) {
            refused = true;
        }
        helper.assertTrue(refused, "a plain tag refuses a table this big, which is why the payload uses trusted ones");
        helper.succeed();
    }

    // ------------------------------------------------------------------ helpers

    private static boolean ours(ResourceLocation id) {
        return id != null && MiddleManagement.MODID.equals(id.getNamespace());
    }

    private static Path resource(String... path) {
        return ModList.get().getModFileById(MiddleManagement.MODID).getFile().findResource(path);
    }

    private static JsonObject json(Path path) throws Exception {
        try (Reader r = Files.newBufferedReader(path)) {
            return JsonParser.parseReader(r).getAsJsonObject();
        }
    }

    private static void finish(GameTestHelper helper, List<String> problems, String what) {
        if (problems.isEmpty()) {
            helper.succeed();
            return;
        }
        for (String p : problems) MiddleManagement.LOGGER.error("QA {}: {}", what, p);
        helper.fail(problems.size() + " " + what + " problem(s): " + String.join(" | ", problems.subList(0, Math.min(12, problems.size())))
                + (problems.size() > 12 ? " | ..." : ""));
    }

    private static String describe(Throwable t) {
        StackTraceElement at = null;
        for (StackTraceElement e : t.getStackTrace()) {
            if (e.getClassName().startsWith("com.middlemanagement") && !e.getClassName().contains(".gametest.")) {
                at = e;
                break;
            }
        }
        return t.getClass().getSimpleName() + (t.getMessage() == null ? "" : " '" + t.getMessage() + "'")
                + (at == null ? "" : " at " + at.getClassName().substring(at.getClassName().lastIndexOf('.') + 1) + ":" + at.getLineNumber());
    }

    /** Checks a model and its parents (ours only) exist and every texture they name is there. */
    private static void checkModel(String ref, List<String> problems, String owner, Set<String> seen) {
        ResourceLocation id = ResourceLocation.parse(ref);
        if (!ours(id) || !seen.add(ref)) return;
        Path p = resource("assets", id.getNamespace(), "models", id.getPath() + ".json");
        if (!Files.exists(p)) {
            problems.add(owner + ": missing model " + ref);
            return;
        }
        try {
            JsonObject m = json(p);
            if (m.has("textures")) {
                for (var e : m.getAsJsonObject("textures").entrySet()) {
                    if (!e.getValue().isJsonPrimitive()) continue;
                    String tex = e.getValue().getAsString();
                    if (tex.startsWith("#")) continue;
                    ResourceLocation t = ResourceLocation.parse(tex);
                    if (ours(t) && !Files.exists(resource("assets", t.getNamespace(), "textures", t.getPath() + ".png"))) {
                        problems.add(owner + ": model " + ref + " texture " + tex + " is missing");
                    }
                }
            }
            if (m.has("parent")) checkModel(m.get("parent").getAsString(), problems, owner, seen);
        } catch (Exception ex) {
            problems.add(owner + ": model " + ref + " unreadable: " + ex.getMessage());
        }
    }

    private static void collectModels(JsonElement e, Set<String> out) {
        if (e.isJsonObject()) {
            for (var kv : e.getAsJsonObject().entrySet()) {
                if (kv.getKey().equals("model") && kv.getValue().isJsonPrimitive()) out.add(kv.getValue().getAsString());
                else collectModels(kv.getValue(), out);
            }
        } else if (e.isJsonArray()) {
            for (JsonElement c : e.getAsJsonArray()) collectModels(c, out);
        }
    }

    /** Clears the pad back to air above the floor and removes anything spawned on it (players excepted). */
    private static void tidy(GameTestHelper helper) {
        for (int x = 0; x < 5; x++) {
            for (int y = 1; y < 3; y++) {
                for (int z = 0; z < 5; z++) {
                    helper.setBlock(new BlockPos(x, y, z), Blocks.AIR);
                }
            }
        }
        AABB box = new AABB(helper.absolutePos(new BlockPos(-4, -2, -4)).getCenter(), helper.absolutePos(new BlockPos(9, 8, 9)).getCenter());
        for (Entity e : helper.getLevel().getEntities((Entity) null, box, e -> !(e instanceof Player))) e.discard();
    }

    private static ServerPlayer employee(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.mock(helper);
        // Senior enough to use almost everything, short of the Level 12 ending (which is server-wide).
        CareerService.setLevel(player, 11);
        return player;
    }

    // ------------------------------------------------------------------ assets

    @GameTest(template = "test_pad", batch = "qa_assets")
    public static void everyBlockAndItemHasANameModelAndTextures(GameTestHelper helper) {
        List<String> problems = new ArrayList<>();
        JsonObject lang;
        try {
            lang = json(resource("assets", MiddleManagement.MODID, "lang", "en_us.json"));
        } catch (Exception ex) {
            helper.fail("can't read en_us.json: " + ex);
            return;
        }
        for (Item item : BuiltInRegistries.ITEM) {
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
            if (!ours(id)) continue;
            if (!lang.has(item.getDescriptionId())) problems.add(id.getPath() + ": no English name (" + item.getDescriptionId() + ")");
            checkModel(MiddleManagement.MODID + ":item/" + id.getPath(), problems, "item " + id.getPath(), new HashSet<>());
        }
        for (Block block : BuiltInRegistries.BLOCK) {
            ResourceLocation id = BuiltInRegistries.BLOCK.getKey(block);
            if (!ours(id)) continue;
            if (!lang.has(block.getDescriptionId())) problems.add(id.getPath() + ": no English block name");
            Path bs = resource("assets", MiddleManagement.MODID, "blockstates", id.getPath() + ".json");
            if (!Files.exists(bs)) {
                problems.add(id.getPath() + ": no blockstate file");
                continue;
            }
            try {
                Set<String> models = new HashSet<>();
                collectModels(json(bs), models);
                if (models.isEmpty()) problems.add(id.getPath() + ": blockstate names no models");
                Set<String> seen = new HashSet<>();
                for (String m : models) checkModel(m, problems, "block " + id.getPath(), seen);
            } catch (Exception ex) {
                problems.add(id.getPath() + ": blockstate unreadable: " + ex.getMessage());
            }
        }
        for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
            ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
            if (ours(id) && !lang.has(type.getDescriptionId())) problems.add(id.getPath() + ": no English entity name");
        }
        finish(helper, problems, "asset");
    }

    @GameTest(template = "test_pad", batch = "qa_assets")
    public static void everyRecipeAndLootTableLoads(GameTestHelper helper) {
        List<String> problems = new ArrayList<>();
        var server = helper.getLevel().getServer();
        var recipes = server.getResourceManager().listResources("recipe", rl -> ours(rl) && rl.getPath().endsWith(".json"));
        int loaded = 0;
        for (var entry : recipes.entrySet()) {
            String path = entry.getKey().getPath();
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, path.substring("recipe/".length(), path.length() - ".json".length()));
            if (server.getRecipeManager().byKey(id).isPresent()) {
                loaded++;
                continue;
            }
            // A recipe for another mod's machine is meant to stay out when that mod isn't installed.
            boolean optionalAndAbsent = false;
            try (Reader r = entry.getValue().openAsReader()) {
                JsonObject j = JsonParser.parseReader(r).getAsJsonObject();
                if (j.has("neoforge:conditions")) {
                    for (JsonElement c : j.getAsJsonArray("neoforge:conditions")) {
                        JsonObject co = c.getAsJsonObject();
                        if ("neoforge:mod_loaded".equals(co.get("type").getAsString()) && !ModList.get().isLoaded(co.get("modid").getAsString())) {
                            optionalAndAbsent = true;
                        }
                    }
                }
            } catch (Exception ex) {
                problems.add("recipe " + id.getPath() + " unreadable: " + ex.getMessage());
                continue;
            }
            if (!optionalAndAbsent) problems.add("recipe " + id.getPath() + " didn't load (bad ingredient, result or format)");
        }
        if (loaded == 0) problems.add("no recipes found at all");

        var tables = server.getResourceManager().listResources("loot_table", rl -> ours(rl) && rl.getPath().endsWith(".json"));
        for (var entry : tables.keySet()) {
            String path = entry.getPath();
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, path.substring("loot_table/".length(), path.length() - ".json".length()));
            if (server.reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, id)) == LootTable.EMPTY) {
                problems.add("loot table " + id.getPath() + " didn't load");
            }
        }
        // Every breakable block that drops something has a table.
        for (Block block : BuiltInRegistries.BLOCK) {
            ResourceLocation id = BuiltInRegistries.BLOCK.getKey(block);
            if (!ours(id) || block.getLootTable() == BuiltInLootTables.EMPTY) continue;
            if (block.defaultDestroyTime() < 0) continue; // unbreakable company furniture
            if (server.reloadableRegistries().getLootTable(block.getLootTable()) == LootTable.EMPTY) {
                problems.add(id.getPath() + " drops nothing when broken (no loot table)");
            }
        }
        finish(helper, problems, "data");
    }

    // ------------------------------------------------------------------ blocks

    @GameTest(template = "test_pad", batch = "qa_blocks", timeoutTicks = 200)
    public static void everyBlockPlacesRunsSavesUsesAndBreaks(GameTestHelper helper) {
        List<String> problems = new ArrayList<>();
        ServerLevel level = helper.getLevel();
        ServerPlayer player = employee(helper);
        BlockPos rel = new BlockPos(2, 1, 2);
        BlockPos at = helper.absolutePos(rel);
        int checked = 0;
        for (Block block : BuiltInRegistries.BLOCK) {
            ResourceLocation id = BuiltInRegistries.BLOCK.getKey(block);
            if (!ours(id)) continue;
            checked++;
            String step = "place";
            try {
                player.teleportTo(at.getX() + 0.5, at.getY(), at.getZ() - 0.5);
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                level.setBlock(at, block.defaultBlockState(), 3);
                BlockState state = level.getBlockState(at);
                step = "setPlacedBy";
                block.setPlacedBy(level, at, state, player, new ItemStack(block.asItem()));
                state = level.getBlockState(at);
                BlockEntity be = level.getBlockEntity(at);
                if (be != null) {
                    step = "tick";
                    @SuppressWarnings("unchecked")
                    net.minecraft.world.level.block.entity.BlockEntityType<BlockEntity> beType =
                            (net.minecraft.world.level.block.entity.BlockEntityType<BlockEntity>) be.getType();
                    BlockEntityTicker<BlockEntity> ticker = state.getTicker(level, beType);
                    if (ticker != null) {
                        for (int i = 0; i < 40; i++) ticker.tick(level, at, level.getBlockState(at), be);
                    }
                    step = "save/load";
                    be = level.getBlockEntity(at);
                    if (be != null) {
                        CompoundTag saved = be.saveWithFullMetadata(level.registryAccess());
                        BlockEntity copy = BlockEntity.loadStatic(at, level.getBlockState(at), saved, level.registryAccess());
                        if (copy == null) {
                            problems.add(id.getPath() + ": block entity didn't load back from its save");
                        } else {
                            CompoundTag again = copy.saveWithFullMetadata(level.registryAccess());
                            if (!again.equals(saved)) {
                                Set<String> diff = new HashSet<>();
                                for (String k : saved.getAllKeys()) if (!saved.get(k).equals(again.get(k))) diff.add(k);
                                for (String k : again.getAllKeys()) if (!saved.contains(k)) diff.add(k);
                                problems.add(id.getPath() + ": save -> load -> save changes " + diff);
                            }
                        }
                    }
                }
                state = level.getBlockState(at);
                if (state.isRandomlyTicking()) {
                    step = "randomTick";
                    for (int i = 0; i < 5; i++) state.randomTick(level, at, level.getRandom());
                }
                state = level.getBlockState(at);
                if (!state.isAir()) {
                    step = "use";
                    BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(at), Direction.NORTH, at, false);
                    state.useWithoutItem(level, player, hit);
                    player.closeContainer();
                    step = "neighborChanged";
                    level.getBlockState(at).handleNeighborChanged(level, at, Blocks.STONE, at.below(), false);
                }
                step = "break";
                level.destroyBlock(at, true, player);
            } catch (Throwable t) {
                MiddleManagement.LOGGER.error("QA block {} failed at {}", id, step, t);
                problems.add(id.getPath() + " (" + step + "): " + describe(t));
            } finally {
                try {
                    player.closeContainer();
                    if (player.isPassenger()) player.stopRiding();
                    tidy(helper);
                } catch (Throwable ignored) {
                    // Keep going: the next block still deserves a turn.
                }
            }
        }
        if (checked < 20) problems.add("only " + checked + " blocks found");
        finish(helper, problems, "block");
    }

    // ------------------------------------------------------------------ items

    /** Items whose use reshapes the world far past a 5x5 pad. They have their own tests. */
    private static final Set<String> BIG_BUILDS = Set.of("branch_charter");

    @GameTest(template = "test_pad", batch = "qa_items", timeoutTicks = 200)
    public static void everyItemUsesWithoutTrouble(GameTestHelper helper) {
        List<String> problems = new ArrayList<>();
        ServerLevel level = helper.getLevel();
        ServerPlayer player = employee(helper);
        BlockPos floor = helper.absolutePos(new BlockPos(2, 0, 2));
        int checked = 0;
        for (Item item : BuiltInRegistries.ITEM) {
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
            if (!ours(id)) continue;
            checked++;
            String step = "use";
            try {
                player.teleportTo(floor.getX() + 0.5, floor.getY() + 1, floor.getZ() - 0.5);
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
                ItemStack held = player.getMainHandItem();
                InteractionResultHolder<ItemStack> r = held.use(level, player, InteractionHand.MAIN_HAND);
                player.setItemInHand(InteractionHand.MAIN_HAND, r.getObject());
                if (player.isUsingItem()) {
                    step = "finish using";
                    ItemStack after = player.getUseItem().finishUsingItem(level, player);
                    player.stopUsingItem();
                    player.setItemInHand(InteractionHand.MAIN_HAND, after);
                }
                player.closeContainer();
                if (!BIG_BUILDS.contains(id.getPath())) {
                    step = "use on a block";
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
                    BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(floor).add(0, 0.5, 0), Direction.UP, floor, false);
                    player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
                    player.closeContainer();
                }
                step = "tooltip";
                List<net.minecraft.network.chat.Component> lines = new ArrayList<>();
                new ItemStack(item).getItem().appendHoverText(new ItemStack(item), Item.TooltipContext.of(level), lines,
                        net.minecraft.world.item.TooltipFlag.NORMAL);
            } catch (Throwable t) {
                MiddleManagement.LOGGER.error("QA item {} failed at {}", id, step, t);
                problems.add(id.getPath() + " (" + step + "): " + describe(t));
            } finally {
                try {
                    player.closeContainer();
                    if (player.isPassenger()) player.stopRiding();
                    tidy(helper);
                } catch (Throwable ignored) {
                    // next item
                }
            }
        }
        if (checked < 40) problems.add("only " + checked + " items found");
        finish(helper, problems, "item");
    }

    // ------------------------------------------------------------------ entities

    @GameTest(template = "test_pad", batch = "qa_entities", timeoutTicks = 200)
    public static void everyEntitySpawnsTicksSavesAndInteracts(GameTestHelper helper) {
        List<String> problems = new ArrayList<>();
        ServerLevel level = helper.getLevel();
        ServerPlayer player = employee(helper);
        Vec3 spot = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(2, 1, 2)));
        int checked = 0;
        for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
            ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
            if (!ours(id)) continue;
            checked++;
            String step = "create";
            Entity e = null;
            Entity copy = null;
            try {
                e = type.create(level);
                if (e == null) {
                    problems.add(id.getPath() + ": can't be created");
                    continue;
                }
                e.moveTo(spot.x, spot.y, spot.z, 0, 0);
                step = "spawn";
                level.addFreshEntity(e);
                step = "tick";
                for (int i = 0; i < 40 && !e.isRemoved(); i++) e.tick();
                step = "save/load";
                CompoundTag saved = new CompoundTag();
                if (e.save(saved)) {
                    copy = EntityType.create(saved, level).orElse(null);
                    if (copy == null) problems.add(id.getPath() + ": didn't load back from its save");
                    else if (copy.getType() != type) problems.add(id.getPath() + ": loaded back as " + copy.getType());
                }
                if (!e.isRemoved()) {
                    step = "right-click";
                    player.teleportTo(spot.x, spot.y, spot.z - 1.5);
                    player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    player.interactOn(e, InteractionHand.MAIN_HAND);
                    player.closeContainer();
                    if (player.isPassenger()) {
                        step = "ride";
                        for (int i = 0; i < 10; i++) e.tick();
                        player.stopRiding();
                    }
                }
                if (!e.isRemoved()) {
                    step = "hit";
                    e.hurt(player.damageSources().playerAttack(player), 1.0F);
                    for (int i = 0; i < 5 && !e.isRemoved(); i++) e.tick();
                }
            } catch (Throwable t) {
                MiddleManagement.LOGGER.error("QA entity {} failed at {}", id, step, t);
                problems.add(id.getPath() + " (" + step + "): " + describe(t));
            } finally {
                try {
                    player.closeContainer();
                    if (player.isPassenger()) player.stopRiding();
                    if (e != null) e.discard();
                    if (copy != null) copy.discard();
                    tidy(helper);
                } catch (Throwable ignored) {
                    // next entity
                }
            }
        }
        if (checked < 5) problems.add("only " + checked + " entity types found");
        finish(helper, problems, "entity");
    }

    // ------------------------------------------------------------------ saves

    /**
     * Everything the mod saves comes back the same after a restart: every world-wide save file, and a busy employee's
     * career and filing drawer. Each is saved, loaded into a fresh copy and saved again; the two saves must match.
     */
    @GameTest(template = "test_pad", batch = "qa_saves")
    public static void savesComeBackTheSame(GameTestHelper helper) {
        List<String> problems = new ArrayList<>();
        var server = helper.getLevel().getServer();
        var registries = helper.getLevel().registryAccess();
        // Something in the takeover save, put back as it was afterwards.
        var takeover = com.middlemanagement.ending.TakeoverData.get(server);
        boolean wasBegun = takeover.begun;
        long wasTicks = takeover.ticks;
        takeover.begun = true;
        takeover.ticks = 12_345;
        String[][] files = {
                {"com.middlemanagement.machine.MachineLimits", "server"},
                {"com.middlemanagement.economy.GoopAccounts", "server"},
                {"com.middlemanagement.outreach.TerritoryData", "server"},
                {"com.middlemanagement.outreach.CameraData", "server"},
                {"com.middlemanagement.company.EmployeeOfMonth$Data", "server"},
                {"com.middlemanagement.transit.TransitData", "server"},
                {"com.middlemanagement.ending.TakeoverData", "server"},
                {"com.middlemanagement.worldgen.TowerData", "level"}};
        for (String[] f : files) {
            String name = f[0].substring(f[0].lastIndexOf('.') + 1);
            try {
                Class<?> cls = Class.forName(f[0]);
                java.lang.reflect.Method get = f[1].equals("server")
                        ? cls.getDeclaredMethod("get", net.minecraft.server.MinecraftServer.class)
                        : cls.getDeclaredMethod("get", ServerLevel.class);
                get.setAccessible(true);
                net.minecraft.world.level.saveddata.SavedData data = (net.minecraft.world.level.saveddata.SavedData)
                        get.invoke(null, f[1].equals("server") ? server : helper.getLevel());
                CompoundTag first = data.save(new CompoundTag(), registries);
                java.lang.reflect.Method load = cls.getDeclaredMethod("load", CompoundTag.class, net.minecraft.core.HolderLookup.Provider.class);
                load.setAccessible(true);
                net.minecraft.world.level.saveddata.SavedData copy = (net.minecraft.world.level.saveddata.SavedData) load.invoke(null, first.copy(), registries);
                CompoundTag second = copy.save(new CompoundTag(), registries);
                if (!first.equals(second)) problems.add(name + ": save -> load -> save differs (" + first.getAllKeys() + ")");
            } catch (java.lang.reflect.InvocationTargetException e) {
                problems.add(name + ": " + describe(e.getCause()));
            } catch (Throwable t) {
                problems.add(name + ": " + describe(t));
            }
        }
        takeover.begun = wasBegun;
        takeover.ticks = wasTicks;

        // A busy employee: level, credits, tasks, a pending reward, a filled drawer.
        try {
            ServerPlayer player = employee(helper);
            com.middlemanagement.career.CareerData data = CareerService.get(player);
            data.credits = 987_654;
            CompoundTag first = data.save();
            com.middlemanagement.career.CareerData copy = new com.middlemanagement.career.CareerData();
            copy.load(first.copy());
            CompoundTag second = copy.save();
            if (!first.equals(second)) {
                Set<String> diff = new HashSet<>();
                for (String k : first.getAllKeys()) if (!java.util.Objects.equals(first.get(k), second.get(k))) diff.add(k);
                problems.add("career: save -> load -> save changes " + diff);
            }
            if (copy.level != data.level || copy.credits != data.credits || copy.active.size() != data.active.size()) {
                problems.add("career: level/credits/tasks didn't come back");
            }
            var drawer = player.getData(com.middlemanagement.registry.ModAttachments.FILING_CABINET.get());
            drawer.items.setItem(3, new ItemStack(net.minecraft.world.item.Items.EMERALD, 7));
            CompoundTag d1 = drawer.serializeNBT(registries);
            var drawer2 = new com.middlemanagement.keycard.FilingCabinetData();
            drawer2.deserializeNBT(registries, d1.copy());
            if (!drawer2.items.getItem(3).is(net.minecraft.world.item.Items.EMERALD) || drawer2.items.getItem(3).getCount() != 7) {
                problems.add("filing drawer: items didn't come back");
            }
        } catch (Throwable t) {
            problems.add("player data: " + describe(t));
        }
        finish(helper, problems, "save");
    }
}
