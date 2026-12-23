---
title: Machines and how they work together
summary: Which machines feed, fuel and power each other, the best pairings, and builds that run themselves.
spoilers: false
---

Three things move between the company's machines:

- **Items** (Company Goop, Goop Blocks, Enriched Goop): hoppers and any mod's item pipes, from any side.
- **Liquid Goop and Liquid Enriched Goop**: any mod's fluid pipes. 125 mB is one Company Goop or one Enriched Goop.
- **Power (FE)**: any mod's cables or generators, from any side.

Machines that aren't listed here (Elevator, Desk Pad, Filing Cabinet, Inbox Chute, Company Scanner, Maintenance Desk,
Vending Machine) are used by hand and don't connect to anything. The Keycard Reader gives a 3-second redstone pulse, so
it works with doors and anything else redstone can drive.

## At a glance

Read across: what the machine on the left can feed into the machine at the top. ★ is the best use of it, ✓ works, ✗
doesn't, and a blank means the two have nothing to do with each other.

| From ↓ / into → | Goop Enricher | Goop Canister | Transit Pad | Armor Station | Signal Jammer | Guard Post | Synthesizer | Drop Box |
|---|---|---|---|---|---|---|---|---|
| **Goop blocks** (a goop farm) | ✓ after a Crafter | ✓ after a Crafter | | ✓ after a Crafter | ✓ after a Crafter | ✓ after a Crafter | ★ hopper, no Crafter | ✗ |
| **Reclamation Unit** | ✓ on top | ★ on top | | ✓ on top | ✓ on top | ✓ on top | ✓ on top | ✗ |
| **Goop Enricher** | | ✗ | | ★ items or liquid | ✓ items | ✓ items | ✓ items or liquid | ✗ |
| **Goop Canister** | ✗ | | ★ touching | ✓ liquid | ✗ | ✗ | ✓ liquid | ✗ |
| **A plain mob farm** | | | | | | | | ★ hopper |
| **Any power source** | ✓ cables | | | needs none | ✓ cables | | ★ cables | |

## The pairings

| Pairing | How to connect it | What you get | Worth knowing |
|---|---|---|---|
| Goop blocks → hopper | A hopper directly under the goop block the mobs land on. | Goop Blobs from every digested mob. | Each goop block pays at most 256 Company Goop an hour, so spread a big farm over several blocks. Enriched Goop Blocks have no hourly limit: past 256 an hour they use 2,000 FE for each goop, or pay half without power. Any cable works. |
| Goop farm → Synthesizer | Hopper or pipe under the goop blocks, into any side of the machine. | Goop saved to its owner's account, with no limit, even while they're offline. | Takes blobs, Goop, Goop Blocks, Enriched Goop, Liquid Goop and Liquid Enriched Goop. 50 FE a tick while it runs, a Goop Block's worth a tick. Stored goop can only be spent at a Synthesizer. |
| Goop Blobs → Company Goop | Hopper into a Crafter set to 9 blobs, then a hopper out. | Company Goop, ready for every machine. | Only the Synthesizer takes blobs directly. With Create, a Mechanical Press over a Basin does the same. |
| Reclamation Unit → anything below it | Put the machine, or a chest, directly underneath. Hoppers feed the unit's 9 input slots from any side. | Company Goop at 10% of each item's value, one item a second. | It only pushes down. Without a container underneath it holds up to 576 Goop for a hopper or for you. It refuses goop, blobs and keycards. |
| Reclamation Unit → Goop Canister | Canister directly under the unit, Transit Pad touching the canister. | Junk in, free trips out. | The canister holds 576 Goop and a trip costs 1. |
| Reclamation Unit → Guard Post or Signal Jammer | The post or jammer directly under the unit. | Healing and fuel that pay for themselves. | Each goop heals a guard 2 hearts; the jammer burns 1 Goop every 10 minutes. |
| Goop Enricher → Armor Station | A hopper or item pipe for Enriched Goop, or a fluid pipe for Liquid Enriched Goop. | The best suit fuel. | Enriched Goop is 40 suit charges, Company Goop 5 and a Goop Block 45, so one Enriched Goop (4 Goop in) is worth twice what the Goop would have been. |
| Goop Enricher → Guard Post or Signal Jammer | Hopper or item pipe. | Fuel that lasts longer. | Enriched Goop counts as 6 Goop here, from 4 Goop in. |
| Goop Canister → Armor Station | A fluid pipe drawing Liquid Goop out of the canister. | Suit fuel from your canister stock. | Enriched is still the better fuel. |
| Power → Goop Enricher | Cable on any side. | 1 Enriched Goop every 5 seconds from 4 Company Goop. | 80 FE a tick while working (8,000 FE each), takes up to 2,000 FE a tick, stores 100,000. |
| Power → Signal Jammer | Cable on any side. | A jammer that never runs dry. | 20 FE a tick keeps it on; 240,000 FE is worth one goop (10 minutes). Goop and FE fill the same tank. |
| Power → Synthesizer | Cable on any side. | Anything you have unlocked in the store, from Level 7, for 15% under your store price in Goop Blobs. | 500 FE per Goop spent, takes up to 40,000 FE a tick, stores 4,000,000. It pays from your goop account first, then from what you carry. |
| Mob farm → Drop Box | Hopper or item pipe into the box. | Goop for the box's owner, a lot of mob drops at a time. | Mobs digested by goop drop blobs instead of loot, so a kill floor is either a goop farm or a Drop Box farm, not both. Both pay a quarter of the drops' value, but a goop farm also counts experience and health, so it pays more. The box holds 1,728 items while it waits. It won't take string or gunpowder. |

