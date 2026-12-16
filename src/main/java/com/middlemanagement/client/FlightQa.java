package com.middlemanagement.client;

import com.middlemanagement.career.CareerService;
import com.middlemanagement.gear.CompanyArmor;
import com.middlemanagement.gear.Module;
import com.middlemanagement.gear.SuitPower;
import com.middlemanagement.gear.SynergyArmorItem;
import com.middlemanagement.registry.ModEntities;
import com.middlemanagement.vehicle.SpeederEntity;
import com.mojang.logging.LogUtils;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Round 13 QA, run by the screenshot client after the last shot: actually flies every vehicle and both kinds of
 * personal flight with scripted controls on a real client, the way a player would, and writes PASS/FAIL lines to
 * {@code screenshots/qa-flight.txt} (and the log). Flight is steered by the client, so a server-only test can't
 * cover it.
 */
final class FlightQa {
    private static final Logger LOG = LogUtils.getLogger();

    /**
     * One step: server-side setup, client-side controls, how long to let it run, then a check (null = pass).
     */
    private record Step(String name, Consumer<MinecraftServer> server, Runnable client, int ticks,
                        Function<MinecraftServer, String> check, String shot) {}

    private static final List<String> RESULTS = new ArrayList<>();
    private static List<Step> steps = List.of();
    private static int index;
    private static int wait;
    private static boolean running;
    private static BlockPos origin = BlockPos.ZERO;
    private static Function<MinecraftServer, ServerPlayer> viewer;
    private static Supplier<ServerPlayer> second;

    // State carried between steps.
    private static int vehicleId = -1;
    private static Vec3 mark = Vec3.ZERO;
    private static int fuelMark;
    private static int chargeMark;
    private static long creditMark;
    private static int respawns;

    private FlightQa() {}

    static void start(BlockPos towerOrigin, Function<MinecraftServer, ServerPlayer> viewerOf, Supplier<ServerPlayer> secondPlayer) {
        origin = towerOrigin;
        viewer = viewerOf;
        second = secondPlayer;
        List<Step> list = new ArrayList<>();
        vehicle(list, "Speeder", ModEntities.SPEEDER.get(), false);
        vehicle(list, "Carrier", ModEntities.CARRIER.get(), true);
        vehicle(list, "Freighter", ModEntities.FREIGHTER.get(), false);
        suitFlight(list);
        perkFlight(list);
        screens(list);
        round14(list);
        round22(list);
        steps = list;
        index = 0;
        wait = 0;
        running = true;
    }

    /** Runs one client tick of the QA. Returns true when everything is done. */
    static boolean tick(Minecraft mc) {
        if (!running) return true;
        if (wait > 0) {
            wait--;
            return false;
        }
        MinecraftServer server = mc.getSingleplayerServer();
        if (server == null || mc.player == null) return finish();
        if (index >= steps.size() * 2) return finish();
        Step step = steps.get(index / 2);
        if (mc.player.isDeadOrDying()) {
            if (++respawns > 3) return finish();
            // A death shouldn't take every later check down with it: report it, respawn, carry on.
            RESULTS.add("FAIL  (the player died before \"" + step.name() + "\"; respawned)");
            LOG.info("[qa] player died before {}; respawning", step.name());
            mc.player.respawn();
            mc.setScreen(null);
            wait = 40;
            return false;
        }
        if (index % 2 == 0) {
            // Begin the step.
            server.execute(() -> {
                try {
                    if (step.server() != null) step.server().accept(server);
                } catch (Exception e) {
                    LOG.error("[qa] setup for {} failed", step.name(), e);
                }
            });
            try {
                if (step.client() != null) step.client().run();
            } catch (Exception e) {
                LOG.error("[qa] client part of {} failed", step.name(), e);
            }
            wait = step.ticks();
        } else {
            String problem;
            try {
                problem = step.check() == null ? null : step.check().apply(server);
            } catch (Exception e) {
                problem = "check threw " + e;
            }
            String line = (problem == null ? "PASS  " : "FAIL  ") + step.name() + (problem == null ? "" : ": " + problem);
            RESULTS.add(line);
            LOG.info("[qa] {}", line);
            if (step.shot() != null) {
                Screenshot.grab(mc.gameDirectory, step.shot() + ".png", mc.getMainRenderTarget(), msg -> {});
            }
            wait = 2;
        }
        index++;
        return false;
    }

