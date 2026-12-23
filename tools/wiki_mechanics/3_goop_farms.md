---
title: Goop farms
summary: How goop blocks digest mobs, how much they pay, and the hourly cap per block.
---

A Goop Block is sticky like honey, and it eats. Mob farms that drop mobs onto goop blocks turn them into goop blobs
(9 blobs make one Company Goop).

## Digestion

- A mob touching a goop block takes 10 damage every tick, and the half-second of protection after a hit is skipped, so a
  zombie dies on the second tick. A mob touching several goop blocks is only hit once a tick.
- Never digested: players, armor stands, guards, living goop and bosses.
- Mobs can't spawn on goop blocks, so a dark goop floor isn't a free farm. Torches, lanterns, redstone, rails and signs
  attach to goop blocks like any solid block.
- A mob that dies this way drops goop blobs instead of its normal loot and experience (`goop.digestion` turns it off).

## How much it pays

The company adds up what the mob was worth:

1. the company value of the loot it would have dropped,
2. 8 for each point of experience,
3. its maximum health to the power of 1.5, so big mobs are worth far more than small ones.

It keeps 25% of that (`goop.farmRate`) and pays the rest in blobs, at about 7.1 value per blob (64 per Company Goop).
Leftover fractions round up or down at random, so small mobs still pay on average.

| Mob | Roughly |
|---|---|
| Zombie | 5 blobs |
| Iron golem | 8 Company Goop |
| Warden | 45 Company Goop |
| Wither | 550 Company Goop |

A Reclamation Unit pays only 10% of an item's value, so farming is always the better way to turn mobs into goop.

## The hourly cap

Each goop block pays at most 256 Company Goop (four stacks) an hour, real time (`goop.blockAppetitePerHour`). Every
block has a belly that holds one hour's worth and empties at that same rate. While there's room, meals pay in full. Once
it's full the block still digests, so farms never cram, but it keeps the goop for itself and only pays as fast as it
settles.

- A modest farm never notices. A 600-zombies-an-hour spawner on a 2-block kill floor is untouched.
- A huge farm needs a wider kill floor (more blocks, more bellies) or a player tending it.
- Breaking a goop block and putting it back empties its belly.
- Bosses skip the cap.
- **Enriched Goop Blocks have no cap, they have upkeep.** The first 256 an hour from each block is free. Past that, each goop
  costs 2,000 FE (`goop.upkeepFePerGoop`). Without power they pay half of what's over. A farm making 10,000 an hour past the
  free amount needs about 280 FE a tick.
- One cable is enough: a powered Enriched Goop Block feeds every other within 16 blocks. Each holds 1,000,000 FE.
- Facilities department members raise it to 5 stacks an hour for goop blocks within 48 blocks of them.
- The cap is kept in memory only, so a server restart counts as a reset.
