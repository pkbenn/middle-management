## What's new in 0.5.0

- **Creative tab:** a Middle Management tab with the goop icon, holding every item in the mod plus spawn eggs for living goop, guards, employees and thralls.
- **Partner villages feel lived in:** the company guards stationed there now deal with the villagers every day. Their manner may change as your company grows.
- **Company landscaping:** Facilities now looks after company grounds and company villages long before Level 12.
- **New block:** Goop Husk.
- **Goop grass redrawn:** it now looks like one living tissue, with veins that run from block to block, a slow pulse, and frayed edges where it meets normal ground.
- **Admin tools:** `/middlemanagement takeover status` shows the new early stages, and `/middlemanagement takeover resume` restarts them after a stop.
- The handbook, wiki and server guide are updated.

## Is it safe on an existing world?

Yes. Back up first, as always. Players, towers, villages, items and saved progress all carry over.

<details><summary>Server owners: what changes when you update (spoilers)</summary>

- As soon as a player who is Level 4 or higher logs in, the grounds around towers and company villages start turning into goop grass. At this stage it stays put. Once a Level 8 or higher player logs in, it creeps outward slowly (about a block every 10 minutes, up to 96 blocks from towers and 48 from villages) and living goop can appear on it.
- Once it is spreading, goop grass slowly hurts animals and monsters standing on it, and natural trees inside it rot into Goop Husk. Players, guards, employees, villagers, golems, pets and named or leashed animals are never hurt, and log builds and farmland are left alone. Gravel, clay and snow blocks can now turn too.
- Living goop no longer hunts Union members or unhired players. It leaves every player alone until one hits it, then that group goes after them for 30 seconds. It hunts animals and monsters instead.
- A takeover you paused with `/middlemanagement takeover stop` stays paused, and so do the new early stages. A takeover that is running carries on and now spreads from company villages too. Worlds where Herobrine was already beaten get none of this.
- To turn the early stages off, set `takeover.earlyStages = false`. To keep village guards friendly, set `villages.guardMoods = false`. To spare animals and trees, set `takeover.grassHarmsMobs = false` and `takeover.treesRot = false`. All of these live in `serverconfig/middlemanagement-server.toml`.

</details>

**Download:** `middlemanagement-*.jar` under Assets below. Put it in your `mods` folder.

Needs Minecraft 1.21.1 with NeoForge 21.1.200 or newer (All the Mods 10 works). Install it on the server and on every player's game.

Wiki: https://claude.ai/artifact/Ts9mjrcMW3Xc9rQsVEwL3X

This mod was vibe coded with Claude.
