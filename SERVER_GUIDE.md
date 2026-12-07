# Middle Management: server owner guide

Everything a server owner can change, turn off, or fix, without touching code. Written for Minecraft 1.21.1 on
NeoForge, as shipped alongside All the Mods 10.

## The short version

- **Install:** put the mod jar in the server's `mods` folder **and** in every player's `mods` folder. Both sides need it.
- **Settings file:** `<world folder>/serverconfig/middlemanagement-server.toml`. It appears after the first start.
  Edit it while the server is stopped, or use a config editor mod. To give every new world the same settings, copy
  your edited file into the server's `defaultconfigs` folder.
- **Commands:** everything under `/middlemanagement` needs operator level 2. `/company waypoints` works for everyone.
- **Turning off the ending:** set `takeover.enabled = false`. Already started? Run `/middlemanagement takeover undo`.

## Settings (middlemanagement-server.toml)

Every setting, grouped the way the file groups them. Defaults are in brackets.

### Career pace and pay

| Setting | Default | What it does |
|---|---|---|
| `career.pacingMultiplier` | 1.0 | Multiplies the task points every promotion needs. 0.5 = twice as fast, 2.0 = half as fast. 1.0 is about 8 weeks to Level 12 at 5 hours a week. |
| `career.firstPromotion` | 2 | Task points for Level 1 to 2. |
| `career.levelGrowth` | 1.5 | Each promotion asks this many times as much as the one before. |
| `career.maxPointsPerLevel` | 24 | The cap on any one promotion, so the last levels stay about a week and a half each. |
| `career.overtimeRoundsPerDay` | 3 | Extra task boards a player can ask for after clearing the board, pooled per real week (3 = 21 a week). |
| `economy.creditMultiplier` | 1.0 | Multiplies all credit pay: tasks, directives, mob drop sales. |
| `shop.premium` | 3.0 | Extra price on endgame items (anything in the `middlemanagement:premium` item tag: elytra, nether star, netherite, totems). |

### Goop and machines

| Setting | Default | What it does |
|---|---|---|
| `goop.dailyRation` | 3 | goop the cafeteria dispenser hands out per Minecraft day. |
| `goop.digestion` | true | Goop Blocks hurt mobs standing on them (the goop mob farm). Turn off if farms lag your server. |
| `goop.farmRate` | 0.25 | Share of a digested mob's worth paid out as Goop Blobs. |
| `machines.synthFePerGoop` | 500 | Power the Synthesizer uses per goop. 500 = 64,000 FE for a diamond. |

### Towers and guards

| Setting | Default | What it does |
|---|---|---|
| `guards.protectionRadius` | 48 | Blocks around a tower where guards fight and hostile mobs can't spawn. |
| `guards.boltDamage` | 17.0 | Armor-piercing damage per guard shot. |
| `guards.ticksBetweenShots` | 10 | Time between guard shots (20 ticks = 1 second). |
| `guards.defendAgainstPlayers` | true | Guards attack players who hurt an employee near the tower. Turn off for PvP servers that want towers open. |
| `tower.blocksPerTick` | 48 | Blocks placed per tick while a tower builds a new floor. Lower it if floors going up cause lag. |

### Tracking, jammers, cameras

| Setting | Default | What it does |
|---|---|---|
| `tracking.locateCost` | 25,000 | Credits to locate another player from a desk (Level 9 and up). |
| `tracking.viewCost` | 100,000 | Credits to look through another player's eyes. |
| `tracking.viewSeconds` | 30 | How long one remote view lasts. |
| `jammer.radius` | 120 | Signal Jammer reach out from the block (120 = a 240 by 240 area, full height). |
| `jammer.ticksPerGoop` | 12,000 | How long one goop runs a jammer (12,000 ticks = 10 minutes). |
| `cameras.viewSeconds` | 120 | How long one look through a Company Camera lasts. |

### Villages, employees, map

| Setting | Default | What it does |
|---|---|---|
| `villages.goopPerEmerald` | 8 | In company villages, goop charged per emerald a trade used to cost. |
| `villages.guardMoods` | true | Village guards grow stricter as the company grows (watchful from `takeover.expansionLevel`, a daily assembly once the takeover starts) and relax after Herobrine. They never harm villagers. False keeps them friendly. |
| `employees.enabled` | true | Company employees wander the world near towers. Turn off to remove them entirely. |
| `employees.radius` | 1000 | How far from a tower employees can turn up. |
| `employees.spawnChance` | 0.2 | Chance per minute an employee turns up near a player (at most 2 near anyone). Lower it if they feel crowded. |
| `map.waypoints` | true | Players get map waypoints for towers, transit pads and company villages. |