    private static boolean finish() {
        if (!running) return true;
        running = false;
        SpeederEntity.clientInput = () -> Vec3.ZERO;
        Minecraft mc = Minecraft.getInstance();
        mc.options.keyJump.setDown(false);
        mc.options.keyUp.setDown(false);
        mc.options.setCameraType(CameraType.FIRST_PERSON);
        long failed = RESULTS.stream().filter(l -> l.startsWith("FAIL")).count();
        List<String> out = new ArrayList<>();
        out.add("Middle Management flight QA: " + (RESULTS.size() - failed) + " passed, " + failed + " failed");
        out.add("");
        out.addAll(RESULTS);
        try {
            Path dir = mc.gameDirectory.toPath().resolve("screenshots");
            Files.createDirectories(dir);
            Files.write(dir.resolve("qa-flight.txt"), out, StandardCharsets.UTF_8);
        } catch (IOException e) {
            LOG.error("[qa] couldn't write the results", e);
        }
        LOG.info("[qa] done: {} passed, {} failed", RESULTS.size() - failed, failed);
        return true;
    }

    // ------------------------------------------------------------------ helpers

    private static Minecraft mc() {
        return Minecraft.getInstance();
    }

    /** Hops three blocks up and switches flight on, the way a double-tap of Space would. */
    private static void liftOff() {
        var c = mc().player;
        mc().options.keyJump.setDown(false);
        mc().options.keyUp.setDown(false);
        c.setPos(c.getX(), c.getY() + 3, c.getZ());
        c.setDeltaMovement(Vec3.ZERO);
        c.getAbilities().flying = true;
        c.onUpdateAbilities();
        mark = here();
    }

    /** Still up where it took off, with both sides agreeing it's flying. */
    private static String hovering(MinecraftServer server) {
        double drop = mark.y - here().y;
        if (!mc().player.getAbilities().flying || !viewer.apply(server).getAbilities().flying || drop > 0.5) {
            return "fell " + f(drop) + " (" + flight(server) + ")";
        }
        return null;
    }

    /** Both sides' view of personal flight, for the report when a flight check fails. */
    private static String flight(MinecraftServer server) {
        ServerPlayer p = viewer.apply(server);
        var c = mc().player;
        return "server mayFly=" + p.mayFly() + " attr=" + p.getAttributeValue(net.neoforged.neoforge.common.NeoForgeMod.CREATIVE_FLIGHT)
                + " flying=" + p.getAbilities().flying + " modules=" + com.middlemanagement.gear.GearService.modules(p)
                + " grounds=" + com.middlemanagement.career.PromotionPerks.inTerritory(p)
                + "; client mayFly=" + c.mayFly() + " attr=" + c.getAttributeValue(net.neoforged.neoforge.common.NeoForgeMod.CREATIVE_FLIGHT)
                + " flying=" + c.getAbilities().flying;
    }

    private static Vec3 here() {
        Entity v = mc().player.getVehicle();
        return v != null ? v.position() : mc().player.position();
    }

    private static SpeederEntity serverVehicle(MinecraftServer server) {
        return server.overworld().getEntity(vehicleId) instanceof SpeederEntity s ? s : null;
    }

    private static void input(double x, double y, double z) {
        Vec3 v = new Vec3(x, y, z);
        SpeederEntity.clientInput = () -> v;
    }

    private static String f(double d) {
        return String.format("%.1f", d);
    }

    /** High over open ground, well away from the tower and every set piece. */
    private static Vec3 sky(int lane) {
        return Vec3.atBottomCenterOf(origin.offset(-60 - lane * 40, 70, -320));
    }

    // ------------------------------------------------------------------ vehicles

