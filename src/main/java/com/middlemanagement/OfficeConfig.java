package com.middlemanagement;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Server owner settings, saved to serverconfig/middlemanagement-server.toml in each world.
 * Everything a playtest is likely to want to tune lives here so it never needs a rebuild.
 */
public final class OfficeConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.DoubleValue PACING = BUILDER
            .comment("Multiplies the task points needed for every promotion. 1.0 = Level 12 in about 8 weeks at 5 hours a week.",
                    "Use 2.0 for a server that runs twice as long, 0.5 for half as long.")
            .defineInRange("career.pacingMultiplier", 1.0, 0.05, 20.0);

    public static final ModConfigSpec.IntValue FIRST_PROMOTION = BUILDER
            .comment("Task points for the first promotion (Level 1 to 2). Each later promotion needs career.levelGrowth times",
                    "the one before, up to career.maxPointsPerLevel, plus one. Defaults: 3, 4, 6, 8, 11, 16, 24, then 25 a level (172 in all).")
            .defineInRange("career.firstPromotion", 2, 1, 1000);

    public static final ModConfigSpec.DoubleValue LEVEL_GROWTH = BUILDER
            .comment("How much more each promotion asks than the one before. 1.5 = half again as many task points.")
            .defineInRange("career.levelGrowth", 1.5, 1.0, 4.0);

    public static final ModConfigSpec.IntValue MAX_POINTS_PER_LEVEL = BUILDER
            .comment("Most task points any one promotion can need, so the last levels stay about a week and a half each.")
            .defineInRange("career.maxPointsPerLevel", 24, 1, 100_000);

    public static final ModConfigSpec.DoubleValue CREDITS = BUILDER
            .comment("Multiplies all credit payouts (tasks, directives, mob drop sales).")
            .defineInRange("economy.creditMultiplier", 1.0, 0.0, 100.0);

    public static final ModConfigSpec.IntValue OVERTIME = BUILDER
            .comment("Extra task boards an employee can request per day after clearing the board, pooled weekly (3 = 21 a real week,",
                    "used whenever you play). 0 turns overtime off.")
            .defineInRange("career.overtimeRoundsPerDay", 3, 0, 100);

    public static final ModConfigSpec.IntValue RATION = BUILDER
            .comment("Company Goop handed out by the Goop Dispenser once per Minecraft day.")
            .defineInRange("goop.dailyRation", 3, 0, 64);

    public static final ModConfigSpec.BooleanValue DIGESTION = BUILDER
            .comment("Whether goop blocks hurt mobs standing on them.")
            .define("goop.digestion", true);

    public static final ModConfigSpec.DoubleValue FARM_RATE = BUILDER
            .comment("Share of a digested mob's worth (loot value + experience + toughness) paid out as Goop Blobs.",
                    "0.25 = a zombie gives about 5 blobs, a warden about 45 goop, a wither about 550 goop.")
            .defineInRange("goop.farmRate", 0.25, 0.0, 10.0);

    public static final ModConfigSpec.IntValue BLOCK_APPETITE = BUILDER
            .comment("Mob farms: how much goop one goop block can pay out in an hour (256 = four stacks).",
                    "A block holds an hour's worth: once it's full it only pays as fast as it settles. Breaking and",
                    "replacing the block empties it. Bosses ignore this, and Enriched Goop Blocks pay on past it for power (goop.upkeepFePerGoop). 0 = no limit.")
            .defineInRange("goop.blockAppetitePerHour", 256, 0, 1_000_000);

    public static final ModConfigSpec.IntValue GOOP_UPKEEP = BUILDER
            .comment("Upkeep of large goop farms: power (FE) an Enriched Goop Block uses for each goop past goop.blockAppetitePerHour.",
                    "Without power it pays half of what's over. A farm making 10,000 goop an hour over the limit needs about 280 FE a tick",
                    "at 2000. 0 = no upkeep.")
            .defineInRange("goop.upkeepFePerGoop", 2000, 0, 1_000_000);

    public static final ModConfigSpec.IntValue SYNTH_FE = BUILDER
            .comment("Power (FE) the Synthesizer uses per Company Goop spent. 500 = 64,000 FE for a diamond.")
            .defineInRange("machines.synthFePerGoop", 500, 0, 1_000_000);

    public static final ModConfigSpec.IntValue GUARD_RADIUS = BUILDER
            .comment("Blocks around a tower's center where guards fight and hostile mobs can't spawn.")
            .defineInRange("guards.protectionRadius", 48, 8, 256);

    public static final ModConfigSpec.DoubleValue GUARD_DAMAGE = BUILDER
            .comment("Armor-piercing damage per guard shot. 17 with a shot every half second = 3 guards kill a warden in ~5 s.")
            .defineInRange("guards.boltDamage", 17.0, 0.0, 1000.0);

    public static final ModConfigSpec.IntValue GUARD_FIRE_TICKS = BUILDER
            .comment("Ticks between a guard's shots. 20 ticks = 1 second.")
            .defineInRange("guards.ticksBetweenShots", 10, 2, 200);

    public static final ModConfigSpec.BooleanValue GUARDS_VS_PLAYERS = BUILDER
            .comment("Whether guards attack players who hurt an employee near the tower.")
            .define("guards.defendAgainstPlayers", true);

    public static final ModConfigSpec.IntValue FLOOR_BLOCKS_PER_TICK = BUILDER
            .comment("How many blocks per tick the tower places while a new floor goes up. Lower is gentler on the server.")
            .defineInRange("tower.blocksPerTick", 48, 1, 4096);

    public static final ModConfigSpec.IntValue LOCATE_COST = BUILDER
            .comment("Credits it costs to locate another player from your desk (level 9 and up).")
            .defineInRange("tracking.locateCost", 25_000, 0, Integer.MAX_VALUE);

    public static final ModConfigSpec.IntValue VIEW_COST = BUILDER
            .comment("Credits it costs to see through another player's eyes.")
            .defineInRange("tracking.viewCost", 100_000, 0, Integer.MAX_VALUE);

    public static final ModConfigSpec.IntValue VIEW_SECONDS = BUILDER
            .comment("How long one remote view lasts, in seconds.")
            .defineInRange("tracking.viewSeconds", 30, 5, 600);

    public static final ModConfigSpec.IntValue JAMMER_RADIUS = BUILDER
            .comment("Signal Jammer reach in blocks, out from the jammer along x and z (120 = a 240 x 240 area, full height).")
            .defineInRange("jammer.radius", 120, 8, 1024);

    public static final ModConfigSpec.IntValue JAMMER_TICKS_PER_GOOP = BUILDER
            .comment("How long one Company Goop runs a Signal Jammer, in ticks (12000 = 10 minutes). A Goop Block is 9 goop, an Enriched Goop 6.")
            .defineInRange("jammer.ticksPerGoop", 12_000, 20, 10_000_000);

    public static final ModConfigSpec.IntValue CAMERA_SECONDS = BUILDER
            .comment("How long one look through a Company Camera lasts, in seconds. Camera feeds are free.")
            .defineInRange("cameras.viewSeconds", 120, 5, 3600);

    public static final ModConfigSpec.IntValue GOOP_PER_EMERALD = BUILDER
            .comment("In company villages, what villagers charge in Company Goop for each emerald a trade used to cost.",
                    "Costs over a stack are charged in Goop Blocks. Villagers still pay 1 goop where they used to pay 1 emerald.",
                    "An emerald is worth 256 goop, so at 1 a partner armorer sells diamond gear the Reclamation Unit turns into more goop than it cost.")
            .defineInRange("villages.goopPerEmerald", 8, 1, 64);

    public static final ModConfigSpec.BooleanValue GUARD_MOODS = BUILDER
            .comment("Company village guards change their manner as the company grows: friendly at first, watchful once anyone",
                    "reaches the goop expansion level, a daily assembly at the bell once the Level 12 takeover starts, and friendly",
                    "again after Herobrine is beaten. Guards never harm villagers either way. False keeps them friendly for good.")
            .define("villages.guardMoods", true);

    public static final ModConfigSpec.BooleanValue VILLAGE_CHATTER = BUILDER
            .comment("Villagers, mayors and guards talk. Guards say things to villagers as they go about their day (friendly, curt or",
                    "rude, following villages.guardMoods), and villagers, mayors and guards remark on the world as players walk past:",
                    "the company, goop grass and what it's done to the animals, drifters, the player's job and the bosses they've beaten,",
                    "news from other villages. Players within 12 to 16 blocks see it in chat.")
            .define("villages.chatter", true);

    public static final ModConfigSpec.IntValue REMARK_SECONDS = BUILDER
            .comment("The least time, in seconds, between two remarks to the same player (villages.chatter).")
            .defineInRange("villages.remarkSeconds", 60, 5, 3600);

    public static final ModConfigSpec.BooleanValue VILLAGE_POSTERS = BUILDER
            .comment("The company hangs its posters on the outside walls of partner villages: 3 per village, 4 once anyone reaches",
                    "the landscaping level, 6 at the expansion level and 8 during the takeover, one at a time while a player is",
                    "near. Liberated villages take theirs down. They're plain paintings and never touch a block. False stops it.")
            .define("villages.posters", true);

    // Round 20: markets, growing villages, prosperity, news and caravans.
    public static final ModConfigSpec.BooleanValue VILLAGE_MARKETS = BUILDER
            .comment("Every village a player walks into (from any mod, found by its bell) gets a small market stall by the bell, with a",
                    "villager to run it. Placed once, on clear ground, and never over a path or a building. False stops new stalls.")
            .define("villages.markets", true);

    public static final ModConfigSpec.BooleanValue VILLAGE_GROWTH = BUILDER
            .comment("Partner villages get a full market with three new jobs, then company crews put up a new building every few days",
                    "(houses with beds and job sites, gardens, a well, lamp posts) while the village's prosperity is steady or better.")
            .define("villages.growth", true);

    public static final ModConfigSpec.IntValue GROWTH_DAYS = BUILDER
            .comment("Minecraft days between new buildings in a partner village (villages.growth).")
            .defineInRange("villages.growthDays", 3, 1, 365);

    public static final ModConfigSpec.IntValue GROWTH_MAX = BUILDER
            .comment("How many buildings the crews add to one partner village, not counting the market.")
            .defineInRange("villages.growthMax", 10, 0, 40);

    public static final ModConfigSpec.BooleanValue VILLAGE_DIVIDENDS = BUILDER
            .comment("Each Minecraft day a partner village pays the player who signed it a share of one task's pay by its prosperity:",
                    "5% when steady, 10% thriving, 20% grand. Paid when they're online; up to a week of it waits for them.")
            .define("villages.dividends", true);

    public static final ModConfigSpec.BooleanValue VILLAGE_NEWS = BUILDER
            .comment("Big deeds become news that villagers pass on, by name: dragon, wither, warden and elder guardian kills, reaching",
                    "the top level, the final boss, and caravans lost on the road. News spreads from where it happened, nearest villages first.")
            .define("villages.news", true);

    public static final ModConfigSpec.IntValue NEWS_BLOCKS_PER_DAY = BUILDER
            .comment("How far news travels in one Minecraft day, in blocks (villages.news). Caravans carry it faster.")
            .defineInRange("villages.newsBlocksPerDay", 800, 50, 1_000_000);

    public static final ModConfigSpec.IntValue NEWS_DAYS = BUILDER
            .comment("Minecraft days before villagers stop talking about a piece of news.")
            .defineInRange("villages.newsDays", 30, 1, 3650);

    public static final ModConfigSpec.BooleanValue VILLAGE_CARAVANS = BUILDER
            .comment("Villages doing steadily well send caravans (a trader, two pack llamas and two company guards) to other villages",
                    "players have found. They trade with anyone they meet, count as trade for both villages and carry the news.")
            .define("villages.caravans", true);

    public static final ModConfigSpec.IntValue CARAVAN_MAX = BUILDER
            .comment("Most caravans on the road at once, server-wide.")
            .defineInRange("villages.caravanMax", 6, 0, 64);

    public static final ModConfigSpec.IntValue CARAVAN_RANGE = BUILDER
            .comment("Farthest a caravan goes, in blocks. Villages closer than 120 blocks don't send caravans to each other.")
            .defineInRange("villages.caravanRange", 1500, 200, 100_000);

    public static final ModConfigSpec.DoubleValue CARAVAN_SPEED = BUILDER
            .comment("How fast caravans travel while no player is near them, in blocks a second.")
            .defineInRange("villages.caravanSpeed", 0.8, 0.05, 20.0);

    public static final ModConfigSpec.ConfigValue<String> MASTER_TRADE_ITEM = BUILDER
            .comment("The rare item every master Mekanism Trader sells (one at a time, for 6 emerald blocks and 16 emeralds).",
                    "If no item has this id, nobody sells it. Empty turns the trade off. Changes apply to villagers who reach master after the change.")
            .define("villages.masterTradeItem", "mekanism:pellet_plutonium");

    public static final ModConfigSpec.BooleanValue VILLAGE_REQUESTS = BUILDER
            .comment("Villagers pin requests on village notice boards (deliveries, hunts, lighting, walking a caravan) that pay emeralds.")
            .define("villages.requests", true);

    public static final ModConfigSpec.BooleanValue MARKET_DAYS = BUILDER
            .comment("Every seventh Minecraft day is market day in every village players have found: visiting merchants, rugs and",
                    "crates out, and 10% off. Villages throw a festival when big news reaches them (fireworks at night, 10% off).")
            .define("villages.marketDays", true);

    public static final ModConfigSpec.BooleanValue VILLAGE_WATCH = BUILDER
            .comment("Villages players have found keep a watch of their own: guards as strong as the company's (2, 3 when Thriving,",
                    "4 when Grand). They become company guards when the company takes the village over.")
            .define("villages.watch", true);

    public static final ModConfigSpec.BooleanValue VILLAGER_NAMES = BUILDER
            .comment("Every villager and guard gets a name (shown when you look at them).")
            .define("villages.names", true);

    public static final ModConfigSpec.BooleanValue SMITH_TEMPLATES = BUILDER
            .comment("Master armorers, weaponsmiths and toolsmiths sell upgrade smithing templates (netherite, plus one high-tier",
                    "metal template each when that mod is installed) in place of their usual master trades.")
            .define("villages.smithTemplates", true);

    public static final ModConfigSpec.BooleanValue EMPLOYEES = BUILDER
            .comment("Whether company employees turn up out in the world near office towers (busy 9 to 5, trading after hours).")
            .define("employees.enabled", true);

    public static final ModConfigSpec.IntValue EMPLOYEE_RADIUS = BUILDER
            .comment("How far from an office tower, in blocks, company employees can turn up.")
            .defineInRange("employees.radius", 1000, 64, 30_000);

    public static final ModConfigSpec.DoubleValue EMPLOYEE_CHANCE = BUILDER
            .comment("Chance each minute that an employee turns up near a player inside that radius (at most 2 near anyone).")
            .defineInRange("employees.spawnChance", 0.2, 0.0, 1.0);

    public static final ModConfigSpec.BooleanValue BARRACKS = BUILDER
            .comment("Whether each tower gets a Company Barracks: a bunkhouse north-west of the tower with eight bunks, levelled and",
                    "built by the crew over natural ground only (admins: /middlemanagement barracks force or skip). After dark, employees",
                    "out in the world head for the nearest company property within 160 blocks (a tower or a partner village) and sleep in",
                    "the barracks or stay close by; the rest go home. Without a barracks they stay near the tower's front steps.")
            .define("employees.barracks", true);

    public static final ModConfigSpec.BooleanValue TAKEOVER = BUILDER
            .comment("Whether the ending runs: once anyone reaches Level 12, or half the active players reach takeover.crewLevel, goop grass creeps out from every office tower",
                    "and tower guards start shooting animals near the tower. /middlemanagement takeover stop pauses it.")
            .define("takeover.enabled", true);

    public static final ModConfigSpec.DoubleValue TAKEOVER_RATE = BUILDER
            .comment("How many blocks per minute the goop grass front moves outward from each tower during the takeover.")
            .defineInRange("takeover.frontBlocksPerMinute", 2.5, 0.0, 64.0);

    public static final ModConfigSpec.IntValue TAKEOVER_MAX = BUILDER
            .comment("How far from a tower, in blocks, the takeover creep can reach. Things dying near goop grass still grow it anywhere.")
            .defineInRange("takeover.reach", 1000, 32, 30_000);

    public static final ModConfigSpec.IntValue TAKEOVER_CREW_LEVEL = BUILDER
            .comment("The takeover starts at the first Level 12, or once half the active players (offline ones too, at least two in all) have",
                    "reached this level, whichever comes first. 13 = only the first Level 12 starts it.")
            .defineInRange("takeover.crewLevel", 8, 2, 13);

    public static final ModConfigSpec.IntValue TAKEOVER_ACTIVE_DAYS = BUILDER
            .comment("For takeover.crewLevel: an employee counts as active if they've played in this many real days.")
            .defineInRange("takeover.activeDays", 7, 1, 365);

    public static final ModConfigSpec.BooleanValue TAKEOVER_EARLY = BUILDER
            .comment("Whether goop grass shows up before the takeover: company grounds and company villages turn white once any",
                    "employee reaches takeover.landscapingLevel, and start creeping slowly at takeover.expansionLevel.")
            .define("takeover.earlyStages", true);

    public static final ModConfigSpec.IntValue TAKEOVER_LANDSCAPING = BUILDER
            .comment("The level (reached by anyone on the server) at which company grounds and villages first turn to goop grass.")
            .defineInRange("takeover.landscapingLevel", 4, 1, 12);

    public static final ModConfigSpec.IntValue TAKEOVER_EXPANSION = BUILDER
            .comment("The level (reached by anyone on the server) at which that goop grass starts creeping outward, slowly.")
            .defineInRange("takeover.expansionLevel", 8, 1, 12);

    public static final ModConfigSpec.IntValue TAKEOVER_VILLAGE_MAX = BUILDER
            .comment("How far from a company village, in blocks, the takeover creep can reach.")
            .defineInRange("takeover.villageReach", 500, 16, 30_000);

    public static final ModConfigSpec.BooleanValue TAKEOVER_HARMS_MOBS = BUILDER
            .comment("Whether goop grass slowly hurts monsters standing on it (1 damage every 2 seconds) once it is spreading",
                    "(takeover.expansionLevel or the takeover). Only monsters that are hostile by default and that the goop doesn't",
                    "turn (see takeover.goopifiedMobs and takeover.wildlife). Passive and neutral mobs, players, guards, employees,",
                    "villagers, golems, pets and named or leashed mobs are never hurt.")
            .define("takeover.grassHarmsMobs", true);

    public static final ModConfigSpec.BooleanValue TAKEOVER_TREES_ROT = BUILDER
            .comment("Whether natural trees inside the spreading goop rot: their leaves fall away and their logs turn to goop Husk.",
                    "Only trees with natural (not player-placed) leaves. Log builds are left alone.")
            .define("takeover.treesRot", true);

    public static final ModConfigSpec.BooleanValue TAKEOVER_HUNT = BUILDER
            .comment("Whether tower guards shoot animals inside their patrol range during the takeover (tamed and name-tagged animals are spared).")
            .define("takeover.guardsHuntAnimals", true);

    public static final ModConfigSpec.BooleanValue TAKEOVER_SIGHTINGS = BUILDER
            .comment("Whether the Founder is sometimes seen standing on goop grass at night during the takeover.")
            .define("takeover.founderSightings", true);

    public static final ModConfigSpec.BooleanValue LIVING_GOOP = BUILDER
            .comment("Whether living goop (a goop slime) gets up out of goop grass near players. It hunts animals and monsters, and only goes after a player who hits it.")
            .define("takeover.livingGoop", true);

    public static final ModConfigSpec.IntValue LIVING_GOOP_PER_PLAYER = BUILDER
            .comment("How many living goop can be around one player (within 48 blocks) before no more get up (twice as many during the takeover). 0 turns them off.")
            .defineInRange("takeover.livingGoopPerPlayer", 4, 0, 32);

    public static final ModConfigSpec.BooleanValue TAKEOVER_WILDLIFE = BUILDER
            .comment("Whether the goop keeps animals, once it is spreading: cows, pigs, sheep and chickens that stand on goop grass for",
                    "about 16 seconds turn into goop animals (the lawn grows where they turn), small herds of them turn up on goop lawns,",
                    "rotting trees can grow goop Nests, and goop Drifters come out of the lawn and the nests at night and carry goop to",
                    "plain ground at the lawn's edge. Pets, babies and named or leashed animals never turn.")
            .define("takeover.wildlife", true);

    public static final ModConfigSpec.BooleanValue TAKEOVER_GOOPIFIED = BUILDER
            .comment("Whether monsters that stand on goop grass for about 16 seconds turn goopified, once the goop is spreading:",
                    "zombies, husks, skeletons, strays, spiders, creepers and endermen. The lawn grows where one turns. Goopified mobs",
                    "leave everyone alone until hit, never break or move blocks (a goopified creeper's blast spares every block), and",
                    "drop a little goop. Goop BLOCKS never turn anything, so goop block mob farms work as before. Herobrine's own",
                    "goopified in the final fight are not affected.")
            .define("takeover.goopifiedMobs", true);

    public static final ModConfigSpec.IntValue TAKEOVER_INFECTION_REACH = BUILDER
            .comment("How far past the slow expansion front (from takeover.expansionLevel until the takeover) goop grass can spread",
                    "from infection: mobs turning, deaths on the lawn, goop animals grazing and goop Drifters seeding. 0 keeps it",
                    "inside the front, -1 means no limit. During the takeover there is no limit either way.")
            .defineInRange("takeover.infectionReach", 24, -1, 1024);

    public static final ModConfigSpec.BooleanValue INCIDENTS = BUILDER
            .comment("Whether office incidents happen at towers during office hours: containment breaches, fire drills, surprise",
                    "audits and interoffice packages. Only when an employee is in or near the tower; never during the final fight.")
            .define("incidents.enabled", true);

    public static final ModConfigSpec.DoubleValue INCIDENT_MIN_DAYS = BUILDER
            .comment("Fewest Minecraft days between incidents at one tower (a quarter fewer once the goop is spreading).")
            .defineInRange("incidents.minDays", 1.0, 0.05, 30.0);

    public static final ModConfigSpec.DoubleValue INCIDENT_MAX_DAYS = BUILDER
            .comment("Most Minecraft days between incidents at one tower.")
            .defineInRange("incidents.maxDays", 2.0, 0.05, 30.0);

    public static final ModConfigSpec.BooleanValue COWORKERS = BUILDER
            .comment("Whether each tower has a staff roster: named coworkers who keep office hours at spare floor 1 desks, eat lunch in",
                    "the cafeteria and remember the players they've met. As the goop spreads they stop coming in (none of this happens",
                    "with takeover.enabled off), and about half come back after the stalemate. They can't be hurt.")
            .define("coworkers.enabled", true);

    public static final ModConfigSpec.IntValue COWORKERS_PER_TOWER = BUILDER
            .comment("How many coworkers are on a tower's roster when it's first staffed (later changes only affect new towers).")
            .defineInRange("coworkers.perTower", 8, 2, 16);

    public static final ModConfigSpec.BooleanValue ANNEX = BUILDER
            .comment("Whether a tower gets its R&D Annex: a three-story lab west of the tower, joined to floor 3 by a glass sky bridge,",
                    "built by the crew once someone there reaches annex.level. It only builds over natural ground; if a player build",
                    "is in the way it stops and says where (admins: /middlemanagement annex force or skip).")
            .define("annex.enabled", true);

    public static final ModConfigSpec.IntValue ANNEX_LEVEL = BUILDER
            .comment("The level someone at a tower must reach before its R&D Annex goes up.")
            .defineInRange("annex.level", 4, 1, 12);

    public static final ModConfigSpec.BooleanValue UNION = BUILDER
            .comment("Whether the fight-back questline runs: once the takeover starts, Dr. Pike invites every employee to the Union.")
            .define("union.enabled", true);

    public static final ModConfigSpec.BooleanValue UNION_BOUNTIES = BUILDER
            .comment("Whether a rebel caught damaging company property is reported to every other employee, with a bonus for",
                    "taking them down (player against player). Off: guards still hunt them, nobody else is told.")
            .define("union.bounties", true);

    public static final ModConfigSpec.IntValue UNION_OPEN_LEVEL = BUILDER
            .comment("12 = the Union opens when the takeover starts. Lower: it opens for anyone who reaches this level, even before",
                    "(steps that need goop grass still wait for the takeover).")
            .defineInRange("union.openLevel", 12, 1, 12);

    public static final ModConfigSpec.IntValue UPLINK_DAYS = BUILDER
            .comment("Minecraft days a broken Uplink stays down (the tower's goop grass front stops moving meanwhile).")
            .defineInRange("union.uplinkDownDays", 3, 0, 365);

    public static final ModConfigSpec.BooleanValue BRIAN_REMATCH = BUILDER
            .comment("Whether the goop pyramid can summon Herobrine again after he's been sent home (each defeat drops one Goop Shard).")
            .define("union.rematch", true);

    public static final ModConfigSpec.LongValue GOOP_PORTAL_FE_PER_DAY = BUILDER
            .comment("FE one Executive goop Fusion Battery hands out per Minecraft day (20 minutes). 0 (the default) means endless.")
            .defineInRange("fusionBattery.fePerDay", 0L, 0L, Long.MAX_VALUE);

    public static final ModConfigSpec.IntValue GOOP_PORTAL_MAX_FE_PER_TICK = BUILDER
            .comment("Most FE one Executive goop Fusion Battery hands out in a single tick, across all six sides.")
            .defineInRange("fusionBattery.maxFePerTick", 8_000_000, 0, Integer.MAX_VALUE);

    public static final ModConfigSpec.BooleanValue MAP_WAYPOINTS = BUILDER
            .comment("Whether employees get map waypoints for company towers, transit pads and company villages (needs a supported map mod on the client).")
            .define("map.waypoints", true);

    public static final ModConfigSpec SPEC = BUILDER.build();

    public static boolean mapWaypoints() {
        return !SPEC.isLoaded() || MAP_WAYPOINTS.get();
    }

    public static boolean employeesEnabled() {
        return !SPEC.isLoaded() || EMPLOYEES.get();
    }

    public static int employeeRadius() {
        return SPEC.isLoaded() ? EMPLOYEE_RADIUS.get() : 1000;
    }

    public static double employeeChance() {
        return SPEC.isLoaded() ? EMPLOYEE_CHANCE.get() : 0.2;
    }

    public static boolean takeoverEnabled() {
        return !SPEC.isLoaded() || TAKEOVER.get();
    }

    public static int takeoverCrewLevel() {
        return SPEC.isLoaded() ? TAKEOVER_CREW_LEVEL.get() : 8;
    }

    public static int takeoverActiveDays() {
        return SPEC.isLoaded() ? TAKEOVER_ACTIVE_DAYS.get() : 7;
    }

    public static double takeoverRate() {
        return SPEC.isLoaded() ? TAKEOVER_RATE.get() : 2.5;
    }

    public static int takeoverMaxRadius() {
        return SPEC.isLoaded() ? TAKEOVER_MAX.get() : 1000;
    }

    public static boolean takeoverEarlyStages() {
        return !SPEC.isLoaded() || TAKEOVER_EARLY.get();
    }

    public static int takeoverLandscapingLevel() {
        return SPEC.isLoaded() ? TAKEOVER_LANDSCAPING.get() : 4;
    }

    public static int takeoverExpansionLevel() {
        return SPEC.isLoaded() ? TAKEOVER_EXPANSION.get() : 8;
    }

    public static int takeoverVillageMaxRadius() {
        return SPEC.isLoaded() ? TAKEOVER_VILLAGE_MAX.get() : 500;
    }

    public static boolean guardsHuntAnimals() {
        return !SPEC.isLoaded() || TAKEOVER_HUNT.get();
    }

    public static boolean founderSightings() {
        return !SPEC.isLoaded() || TAKEOVER_SIGHTINGS.get();
    }

    public static boolean livingGoop() {
        return !SPEC.isLoaded() || LIVING_GOOP.get();
    }

    public static int livingGoopPerPlayer() {
        return SPEC.isLoaded() ? LIVING_GOOP_PER_PLAYER.get() : 4;
    }

    public static boolean unionEnabled() {
        return !SPEC.isLoaded() || UNION.get();
    }

    public static boolean unionBounties() {
        return !SPEC.isLoaded() || UNION_BOUNTIES.get();
    }

    public static int unionOpenLevel() {
        return SPEC.isLoaded() ? UNION_OPEN_LEVEL.get() : 12;
    }

    public static int uplinkDownDays() {
        return SPEC.isLoaded() ? UPLINK_DAYS.get() : 3;
    }

    public static boolean brianRematch() {
        return !SPEC.isLoaded() || BRIAN_REMATCH.get();
    }

    public static long goopPortalFePerDay() {
        return SPEC.isLoaded() ? GOOP_PORTAL_FE_PER_DAY.get() : 0L;
    }

    public static int goopPortalMaxFePerTick() {
        return SPEC.isLoaded() ? GOOP_PORTAL_MAX_FE_PER_TICK.get() : 8_000_000;
    }

    public static boolean grassHarmsMobs() {
        return !SPEC.isLoaded() || TAKEOVER_HARMS_MOBS.get();
    }

    public static boolean incidents() {
        return !SPEC.isLoaded() || INCIDENTS.get();
    }

    public static double incidentMinDays() {
        return SPEC.isLoaded() ? INCIDENT_MIN_DAYS.get() : 1.0;
    }

    public static double incidentMaxDays() {
        return SPEC.isLoaded() ? INCIDENT_MAX_DAYS.get() : 2.0;
    }

    public static boolean barracks() {
        return !SPEC.isLoaded() || BARRACKS.get();
    }

    public static boolean annex() {
        return !SPEC.isLoaded() || ANNEX.get();
    }

    public static int annexLevel() {
        return SPEC.isLoaded() ? ANNEX_LEVEL.get() : 4;
    }

    public static boolean coworkers() {
        return !SPEC.isLoaded() || COWORKERS.get();
    }

    public static int coworkersPerTower() {
        return SPEC.isLoaded() ? COWORKERS_PER_TOWER.get() : 8;
    }

    public static boolean wildlife() {
        return !SPEC.isLoaded() || TAKEOVER_WILDLIFE.get();
    }

    public static boolean goopifiedMobs() {
        return !SPEC.isLoaded() || TAKEOVER_GOOPIFIED.get();
    }

    public static int infectionReach() {
        return SPEC.isLoaded() ? TAKEOVER_INFECTION_REACH.get() : 24;
    }

    public static boolean treesRot() {
        return !SPEC.isLoaded() || TAKEOVER_TREES_ROT.get();
    }

    public static boolean guardMoods() {
        return !SPEC.isLoaded() || GUARD_MOODS.get();
    }

    public static boolean villageChatter() {
        return !SPEC.isLoaded() || VILLAGE_CHATTER.get();
    }

    public static int remarkSeconds() {
        return SPEC.isLoaded() ? REMARK_SECONDS.get() : 60;
    }

    public static boolean villagePosters() {
        return !SPEC.isLoaded() || VILLAGE_POSTERS.get();
    }

    public static boolean villageMarkets() {
        return !SPEC.isLoaded() || VILLAGE_MARKETS.get();
    }

    public static boolean villageGrowth() {
        return !SPEC.isLoaded() || VILLAGE_GROWTH.get();
    }

    public static int growthDays() {
        return SPEC.isLoaded() ? GROWTH_DAYS.get() : 3;
    }

    public static int growthMax() {
        return SPEC.isLoaded() ? GROWTH_MAX.get() : 10;
    }

    public static boolean villageDividends() {
        return !SPEC.isLoaded() || VILLAGE_DIVIDENDS.get();
    }

    public static boolean villageNews() {
        return !SPEC.isLoaded() || VILLAGE_NEWS.get();
    }

    public static int newsBlocksPerDay() {
        return SPEC.isLoaded() ? NEWS_BLOCKS_PER_DAY.get() : 800;
    }

    public static int newsDays() {
        return SPEC.isLoaded() ? NEWS_DAYS.get() : 30;
    }

    public static boolean villageCaravans() {
        return !SPEC.isLoaded() || VILLAGE_CARAVANS.get();
    }

    public static int caravanMax() {
        return SPEC.isLoaded() ? CARAVAN_MAX.get() : 6;
    }

    public static int caravanRange() {
        return SPEC.isLoaded() ? CARAVAN_RANGE.get() : 1500;
    }

    public static double caravanSpeed() {
        return SPEC.isLoaded() ? CARAVAN_SPEED.get() : 0.8;
    }

    public static String masterTradeItem() {
        return SPEC.isLoaded() ? MASTER_TRADE_ITEM.get() : "mekanism:pellet_plutonium";
    }

    public static boolean villageRequests() {
        return !SPEC.isLoaded() || VILLAGE_REQUESTS.get();
    }

    public static boolean marketDays() {
        return !SPEC.isLoaded() || MARKET_DAYS.get();
    }

    public static boolean villageWatch() {
        return !SPEC.isLoaded() || VILLAGE_WATCH.get();
    }

    public static boolean villagerNames() {
        return !SPEC.isLoaded() || VILLAGER_NAMES.get();
    }

    public static boolean smithTemplates() {
        return !SPEC.isLoaded() || SMITH_TEMPLATES.get();
    }

    public static int goopPerEmerald() {
        return SPEC.isLoaded() ? GOOP_PER_EMERALD.get() : 8;
    }

    public static int cameraSeconds() {
        return SPEC.isLoaded() ? CAMERA_SECONDS.get() : 120;
    }

    public static int locateCost() {
        return SPEC.isLoaded() ? LOCATE_COST.get() : 25_000;
    }

    public static int viewCost() {
        return SPEC.isLoaded() ? VIEW_COST.get() : 100_000;
    }

    public static int viewSeconds() {
        return SPEC.isLoaded() ? VIEW_SECONDS.get() : 30;
    }

    public static int jammerRadius() {
        return SPEC.isLoaded() ? JAMMER_RADIUS.get() : 120;
    }

    public static int jammerTicksPerGoop() {
        return SPEC.isLoaded() ? JAMMER_TICKS_PER_GOOP.get() : 12_000;
    }

    private OfficeConfig() {}

    // The values are only readable once the world's config has loaded. These helpers fall back to defaults before
    // that (for example on the client's title screen) instead of crashing.
    public static int firstPromotion() {
        return SPEC.isLoaded() ? FIRST_PROMOTION.get() : 2;
    }

    public static double levelGrowth() {
        return SPEC.isLoaded() ? LEVEL_GROWTH.get() : 1.5;
    }

    public static int maxPointsPerLevel() {
        return SPEC.isLoaded() ? MAX_POINTS_PER_LEVEL.get() : 24;
    }

    public static double pacingMultiplier() {
        return SPEC.isLoaded() ? PACING.get() : 1.0;
    }

    public static double creditMultiplier() {
        return SPEC.isLoaded() ? CREDITS.get() : 1.0;
    }

    public static int overtimeRounds() {
        return SPEC.isLoaded() ? OVERTIME.get() : 3;
    }

    public static int dailyRation() {
        return SPEC.isLoaded() ? RATION.get() : 3;
    }

    public static boolean digestion() {
        return !SPEC.isLoaded() || DIGESTION.get();
    }

    public static double goopFarmRate() {
        return SPEC.isLoaded() ? FARM_RATE.get() : 0.25;
    }

    public static int goopUpkeepFePerGoop() {
        return SPEC.isLoaded() ? GOOP_UPKEEP.get() : 2000;
    }

    public static int goopBlockAppetitePerHour() {
        return SPEC.isLoaded() ? BLOCK_APPETITE.get() : 256;
    }

    public static int synthFePerGoop() {
        return SPEC.isLoaded() ? SYNTH_FE.get() : 500;
    }

    public static int guardRadius() {
        return SPEC.isLoaded() ? GUARD_RADIUS.get() : 48;
    }

    public static double guardBoltDamage() {
        return SPEC.isLoaded() ? GUARD_DAMAGE.get() : 17.0;
    }

    public static int guardFireTicks() {
        return SPEC.isLoaded() ? GUARD_FIRE_TICKS.get() : 10;
    }

    public static boolean guardsVsPlayers() {
        return !SPEC.isLoaded() || GUARDS_VS_PLAYERS.get();
    }

    public static int floorBlocksPerTick() {
        return SPEC.isLoaded() ? FLOOR_BLOCKS_PER_TICK.get() : 48;
    }
}
