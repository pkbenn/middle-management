## What's new in 0.6.0

- **Departments:** at Level 4 you join R&D, Security, Logistics or Facilities. Each has its own perk and a daily department task on your board, and you can switch once every 7 Minecraft days. Type `/company department` to see yours.
- **The R&D Annex:** once someone at a tower reaches Level 4, the crew builds a three-story lab next door, joined to floor 3 by a glass sky bridge. Dr. Pike moves in.
- **Coworkers:** every tower now has its own staff. They keep office hours at the spare desks on floor 1, eat lunch in the cafeteria, and remember you. The Staff Directory by reception lists who works there.
- **Office incidents:** every day or two, something happens at the office while you're in or near it: a containment breach, a fire drill, a surprise audit or an interoffice package to deliver. Each one pays.
- **New blocks and items:** Staff Directory, Company Mug, Goop Residue, Goop Nest, Goop Specimen and Interoffice Package.
- **Create support:** if Create is installed, goop works in its mixers, presses, fans, millstones and crushing wheels.
- **Admin tools:** `/middlemanagement incident`, `/middlemanagement coworkers` and `/middlemanagement annex`. The server guide lists them all.
- The handbook, wiki and server guide are updated. The wiki has a new credits page saying where ideas came from.

## Is it safe on an existing world?

Yes. Back up first, as always. Players, towers, villages, items and saved progress all carry over.

<details><summary>Server owners: what changes when you update (spoilers)</summary>

- **The R&D Annex** builds itself next to every existing tower that has at least 3 floors, once a player with a desk there is Level 4 or higher. It goes west of the tower and only builds over natural ground. If a player build is in the way, it doesn't start: everyone with a desk at that tower is told where the first blocked spot is, and it checks again every 5 minutes. `/middlemanagement annex skip` stops it for one tower, and `annex.enabled = false` stops it everywhere. `/middlemanagement annex force` builds over whatever is in the way.
- **Coworkers** appear at every existing tower. The Staff Directory is placed in existing lobbies only if its spot by reception is empty.
- **Coworkers stop coming in as the goop spreads:** one per tower once anyone on the server reaches Level 4, three or four per tower at Level 8, and all but two during the takeover. Each one leaves a little goop by their chair and their mug, and is crossed off the Staff Directory. On a world that's already past those levels, they start going missing within the first few days. After Herobrine is beaten, about half come back. None of this happens with `takeover.enabled = false`, and `coworkers.enabled = false` removes coworkers entirely.
- **Goop wildlife:** once goop grass is spreading (Level 8), cows, pigs, sheep and chickens that die on it can get back up as goop animals, small herds turn up on goop lawns, Goop Drifters float over goop land at night, and rotting trees can grow Goop Nests. Pets and named or leashed animals never rise. Turn it off with `takeover.wildlife = false`.
- **Departments:** players who are already Level 4 or higher are asked to pick one the next time they log in.
- **Office incidents** start at every tower. Turn them off with `incidents.enabled = false`.
- All the new settings live in `serverconfig/middlemanagement-server.toml` and are added with their defaults the first time the server starts.

</details>

**Download:** `middlemanagement-*.jar` under Assets below. Put it in your `mods` folder.

Needs Minecraft 1.21.1 with NeoForge 21.1.200 or newer (All the Mods 10 works). Install it on the server and on every player's game.

Wiki: https://claude.ai/artifact/Ts9mjrcMW3Xc9rQsVEwL3X

This mod was vibe coded with Claude.
