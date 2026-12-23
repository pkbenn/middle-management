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

### Goop and machines

| Setting | Default | What it does |
|---|---|---|
| `goop.dailyRation` | 3 | goop the cafeteria dispenser hands out per Minecraft day. |
| `goop.digestion` | true | Goop Blocks hurt mobs standing on them (the goop mob farm). Turn off if farms lag your server. |
| `goop.farmRate` | 0.25 | Share of a digested mob's worth paid out as Goop Blobs. |
| `machines.synthFePerGoop` | 500 | Power the Synthesizer uses per goop. 500 = about 54,000 FE for a diamond at its lowest price. One job never needs more than a full machine. |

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
| `villages.chatter` | true | Guards say things to villagers as they go about their day (friendly, curt or rude, following `villages.guardMoods`), and villagers, mayors and guards remark on the world as players walk past: the company, goop grass and its creatures, drifters, posters, the player's job and the bosses they've killed, news from other villages. Players within 12 to 16 blocks see it in chat. |
| `villages.remarkSeconds` | 60 | The least time between two remarks to the same player. |
| `villages.posters` | true | The company hangs cheerful posters (paintings) on the outside walls of partner villages: 3 each, 4 from `takeover.landscapingLevel`, 6 from `takeover.expansionLevel`, 8 during the takeover, one at a time while a player is near. Liberated villages lose theirs. They never touch a block. False stops new ones (knock old ones down by hand). |
| `villages.markets` | true | Every village a player walks into (any mod's, found by its bell with at least two villagers) gets a small market stall by the bell, on clear ground, with a villager to run it. False stops new stalls. |
| `villages.growth` | true | Partner villages get a market square (three covered stalls and a side stall, a notice board, a fountain; a smaller market hall where there is no room) with a new villager for each job, then a company contractor adds a building every few days while the village is Steady or better. |
| `villages.growthDays` | 3 | Minecraft days between new buildings in a partner village. |
| `villages.growthMax` | 10 | Buildings added to one partner village, not counting the market. |
| `villages.dividends` | true | Each Minecraft day a partner village pays the player who signed it 5%, 10% or 20% of one task's pay by its prosperity (Steady, Thriving, Grand). Up to a week waits for offline players. |
| `villages.news` | true | Big deeds (dragon, wither, warden, elder guardian, reaching Level 12, the final boss, lost caravans) become news villagers pass on by name. |
| `villages.newsBlocksPerDay` | 800 | How far news spreads in a Minecraft day. Caravans carry it faster. |
| `villages.newsDays` | 30 | Days before news is forgotten. |
| `villages.caravans` | true | Villages that are Steady or better send caravans (a trader, two pack llamas, two company guards and two of the village's watch) to nearby villages players have found. |
| `villages.caravanMax` | 6 | Most caravans on the road at once. |
| `villages.caravanRange` | 1500 | Farthest a caravan goes, in blocks (never closer than 120). |
| `villages.caravanSpeed` | 0.8 | Blocks a second a caravan covers while no player is near. |
| `villages.masterTradeItem` | `mekanism:pellet_plutonium` | What every master Mekanism Trader sells (the job only exists with Mekanism; villagers take it from an Enrichment Chamber, and village market stalls and partner markets get one), 3 a restock, for 6 emerald blocks and 16 emeralds. If no item has this id, nobody sells it; empty turns it off. |
| `villages.requests` | true | Villagers pin requests (deliveries, hunts, lights, caravan escorts) on village notice boards; finishing them pays emeralds, raises prosperity and earns titles in that village (Friend, Trusted, Hero, Thane; up to 15% off and a festival). |
| `villages.marketDays` | true | Every seventh Minecraft day is market day in every village players have found (decorations, a visiting merchant, 10% off). Villages throw a one-day festival (decorations, fireworks at night, 10% off) when fresh big news reaches them, when they first become Grand and when someone becomes their Thane. Decorations only go on empty spots and are removed afterwards. |
| `villages.watch` | true | Villages players have found keep their own guards, as strong as the company's: 2, 3 at Thriving, 4 at Grand. Caravans take two of them along. When the company signs a village, its watch become company guards. |
| `villages.names` | true | Every villager and guard gets a name. Already-named villagers are left alone. |
| `villages.smithTemplates` | `true` | Master armorers, weaponsmiths and toolsmiths sell the netherite upgrade template (24 emeralds + 4 diamonds) and, with Allthemodium installed, one of its upgrade templates each (toolsmith Allthemodium, weaponsmith Vibranium, armorer Unobtainium; emerald blocks + a netherite ingot), in place of their usual master trades. Smiths already at master keep what they had. |
| `employees.enabled` | true | Company employees wander the world near towers. Turn off to remove them entirely. |
| `employees.radius` | 1000 | How far from a tower employees can turn up. |
| `employees.barracks` | true | Each tower gets a Company Barracks: an 8-bunk bunkhouse north-west of the tower, levelled and built by the crew over natural ground (see building lots below). After dark (about 6:30 PM to 5:30 AM), employees head for the nearest company property within 160 blocks (a tower or a partner village or terminal claim), sleep in the barracks or stay within 10 blocks, and go home if there's none near. No new employees turn up after dark. Without a barracks they wait by the tower's front steps. |
| `employees.spawnChance` | 0.2 | Chance per minute an employee turns up near a player (at most 2 near anyone). Lower it if they feel crowded. |
| `map.waypoints` | true | Players get map waypoints for towers, transit pads and company villages. |

### Office life: incidents, coworkers, the R&D Annex (spoilers)

| Setting | Default | What it does |
|---|---|---|
| `incidents.enabled` | true | Office incidents at towers during office hours: containment breaches, fire drills, surprise audits and interoffice packages. They only happen when an employee is in or near the tower (within 48 blocks), never during the final fight. Each pays a quarter of a task (a package pays a third). |
| `incidents.minDays` | 1.0 | Fewest Minecraft days between incidents at one tower. A quarter fewer once the goop is spreading. |
| `incidents.maxDays` | 2.0 | Most Minecraft days between incidents at one tower. |
| `coworkers.enabled` | true | Each tower gets a staff roster: named coworkers who keep office hours (8:30 to 5) at spare floor 1 desks, eat lunch in the cafeteria and remember players. As the goop spreads they stop coming in (one at Level 4, a few at Level 8, all but two in the takeover); about half come back after the stalemate. They can't be hurt. None of the disappearing happens with `takeover.enabled` off. |
| `coworkers.perTower` | 8 | How many coworkers a tower's roster starts with (2 to 16). Only affects towers staffed after the change. |
| `annex.enabled` | true | The R&D Annex: a three-story lab built west of each tower and joined to floor 3 by a glass sky bridge, once someone at that tower reaches `annex.level` and the tower has 3 floors. The crew builds it at the same pace as new floors (`tower.blocksPerTick`). Dr. Pike moves into it, and containment breaches happen there once it's up. |
| `annex.level` | 4 | The level someone at a tower must reach before its annex goes up. |

**Building lots (the annex and the barracks).** The crew levels its own lots: hills are cut down and dips and water filled to
the lobby's ground height, with a 2-block flat margin, and the ground eases back to its natural height over the next 8 blocks.
It only ever moves natural blocks (grass, dirt, stone, sand, water, plants, logs and the like): any column with something built
in it is left exactly as it is. If a player build is on the lot itself (the footprint, the annex's front path or under the sky
bridge), the building waits and the tower's employees get a "Clear the Lot" assignment: the lot is outlined while they're near
it, `/company lot` lists what's in the way, and players near the lot when it clears are paid one assignment's pay (once per
building). It checks every 10 seconds while someone is near, otherwise every 5 minutes. Admins can force a building (it builds
over whatever is there) or skip it for that tower. Departments, which players pick at Level 4, have no settings.

### Goop grass and the Level 12 ending (the takeover)

| Setting | Default | What it does |
|---|---|---|
| `takeover.enabled` | true | Once anyone reaches Level 12, goop grass creeps out from every tower, server-wide. Set false to never run it. |
| `takeover.earlyStages` | true | goop grass before Level 12: tower grounds and company villages turn white at `takeover.landscapingLevel`, then creep a block every 10 minutes from `takeover.expansionLevel` (up to 96 blocks from towers, 48 from villages). |
| `takeover.landscapingLevel` | 4 | The level anyone on the server must reach for the first goop grass. It stays put at this stage. |
| `takeover.expansionLevel` | 8 | The level at which the early goop grass starts creeping and living goop starts to appear. |
| `takeover.blocksPerMinute` | 1.0 | How fast the front moves outward. |
| `takeover.maxRadius` | 640 | How far from a tower the creep can reach. Deaths near goop grass still grow it anywhere. |
| `takeover.villageMaxRadius` | 320 | How far from a company village (charter bell or Access Terminal claim) the takeover creep can reach. Freed villages never grow it. |
| `takeover.guardsHuntAnimals` | true | Guards shoot animals in range during the takeover. Tamed, leashed and name-tagged animals are spared. |
| `takeover.founderSightings` | true | A figure is sometimes seen standing on goop grass at night. |
| `takeover.livingGoop` | true | Living goop gets up out of goop grass (from `takeover.expansionLevel`). It hunts animals and monsters and leaves players alone until one hits it; then it and any living goop within 16 blocks go after that player for 30 seconds. |
| `takeover.grassHarmsMobs` | true | Once goop grass is spreading, monsters that are hostile by default and that the goop doesn't turn (witches, cave spiders, slimes, pillagers and so on) lose 1 health every 2 seconds while standing on it. Passive and neutral mobs, players, guards, employees, villagers, golems, pets and named or leashed mobs are never hurt. |
| `takeover.treesRot` | true | Natural trees inside the spreading goop rot: logs turn to goop Husk and the leaves fall away. Trees with only player-placed leaves, and log builds, are left alone. |
| `takeover.livingGoopPerPlayer` | 4 | How many living goop can be around one player. 0 turns them off. |
| `takeover.wildlife` | true | Once goop grass is spreading (Level 8), cows, pigs, sheep and chickens that stand on it for about 16 seconds turn into goop animals (the lawn grows where they turn), small herds turn up on goop lawns, rotting trees can grow goop Nests, and goop Drifters come out of the lawn and the nests at night and carry goop to plain ground at the lawn's edge. Pets, babies and named or leashed animals never turn. |
| `takeover.goopifiedMobs` | true | Once the goop is spreading, zombies, husks, skeletons, strays, spiders, creepers and endermen that stand on goop grass for about 16 seconds turn goopified, and the lawn grows where they turn. They leave players alone until hit and never break, take or blow up blocks. Goop *blocks* never turn anything, so goop block mob farms are unaffected. Herobrine's own goopified in the final fight are not affected by this setting. |
| `takeover.infectionReach` | 24 | How far past the slow expansion front (Levels 8 to 11) the grass can spread from infection: mobs turning, deaths on the lawn, goop animals grazing and drifters seeding. 0 keeps it inside the front, -1 removes the limit. No limit during the takeover either way. |

### Fighting back (spoilers: the Union, Herobrine, the Executive goop Fusion Battery)

| Setting | Default | What it does |
|---|---|---|
| `union.enabled` | true | Once the takeover starts, Dr. Pike invites every employee to the Union, the questline that ends in the Herobrine fight. |
| `union.openLevel` | 12 | Level the Union opens at. Lower opens it earlier (steps that need goop grass still wait for the takeover). |
| `union.bounties` | true | A rebel caught breaking company property is reported to every employee, with a bonus for taking them down (PvP). Off: guards still hunt them, nobody else is told. |
| `union.uplinkDownDays` | 3 | Minecraft days a broken Uplink stays down; that tower's goop grass front stops meanwhile. |
| `union.rematch` | true | After Herobrine is first sent home, Dr. Pike prints a Pink Slip for anyone who hands him an Enriched Goop Block, and the pyramid can call Herobrine again. Every win drops one Goop Shard (one per fight) and gives each fighter hazard pay (5 Level 12 tasks); three shards and an Elder Worm Tooth make an Executive goop Fusion Battery. |
| `fusionBattery.fePerDay` | 0 | FE one Executive goop Fusion Battery hands out per Minecraft day. 0 means endless. (Renamed from `goopPortal.fePerDay` in 0.8.1, so an old daily limit no longer applies.) |
| `fusionBattery.maxFePerTick` | 8,000,000 | Most FE one Executive goop Fusion Battery hands out in one tick, across all six sides. |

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
| `/middlemanagement incident start <breach\|drill\|audit\|package>` | Starts that incident at the nearest tower now (for testing). |
| `/middlemanagement incident stop` | Ends the nearest tower's incident with no reward and removes its breach goop. |
| `/middlemanagement barracks status` / `start` / `force` / `skip` | The nearest tower's Company Barracks, like the annex commands below. `force` builds over anything in the way. |
| `/middlemanagement coworkers list` | Lists the nearest tower's roster and who's still coming in. |
| `/middlemanagement coworkers vanish` | Makes the next coworker on the roster stop coming in (for testing). |
| `/middlemanagement coworkers restore` | Brings every missing coworker back and clears the crossed-out names on the Staff Directory. If the goop is still spreading they start going missing again, a day at a time. |
| `/middlemanagement annex status` | Says whether the nearest tower's annex is waiting, building (and how far along), done, blocked or skipped. |
| `/middlemanagement annex start` | Checks the ground and starts the annex now, even below `annex.level`. Says where it's blocked if it can't. |
| `/middlemanagement annex force` | Builds the annex without the ground check. It replaces anything in the way, player builds included. |
| `/middlemanagement annex skip` | This tower never gets an annex. Run `annex start` later to change your mind. |
| `/company waypoints` | Anyone: lists their company places in chat and re-sends them to their map. |
| `/company department [rd\|security\|logistics\|facilities]` | Anyone Level 4 or up: shows their department, or joins one (one switch every 7 Minecraft days). |
| `/company lot` | Anyone: lists what's in the way of a building the nearest tower's crew is waiting to put up. |
| `/company audit <1-3>` | Anyone: answers the current surprise audit question (the chat line is clickable, so players rarely type it). |

## Turning things off

| You want to... | Do this |
|---|---|
| Never have the ending | `takeover.enabled = false` |
| No company landscaping before Level 12 | `takeover.earlyStages = false` |
| Keep village guards friendly | `villages.guardMoods = false` |
| No company posters in villages | `villages.posters = false` |
| Keep monsters and trees safe from goop grass | `takeover.grassHarmsMobs = false`, `takeover.treesRot = false` (farm animals turning is `takeover.wildlife`) |
| No goopified monsters turning on goop grass | `takeover.goopifiedMobs = false` |
| Keep infection inside the slow front before Level 12 | `takeover.infectionReach = 0` |
| Quiet villages (no guard or villager chatter) | `villages.chatter = false` |
| No market stalls in other villages | `villages.markets = false` |
| Partner villages stay the size they are | `villages.growth = false` |
| No caravans | `villages.caravans = false` |
| No plutonium at the market | `villages.masterTradeItem = ""` |
| Clean up an ending that already ran | `/middlemanagement takeover undo`, then walk around the affected area |
| Remove wandering employees | `employees.enabled = false` |
| No office incidents | `incidents.enabled = false` |
| No coworkers at the desks | `coworkers.enabled = false` |
| No R&D Annex next to towers | `annex.enabled = false` (or `/middlemanagement annex skip` for one tower) |
| No barracks next to towers | `employees.barracks = false` (or `/middlemanagement barracks skip` for one tower) |
| No goop animals, drifters or nests | `takeover.wildlife = false` |
| Stop ships flying between towers | `/middlemanagement transit off` |
| Stop guards fighting players | `guards.defendAgainstPlayers = false` |
| Stop goop mob farms | `goop.digestion = false` |
| Make towers rarer or commoner | Data pack: `data/middlemanagement/worldgen/structure_set/office_tower.json` (`spacing` 96, `separation` 24, in chunks; bigger numbers = rarer). The guaranteed tower near 0,0 is `office_tower_spawn.json` (`distance` 4 = roughly 180-340 blocks out) |
| Keep towers out of some biomes | Data pack: the biome tag `data/middlemanagement/tags/worldgen/biome/has_structure/office_tower.json` |

## Changing prices, tasks and rewards (data packs)

Everything below is read from data packs, so you can override it without rebuilding the mod. Put your files in a data
pack under the same path; a later pack wins.

- **Item values:** `data/<any namespace>/middlemanagement/item_values/*.json`, as `{"values": {"modid:item": 1234}}`.
  A second list, `"shop_prices"`, sets a price only the store uses. Items with no value can't be reclaimed. Run `/middlemanagement values unpriced` for the list.
- **Tasks:** `data/middlemanagement/middlemanagement/tasks/*.json`. Each task has a `type`, `min_level`, `max_level`
  and its targets. A kill (`specimen`) or site visit (`survey`) can name a `location` (`structure:<id>`, `structure:#<tag>`,
  a biome id or `#tag`, `dim:<id>`, `below:<y>`, `village`) and only counts there. `grade` (1 to 4) is the risk label
  on the board; only grade 1 can be a rush job. `pay` is a list of credits, one per level from `min_level` to
  `max_level`; leave it out and the task pays the level's standard rate.
- **Promotion rewards:** `data/middlemanagement/middlemanagement/rewards/level_N.json` (the options offered at each level).
- **Mob drops the company takes (for goop):** `data/middlemanagement/middlemanagement/samples/*.json`.
- **Shop rules (item tags under `data/middlemanagement/tags/item/`):**
  - `shop_level/3` to `shop_level/12`: when each vanilla and company item goes on sale. Not in one: not sold.
  - `shop_material/3` to `shop_material/12`: other mods' items in these unlock at that level or later. Without a tag, the
    price decides.
  - `shop_ultra`: ultra-rares, twice the markup. Other mods' items from Level 9 up count by themselves.
  - `excluded`: never sold. `no_reclaim`: no goop for it as a loose item.
  - `synthesis/level_7` to `level_12`: things only the Synthesizer makes.
- **ProjectE:** if it's installed, the store's base price is the item's EMC or its company value, whichever is higher.

## Where every item comes from

Every item in the mod is in the Middle Management creative tab. In survival, each one has a recipe, is sold in the
Company Store, or is handed out by the company or the world: hiring and promotions, benefits bought at the terminal,
the vending machine, Dr. Pike (the Synergy suit, its modules and special-project badges) and the Union, incidents, digested mobs, Herobrine, Silk Touch on goop grass, rotted trees
and goop Nests. A few are creative-only on purpose: the guard bolt (a guard's shot), goop Residue, the goop Nest (it
would release drifters wherever it's placed), the Hiring Terminal, Desk Computer and Goop Dispenser (company fixtures
the company places for you), and the spawn eggs. A game test fails the build if a new item has no source.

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
- **Create:** a heated Mixer turns 4 Company Goop into Enriched Goop, a Mixer melts Company Goop into Liquid Goop, a Press
  basin compacts 9 goop blobs or 125 mB of Liquid Goop into Company Goop, fans wash goop grass back to dirt and goop
  Husk to oak logs, Millstones grind goop grass to dirt, and Crushing Wheels break husk into bone meal and sticks.
  None of it makes goop out of nothing.

## Saved data and backups

The mod keeps its world-wide state in the world's `data` folder: `middlemanagement_towers.dat`,
`middlemanagement_territory.dat` (village claims and pads), `middlemanagement_takeover.dat`,
`middlemanagement_team_goals.dat`, `middlemanagement_transit.dat`, `middlemanagement_cameras.dat`,
`middlemanagement_eotm.dat`, `middlemanagement_machines.dat` and `middlemanagement_coworkers.dat` (tower staff
rosters). Player careers are saved with each player. A normal
world backup covers all of it.

## Performance

The heavy parts, and the setting for each:

- New floors going up: `tower.blocksPerTick`.
- Goop grass during the takeover: `takeover.blocksPerMinute` (it only spreads near online players).
- Goop Block mob farms: `goop.digestion`.
- Wandering employees: `employees.spawnChance`.
- The R&D Annex and the Company Barracks going up: they share `tower.blocksPerTick` with new floors (levelling a column of
  ground counts as 6 blocks).
- Coworkers: `coworkers.enabled` (they only walk around while a player is within 128 blocks of the tower).