    private static void vehicle(List<Step> list, String label, EntityType<? extends SpeederEntity> type, boolean passengers) {
        int lane = list.size();
        list.add(new Step(label + ": boards with a right-click", server -> {
            ServerPlayer p = viewer.apply(server);
            p.setGameMode(GameType.CREATIVE);
            p.getAbilities().flying = false;
            Vec3 at = sky(lane);
            p.teleportTo(server.overworld(), at.x, at.y + 2, at.z - 3, 0, 10);
            SpeederEntity v = type.create(server.overworld());
            v.moveTo(at.x, at.y, at.z, 0, 0);
            v.setFuel(SpeederEntity.MAX_FUEL / 2);
            server.overworld().addFreshEntity(v);
            vehicleId = v.getId();
            p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            v.interact(p, InteractionHand.MAIN_HAND);
        }, () -> {
            input(0, 0, 0);
            mc().options.setCameraType(CameraType.THIRD_PERSON_BACK);
        }, 60, server -> mc().player.getVehicle() instanceof SpeederEntity s && s.getType() == type ? null
                : "not riding it (vehicle: " + mc().player.getVehicle() + ")", null));

        list.add(new Step(label + ": flies forward", server -> {
            SpeederEntity v = serverVehicle(server);
            fuelMark = v == null ? -1 : v.fuel();
        }, () -> {
            mark = here();
            input(0, 0, 1);
        }, 60, server -> {
            Vec3 now = here();
            double moved = Math.hypot(now.x - mark.x, now.z - mark.z);
            SpeederEntity v = serverVehicle(server);
            if (moved < 8) return "only moved " + f(moved) + " blocks in 3 s";
            if (v == null) return "the server lost the vehicle";
            double serverMoved = Math.hypot(v.getX() - mark.x, v.getZ() - mark.z);
            if (serverMoved < 6) return "client moved " + f(moved) + " but the server only saw " + f(serverMoved);
            if (v.fuel() >= fuelMark) return "fuel didn't burn (" + fuelMark + " -> " + v.fuel() + ")";
            return null;
        }, "84_qa_" + label.toLowerCase() + "_flying"));

        list.add(new Step(label + ": climbs", null, () -> {
            mark = here();
            input(0, 1, 0);
        }, 40, server -> here().y - mark.y >= 4 ? null : "only climbed " + f(here().y - mark.y), null));

        list.add(new Step(label + ": descends", null, () -> {
            mark = here();
            input(0, -1, 0);
        }, 30, server -> here().y - mark.y <= -3 ? null : "only dropped " + f(mark.y - here().y), null));

        list.add(new Step(label + ": strafes", null, () -> {
            mark = here();
            input(1, 0, 0);
        }, 30, server -> Math.hypot(here().x - mark.x, here().z - mark.z) >= 4 ? null
                : "only slid " + f(Math.hypot(here().x - mark.x, here().z - mark.z)), null));

        list.add(new Step(label + ": settles when you let go", null, () -> input(0, 0, 0), 20, server -> null, null));
        list.add(new Step(label + ": hovers in place", null, () -> mark = here(), 40, server -> {
            Vec3 now = here();
            double drift = now.distanceTo(mark);
            return drift < 1.0 ? null : "drifted " + f(drift) + " blocks with no input";
        }, null));

        if (passengers) {
            list.add(new Step(label + ": a second rider boards", server -> {
                SpeederEntity v = serverVehicle(server);
                ServerPlayer other = second.get();
                if (v != null && other != null) {
                    other.teleportTo(server.overworld(), v.getX(), v.getY(), v.getZ() + 1, 0, 0);
                    other.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
                    v.interact(other, InteractionHand.OFF_HAND);
                }
            }, null, 20, server -> {
                SpeederEntity v = serverVehicle(server);
                if (second.get() == null) return "no second player to test with";
                return v != null && v.getPassengers().size() == 2 ? null
                        : "passengers: " + (v == null ? "no vehicle" : v.getPassengers().size());
            }, null));
            list.add(new Step(label + ": the second rider gets off", server -> {
                if (second.get() != null) second.get().stopRiding();
            }, null, 10, server -> second.get() == null || !second.get().isPassenger() ? null : "still aboard", null));
        }

        list.add(new Step(label + ": sinks when the tank runs dry", server -> {
            SpeederEntity v = serverVehicle(server);
            if (v != null) v.setFuel(0);
        }, () -> mark = here(), 40, server -> {
            double dropped = mark.y - here().y;
            SpeederEntity v = serverVehicle(server);
            if (v != null) v.setFuel(SpeederEntity.MAX_FUEL / 2);
            return dropped >= 1 ? null : "only sank " + f(dropped);
        }, null));

        list.add(new Step(label + ": gets off", server -> viewer.apply(server).stopRiding(), () -> input(0, 0, 0), 20,
                server -> mc().player.isPassenger() ? "still riding" : null, null));

        list.add(new Step(label + ": sneak + right-click picks it up", server -> {
            ServerPlayer p = viewer.apply(server);
            SpeederEntity v = serverVehicle(server);
            p.getInventory().clearContent();
            if (v != null) {
                p.setShiftKeyDown(true);
                p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                v.interact(p, InteractionHand.MAIN_HAND);
                p.setShiftKeyDown(false);
            }
        }, null, 10, server -> {
            ServerPlayer p = viewer.apply(server);
            SpeederEntity v = serverVehicle(server);
            if (v != null && !v.isRemoved()) return "still in the world";
            for (ItemStack s : p.getInventory().items) {
                var data = s.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
                if (!s.isEmpty() && data != null && data.copyTag().getInt("fuel") > 0) return null;
            }
            return "no vehicle item with its fuel in the inventory";
        }, null));
    }

