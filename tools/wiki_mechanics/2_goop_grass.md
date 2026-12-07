---
title: Goop grass
summary: How the white lawn spreads, what it eats, what it leaves alone, and how to clean it up.
---

Goop grass is the company's lawn: white, veined, slowly pulsing tissue that joins up with its neighbours. It goes
through stages, and the stage is **server-wide**: it follows the highest level anyone on the server has ever reached.

## The stages

| Stage | Starts when | What happens |
|---|---|---|
| Landscaping | Anyone reaches Level 4 | Tower grounds (44 blocks from a tower's middle) and the ground around company villages (12 blocks from the bell or Access Terminal) turn white. It stays put. |
| Expansion | Anyone reaches Level 8 | It creeps outward, about a block every 10 minutes, up to 96 blocks from towers and 48 from villages. Living goop starts rising, prey on it gets bitten, natural trees inside it rot, and goop wildlife appears. |
| Takeover | Anyone reaches Level 12 | The front moves about a block a minute (`takeover.blocksPerMinute`), up to 640 blocks from towers and 320 from villages. Guards clear animals off company ground, the Founder is seen at night, and most coworkers stop coming in. |
| After the fight | Herobrine is beaten for the first time | The grass stops growing for good. What's there stays, and living goop still rises from it. |

Admins can pause or undo it (see Server owners). Villages a rebel freed never grow it.

## How it spreads

- **The front.** Each tower and company village has a front that moves outward. The edge is ragged on purpose: veins can
  reach up to 32 blocks ahead of it, and stubborn patches hold out up to 18 blocks behind.
- **Only where someone is.** Ground only turns around online players: every half second, a few random surface blocks
  within 40 blocks of each player turn, if they're inside the front. Walk into the front and the ground goes white under
  you. Places nobody visits don't change until somebody does.
- **Deaths feed it, like sculk.** When anything dies within 5 blocks of goop grass, the grass grows outward from there by
  about half the creature's maximum health in blocks (1 to 48). This works anywhere, even far from a tower, so a block of
  goop grass carried off with Silk Touch keeps the habit. During the expansion stage, deaths can't push it past the
  stage's limits. Goop animals' deaths don't count.

## What it turns, and what it doesn't

- **Turns:** grass blocks, dirt of every kind (coarse, rooted, podzol, mycelium, mud, moss), sand, red sand, gravel, clay
  and snow blocks. Plants on top die.
- **Never turns:** farmland and its crops, paths, stone, ores, and anything built.
- Animals don't spawn on goop grass and plants don't grow on it. Silk Touch picks it up; otherwise it drops dirt.

## What it does to living things

From the expansion stage, every 2 seconds, anything that counts as prey standing on goop grass near a player loses 1
health (`takeover.grassHarmsMobs`). Living goop hunts the same prey.

- **Prey:** animals and monsters.
- **Never hurt:** players, guards, employees, coworkers, villagers, golems, allays, tamed pets, named or leashed animals,
  anything being ridden or riding, bosses, and the goop's own creatures. The goop wants people alive and working.

## Trees rot

Natural trees inside spreading goop rot (`takeover.treesRot`): every log turns into Goop Husk, keeping its direction,
and the leaves fall away on their own. A tree only counts as natural if at least three natural leaves touch its logs,
so log cabins and builds are safe, and anything over 200 logs is left alone. One rotted tree in three grows a Goop Nest
where its crown was.

<!-- gate: Show how to clean it up (late-game spoiler) -->

## Cleaning it up

- **World Seed.** A fighter's first win over Herobrine gives one. Use it and goop grass within 24 blocks turns back into
  grass. It has a five-minute cooldown.
- **With Create installed,** fans wash goop grass back into dirt and Goop Husk into oak logs, and millstones grind goop
  grass into dirt.
- **Admins** can run `/middlemanagement takeover undo`, which turns goop grass back into grass a few chunks at a time
  around online players.

<!-- /gate -->
