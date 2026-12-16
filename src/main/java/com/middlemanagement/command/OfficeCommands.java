package com.middlemanagement.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.middlemanagement.MiddleManagement;
import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerLevels;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.economy.ItemValues;
import com.middlemanagement.worldgen.TowerService;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.nio.file.Path;

/**
 * Admin commands (operators only), mainly for testing and running a server:
 * <pre>
 * /middlemanagement career info|hire|reset &lt;player&gt;
 * /middlemanagement career setlevel &lt;player&gt; &lt;0-12&gt;
 * /middlemanagement career addpoints &lt;player&gt; &lt;n&gt;
 * /middlemanagement career addcredits &lt;player&gt; &lt;n&gt;
 * /middlemanagement tower place          builds a 5-floor tower where you stand
 * /middlemanagement transit on|off|status  company cargo ships flying between towers
 * /middlemanagement values unpriced      writes every item without a value to middlemanagement-unpriced.txt
 * /middlemanagement takeover start|stop|status  the Level 12 ending (Goop Grass creeping out from towers)
 * /middlemanagement takeover undo      stops it for good and turns Goop Grass back into grass near players
 * /middlemanagement takeover founder     puts the Founder on the Goop Grass behind you, for testing
 * </pre>
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class OfficeCommands {
    private OfficeCommands() {}

    @SubscribeEvent
    static void register(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> d = event.getDispatcher();
        d.register(Commands.literal("middlemanagement").requires(s -> s.hasPermission(2))
                .then(Commands.literal("career")
                        .then(Commands.literal("info").then(Commands.argument("player", EntityArgument.player())
                                .executes(c -> info(c.getSource(), EntityArgument.getPlayer(c, "player")))))
                        .then(Commands.literal("hire").then(Commands.argument("player", EntityArgument.player())
                                .executes(c -> setLevel(c.getSource(), EntityArgument.getPlayer(c, "player"), 1))))
                        .then(Commands.literal("reset").then(Commands.argument("player", EntityArgument.player())
                                .executes(c -> setLevel(c.getSource(), EntityArgument.getPlayer(c, "player"), 0))))
                        .then(Commands.literal("setlevel").then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument("level", IntegerArgumentType.integer(0, CareerLevels.MAX_LEVEL))
                                        .executes(c -> setLevel(c.getSource(), EntityArgument.getPlayer(c, "player"),
                                                IntegerArgumentType.getInteger(c, "level"))))))
                        .then(Commands.literal("addpoints").then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument("points", IntegerArgumentType.integer(1, 1000))
                                        .executes(c -> addPoints(c.getSource(), EntityArgument.getPlayer(c, "player"),
                                                IntegerArgumentType.getInteger(c, "points"))))))
                        .then(Commands.literal("addcredits").then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument("credits", LongArgumentType.longArg())
                                        .executes(c -> addCredits(c.getSource(), EntityArgument.getPlayer(c, "player"),
                                                LongArgumentType.getLong(c, "credits")))))))
                .then(Commands.literal("tower")
                        .then(Commands.literal("place").executes(c -> {
                            ServerPlayer player = c.getSource().getPlayerOrException();
                            TowerService.placeTowerNow(player.serverLevel(), player.blockPosition());
                            c.getSource().sendSuccess(() -> Component.literal("Placing an office tower here."), true);
                            return 1;
                        })))
                .then(Commands.literal("transit")
                        .then(Commands.literal("on").executes(c -> transit(c.getSource(), true)))
                        .then(Commands.literal("off").executes(c -> transit(c.getSource(), false)))
                        .then(Commands.literal("status").executes(c -> {
                            boolean on = com.middlemanagement.transit.TransitService.enabled(c.getSource().getServer());
                            c.getSource().sendSuccess(() -> Component.literal("Ship traffic is " + (on ? "on" : "off")), false);
                            return on ? 1 : 0;
                        })))
                .then(Commands.literal("takeover")
                        .then(Commands.literal("start").executes(c -> {
                            com.middlemanagement.ending.TakeoverService.start(c.getSource().getServer(), c.getSource().getPlayer());
                            c.getSource().sendSuccess(() -> Component.translatable("middlemanagement.takeover.started"), true);
                            return 1;
                        }))
                        .then(Commands.literal("stop").executes(c -> {
                            com.middlemanagement.ending.TakeoverService.stop(c.getSource().getServer());
                            c.getSource().sendSuccess(() -> Component.translatable("middlemanagement.takeover.stopped"), true);
                            return 1;
                        }))
                        .then(Commands.literal("undo").executes(c -> {
                            com.middlemanagement.ending.TakeoverService.undo(c.getSource().getServer());
                            c.getSource().sendSuccess(() -> Component.translatable("middlemanagement.takeover.undone"), true);
                            return 1;
                        }))
                        .then(Commands.literal("resume").executes(c -> {
                            // Round 17: lets the early goop grass carry on after a stop or undo, without starting the takeover.
                            var data = com.middlemanagement.ending.TakeoverData.get(c.getSource().getServer());
                            data.halted = false;
                            data.reverting = false;
                            data.setDirty();
                            c.getSource().sendSuccess(() -> Component.translatable("middlemanagement.takeover.resumed"), true);
                            return 1;
                        }))
                        .then(Commands.literal("status").executes(c -> takeoverStatus(c.getSource())))
                        .then(Commands.literal("founder").executes(c -> {
                            ServerPlayer player = c.getSource().getPlayerOrException();
                            boolean ok = com.middlemanagement.ending.FounderSighting.summonBehind(player) != null;
                            c.getSource().sendSuccess(() -> Component.translatable(ok ? "middlemanagement.takeover.founder"
                                    : "middlemanagement.takeover.founder.none"), false);
                            return ok ? 1 : 0;
                        })))
                .then(Commands.literal("values")
                        .then(Commands.literal("unpriced").executes(c -> {
                            try {
                                Path path = ItemValues.writeUnpricedReport(c.getSource().getServer());
                                c.getSource().sendSuccess(() -> Component.literal("Wrote " + path), false);
                                return 1;
                            } catch (java.io.IOException e) {
                                c.getSource().sendFailure(Component.literal("Could not write report: " + e.getMessage()));
                                return 0;
                            }
                        }))));
        // For everyone: the company's places, listed in chat and re-sent to the map.
        d.register(Commands.literal("company")
                .then(Commands.literal("waypoints").executes(c ->
                        com.middlemanagement.company.WaypointService.list(c.getSource().getPlayerOrException())))
                // Performance Points (the chat menu runs these).
                .then(Commands.literal("perks")
                        .executes(c -> com.middlemanagement.career.Perks.menu(c.getSource().getPlayerOrException()))
                        .then(Commands.literal("respec").executes(c -> com.middlemanagement.career.Perks.respec(c.getSource().getPlayerOrException())))
                        .then(Commands.literal("buy").then(Commands.argument("perk", com.mojang.brigadier.arguments.StringArgumentType.word())
                                .executes(c -> com.middlemanagement.career.Perks.buy(c.getSource().getPlayerOrException(),
                                        com.mojang.brigadier.arguments.StringArgumentType.getString(c, "perk"))))))
                // Round 18: departments (the chat choices run this).
                .then(Commands.literal("department")
                        .executes(c -> com.middlemanagement.department.DepartmentService.status(c.getSource().getPlayerOrException()))
                        .then(Commands.literal("embezzle")
                                .executes(c -> com.middlemanagement.department.DepartmentService.embezzle(c.getSource().getPlayerOrException())))
                        .then(Commands.argument("name", com.mojang.brigadier.arguments.StringArgumentType.word())
                                .suggests((c, b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(
                                        java.util.Arrays.stream(com.middlemanagement.department.Department.values()).map(dd -> dd.id), b))
                                .executes(c -> com.middlemanagement.department.DepartmentService.pick(c.getSource().getPlayerOrException(),
                                        com.mojang.brigadier.arguments.StringArgumentType.getString(c, "name")))))
                // 0.6.0: what's in the way of a building the crew is waiting to put up (the chat notice runs this).
                .then(Commands.literal("lot")
                        .executes(c -> com.middlemanagement.department.Outbuildings.lotReport(c.getSource().getPlayerOrException())))
                // Round 18: answering the auditor (the chat options run this).
                .then(Commands.literal("audit").then(Commands.argument("answer", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, 3))
                        .executes(c -> Math.max(0, com.middlemanagement.office.IncidentService.answer(c.getSource().getPlayerOrException(),
                                com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "answer")))))));
        d.register(Commands.literal("middlemanagement").requires(s -> s.hasPermission(2))
                .then(Commands.literal("incident")
                        .then(Commands.literal("start").then(Commands.argument("kind", com.mojang.brigadier.arguments.StringArgumentType.word())
                                .suggests((c, b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(
                                        java.util.Arrays.stream(com.middlemanagement.office.IncidentService.Kind.values())
                                                .map(com.middlemanagement.office.IncidentService.Kind::id), b))
                                .executes(c -> incident(c.getSource(), com.mojang.brigadier.arguments.StringArgumentType.getString(c, "kind")))))
                        .then(Commands.literal("stop").executes(c -> incident(c.getSource(), null))))
                // Round 18: the nearest tower's R&D Annex.
                .then(Commands.literal("annex")
                        .then(Commands.literal("status").executes(c -> annex(c.getSource(), "status")))
                        .then(Commands.literal("start").executes(c -> annex(c.getSource(), "start")))
                        .then(Commands.literal("force").executes(c -> annex(c.getSource(), "force")))
                        .then(Commands.literal("skip").executes(c -> annex(c.getSource(), "skip"))))
                // 0.6.0: the nearest tower's Company Barracks.
                .then(Commands.literal("barracks")
                        .then(Commands.literal("status").executes(c -> barracks(c.getSource(), "status")))
                        .then(Commands.literal("start").executes(c -> barracks(c.getSource(), "start")))
                        .then(Commands.literal("force").executes(c -> barracks(c.getSource(), "force")))
                        .then(Commands.literal("skip").executes(c -> barracks(c.getSource(), "skip"))))
                // Round 18: the nearest tower's staff roster.
                .then(Commands.literal("coworkers")
                        .then(Commands.literal("list").executes(c -> coworkers(c.getSource(), "list")))
                        .then(Commands.literal("vanish").executes(c -> coworkers(c.getSource(), "vanish")))
                        .then(Commands.literal("restore").executes(c -> coworkers(c.getSource(), "restore")))));
    }

    /** The nearest tower's barracks: say where it's at, start it (checking the lot), force it, or skip it. */
    private static int barracks(CommandSourceStack source, String what) {
        var level = source.getLevel();
        var found = com.middlemanagement.worldgen.TowerService.nearestTower(level, net.minecraft.core.BlockPos.containing(source.getPosition()), 160);
        if (found.isEmpty()) {
            source.sendFailure(Component.translatable("middlemanagement.incident.cmd.no_tower"));
            return 0;
        }
        var tower = found.get();
        switch (what) {
            case "start", "force" -> {
                if (tower.barracksState == com.middlemanagement.department.Outbuildings.DONE) {
                    source.sendFailure(Component.translatable("middlemanagement.barracks.status.2", 0));
                    return 0;
                }
                var blocked = com.middlemanagement.department.BarracksService.begin(level, tower, what.equals("force"));
                if (blocked != null) {
                    source.sendFailure(Component.translatable("middlemanagement.lot.cmd.blocked", blocked.getX(), blocked.getY(), blocked.getZ()));
                    return 0;
                }
                source.sendSuccess(() -> Component.translatable("middlemanagement.barracks.cmd.started"), true);
                return 1;
            }
            case "skip" -> {
                com.middlemanagement.department.BarracksService.skip(level, tower);
                source.sendSuccess(() -> Component.translatable("middlemanagement.barracks.cmd.skipped"), true);
                return 1;
            }
            default -> {
                source.sendSuccess(() -> com.middlemanagement.department.BarracksService.status(tower), false);
                return tower.barracksState;
            }
        }
    }

    /** The nearest tower's annex: say where it's at, start it (checking the ground), force it, or skip it. */
    private static int annex(CommandSourceStack source, String what) {
        var level = source.getLevel();
        var found = com.middlemanagement.worldgen.TowerService.nearestTower(level, net.minecraft.core.BlockPos.containing(source.getPosition()), 160);
        if (found.isEmpty()) {
            source.sendFailure(Component.translatable("middlemanagement.incident.cmd.no_tower"));
            return 0;
        }
        var tower = found.get();
        switch (what) {
            case "start", "force" -> {
                if (tower.annexState == com.middlemanagement.department.AnnexService.DONE) {
                    source.sendFailure(Component.translatable("middlemanagement.annex.status.2", 0));
                    return 0;
                }
                if (tower.builtFloors < com.middlemanagement.department.AnnexLayout.BRIDGE_FLOOR) {
                    source.sendFailure(Component.translatable("middlemanagement.annex.cmd.floors"));
                    return 0;
                }
                var blocked = com.middlemanagement.department.AnnexService.begin(level, tower, what.equals("force"));
                if (blocked != null) {
                    source.sendFailure(Component.translatable("middlemanagement.annex.cmd.blocked", blocked.getX(), blocked.getY(), blocked.getZ()));
                    return 0;
                }
                source.sendSuccess(() -> Component.translatable("middlemanagement.annex.cmd.started"), true);
                return 1;
            }
            case "skip" -> {
                com.middlemanagement.department.AnnexService.skip(level, tower);
                source.sendSuccess(() -> Component.translatable("middlemanagement.annex.cmd.skipped"), true);
                return 1;
            }
            default -> {
                source.sendSuccess(() -> com.middlemanagement.department.AnnexService.status(tower), false);
                return tower.annexState;
            }
        }
    }

    /** Lists the nearest tower's roster, makes the next coworker stop coming in, or brings everyone back. */
    private static int coworkers(CommandSourceStack source, String what) {
        var level = source.getLevel();
        var tower = com.middlemanagement.worldgen.TowerService.nearestTower(level, net.minecraft.core.BlockPos.containing(source.getPosition()), 160);
        if (tower.isEmpty()) {
            source.sendFailure(Component.translatable("middlemanagement.incident.cmd.no_tower"));
            return 0;
        }
        switch (what) {
            case "vanish" -> {
                String who = com.middlemanagement.office.CoworkerService.forceVanish(level, tower.get());
                if (who == null) {
                    source.sendFailure(Component.translatable("middlemanagement.coworker.cmd.nobody"));
                    return 0;
                }
                source.sendSuccess(() -> Component.translatable("middlemanagement.coworker.cmd.vanished", who), true);
                return 1;
            }
            case "restore" -> {
                int n = com.middlemanagement.office.CoworkerService.restore(level, tower.get());
                source.sendSuccess(() -> Component.translatable("middlemanagement.coworker.cmd.restored", n), true);
                return n;
            }
            default -> {
                var roster = com.middlemanagement.office.CoworkerService.rosterFor(level, tower.get());
                for (Component line : com.middlemanagement.office.CoworkerService.directory(roster)) source.sendSuccess(() -> line, false);
                return roster.staff.size();
            }
        }
    }

    /** Starts an incident of {@code kind} at the nearest tower (within 160 blocks), or stops the one there if kind is null. */
    private static int incident(CommandSourceStack source, @org.jetbrains.annotations.Nullable String kind) {
        var level = source.getLevel();
        var tower = com.middlemanagement.worldgen.TowerService.nearestTower(level, net.minecraft.core.BlockPos.containing(source.getPosition()), 160);
        if (tower.isEmpty()) {
            source.sendFailure(Component.translatable("middlemanagement.incident.cmd.no_tower"));
            return 0;
        }
        if (kind == null) {
            boolean stopped = com.middlemanagement.office.IncidentService.stop(level, tower.get().origin);
            source.sendSuccess(() -> Component.translatable(stopped ? "middlemanagement.incident.cmd.stopped" : "middlemanagement.incident.cmd.none"), true);
            return stopped ? 1 : 0;
        }
        com.middlemanagement.office.IncidentService.Kind k;
        try {
            k = com.middlemanagement.office.IncidentService.Kind.valueOf(kind.toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException e) {
            source.sendFailure(Component.translatable("middlemanagement.incident.cmd.unknown", kind));
            return 0;
        }
        var started = com.middlemanagement.office.IncidentService.start(level, tower.get(), k);
        if (started == null) {
            source.sendFailure(Component.translatable("middlemanagement.incident.cmd.failed", kind));
            return 0;
        }
        source.sendSuccess(() -> Component.translatable("middlemanagement.incident.cmd.started", kind), true);
        return 1;
    }

    private static int takeoverStatus(CommandSourceStack source) {
        var data = com.middlemanagement.ending.TakeoverData.get(source.getServer());
        if (data.reverting) {
            source.sendSuccess(() -> Component.translatable("middlemanagement.takeover.status.reverting"), false);
            return 0;
        }
        if (!data.begun) {
            int stage = com.middlemanagement.ending.TakeoverService.stage(data);
            String key = data.halted ? "halted" : stage == com.middlemanagement.ending.TakeoverService.EXPANSION ? "expansion"
                    : stage == com.middlemanagement.ending.TakeoverService.LANDSCAPING ? "landscaping" : "none";
            source.sendSuccess(() -> Component.translatable("middlemanagement.takeover.status.early",
                    Component.translatable("middlemanagement.takeover.stage." + key), data.peakLevel), false);
            return 0;
        }
        int front = (int) com.middlemanagement.ending.TakeoverService.frontRadius(data);
        source.sendSuccess(() -> Component.translatable("middlemanagement.takeover.status",
                Component.translatable(data.active ? "middlemanagement.takeover.state.active" : "middlemanagement.takeover.state.paused"),
                front, data.byName.isEmpty() ? "an admin" : data.byName), false);
        return data.active ? 1 : 0;
    }

    private static int transit(CommandSourceStack source, boolean on) {
        com.middlemanagement.transit.TransitService.setEnabled(source.getServer(), on);
        source.sendSuccess(() -> Component.literal(on ? "Ship traffic on: cargo ships will fly between towers."
                : "Ship traffic off: ships in the air will leave and no new ones come."), true);
        return 1;
    }

    private static int info(CommandSourceStack source, ServerPlayer player) {
        CareerData d = CareerService.get(player);
        source.sendSuccess(() -> Component.literal(String.format(
                "%s: hired=%s level=%d (%s) points=%d/%d credits=%,d tasks done=%d active=%d directives banked=%d desk=%s",
                player.getGameProfile().getName(), d.hired, d.level, CareerLevels.title(d.level), d.points,
                d.pointsForNextLevel(), d.credits, d.tasksCompleted, d.active.size(), d.directiveCharges,
                d.desk == null ? "none" : d.desk.toShortString())), false);
        return 1;
    }

    private static int setLevel(CommandSourceStack source, ServerPlayer player, int level) {
        CareerService.setLevel(player, level);
        source.sendSuccess(() -> Component.literal("Set " + player.getGameProfile().getName() + " to level " + level), true);
        return 1;
    }

    private static int addPoints(CommandSourceStack source, ServerPlayer player, int points) {
        if (!CareerService.get(player).hired) {
            CareerService.setLevel(player, 1);
        }
        CareerService.addPoints(player, CareerService.get(player), points);
        CareerService.sync(player);
        source.sendSuccess(() -> Component.literal("Gave " + points + " points"), true);
        return 1;
    }

    private static int addCredits(CommandSourceStack source, ServerPlayer player, long credits) {
        CareerData d = CareerService.get(player);
        d.credits = Math.max(0, d.credits + credits);
        CareerService.sync(player);
        source.sendSuccess(() -> Component.literal("Credits now " + d.credits), true);
        return 1;
    }
}
