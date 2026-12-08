---
title: Villages, markets and caravans
summary: Market stalls in every village, the three market jobs, partner markets and growing villages, prosperity, news that travels, and guarded caravans.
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
a 9 by 7 open hall with a striped company roof, all three job sites (four with Mekanism's Enrichment Chamber), and a
new villager for each. After that,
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
(Grand) of one task's pay at their level, paid when they're online, up to a week saved (`villages.dividends`).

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
llamas and two company guards.

While nobody is near, a caravan is only a position moving along the straight road at 0.8 blocks a second
(`villages.caravanSpeed`). When a player comes within 80 blocks, the trader, llamas and guards appear and walk the rest
of the way; past 112 blocks they pack up again. A caravan stuck behind water or a cliff for 30 seconds with nobody
close hops ahead. Hurting the trader or a llama sets the guards on you (if guards fight players on your server). If
the trader dies, the caravan is lost, its home village loses some trade, and that's news.
