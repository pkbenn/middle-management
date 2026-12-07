## What's new in 0.6.0

- **Departments:** at Level 4 you join R&D, Security, Logistics or Facilities. Each has its own perk and a daily department task on your board, and you can switch once every 7 Minecraft days. Type `/company department` to see yours.
- **The R&D Annex:** once someone at a tower reaches Level 4, the crew builds a three-story lab next door, joined to floor 3 by a glass sky bridge. Dr. Pike moves in.
- **Coworkers:** every tower now has its own staff. They keep office hours standing at the spare desks on floor 1, eat lunch in the cafeteria, and remember you. The Staff Directory by reception lists who works there.
- **Company Barracks:** every tower gets a bunkhouse next door. After dark, field staff head for company property and sleep there (or wait nearby) instead of wandering about all night.
- **Building lots:** the crew levels hills and fills water before it builds. If something you built is on a lot, you get a "Clear the Lot" assignment that pays you to move it.
- **Office incidents:** every day or two, something happens at the office while you're in or near it: a containment breach, a fire drill, a surprise audit or an interoffice package to deliver. Each one pays.
- **New blocks and items:** Staff Directory, Company Mug, Goop Residue, Goop Nest, Goop Specimen and Interoffice Package.
- **Create support:** if Create is installed, goop works in its mixers, presses, fans, millstones and crushing wheels.
- **Admin tools:** `/middlemanagement incident`, `/middlemanagement coworkers`, `/middlemanagement annex` and `/middlemanagement barracks`. Players get `/company lot`. The server guide lists them all.
- The handbook, wiki and server guide are updated. The wiki has a new credits page saying where ideas came from, and a new "How it works" section with the real numbers behind creatures, goop grass, goop farms, guards and office life, all behind spoiler buttons.

## Fixes

- Torches, lanterns, redstone, rails, signs, buttons and other attachable blocks can now be placed on Goop Blocks and Enriched Goop Blocks. You still sink into goop, and mobs still can't spawn on it.

## Is it safe on an existing world?

Yes. Back up first, as always. Players, towers, villages, items and saved progress all carry over.

<details><summary>Server owners: what changes when you update (spoilers)</summary>

- **The Company Barracks** builds itself next to every existing tower, north-west of it, as soon as someone is nearby. The crew levels natural ground around it (hills cut down, dips and water filled, about 10 blocks out) but never moves anything a player built. If a player build is on the lot itself, it waits and the tower's employees get a "Clear the Lot" assignment instead. `/middlemanagement barracks skip` stops it for one tower, and `employees.barracks = false` stops it everywhere.
- **Field employees** now head for the nearest tower or partner village after dark and sleep in the barracks or stay close by; with no company property within 160 blocks they go home. No new ones turn up at night.
- **The R&D Annex** builds itself next to every existing tower that has at least 3 floors, once a player with a desk there is Level 4 or higher. It goes west of the tower, with the same levelling and "Clear the Lot" rules as the barracks. `/middlemanagement annex skip` stops it for one tower, and `annex.enabled = false` stops it everywhere. `/middlemanagement annex force` builds over whatever is in the way.
- **Coworkers** appear at every existing tower. The Staff Directory is placed in existing lobbies only if its spot by reception is empty.
- **Coworkers stop coming in as the goop spreads:** one per tower once anyone on the server reaches Level 4, three or four per tower at Level 8, and all but two during the takeover. Each one leaves a little goop by their chair and their mug, and is crossed off the Staff Directory. On a world that's already past those levels, they start going missing within the first few days. After Herobrine is beaten, about half come back. None of this happens with `takeover.enabled = false`, and `coworkers.enabled = false` removes coworkers entirely.
- **Goop wildlife:** once goop grass is spreading (Level 8), cows, pigs, sheep and chickens that die on it can get back up as goop animals, small herds turn up on goop lawns, Goop Drifters float over goop land at night, and rotting trees can grow Goop Nests. Pets and named or leashed animals never rise. Turn it off with `takeover.wildlife = false`.
- **Departments:** players who are already Level 4 or higher are asked to pick one the next time they log in.
- **Office incidents** start at every tower. Turn them off with `incidents.enabled = false`.
- **Two endgame fixes:** the pyramid that calls Herobrine can now be built in survival (its redstone torches stand on goop now), and the Goop Portal is crafted from three Goop Shards in any arrangement, as the handbook says. It used to need four Enriched Goop Blocks and two Company Alloy Blocks in a fixed pattern as well.
- All the new settings live in `serverconfig/middlemanagement-server.toml` and are added with their defaults the first time the server starts.

</details>

**Download:** `middlemanagement-*.jar` under Assets below. Put it in your `mods` folder.

Needs Minecraft 1.21.1 with NeoForge 21.1.200 or newer (All the Mods 10 works). Install it on the server and on every player's game.

Wiki: https://claude.ai/artifact/Ts9mjrcMW3Xc9rQsVEwL3X

This mod was vibe coded with Claude.