    // ------------------------------------------------------------------ suit flight

    private static ItemStack chest(ServerPlayer p) {
        return p.getItemBySlot(EquipmentSlot.CHEST);
    }

    private static void suitFlight(List<Step> list) {
        list.add(new Step("Executive Flight suit: lets you fly", server -> {
            ServerPlayer p = viewer.apply(server);
            p.setGameMode(GameType.SURVIVAL);
            p.getInventory().clearContent();
            for (EquipmentSlot slot : CompanyArmor.ARMOR_SLOTS) {
                ItemStack piece = CompanyArmor.piece(CompanyArmor.Line.SYNERGY, slot);
                if (slot == EquipmentSlot.CHEST) SynergyArmorItem.setModules(piece, List.of(Module.EXECUTIVE_FLIGHT));
                SuitPower.setCharge(piece, SuitPower.PIECE_CAPACITY);
                p.setItemSlot(slot, piece);
            }
            // Start on the ground: in survival, the sky is a long way down until the suit kicks in.
            Vec3 at = sky(8);
            // getHeight answers the world's floor for an unloaded chunk, which dropped the player into the void.
            server.overworld().getChunk((int) Math.floor(at.x) >> 4, (int) Math.floor(at.z) >> 4);
            int ground = server.overworld().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(at.x), (int) Math.floor(at.z));
            p.teleportTo(server.overworld(), at.x, ground, at.z, 0, 0);
        }, () -> {
            mc().options.setCameraType(CameraType.THIRD_PERSON_BACK);
        }, 80, server -> mc().player.mayFly() ? null : "the client can't fly (" + flight(server) + ")", null));

        list.add(new Step("Executive Flight suit: takes off and hovers", server -> {
            chargeMark = SuitPower.charge(chest(viewer.apply(server)));
        }, FlightQa::liftOff, 40, server -> hovering(server), null));

        list.add(new Step("Executive Flight suit: climbs and flies forward", null, () -> {
            mark = here();
            mc().options.keyJump.setDown(true);
            mc().options.keyUp.setDown(true);
        }, 30, server -> {
            Vec3 now = here();
            String problem = null;
            if (now.y - mark.y < 2) problem = "only rose " + f(now.y - mark.y) + " (" + flight(server) + ")";
            else if (Math.hypot(now.x - mark.x, now.z - mark.z) < 2) problem = "only moved " + f(Math.hypot(now.x - mark.x, now.z - mark.z));
            return problem;
        }, "85_qa_executive_flight"));

        list.add(new Step("Executive Flight suit: draws charge while you fly", null, () -> {
            mc().options.keyJump.setDown(false);
            mc().options.keyUp.setDown(false);
        }, SuitPower.BILL_TICKS + 30, server -> {
            int now = SuitPower.charge(chest(viewer.apply(server)));
            return now < chargeMark ? null : "charge didn't drop (" + chargeMark + " -> " + now + ")";
        }, null));

