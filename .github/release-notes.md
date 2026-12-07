## What's new in 0.7.0

- **Company posters:** partner villages now get cheerful company posters on their outside walls. A few go up when a village signs, and more as the company grows. They're ordinary paintings, so you can knock one down (the company may put up another). All six are in the creative tab.
- **New creatures:** something new happens on goop grass in the mid game, and the final fight has new enemies. Details are under the spoilers below.
- **Wiki:** a new "Machines and how they work together" page, free of spoilers, with a table of which machine feeds which and builds that run themselves. The creatures page and the credits page are updated, and there are new pictures of the posters and the new creatures.

## Is it safe on an existing world?

Yes. Back up first, as always. Players, towers, villages, items and saved progress all carry over.

<details><summary>Server owners: what changes when you update (spoilers)</summary>

- **Posters** start going up in existing partner villages while a player is within 96 blocks: one every 30 seconds until the village has 3 (4 once anyone reaches Level 4, 6 at Level 8, 8 during the takeover). They hang only on outside walls open to the sky, never replace or touch a block, and a liberated village loses all of them. `villages.posters = false` stops new ones (knock old ones down by hand).
- **Goopified monsters:** once goop grass is spreading (Level 8), zombies, husks, skeletons, strays, spiders, creepers and endermen that die on goop grass have a 2 in 5 chance of getting back up under a coat of goop. They leave players alone until hit, and never break, take or blow up a block (a goopified creeper's burst breaks nothing). Deaths on goop **blocks** never count, so goop block mob farms work exactly as before. At most 8 near any one spot. Turn it off with `takeover.goopifiedMobs = false`.
- **The final fight:** Herobrine now raises goopified zombies, skeletons and spiders, with creepers and endermen joining in the second phase. Their arrows and bursts can't hurt him, and they drop nothing. The old Goop Thrall is gone: any already in a world, and its spawn egg, turn into the Goopified Zombie on their own.
- All the new settings live in `serverconfig/middlemanagement-server.toml` and are added with their defaults the first time the server starts.

</details>

**Download:** `middlemanagement-*.jar` under Assets below. Put it in your `mods` folder.

Needs Minecraft 1.21.1 with NeoForge 21.1.200 or newer (All the Mods 10 works). Install it on the server and on every player's game.

Wiki: https://claude.ai/artifact/Ts9mjrcMW3Xc9rQsVEwL3X

This mod was vibe coded with Claude.
