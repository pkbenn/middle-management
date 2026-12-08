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

**They talk.** The guards say things to the villagers while they go about it, and their tone follows the mood: warm and
chatty at first, curt and suspicious from Level 8, cold and rude in the takeover, and a little sheepish once Herobrine is
beaten. Each guard speaks at most every 30 seconds, and players within 16 blocks see it in chat (`villages.chatter`).

**The assembly.** At noon the village is called to the bell and held still nearby. A little after noon one villager is
picked to stand at the company kiosk until nightfall (6 PM). Everyone else is let go at about 2:20 PM. Anyone who
wanders more than 16 blocks off during the assembly is pushed back, with 4 seconds' protection from fall damage. The
mayor is never picked, and children are left out of it.

## What people say

Villagers, mayors and guards remark on the world as you walk past, the way townsfolk do in a role-playing game. When one
within 8 blocks can see you, it may say something that fits what's going on right now. You hear at most one remark a
minute (`villages.remarkSeconds`), and everyone within 12 blocks of the speaker hears it too.

What they pick from:

- **How the company treats their village.** Content at first, uneasy from Level 8, sad and regretful in the takeover
  (the mayor most of all), and relieved once Herobrine is beaten and the company is under new leadership.
- **Outside the company.** Villages that never joined trade rumors about it, and grow worried once the takeover starts.
  Villages a rebel freed talk about being free.
- **What's around them.** Goop grass near the village, goopified monsters and goop livestock nearby, drifters over the
  fields at night, and the company's posters.
- **You.** Whether you work for the company (welcome at first, wary later), and whether you've killed the Ender Dragon,
  the Wither or a Warden.
- **News.** Other villages that joined the company, or threw it out, and big deeds by other players, by name, once the
  news has reached them (see Villages, markets and caravans).
- **Their village.** How it's doing (its prosperity), its market, the company contractor at work, caravans coming and
  going, and, from the market jobs, their trade.

<!-- /gate -->