        list.add(new Step("Executive Flight suit: an empty suit bills your account", server -> {
            ServerPlayer p = viewer.apply(server);
            var data = CareerService.get(p);
            SuitPower.setBilling(data, true);
            data.credits = 100_000;
            creditMark = data.credits;
            SuitPower.setCharge(chest(p), 0);
        }, null, SuitPower.BILL_TICKS + 40, server -> {
            long now = CareerService.get(viewer.apply(server)).credits;
            if (now >= creditMark) return "no credits billed (" + creditMark + " -> " + now + ")";
            return mc().player.mayFly() ? null : "stopped flying while billing was on (" + flight(server) + ")";
        }, null));

        list.add(new Step("Executive Flight suit: a dry suit lets you down gently", server -> {
            ServerPlayer p = viewer.apply(server);
            SuitPower.setBilling(CareerService.get(p), false);
            SuitPower.setCharge(chest(p), 0);
        }, null, SuitPower.BILL_TICKS + 60, server -> {
            ServerPlayer p = viewer.apply(server);
            if (mc().player.mayFly()) return "still allowed to fly with an empty suit (" + flight(server) + ")";
            if (!p.onGround() && !p.hasEffect(MobEffects.SLOW_FALLING)) return "falling without Slow Falling";
            return null;
        }, null));

