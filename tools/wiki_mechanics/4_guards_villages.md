---
title: Guards and partner villages
summary: What guards protect, who they shoot, and how the guards in partner villages change as the company grows.
---

## Tower guards

- Guards stand posts at their tower and stay within 48 blocks of it.
- They shoot hostile mobs that come near, and anyone who hurts an employee. That includes players unless the server sets
  `guards.defendAgainstPlayers = false`.
- Their gear, health (30 to 60) and bolt damage (30% to 100% of 17) grow with the branch's level. Bolts ignore armor.
  See Creatures and enemies for the numbers.
- During the takeover they also shoot animals in range (`takeover.guardsHuntAnimals`), but never tamed, leashed or
  name-tagged ones.

<!-- gate: Show how village guards change (story spoilers) -->

## Partner villages: the guards' manner

Each partner village (a charter bell) has two company guards. How they treat the villagers drifts as the company grows,
following the highest level anyone on the server has reached (`villages.guardMoods`). Guards never damage a villager.

| Mood | When | What they do |
|---|---|---|
| Friendly | From the start | Say hello, and hand out goop at noon (until about 1 PM). |
| Watchful | Anyone reaches Level 8 | Follow villagers about, do spot checks, and send everyone indoors after dark. |
| Peacekeepers | The Level 12 takeover starts | A daily assembly at the bell (below). |
| Friendly again | Herobrine is beaten | Back to hellos and goop. |

**The assembly.** At noon the village is called to the bell and held still nearby. A little after noon one villager is
picked to stand at the company kiosk until nightfall (6 PM). Everyone else is let go at about 2:20 PM. Anyone who
wanders more than 16 blocks off during the assembly is pushed back, with 4 seconds' protection from fall damage. The
mayor is never picked, and children are left out of it.

<!-- /gate -->
