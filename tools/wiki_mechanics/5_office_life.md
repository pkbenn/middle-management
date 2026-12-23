---
title: Office life, departments and buildings
summary: Incident timing and pay, department perk numbers, the crew's buildings and lots, staff at night, and coworkers.
---

## Office incidents

About once every 1 to 2 Minecraft days per tower (a quarter sooner once goop grass is spreading), during office hours
and only while an employee is in the tower or within 48 blocks, the PA announces an incident. One at a time per tower,
never during the final fight. A server restart ends one, and the next is scheduled afresh.

An incident waits if anyone near the tower has had a surprise in the last 20 minutes, whether that was another incident or a visitor
from another mod in the pack.

| Incident | Time limit | To get paid |
|---|---|---|
| Containment breach | 3 minutes | Clear all 3 to 5 escaped living goop in time. Everyone who hit one is paid. |
| Fire drill | 60 seconds | Get from inside the tower to the front steps. |
| Surprise audit | 5 minutes | Answer all three of the Auditor's questions right. |
| Interoffice package | 5 minutes | Hand the package to the coworker or player it's addressed to. |

Each pays a quarter of one assignment's pay at your level (a third for the package), or Company Goop before you've got
credits. Ignoring one costs nothing.

## Departments

From Level 4 you join one of four departments, and can switch once every 7 Minecraft days. Players who were already past
Level 4 are asked when they next log in. Each department adds one daily task to your board, and every department task
you finish adds a point to that department's budget at your tower (funded buildings are coming in a later update).

| Department | Perk |
|---|---|
| R&D | Each new item scanned pays 5% of an assignment, for 10 scans per Minecraft day. Dr. Pike's spare modules cost 20% less. |
| Security | Guard contracts cost 15% less. Each hostile mob killed within 64 blocks of a tower pays 1/50 of an assignment, up to 25 a day. |
| Logistics | Company vehicles burn 25% less fuel. Transit pads cost no goop. |
| Facilities | Goop blocks within 48 blocks of a Facilities member pay up to 5 stacks an hour instead of 4. |

## The crew's buildings

Two buildings go up next to each tower, built block by block by the crew at no cost:

- **Company Barracks**, north-west of the tower: eight bunks for field staff. It's built as soon as the tower stands and
  someone's nearby (`employees.barracks`).
- **R&D Annex**, west of the tower: three floors, joined to floor 3 by a glass sky bridge. It's built once someone at
  that tower is Level 4 and the tower has 3 floors. Dr. Pike moves in, and containment breaches happen there afterwards.

**Lots.** Before building, the crew levels the lot: hills are cut down and dips and water filled to the lobby's ground
height, with a 2-block flat margin, and the ground eases back to its natural height over the next 8 blocks. It only ever
moves natural blocks. Any column with something built in it is left exactly as it is.

**Clear the Lot.** If something a player built is on the lot itself, the building waits and the tower's employees get a
Clear the Lot assignment. The lot is outlined in the air while they're near it, a red marker shows the first thing in the
way, and `/company lot` lists up to five of them. Once it's clear, every employee within 48 blocks of the lot is paid
one assignment's pay, once per building. It checks every 10 seconds while someone's near, otherwise every 5 minutes.

## Field staff at night

From about 6:30 PM to 5:30 AM, employees out in the world head for the nearest company property within 160 blocks: a
tower, a partner village or a terminal claim. At a tower they sleep in a free barracks bunk, or stay within 10 blocks
of the front steps if there's no barracks or the bunks are full. At a village they stay within 10 blocks of the bell or
terminal. Far from company property, they go home as soon as nobody's watching, and if nobody's watching they can turn
up at the barracks in an instant rather than walk. No new employees turn up after dark. At dawn they get up and go back
to work. Hitting a sleeping employee wakes them up, with the usual consequences.

<!-- gate: Show what happens to coworkers (story spoilers) -->

## Coworkers who stop coming in

As goop grass spreads, coworkers stop coming in. It goes by the server-wide stage, so one fast player moves it for
every tower.

| Stage | Gone per tower |
|---|---|
| Landscaping (Level 4) | 1 |
| Expansion (Level 8) | 3 or 4 in all |
| Takeover (Level 12) | All but 2 |

At most one goes a day (two a day during the takeover), and only someone who isn't in the building and has nobody within
12 blocks of their desk: nobody sees them go. Each leaves a little goop by their chair and their mug on the partition,
and is crossed off the Staff Directory with the day they stopped coming in. The others mention it for about five days,
then stop. After Herobrine is beaten, about half come back, cheerful, with pale goop-tinted eyes. None of this happens
with `takeover.enabled = false`.

<!-- /gate -->