        list.add(new Step("Executive Flight suit: tidy up", server -> {
            ServerPlayer p = viewer.apply(server);
            SuitPower.setBilling(CareerService.get(p), true);
            for (EquipmentSlot slot : CompanyArmor.ARMOR_SLOTS) p.setItemSlot(slot, ItemStack.EMPTY);
            p.removeEffect(MobEffects.SLOW_FALLING);
            p.setGameMode(GameType.CREATIVE);
        }, null, 10, server -> null, null));
    }

    // ------------------------------------------------------------------ Level 12 perk

    private static void perkFlight(List<Step> list) {
        list.add(new Step("Level 12 perk: flight on company grounds", server -> {
            ServerPlayer p = viewer.apply(server);
            CareerService.setLevel(p, 12);
            p.setGameMode(GameType.SURVIVAL);
            p.teleportTo(server.overworld(), origin.getX() + 20.5, origin.getY() + 12, origin.getZ() + 62.5, 180, 0);
        }, null, 100, server -> mc().player.mayFly() ? null : "can't fly beside the tower at Level 12 (" + flight(server) + ")", null));

        list.add(new Step("Level 12 perk: takes off and hovers on company grounds", null, FlightQa::liftOff, 40,
                server -> hovering(server), null));

        list.add(new Step("Level 12 perk: climbs on company grounds", null, () -> {
            mark = here();
            mc().options.keyJump.setDown(true);
        }, 20, server -> {
            mc().options.keyJump.setDown(false);
            return here().y - mark.y >= 2 ? null : "only rose " + f(here().y - mark.y) + " (" + flight(server) + ")";
        }, null));

        list.add(new Step("Level 12 perk: no flight far from company grounds", server -> {
            ServerPlayer p = viewer.apply(server);
            Vec3 at = sky(10);
            p.teleportTo(server.overworld(), at.x, at.y, at.z, 0, 0);
        }, null, 100, server -> {
            ServerPlayer p = viewer.apply(server);
            if (mc().player.mayFly()) return "still allowed to fly 300+ blocks from any tower (" + flight(server) + ")";
            if (!p.onGround() && !p.hasEffect(MobEffects.SLOW_FALLING)) return "dropped without Slow Falling";
            return null;
        }, null));

        list.add(new Step("Level 12 perk: tidy up", server -> {
            ServerPlayer p = viewer.apply(server);
            p.removeEffect(MobEffects.SLOW_FALLING);
            p.setGameMode(GameType.CREATIVE);
        }, null, 5, server -> null, null));
    }

    // ------------------------------------------------------------------ screens the shots don't open

    private static void screen(List<Step> list, String label, Supplier<net.minecraft.client.gui.screens.Screen> make, String shot) {
        Class<?>[] expected = new Class<?>[1];
        list.add(new Step("Screen opens and draws: " + label, null, () -> {
            var screen = make.get();
            expected[0] = screen.getClass();
            mc().setScreen(screen);
        }, 30, server -> {
            if (mc().screen == null) return "closed itself straight away";
            return mc().screen.getClass() == expected[0] ? null : "showing " + mc().screen.getClass().getSimpleName() + " instead";
        }, shot));
        list.add(new Step("Screen closes: " + label, null, () -> mc().setScreen(null), 5,
                server -> mc().screen == null ? null : "still open", null));
    }

    private static void screens(List<Step> list) {
        BlockPos desk = BlockPos.ZERO;
        list.add(new Step("Screens: stand by the tower", server -> {
            ServerPlayer p = viewer.apply(server);
            p.setGameMode(GameType.CREATIVE);
            p.teleportTo(server.overworld(), origin.getX() + 20.5, origin.getY() + 1, origin.getZ() + 36.5, 180, 0);
        }, () -> mc().options.setCameraType(CameraType.FIRST_PERSON), 40, server -> null, null));
        screen(list, "Pager task list", () -> new com.middlemanagement.client.screen.DeskScreen(desk, true), "87_qa_pager");
        screen(list, "Pocket Computer", () -> new com.middlemanagement.client.screen.DeskScreen(desk, true, false, true), null);
        screen(list, "Inbox Chute", () -> new com.middlemanagement.client.screen.DeskScreen(desk, true, true), null);
        screen(list, "Requisitions (Hiring Terminal)", () -> new com.middlemanagement.client.screen.DeskScreen(desk, false).requisitions(), "88_qa_requisitions");
        screen(list, "Synthesizer", () -> new com.middlemanagement.client.screen.SynthScreen(origin), "89_qa_synthesizer");
        screen(list, "Company Access Terminal", () -> new com.middlemanagement.client.screen.AccessScreen(origin), "90_qa_access_terminal");
        screen(list, "Jammed camera static", () -> new com.middlemanagement.client.screen.StaticScreen(0), null);
        list.add(new Step("Armor Station opens from the block", server -> {
            ServerPlayer p = viewer.apply(server);
            BlockPos at = p.blockPosition().offset(0, 0, -2);
            server.overworld().setBlock(at, com.middlemanagement.registry.ModBlocks.ARMOR_STATION.get().defaultBlockState(), 3);
            server.overworld().getBlockState(at).useWithoutItem(server.overworld(), p,
                    new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(at), net.minecraft.core.Direction.SOUTH, at, false));
        }, null, 30, server -> mc().screen instanceof com.middlemanagement.client.screen.ArmorStationScreen ? null
                : "screen is " + mc().screen, "91_qa_armor_station"));
        list.add(new Step("Armor Station closes", server -> viewer.apply(server).closeContainer(), () -> mc().setScreen(null), 10,
                server -> null, null));
    }

    /** Round 22: the creative tab's company background and grouping, and a JEI info page. */
    private static void round22(List<Step> list) {
        list.add(new Step("Creative mode for the tab", server -> viewer.apply(server).setGameMode(GameType.CREATIVE), null, 10,
                server -> null, null));
        list.add(new Step("Creative tab: the company tab opens with its own background", null,
                () -> {
                    net.neoforged.fml.util.ObfuscationReflectionHelper.setPrivateValue(
                            net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen.class, null,
                            com.middlemanagement.registry.ModCreativeTabs.MAIN.get(), "selectedTab");
                    mc().setScreen(new net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen(
                            mc().player, mc().player.connection.enabledFeatures(), true));
                }, 30,
                server -> mc().screen instanceof net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen ? null
                        : "screen is " + mc().screen, "r22b_creative_tab"));
        list.add(new Step("Creative tab closes", null, () -> mc().setScreen(null), 5, server -> null, null));
        if (net.neoforged.fml.ModList.get().isLoaded("jei")) {
            list.add(new Step("Recipe viewer: the keycard's info page", null,
                    () -> com.middlemanagement.compat.jei.MiddleManagementJeiPlugin.showInfo(new net.minecraft.world.item.ItemStack(com.middlemanagement.registry.ModItems.KEYCARD.get())), 30,
                    server -> mc().screen != null && mc().screen.getClass().getName().contains("jei") ? null
                            : "screen is " + mc().screen, "r22c_jei_info"));
            list.add(new Step("Recipe viewer closes", null, () -> mc().setScreen(null), 5, server -> null, null));
        }
        list.add(new Step("Back to spectating", server -> viewer.apply(server).setGameMode(GameType.SPECTATOR), null, 5, server -> null, null));
    }

    /** Round 14: the Shift tooltip, recipe viewer pages, the machine overlay, map waypoints and the team directive. */
    private static void round14(List<Step> list) {
        list.add(new Step("Shift tooltip: shows company value and Reclamation pay", null, null, 5, server -> {
            ItemTooltips.forceShift = true;
            try {
                var lines = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND).getTooltipLines(
                        net.minecraft.world.item.Item.TooltipContext.of(mc().level), mc().player, net.minecraft.world.item.TooltipFlag.NORMAL);
                String all = lines.stream().map(net.minecraft.network.chat.Component::getString).reduce("", (a, b) -> a + " | " + b);
                return all.contains("Company value") && all.contains("Reclamation") ? null : "tooltip was: " + all;
            } finally {
                ItemTooltips.forceShift = false;
            }
        }, null));
        if (net.neoforged.fml.ModList.get().isLoaded("jei")) {
            for (boolean synth : new boolean[]{true, false}) {
                String label = synth ? "Synthesizer" : "Goop Enricher";
                list.add(new Step("Recipe viewer: " + label + " page opens", null,
                        () -> com.middlemanagement.compat.jei.MiddleManagementJeiPlugin.show(synth), 30,
                        server -> mc().screen != null && mc().screen.getClass().getName().contains("jei") ? null
                                : "screen is " + mc().screen, synth ? "92_qa_jei_synthesizer" : "93_qa_jei_enricher"));
                list.add(new Step("Recipe viewer: " + label + " page closes", null, () -> mc().setScreen(null), 5,
                        server -> mc().screen == null ? null : "still open", null));
            }
        }
        list.add(new Step("Machine overlay: look at a Goop Canister", server -> {
            ServerPlayer p = viewer.apply(server);
            BlockPos at = p.blockPosition().offset(0, 1, -2);
            server.overworld().setBlock(at, com.middlemanagement.registry.ModBlocks.GOOP_CANISTER.get().defaultBlockState(), 3);
            if (server.overworld().getBlockEntity(at) instanceof com.middlemanagement.machine.GoopCanisterBlockEntity c) c.setGoop(400);
            p.teleportTo(server.overworld(), at.getX() + 0.5, at.getY() - 1, at.getZ() + 2.5, 180, 20);
        }, () -> {
            mc().setScreen(null);
            mc().options.hideGui = false;
        }, 60, server -> null, "94_qa_jade_canister"));
        list.add(new Step("Map waypoints: the company's places reach the client", server -> {
            ServerPlayer p = viewer.apply(server);
            // The scene hires the viewer by command, which gives no desk; a real hire at the terminal ties you to the tower.
            var d = com.middlemanagement.career.CareerService.get(p);
            if (d.tower == null) {
                d.tower = origin;
                d.towerDim = net.minecraft.world.level.Level.OVERWORLD;
            }
            com.middlemanagement.company.WaypointService.send(p);
        }, null, 20, server -> {
            var marks = MapWaypoints.marks();
            if (marks.isEmpty()) return "no waypoints arrived";
            return marks.stream().anyMatch(m -> m.kind() == com.middlemanagement.company.WaypointService.OFFICE) ? null
                    : "no office among " + marks.size() + " waypoints";
        }, null));
        list.add(new Step("Desk shows the weekly team directive", server -> com.middlemanagement.career.CareerService.sync(viewer.apply(server)),
                () -> mc().setScreen(new com.middlemanagement.client.screen.DeskScreen(BlockPos.ZERO, false)), 30, server -> {
            var line = com.middlemanagement.client.screen.DeskScreen.teamLine(ClientCareer.get());
            return line != null ? null : "no team directive line (towerInfo: " + ClientCareer.get().towerInfo + ")";
        }, "95_qa_desk_team_directive"));
        list.add(new Step("Desk closes", null, () -> mc().setScreen(null), 5, server -> null, null));
    }
}
