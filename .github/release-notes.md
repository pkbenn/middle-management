## What's new in 0.7.2

- **Villages talk.** Villagers, mayors and guards now remark on the world as you walk past: what's going on around them, news from other villages, and what you've done. Company guards also chat with villagers on their rounds. What they say changes as the company grows.
- **The goop spreads differently** once it starts creeping out from the company's grounds. Details are under the spoilers below.
- **Kinder to wildlife:** goop grass no longer harms passive or neutral animals.
- The wiki, handbook and server guide are updated.

## Is it safe on an existing world?

Yes. Back up first, as always. Nothing is removed or renamed, and new settings fill in with their defaults. If your world is already past Level 8, expect the changes below to start working right away.

<details><summary>Server owners: what changes when you update (spoilers)</summary>

- **Standing on goop grass turns monsters and livestock.** From Level 8, a zombie, husk, skeleton, stray, spider, creeper or enderman that stands on goop grass for about 16 seconds turns goopified on the spot. A cow, pig, sheep or chicken turns into a goop animal the same way. The lawn grows where each one turns, by about half its health in blocks. Monsters no longer rise after *dying* on it (that was a 2 in 5 roll in 0.7.0 and 0.7.1). Goop block mob farms are still untouched. Babies don't turn, and none turn where 8 goopified or 8 goop animals are already within 32 blocks.
- **Only hostile monsters get bitten.** Goop grass and living goop now only harm monsters that are hostile by default (witches, cave spiders, slimes, pillagers and the like). Horses, wolves, rabbits, foxes, bees, llamas, polar bears, zombified piglins and other passive or neutral mobs are left alone. `takeover.grassHarmsMobs` now only covers those hostile monsters.
- **Goop Drifters carry the infection.** At night drifters fly to plain ground at the lawn's edge and sink into it, turning a small patch to goop grass. Goop Nests only let drifters out while the goop is spreading (not before Level 8, and not after the final fight).
- **Infection can run ahead of the slow front.** At Levels 8 to 11, deaths, turnings, grazing and drifters can now push goop grass up to 24 blocks past the slow creep's line (it used to stop at the line). New setting `takeover.infectionReach` (24; 0 keeps the old behaviour, -1 removes the limit). The takeover itself is unchanged.
- **Village chatter.** New settings `villages.chatter` (on) and `villages.remarkSeconds` (60, the least time between two remarks to the same player). Lines show in chat to players within 12 to 16 blocks of the speaker. Guards' tone follows `villages.guardMoods`.

</details>

**Download:** `middlemanagement-*.jar` under Assets below. Put it in your `mods` folder.

Needs Minecraft 1.21.1 with NeoForge 21.1.200 or newer (All the Mods 10 works). Install it on the server and on every player's game.

Wiki: https://claude.ai/artifact/Ts9mjrcMW3Xc9rQsVEwL3X

This mod was vibe coded with Claude.