### Goop grass and the Level 12 ending (the takeover)

| Setting | Default | What it does |
|---|---|---|
| `takeover.enabled` | true | Once anyone reaches Level 12, goop grass creeps out from every tower, server-wide. Set false to never run it. |
| `takeover.earlyStages` | true | Goop grass before Level 12: tower grounds and company villages turn white at `takeover.landscapingLevel`, then creep a block every 10 minutes from `takeover.expansionLevel` (up to 96 blocks from towers, 48 from villages). |
| `takeover.landscapingLevel` | 4 | The level anyone on the server must reach for the first goop grass. It stays put at this stage. |
| `takeover.expansionLevel` | 8 | The level at which the early goop grass starts creeping and living goop starts to appear. |
| `takeover.blocksPerMinute` | 1.0 | How fast the front moves outward. |
| `takeover.maxRadius` | 640 | How far from a tower the creep can reach. Deaths near goop grass still grow it anywhere. |
| `takeover.villageMaxRadius` | 320 | How far from a company village (charter bell or Access Terminal claim) the takeover creep can reach. Freed villages never grow it. |
| `takeover.guardsHuntAnimals` | true | Guards shoot animals in range during the takeover. Tamed, leashed and name-tagged animals are spared. |
| `takeover.founderSightings` | true | A figure is sometimes seen standing on goop grass at night. |
| `takeover.livingGoop` | true | Living goop gets up out of goop grass (from `takeover.expansionLevel`). It hunts animals and monsters and leaves players alone until one hits it; then it and any living goop within 16 blocks go after that player for 30 seconds. |
| `takeover.grassHarmsMobs` | true | Once goop grass is spreading, animals and monsters standing on it lose 1 health every 2 seconds. Players, guards, employees, villagers, golems, pets and named or leashed animals are never hurt. |
| `takeover.treesRot` | true | Natural trees inside the spreading goop rot: logs turn to Goop Husk and the leaves fall away. Trees with only player-placed leaves, and log builds, are left alone. |
| `takeover.livingGoopPerPlayer` | 4 | How many living goop can be around one player. 0 turns them off. |

### Fighting back (spoilers: the Union, Herobrine, the Goop Portal)

| Setting | Default | What it does |
|---|---|---|
| `union.enabled` | true | Once the takeover starts, Dr. Pike invites every employee to the Union, the questline that ends in the Herobrine fight. |
| `union.openLevel` | 12 | Level the Union opens at. Lower opens it earlier (steps that need goop grass still wait for the takeover). |
| `union.bounties` | true | A rebel caught breaking company property is reported to every employee, with a bonus for taking them down (PvP). Off: guards still hunt them, nobody else is told. |
| `union.uplinkDownDays` | 3 | Minecraft days a broken Uplink stays down; that tower's goop grass front stops meanwhile. |
| `union.rematch` | true | After Herobrine is first sent home, Dr. Pike prints a Pink Slip for anyone who hands him an Enriched Goop Block, and the pyramid can call Herobrine again. Every win gives each fighter a Goop Shard and hazard pay (5 Level 12 tasks); three shards make a Goop Portal. |
| `goopPortal.fePerDay` | 48,000,000,000 | FE one Goop Portal hands out per Minecraft day (about 2 million FE a tick averaged over the day). |
| `goopPortal.maxFePerTick` | 8,000,000 | Most FE one Goop Portal hands out in one tick, across all six sides. |

Herobrine places no blocks and breaks nothing anyone built: like the takeover, he only turns open soil into goop
grass. His goop cores float in the air and leave with him. Winning the first time stops the takeover for good, pardons every rebel and turns hostile villages friendly
again. Goop grass that's already down stays until players use World Seeds (or you run `/middlemanagement takeover undo`).

## Commands

All of these need operator level 2 unless noted.

