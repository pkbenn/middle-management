## What's new in 0.8.0: villages worth taking over

- **A market stall in every village.** The first time you walk into any village (vanilla or from another mod), a small striped stall goes up by the bell, with a villager to run it.
- **Three new jobs.** The Market Counter makes a Stallkeeper (goods from far-off places), the Produce Stand a Grocer (food in bulk), the Ledger Desk a Broker (metals and gems). All three blocks can be crafted.
- **The Mekanism Trader.** With Mekanism installed, a villager who claims an Enrichment Chamber becomes a Mekanism Trader (alloys, carbon, substrate, bio fuel), and every master Mekanism Trader sells plutonium pellets, guaranteed: 3 a restock, for 6 emerald blocks and 16 emeralds. Every village's market stall and every partner market square has a chamber, so you'll find them in villages.
- **Smiths sell upgrade templates.** Master armorers, weaponsmiths and toolsmiths in every village sell the netherite upgrade template, and with Allthemodium installed each also sells one of its upgrade templates (toolsmith Allthemodium, weaponsmith Vibranium, armorer Unobtainium). These replace their usual master trades.
- **Partner villages grow.** Signing a village gets it a market square (below) with all its jobs and a new villager for each. After that a company contractor turns up every few days and puts up a house, garden, well or lamp post while the village is doing well.
- **Prosperity.** Every village is Struggling, Steady, Thriving or Grand, depending on its people, your trade there, its defenders, its market, and any goop at the fence. Partner villages pay the player who signed them a daily dividend that grows with it.
- **News travels.** Kill the dragon and the nearest villages hear about it first, the rest over the next few days. Villagers will tell your friends about it, by name.
- **Caravans.** Villages doing well send traders, with pack llamas and four guards, to other villages you've found. They trade on the road, carry the news, and the guards defend them.
- **Market squares.** Partner villages get a real market square: three covered stalls in their own colours with traders behind the counters, a side stall, a fountain, benches and lamp posts.
- **The notice board.** Villagers pin requests on the board in their market: deliveries, monster hunts, lighting the place up, walking with a caravan. Everyone who helps gets paid in emeralds, and the village does better for it. The board can be crafted for any village.
- **Titles.** Help a village enough and it gives you a title: Friend, Trusted, Hero and finally **Thane**, with discounts, a gift and a festival in your honour. Titles have nothing to do with the company.
- **Market day and festivals.** Every seventh day is market day, with decorations, a visiting merchant and lower prices. Villages throw a festival with fireworks when big news reaches them.
- **The village watch.** Every village keeps its own guards, as strong as the company's, and two of them go along with every caravan. When the company signs a village, its watch become company guards.
- **Names.** Every villager and guard has a name.
- The wiki (a new Villages section, written without trade spoilers; the full trade lists are on the spoiler page "Villages, markets and caravans"), handbook (new page: Village Markets), credits and server guide are updated.

**Also in this release** (0.7.1 and 0.7.2 were never published, so they ship here):

- **Herobrine hits half as hard**, and makes up for it with a bigger shell, tougher cores and regeneration.
- **Villages talk.** Villagers, mayors and guards remark on the world as you walk past.
- **The goop spreads differently** once it creeps out from the company's grounds, and goop grass no longer harms passive or neutral animals. Details are on the wiki behind spoilers.

## Is it safe on an existing world?

Yes. Back up first, as always. Nothing is removed or renamed, and new settings fill in with their defaults. One thing to know: **villages you already have will change.** The first time someone visits each one after the update, it gets a market stall (on open ground, never over paths or buildings), and your existing partner villages start building their market squares. Villagers also get names, every village you've found raises its watch (two to four guards by the bell), and every seventh day is market day. Turn off `villages.markets`, `villages.growth`, `villages.watch`, `villages.names` or `villages.marketDays` before you update if you don't want those. Decorations for market days and festivals only go on empty spots and are removed afterwards.

<details><summary>Server owners: the new settings</summary>

- `villages.markets` (on): market stalls in every village players visit.
- `villages.growth` (on), `villages.growthDays` (3), `villages.growthMax` (10): partner markets and new buildings.
- `villages.dividends` (on): the daily partner dividend (5%, 10% or 20% of one task's pay).
- `villages.news` (on), `villages.newsBlocksPerDay` (800), `villages.newsDays` (30): travelling news.
- `villages.caravans` (on), `villages.caravanMax` (6), `villages.caravanRange` (1500), `villages.caravanSpeed` (0.8): caravans.
- `villages.requests` (on): notice board requests and village titles.
- `villages.marketDays` (on): market day every seventh day and festivals.
- `villages.watch` (on): village guards, and two of them on every caravan.
- `villages.names` (on): names for every villager and guard.
- `villages.smithTemplates` (on): master smiths sell upgrade smithing templates. Smiths already at master keep their old trades.
- `villages.masterTradeItem` (`mekanism:pellet_plutonium`): what master Mekanism Traders sell. Empty turns it off; an id that doesn't exist means nobody sells anything.

Full details are in the server guide and on the wiki's "Villages, markets and caravans" page.

</details>

**Download:** `middlemanagement-*.jar` under Assets below. Put it in your `mods` folder.

Needs Minecraft 1.21.1 with NeoForge 21.1.200 or newer (All the Mods 10 works). Install it on the server and on every player's game.

Wiki: https://claude.ai/artifact/Ts9mjrcMW3Xc9rQsVEwL3X

This mod was vibe coded with Claude.
