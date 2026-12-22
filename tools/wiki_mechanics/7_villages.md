---
title: Villages, markets and caravans
summary: Market stalls in every village, the three market jobs, partner market squares and growing villages, prosperity, news that travels, guarded caravans, notice board requests and titles, market day and festivals, the village watch, and names.
spoilers: true
---

Every village a player walks into is remembered by its bell, whatever mod generated it. Nothing is added to a village
until a player has been there, and nothing is ever built over a path, a building or a bell. A village only counts
once at least two ordinary villagers live near its bell, so colonies whose people aren't villagers are left alone.

## Market stalls, everywhere

The first time a player comes within 48 blocks of a village bell (with at least two villagers around), a small striped
market stall goes up on clear ground 5 to 18 blocks from the bell. Its Market Counter is a job site. With Mekanism
installed the stall also has an Enrichment Chamber in one corner, the Mekanism Trader's job site. If the village doesn't
have enough unemployed villagers, new ones move in to take the jobs (`villages.markets`).

## The three market jobs

| Job site | Job | Sells and buys |
|---|---|---|
| Market Counter | Stallkeeper | Goods from elsewhere: sand, red sand, clay, ice, mud, cocoa, cactus, cherry saplings, mangrove propagules, nautilus shells; name tags and saddles at master. |
| Produce Stand | Grocer | Cooked food in bulk, cake, pies, honey, golden carrots; golden apples at master. Buys bread, sugar cane, beetroot, berries. |
| Ledger Desk | Broker | Buys iron, copper, gold, lapis and diamonds; sells coal, iron, redstone, quartz, amethyst, diamonds; netherite scrap and ancient debris at master. |
| Enrichment Chamber (Mekanism) | Mekanism Trader | Buys osmium and tin; sells bio fuel, enriched carbon, infused, reinforced and atomic alloys, substrate, HDPE sheets; **plutonium pellets at master, always**. Only exists with Mekanism installed. |

All three blocks can be crafted, so you can give your own villagers these jobs. They show in JEI with Just Enough
Professions installed.

**The Mekanism Trader and plutonium.** With Mekanism installed, an unemployed villager next to an Enrichment Chamber
takes the Mekanism Trader job, the way villagers take a lectern or a composter. Its master level has a single trade, so
every master Mekanism Trader sells it: Mekanism's plutonium pellet, 3 per restock, for 6 emerald blocks and 16 emeralds
(about half a nether star on the company's value table, roughly what building the reactor chain costs). The item is set
by `villages.masterTradeItem` (default `mekanism:pellet_plutonium`). Every village's market stall and every partner
market hall gets an Enrichment Chamber, so there's one in every village players visit. Without Mekanism the job doesn't
exist and nothing is placed. (Breaking a village's chamber gives you the machine, like any block.)

## Master smiths

At master level, every armorer, weaponsmith and toolsmith (in any village, not only partners) sells the netherite
upgrade smithing template: 3 per restock, for 24 emeralds and 4 diamonds. With Allthemodium installed each smith also
sells one of its upgrade templates, 2 per restock, for emerald blocks and a netherite ingot: the toolsmith the
Allthemodium template (4 blocks), the weaponsmith Vibranium (6) and the armorer Unobtainium (8). These replace the
smith's usual master trades, so both always show; without Allthemodium the smith keeps its first usual master trade.
Smiths who were already masters keep their old trades. Turn it off with `villages.smithTemplates`.

## Partner villages grow

When a village signs with the company (a Partnership Charter at the bell), company crews build it a full market hall:
a 13 by 11 cobbled **market square** 6 to 26 blocks from the bell: three covered stalls along the back (red, yellow and
blue awnings, each with a counter, goods on display and a job site behind it, so the trader works from behind the
counter), a fourth side stall for the Enrichment Chamber (a hay bale without Mekanism), a notice board, a fountain
with flowers and benches in the middle, and lamp posts at the entrance. Each job gets a new villager, who arrives at
the entrance. If no flat site that big turns up after 30 tries, the crews put up the old 9 by 7 open market hall
instead. After that,
while the village's prosperity is Steady or better, a Company Contractor turns up every 3 Minecraft days
(`villages.growthDays`) and puts up the next building, a few blocks a second, while a player is within 96 blocks:

house, lamp post, house, garden, house, well, house, lamp post, house, garden (`villages.growthMax`, default 10).

Houses are 7 by 7 cottages in the village's own wood (picked from the biome: spruce in the cold, acacia on the
savanna, sandstone in the desert, and so on), each with a bed (so villagers breed) and a job site. Gardens are 7 by 7
crop patches round a water block. Liberated villages stop growing but keep what was built.

## Prosperity

Every village is scored 0 to 100, every 30 seconds while a player is near:

| Part | Points |
|---|---|
| Villagers | 2 each, up to 30 |
| Player trades with its villagers in the last 7 days | 1 per 2 trades, up to 30 (caravans arriving or leaving add 6) |
| Iron golems and guards | 5 each, up to 15 |
| Stall 4, market 8, crew buildings 2 each | up to 25 |
| Goop grass within 16 blocks | minus about 2 per 1% of the ground covered, up to minus 40 |

Struggling below 25, Steady from 25, Thriving from 50, Grand from 75. Prosperity decides what villagers say about their
village, whether it sends caravans (Steady or better), whether a partner village keeps growing, and the **community
dividend**: each Minecraft day a partner village pays the player who signed it 5% (Steady), 10% (Thriving) or 20%
(Grand) of one task's pay at their level, only if they're online that day (`villages.dividends`). All your villages together pay at most 14 tasks' worth per real day, however many you have. From Level 8 up, "a task" here is always a Level 8 task (84,000 credits), so the most is 1,176,000 a day.

## News that travels

Big deeds become news, with the player's name: killing the Ender Dragon, a Wither, a Warden or an Elder Guardian,
reaching Level 12, beating Herobrine, and caravans lost on the road. News spreads out from where it happened at 800
blocks a Minecraft day (`villages.newsBlocksPerDay`), so the nearest villages hear first. News from the Nether or the
End starts at world spawn. A caravan arriving brings everything its home village had heard. Villagers and guards pass
news on as part of their remarks (see Guards and partner villages), and never tell you your own news. It's forgotten
after 30 days (`villages.newsDays`).

## Caravans

About once a Minecraft day, a village that's Steady or better may send a caravan to one of the three nearest villages
players have found, 120 to 1,500 blocks away (`villages.caravanRange`), up to 6 on the road at once
(`villages.caravanMax`). A caravan is a wandering trader with a new stock (building goods, food, books, iron), two pack
llamas and four guards: two company guards and two of the home village's watch (four company guards if the home
village is a partner).