| Command | What it does |
|---|---|
| `/middlemanagement career info <player>` | Shows a player's level, points, credits and tasks. |
| `/middlemanagement career hire <player>` | Hires a player without the interview. |
| `/middlemanagement career reset <player>` | Wipes a player's career back to unhired. Can't be undone. |
| `/middlemanagement career setlevel <player> <level>` | Sets a level (0 to 12; 0 means unhired). Setting 12 starts the takeover if it's enabled. |
| `/middlemanagement career addpoints <player> <points>` | Adds task points (can promote). |
| `/middlemanagement career addcredits <player> <credits>` | Adds credits. |
| `/middlemanagement tower place` | Builds an office tower where you stand. Use it if no tower spawned near your base. |
| `/middlemanagement transit on` / `off` / `status` | Cargo ships flying between towers. Off sends ships in the air home and stops new ones. |
| `/middlemanagement takeover start` / `stop` / `status` | Starts, pauses or checks the Level 12 ending. Stop freezes all goop grass where it is, early stages included. Status shows the early stage and the highest level reached. |
| `/middlemanagement takeover resume` | Lets the early goop grass (Level 4 and 8 stages) carry on after a stop or undo, without starting the takeover. |
| `/middlemanagement takeover undo` | Stops the ending and turns goop grass back into grass, a few chunks at a time around online players. Walk around the affected area to clean it. Start it again with `takeover start`. |
| `/middlemanagement takeover founder` | Spawns a Founder sighting in front of you (for testing). |
| `/middlemanagement values unpriced` | Writes a report of modded items with no company value, so you can price them (see below). |
| `/company waypoints` | Anyone: lists their company places in chat and re-sends them to their map. |

## Turning things off

| You want to... | Do this |
|---|---|
| Never have the ending | `takeover.enabled = false` |
| No company landscaping before Level 12 | `takeover.earlyStages = false` |
| Keep village guards friendly | `villages.guardMoods = false` |
| Keep animals and trees safe from goop grass | `takeover.grassHarmsMobs = false`, `takeover.treesRot = false` |
| Clean up an ending that already ran | `/middlemanagement takeover undo`, then walk around the affected area |
| Remove wandering employees | `employees.enabled = false` |
| Stop ships flying between towers | `/middlemanagement transit off` |
| Stop guards fighting players | `guards.defendAgainstPlayers = false` |
| Stop goop mob farms | `goop.digestion = false` |
| Make towers rarer or commoner | Data pack: `data/middlemanagement/worldgen/structure_set/office_tower.json` (`spacing` 80, `separation` 20; bigger numbers = rarer) |
| Keep towers out of some biomes | Data pack: the biome tag `data/middlemanagement/tags/worldgen/biome/has_structure/office_tower.json` |

## Changing prices, tasks and rewards (data packs)

Everything below is read from data packs, so you can override it without rebuilding the mod. Put your files in a data
pack under the same path; a later pack wins.

- **Item values:** `data/<any namespace>/middlemanagement/item_values/*.json`, as `{"values": {"modid:item": 1234}}`.
  Items with no value can't be bought, sold or reclaimed. Run `/middlemanagement values unpriced` for the list.
- **Tasks:** `data/middlemanagement/middlemanagement/tasks/*.json`. Each task has a `type`, `min_level`, `max_level`
  and its targets.
- **Promotion rewards:** `data/middlemanagement/middlemanagement/rewards/level_N.json` (the options offered at each level).
- **Mob drops the company buys:** `data/middlemanagement/middlemanagement/samples/*.json`.
- **Shop rules (item tags under `data/middlemanagement/tags/item/`):** `premium` (price raised by `shop.premium`),
  `excluded` (never sold), `gated` (needs a higher level), `no_scan`, `no_requisition`, `company_store`, and
  `synthesis/level_7` to `level_12` (what the Synthesizer makes at each level).

## Other mods it works with

All optional. Each one is only used when it's installed.

- **Mekanism:** Liquid Goop goes in its tanks and pipes, goop is an infusion type, and its Metallurgic Infuser makes
  Enriched Goop and Company Alloy for less goop than the company machines.
- **JEI:** recipe pages for the Synthesizer and Goop Enricher, info pages for the goop machines.
- **Jade:** shows what's inside company machines when you look at them.
- **FTB Chunks:** company waypoints on its map. Other map mods: players use `/company waypoints` and click a line to share it.
- **FTB Chunks, JourneyMap, Advanced Peripherals:** players inside a running Signal Jammer don't show on their trackers.
- **GuideME:** the Employee Handbook opens as an illustrated guide.
- **Curios:** company badges go in curio slots.

## Saved data and backups

The mod keeps its world-wide state in the world's `data` folder: `middlemanagement_towers.dat`,
`middlemanagement_territory.dat` (village claims and pads), `middlemanagement_takeover.dat`,
`middlemanagement_team_goals.dat`, `middlemanagement_transit.dat`, `middlemanagement_cameras.dat`,
`middlemanagement_eotm.dat` and `middlemanagement_machines.dat`. Player careers are saved with each player. A normal
world backup covers all of it.

## Performance

The heavy parts, and the setting for each:

- New floors going up: `tower.blocksPerTick`.
- Goop grass during the takeover: `takeover.blocksPerMinute` (it only spreads near online players).
- Goop Block mob farms: `goop.digestion`.
- Wandering employees: `employees.spawnChance`.