## Builds that run themselves

1. **Goop farm to suit fuel.** Mob farm → goop blocks → hoppers → Crafter (9 blobs) → Goop Enricher on power → hopper
   → Armor Station. Park a Synergy piece in the station and it tops itself up.
2. **Junk to travel.** Reclamation Unit on top of a Goop Canister, with a crafted Transit Pad touching the canister. Throw
   your junk in the top; the pad keeps working.
3. **A base that guards itself.** Reclamation Unit on top of a Guard Post, fed by a hopper from your storage overflow.
   Your junk keeps the guards patched up.
4. **Speeder fuel.** Enriched Goop gives a speeder 7.5 minutes of flight against 1.5 minutes for Company Goop, so keep the
   Enricher's output chest by the dockyard.

## With other mods

| Mod | Machine | What goop does there |
|---|---|---|
| Mekanism | Metallurgic Infuser | Company Goop works as an infuse type (10 per Goop, 40 per Enriched Goop, 90 per Goop Block, 1 per blob). Iron + 10 goop = Company Alloy. 4 Company Goop + 10 carbon = 1 Enriched Goop, the same as the Goop Enricher. |
| Mekanism | Crusher | Company Goop → 6 bio fuel, Goop Block → 54. Bio fuel runs the speeder and charges the suit. |
| Mekanism | Fluid and Dynamic Tanks | Hold Liquid Goop and Liquid Enriched Goop. |
| Create | Mixer | 1 Company Goop → 125 mB Liquid Goop. Heated, 4 Company Goop → 1 Enriched Goop, no FE needed. |
| Create | Press and Basin | 9 blobs → 1 Company Goop; 125 mB of either liquid → 1 of the item. |
| Create | Fan through water, Millstone, Crushing Wheels | Clean up goop grass and Goop Husks, with a small chance of a blob. |

<!-- gate: Endgame power: the Executive Goop Fusion Battery -->

The Executive Goop Fusion Battery (three Goop Shards and an Elder Worm Tooth) pushes power into every machine touching
it, on all six sides, and any cable can pull from it too. It's endless: at most 8 million FE in any one tick, forever.

- **Next to a Synthesizer:** the Synthesizer can take 40,000 FE a tick, so one battery could run 200 of them at once.
- **Next to a Signal Jammer:** the jammer never needs goop again.
- **Next to a Goop Enricher:** the enricher never runs out of power, but its speed doesn't change, so goop is the limit.
- **Into a Mekanism or other cable network:** the battery feeds the whole network up to its per-tick limit.

<!-- /gate -->