While nobody is near, a caravan is only a position moving along the straight road at 0.8 blocks a second
(`villages.caravanSpeed`). When a player comes within 80 blocks, the trader, llamas and guards appear and walk the rest
of the way; past 112 blocks they pack up again. A caravan stuck behind water or a cliff for 30 seconds with nobody
close hops ahead. Hurting the trader or a llama sets the guards on you (if guards fight players on your server). If
the trader dies, the caravan is lost, its home village loses some trade, and that's news.

## Notice board requests

Every market stall and market square has a Notice Board (crafted: planks round a paper on two sticks). A board shows
the requests of the village it stands in (within 48 blocks of the bell). Each village keeps up to 3 requests and posts
a new one each Minecraft day while it has room (`villages.requests`); a request nobody touched goes after 3 days.

| Kind | Chance | Asks for | Pays |
|---|---|---|---|
| Delivery | 55% | 2 to 64 of something ordinary: wheat, bread, carrots, potatoes, logs, torches, wool, coal, iron, glass, books, pumpkins, leather, cobblestone, sugar cane, string, cooked cod, flint. Hand in at the board, in parts if you like. | 2 to 7 emeralds |
| Hunt | 23% | 6 to 12 monsters killed within 48 blocks of the bell | 5 to 8 emeralds |
| Lights | 14% | 8 to 12 lights (light level 10 or more) placed within 48 blocks of the bell | 3 emeralds |
| Escort | 8% | Be within 48 blocks of the bell the village's next caravan arrives at. Only in villages Steady or better. | 10 emeralds |

Only one hunt, lights and escort note at a time. When a request is finished, each helper gets a share of the pay by
how much they did (at least 1 emerald each), handed over at once if they're online and kept at the board if not
(collected next time they use any board in that village). Every finished request counts as 10 trades toward the
village's prosperity, and every villager there gains a little good gossip about each helper (like curing a zombie
villager, but smaller).

## Titles

Each finished request a player helped with counts as one deed in that village. Titles: Friend at 1, Trusted at 3
(5% off), Hero at 6 (10% off) and **Thane** at 10 (15% off, a gift of 32 emeralds and a festival). Discounts apply to
every villager in that village and add to market day and festival discounts. Titles are kept per village, with or
without a company job, and villagers and the watch greet a titled player by title.

## Market day and festivals

Market day is every Minecraft day divisible by 7, while the day's clock is under 12000 (morning to dusk), in every
village players have found (`villages.marketDays`). Rugs go down in front of the stalls, crates and banners at the
entrance, a wandering merchant sets up in the square for the day, and every trade in the village is 10% cheaper.

A **festival** starts when news less than 3 days old about a big deed (Ender Dragon, Wither, Warden, Elder Guardian,
Level 12, Herobrine) reaches a village, when the village first reaches Grand, and when a player becomes its Thane. It
lasts a Minecraft day: feast tables with cakes and candles, banners and jack o'lanterns, happy villagers, fireworks
over the square at night and 10% off. Decorations are only put on empty spots with solid ground under them, and are
taken down afterwards (only the blocks that were put there).

## The village watch

Every village players have found keeps guards of its own (`villages.watch`): 2, 3 at Thriving and 4 at Grand, posted
round the bell. They're company guards in a villager's kit (iron helmet, chainmail, a bell tabard), with the same
health, bolts and damage, equipped like a company guard of level 3, 5 or 8 by the village's prosperity. They fight
monsters, and they leave players alone unless the player hits them or something they guard. When the company signs a
village, its watch is enlisted: every guard there turns into a company guard on the spot.

## Names

Every villager gets a name when it first appears (`villages.names`); the watch are "Sentry" and company guards
"Officer", followed by a name. Villagers that already have a name tag, and company contractors, are left alone.
Some villagers introduce themselves now and then as part of their remarks.
