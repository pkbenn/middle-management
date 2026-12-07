"""Writes the Employee Handbook's GuideME pages (assets/middlemanagement/guides/middlemanagement/handbook).

Each entry: file, title, icon item, parent (or None for a chapter), level label, item ids indexed to the page, body.
Run from the repo root: python3 tools/handbook_pages.py
"""
import os, textwrap

OUT = "src/main/resources/assets/middlemanagement/guides/middlemanagement/handbook"
M = "middlemanagement:"

PAGES = []
def page(file, title, icon, parent, level, items, body, position=None):
    PAGES.append(dict(file=file, title=title, icon=icon, parent=parent, level=level, items=items,
                      body=textwrap.dedent(body).strip(), position=position))

# ------------------------------------------------------------------ front page
page("index.md", "Employee Handbook", "employee_handbook", None, None, ["employee_handbook"], """
# Employee Handbook

<Row>
  <ItemImage id="middlemanagement:employee_handbook" scale="3" />
  <ItemImage id="middlemanagement:company_goop" scale="3" />
  <ItemImage id="middlemanagement:keycard" scale="3" />
</Row>

Welcome to the Company! This handbook covers everything you'll use on the job, from your first goop ration to your
corner office. Every section is marked with the clearance level it applies to. You're welcome to read ahead. Reading
ahead is encouraged. We like employees who plan.

Pick a chapter from the list on the left, or start here:

* [Orientation](orientation.md): your desk, your keycard, the cafeteria
* [Assignments](assignments.md): how work works
* [Credits and the Company Store](credits.md): pay, the shop, scanning and requisitions
* [Company Goop](goop.md): food, fuel and a great deal more
* [Office Equipment](equipment.md): machines you can build at home
* [Travel](travel.md): pads, vehicles and the Reassembler
* [Community Outreach](outreach.md): villages, claims and partnerships
* [Benefits](benefits.md): insurance, guards, drones and promotion perks
* [Company Attire](attire.md): uniforms, armor and badges
* [Research and Development](rnd.md): the Synergy Suit and the Armor Station
* [Workplace Security](security.md): jammers, readers and the Locator

Lost this book? A book and one goop make a new one.

<RecipeFor id="middlemanagement:employee_handbook" />
""", position=0)

# ------------------------------------------------------------------ orientation
page("orientation.md", "Orientation", "desk_computer", None, 1, [], """
# Orientation

Congratulations on your new position. This chapter covers your first day: where you sit, how you get in, and where
lunch is. Most of it applies from Level 1.

<SubPages />
""", position=1)

page("desk_computer.md", "Your Desk Computer", "desk_computer", "orientation.md", 1, ["desk_computer"], """
# Your Desk Computer

<BlockImage id="middlemanagement:desk_computer" scale="3" />

Every employee is assigned a desk. Your Desk Computer is where the job happens. Its tabs:

* **TASKS**: your assignment board. Accept work, hand items in, file finished tasks.
* **INBOX**: memos from Human Resources and, later, your manager, including your promotion letters. Each memo ends
  with what your new level unlocks.
* **SHOP** and **SAMPLES** (Level 4): the company store and the Biodiversity Program.
* **BENEFITS**: insurance, guards, drones and services.
* **SPECIAL**: Special Projects, bonuses for remarkable feats.
* **CAMERAS**: feeds from any Company Cameras you've placed.

Your desk is yours alone. Other employees' desks won't respond to you. Please don't take that personally.
""")

page("keycard.md", "Your Keycard", "keycard", "orientation.md", 1, ["keycard", "desk_pad"], """
# Your Keycard

<Row>
  <ItemImage id="middlemanagement:keycard" scale="2" />
  <BlockImage id="middlemanagement:desk_pad" scale="2" />
</Row>

Your Company Keycard opens the lobby security door, the fire escape doors and the Desk Pad that takes you straight to
your chair. It stays with you if you die. We'd hate for you to be locked out.

* Lost it? The Hiring Terminal in any branch lobby prints a new one.
* Promoted? The Hiring Terminal upgrades it to your new clearance.
* **Level 3:** use the keycard in the air to open your Filing Cabinet drawer from anywhere.

The Desk Pad in the lobby takes you to your chair. The one on each upper floor brings you back down. It only works
inside your own branch, and it never has a cooldown. Punctuality matters.
""")

page("cafeteria.md", "The Cafeteria", "goop_dispenser", "orientation.md", 1, ["goop_dispenser", "vending_machine", "coffee", "decaf", "energy_bar", "goop_gummies", "mystery_meat"], """
# The Cafeteria

<Row>
  <BlockImage id="middlemanagement:goop_dispenser" scale="2" />
  <BlockImage id="middlemanagement:vending_machine" scale="2" />
</Row>

The cafeteria is on the first floor. The **Goop Dispensers** give every employee a free ration of Company Goop each day.
It's as filling as a baked potato and far more versatile.

The **vending machine** sells snacks: one goop each before you have credits, then credits from Level 4.

<Row>
  <ItemImage id="middlemanagement:coffee" />
  <ItemImage id="middlemanagement:decaf" />
  <ItemImage id="middlemanagement:energy_bar" />
  <ItemImage id="middlemanagement:goop_gummies" />
  <ItemImage id="middlemanagement:mystery_meat" />
</Row>

Decaf clears every effect you have, good and bad, like milk. Nobody knows what's in the Mystery Meat. Facilities
assures us it's local.

The cafeteria is also where you'll find Dr. Pike from Research and Development, from Level 4.
""")

page("filing_cabinet.md", "Filing Cabinet", "filing_cabinet", "orientation.md", 1, ["filing_cabinet"], """
# Filing Cabinet

<BlockImage id="middlemanagement:filing_cabinet" scale="3" />

Your personal filing drawer holds 27 stacks. It's the same drawer from every Filing Cabinet in every branch, and from
any cabinet you build at home. You need your keycard on you to open it.

From **Level 3**, use your keycard in the air to open the drawer from anywhere.

<RecipeFor id="middlemanagement:filing_cabinet" />
""")

page("getting_around.md", "Getting Around the Tower", "elevator", "orientation.md", 1, ["elevator", "keycard_reader"], """
# Getting Around the Tower

<Row>
  <BlockImage id="middlemanagement:elevator" scale="2" />
  <BlockImage id="middlemanagement:keycard_reader" scale="2" />
</Row>

* **Desk Pads** take you between the lobby and your chair (see [Your Keycard](keycard.md)).
* **Elevators**: stand on one and jump to ride up to the next elevator above, or sneak to ride down. They must be in
  the same column, at most 64 blocks apart, with two clear blocks on top. You can build your own.
* **Fire escape**: the doors on each floor open with your keycard.
* **Keycard Readers** give a short redstone pulse when you swipe a card with enough clearance. Sneak-use with your card
  to set the clearance it asks for, up to your own. Readers inside a company tower keep their settings.

<RecipeFor id="middlemanagement:elevator" />
<RecipeFor id="middlemanagement:keycard_reader" />
""")

page("guards.md", "Company Guards", "guard_post", "orientation.md", 1, [], """
# Company Guards

Our guards protect employees. They keep hostile creatures out of the building and step in if anyone, or anything,
bothers you. Each guard has a post, and each guard returns to it.

Their equipment improves as the branch learns more about this world, which happens faster as its staff are promoted:
security uniforms first, then riot gear, then Asset Protection.

Guards don't chat. They're listening, though.

You can hire a guard of your own from Level 2. See [Guard Contracts](guard_contracts.md).
""")

page("field_staff.md", "Colleagues in the Field", "coffee", "orientation.md", 1, ["coffee"], """
# Colleagues in the Field

*Clearance: Level 1*

<ItemImage id="middlemanagement:coffee" scale="2" />

You'll meet company staff out in the world, up to a thousand blocks from an office tower. They're on assignment:
surveying, sampling, counting things.

* **9 AM to 5 PM** (Minecraft time), they're working, and they'll tell you so. Please don't take it personally.
* **After 5** they're off the clock and happy to trade, like a villager. They deal in Company Goop.
* Each works for a department (Surveying, Biodiversity, Facilities, Catering, Records, Logistics or Research) and
  trades what that department handles. Stock is refreshed every day at five.
* Lost? While you're trading, press **Where's your office?** and they'll tell you where their branch is, how far,
  and which way.
* They're never out for long. After a day and a half they head back to the branch.

Field staff are people, and people bruise. Please don't test this. Staff who are struck will defend themselves, their
colleagues nearby will help, and nobody in the department will do business with you for the rest of the shift.
Staff never start a fight. That's what security is for.

Field staff are not to be confused with security. Guards don't trade. Guards don't talk.
""")

page("special_projects.md", "Special Projects", "eotm_plaque", "orientation.md", 1, ["hazmat_badge", "community_liaison_pin", "frequent_flyer_card", "noise_cancelling_headphones", "eotm_plaque"], """
# Special Projects

<Row>
  <ItemImage id="middlemanagement:hazmat_badge" />
  <ItemImage id="middlemanagement:community_liaison_pin" />
  <ItemImage id="middlemanagement:frequent_flyer_card" />
  <ItemImage id="middlemanagement:noise_cancelling_headphones" />
</Row>

The **SPECIAL** tab on your desk lists Special Projects: bonuses for remarkable things you do out in the world.
Defeating the largest creatures, defending a village, recovering lost treasure. There are fifteen of them, open from
your first day, and the bonuses pay out automatically when you've done the deed.

Some come with a special badge you can't get any other way. The company is always interested in what this world's
toughest residents can do, and how they can be stopped.
""")

# ------------------------------------------------------------------ assignments
page("assignments.md", "Assignments", "company_pager", None, 1, [], """
# Assignments

Work comes from your assignment board. Finish assignments and you're promoted. There are twelve levels, and each one
asks for a few more finished assignments than the last.

<SubPages />
""", position=2)

page("the_board.md", "The Assignment Board", "desk_computer", "assignments.md", 1, [], """
# The Assignment Board

Your board refreshes every Minecraft day. A task you've accepted stays until you finish or abandon it.

* **Deliveries**: bring us something. Hand items in at your desk, an Inbox Chute or your Pocket Computer.
* **Biodiversity**: defeat a number of certain creatures and bring back some of what they drop. The task says how
  many. Coworkers within 48 blocks share every kill, so hunt together.
* **Site visits**: bring back some of the ground from a particular place.
* **Field scans**: scan a particular creature with a Pocket Scanner.
* **Outreach**: help a village get to know the company.
* **Raids** (Level 6): defend a partner village.

Finish two or more in a day for a bonus. Finish your whole board and overtime boards appear.

* **Level 3:** reroll the board once a day.
* **Level 8:** four tasks on the board, and you can hold four at once.
""")

page("directives.md", "The Daily Directive", "desk_computer", "assignments.md", 2, [], """
# The Daily Directive

*Clearance: Level 2*

The Daily Directive is one bigger assignment a day, for **ten times** the pay. It can't be rerolled. Directives you
don't use wait for you, up to seven. Busy week? Catch up on the weekend.
""")

page("team_directive.md", "The Team Directive", "desk_computer", "assignments.md", 1, [], """
# The Team Directive

*Clearance: Level 1*

Every week your branch shares one goal: kill so many hostile mobs, finish so many assignments, scan new items, and
later, take down a boss or two. It's on your desk under the assignment board, with how far along the branch is and how
much of it was you.

* Everyone at your tower pushes the same counter. Bigger branches get bigger goals, but not by much.
* When it's done, **everyone who helped** is paid one Daily Directive's worth (goop before credits) and a directive's
  points. Helping once counts.
* Offline when it finished? You're paid when you next clock in.
* A new one arrives every real-world week.
""")

page("pager_and_chute.md", "Pager and Inbox Chute", "company_pager", "assignments.md", 1, ["company_pager", "inbox_chute"], """
# Pager and Inbox Chute

<Row>
  <ItemImage id="middlemanagement:company_pager" scale="2" />
  <BlockImage id="middlemanagement:inbox_chute" scale="2" />
</Row>

The **Company Pager** is your desk in your pocket: see the board, accept, abandon and file tasks from anywhere. Handing
in items needs your desk, an Inbox Chute or a Pocket Computer, which takes hand-ins and shops from anywhere.

The **Inbox Chute** is a company mail slot for your base. It opens your task list like the pager, and hand-ins work
through it.

<RecipeFor id="middlemanagement:company_pager" />
<RecipeFor id="middlemanagement:inbox_chute" />
""")

page("promotions.md", "Promotions", "keycard", "assignments.md", 1, [], """
# Promotions

There are twelve levels. Each promotion brings a memo and something useful. This handbook covers every level from
day one; pages are marked with the level they apply to. A rough guide to what opens when:

| Level | Highlights |
| --- | --- |
| 1 | Desk, keycard, cafeteria, ID Badge, Special Projects |
| 2 | Daily Directive, Guard Contracts |
| 3 | Speeder, Security Uniform, Pedometer, Field Drone, remote Filing Cabinet |
| 4 | Credits, the company store, scanning, benefits, Research and Development |
| 5 | Carrier, Partnership Charters, Riot Gear, Wristwatch |
| 6 | Freighter, Haste on company grounds, the branch safety project, raids |
| 7 | Synthesizer, no fall damage on company grounds, Pocket Protector |
| 8 | No price limit on scanned goods, endgame metals, Asset Protection, four tasks at once |
| 9 | Locator, Seniority, Tenure Goop, Executive Cufflinks |
| 10 | Night vision on company grounds, final field test |
| 11 | Company property stays with you when you die, no weekly goop limit |
| 12 | Flight on company grounds, list prices, the corner office |

There's no demotion, and nobody is ever let go.
""")

# ------------------------------------------------------------------ credits
page("shareholders.md", "The Shareholder Program", "keycard", "assignments.md", 12, [], """
# The Shareholder Program

*Clearance: Level 12*

There's no Level 13. There is equity. From Level 12, every assignment earns company shares: **1** for an assignment,
**3** for a Daily Directive, **5** for a Team Directive.

| Shares | Title | Grant |
| --- | --- | --- |
| 10 | Shareholder | 16 Enriched Goop |
| 25 | Senior Shareholder | A Synergy Battery Pack |
| 50 | Principal Shareholder | Tenure Goop |
| 100 | Board Member | 2 Tenure Goop |
| 200 | Chair of the Board | 4 Tenure Goop |

Your title shows beside your name in chat and in the player list. Shareholders also get a **dividend**: 1% more pay
per 10 shares, up to 20%.

The company thanks you for your continued investment.
""")

page("credits.md", "Credits and the Company Store", "pocket_computer", None, 4, [], """
# Credits and the Company Store

*Clearance: Level 4*

At Level 4 you get a credit account. Credits come from assignments, the Biodiversity Program and Special Projects, and
they're never lost when you die.

<SubPages />
""", position=3)

page("shop.md", "The Company Store", "pocket_computer", "credits.md", 4, ["pocket_computer"], """
# The Company Store

*Clearance: Level 4*

<ItemImage id="middlemanagement:pocket_computer" scale="2" />

Open the **SHOP** tab on your desk or your **Pocket Computer** (issued at Level 4). Type a quantity and buy.

* Search by name, or type **@** and a name to search by maker. Type **@req** for requisitions.
* Everyday items from this world are on the shelves from day one.
* Anything unusual has to be [scanned](scanning.md) once first, at every level. No promotion skips the scan.
* Items nothing can make are [requisitions](requisitions.md): no scan needed.
* Prices carry a markup that shrinks as you rise, down to list price at Level 12.
* Below Level 8 there's a price limit on rare goods. Level 8 lifts it, for goods you've scanned.
* The rarest goods carry a premium that also shrinks with seniority.
* The shop sells goop, with a weekly allowance: 448 at Levels 4 to 7, 4,032 at 8 to 10, unlimited from 11.

Bought the wrong thing? Your last purchase can be refunded while the items are still in your inventory.

Hold **Shift** over any item to see what the company thinks it is worth, what a Reclamation Unit pays for it, your
shop price (or why it is not on your shelves yet) and what the Biodiversity Program pays.
""")

page("scanning.md", "Scanning", "company_scanner", "credits.md", 4, ["company_scanner", "pocket_scanner"], """
# Scanning

*Clearance: Level 4*

<Row>
  <BlockImage id="middlemanagement:company_scanner" scale="2" />
  <ItemImage id="middlemanagement:pocket_scanner" scale="2" />
</Row>

**Scanning an item adds it to your company credit store.** Hold the item and use the Company Scanner, and from then on
you can buy it with credits from any desk or your Pocket Computer. The scanner reads the item and hands it straight
back.

One scan files the whole material: scan an ingot and its ore, nuggets, dust and block are stocked too.

The **Pocket Scanner** does the same job out in the field: hold it in one hand and the item in the other, then use it.
Use it on a creature to file a field scan, which some assignments ask for.

Knowledge is a company value. Everything you scan helps us understand your world a little better.

<RecipeFor id="middlemanagement:company_scanner" />
<RecipeFor id="middlemanagement:pocket_scanner" />
""")

page("requisitions.md", "Requisitions", "hiring_terminal", "credits.md", 4, ["hiring_terminal"], """
# Requisitions

*Clearance: Level 4*

<BlockImage id="middlemanagement:hiring_terminal" scale="2" />

Some things can't be made by anyone: there's no recipe for them anywhere. You can't scan what you can't get, so the
company stocks them for you as **requisitions**. They need no scan.

* Order them from your desk or Pocket Computer like anything else. Search **@req** to see only requisitions.
* Or use the **Hiring Terminal** in any branch lobby. Once you're on staff at Level 4, it opens the requisition window
  after servicing your keycard.
* Requisitions with no company value yet get a standard price by rarity. Ores and the rarest metals cost more, since
  they turn into something worth more.
* Normal shop rules still apply: level price limits, the Level 8 gate on endgame metals and the premium on rare goods.

Requisition prices only apply to buying. Selling, reclaiming and farm payouts use real company values.
""")

page("enchantment_catalog.md", "Enchantment Catalog", "company_bookshelf", "credits.md", 4, [], """
# Enchantment Catalog

*Clearance: Level 4*

Press **BOOKS** in the shop to order enchanted books, company enchantments included. Higher levels of an enchantment
open as you're promoted. A book's price grows with its strength.

Company enchantments are found nowhere else. Our people developed them. We think you'll find them very useful.
""")

page("biodiversity.md", "The Biodiversity Program", "drop_box", "credits.md", 4, ["drop_box"], """
# The Biodiversity Program

*Clearance: Level 4*

<BlockImage id="middlemanagement:drop_box" scale="2" />

The company buys samples from this world's creatures: a little string, a few bones, the odd spider eye. Open the
**SAMPLES** tab to sell lots. Each week has a limit on how many lots you can sell. The research team takes careful notes
on every creature: what it eats, what it's afraid of, and how much it takes to stop it.

Creature drops are the only things the company buys. It sells them back for a little more than it pays.

The **Biodiversity Drop Box** goes under a farm's hopper and sells what lands in it while you're online. It holds 1,728
items.

<RecipeFor id="middlemanagement:drop_box" />
""")

page("reclamation.md", "Reclamation Unit", "reclamation_unit", "credits.md", 5, ["reclamation_unit"], """
# Reclamation Unit

*Clearance: Level 5*

<BlockImage id="middlemanagement:reclamation_unit" scale="2" />

Feed the Reclamation Unit things you don't need and it turns them into goop. Use it holding an item to feed it the
whole stack, empty-handed to take the goop out. Sneak-use empty-handed to get back anything it hasn't processed yet.

Two per employee.

<RecipeFor id="middlemanagement:reclamation_unit" />
""")

# ------------------------------------------------------------------ goop
page("goop.md", "Company Goop", "company_goop", None, 1, [], """
# Company Goop

<ItemImage id="middlemanagement:company_goop" scale="3" />

Company Goop is food, fuel and currency. It powers vehicles, pads, the Signal Jammer and the Synergy Suit, and the
Synthesizer turns it into raw materials. Goop is the world's resource substrate. Everything is made of something.

<SubPages />
""", position=4)

page("goop_basics.md", "Goop Basics", "company_goop", "goop.md", 1, ["company_goop", "goop_block", "goop_blob"], """
# Goop Basics

<Row>
  <ItemImage id="middlemanagement:company_goop" scale="2" />
  <BlockImage id="middlemanagement:goop_block" scale="2" />
  <ItemImage id="middlemanagement:goop_blob" scale="2" />
</Row>

* Goop fills you up like a baked potato.
* Nine make a **Goop Block**, which behaves like honey: sticky, slow and soft to land on.
* Creatures standing on Goop Blocks are gently digested into **Goop Blobs**. A hopper underneath collects them. Bigger
  creatures make more. Players are never digested.
* Each Goop Block can pay out up to **four stacks of goop an hour**. A busy block gets **full** (you'll hear it) and
  keeps the rest until it settles. Spread a farm over more blocks, or break a full block and put it back to empty it.
* Blobs combine back into goop.

There's no cheap way to make goop from scratch. That's what makes it valuable.

<RecipeFor id="middlemanagement:goop_block" />
<RecipesFor id="middlemanagement:company_goop" />
""")

page("goop_food.md", "Goop Cuisine", "goop_pie", "goop.md", 1, ["goop_pie", "goop_smoothie", "goop_sushi"], """
# Goop Cuisine

<Row>
  <ItemImage id="middlemanagement:goop_pie" scale="2" />
  <ItemImage id="middlemanagement:goop_smoothie" scale="2" />
  <ItemImage id="middlemanagement:goop_sushi" scale="2" />
</Row>

Goop is delicious on its own, but the cafeteria team recommends a little variety.

<RecipeFor id="middlemanagement:goop_pie" />
<RecipeFor id="middlemanagement:goop_smoothie" />
<RecipeFor id="middlemanagement:goop_sushi" />
""")

page("goop_enricher.md", "Goop Enricher", "goop_enricher", "goop.md", 1, ["goop_enricher", "enriched_goop"], """
# Goop Enricher

<Row>
  <BlockImage id="middlemanagement:goop_enricher" scale="2" />
  <ItemImage id="middlemanagement:enriched_goop" scale="2" />
</Row>

The Enricher presses four goop into one **Enriched Goop**, using power (8,000 FE each). Right-click with goop to load
it (sneak for the whole stack), empty-handed to take the Enriched Goop out.

Enriched Goop is the best fuel the company makes. A tank of it goes much further in a vehicle, and it's by far the
cheapest way to run a Synergy Suit.

Pipes can pull finished Enriched Goop out as a liquid, and an empty bucket takes eight at a time. See
[Liquid Goop](liquid_goop.md).

Got an infusing machine that works with carbon? Three goop and one coal's worth of carbon make an Enriched Goop there:
a quarter less goop than the Enricher, if you've built the factory for it.

<RecipeFor id="middlemanagement:goop_enricher" />
""")

page("liquid_goop.md", "Liquid Goop", "goop_bucket", "goop.md", 1, ["goop_bucket", "enriched_goop_bucket", "enriched_goop_block"], """
# Liquid Goop

<Row>
  <ItemImage id="middlemanagement:goop_bucket" scale="2" />
  <ItemImage id="middlemanagement:enriched_goop_bucket" scale="2" />
  <BlockImage id="middlemanagement:enriched_goop_block" scale="2" />
</Row>

Goop keeps just as well as a liquid. A bucket holds **eight**: surround an empty bucket with eight goop (or Enriched
Goop) to fill it, and craft the bucket on its own to get them back. You keep the bucket.

* Liquid Goop goes in any tank that holds liquids and through any pipe that carries them. A big tank is the tidiest
  way to keep a lot of it.
* A [Goop Canister](goop_canister.md) turns goop into Liquid Goop and back: hoppers fill it with goop, pipes can drain
  it as liquid, or pipe liquid in to keep a Transit Pad fuelled.
* The [Goop Enricher](goop_enricher.md) lets pipes drain its Enriched Goop as a liquid.
* Poured out, it's thick and slow, softens a fall, and never spreads into more of itself.

Nine Enriched Goop pack into an **Enriched Goop Block**, sticky like a Goop Block. Craft it back into nine to burn them.

<RecipeFor id="middlemanagement:goop_bucket" />
<RecipeFor id="middlemanagement:enriched_goop_block" />
""")

page("company_alloy.md", "Company Alloy", "company_alloy", "goop.md", 1, ["company_alloy"], """
# Company Alloy

<ItemImage id="middlemanagement:company_alloy" scale="2" />

Iron, made better with goop. Craft an iron ingot with two goop, or, if you have an infuser that can take goop as its
infusing material, feed it goop and iron for half the goop. Infusers that take goop accept goop, Goop Blobs, Goop
Blocks and Enriched Goop.

Company Alloy makes the [Synergy Battery Pack](suit_power.md), and nine of it make a Block of Company Alloy: the
material for [Alloy Gear](alloy_gear.md).

Once anyone at your branch makes Company Alloy, R&D issues the branch's guards rifles, and guards you contract from
that branch carry them too.

<RecipeFor id="middlemanagement:company_alloy" />
<RecipeFor id="middlemanagement:company_alloy_block" />
""")

page("synthesizer.md", "Synthesizer", "synthesizer", "goop.md", 7, ["synthesizer"], """
# Synthesizer

*Clearance: Level 7*

<BlockImage id="middlemanagement:synthesizer" scale="2" />

Goop and a little power in, raw materials out. What the Synthesizer can make depends on your level, from common
metals at first to the rarest things in this world later on. Goop Blocks count as nine goop.

<RecipeFor id="middlemanagement:synthesizer" />
""")

page("tenure_goop.md", "Tenure Goop", "tenure_goop", "goop.md", 9, ["tenure_goop"], """
# Tenure Goop

*Clearance: Level 9*

<ItemImage id="middlemanagement:tenure_goop" scale="2" />

Made at the Synthesizer from 4,096 goop. Combine it with any tool or armor piece in an anvil and that item can never
be let go: it becomes unbreakable. The company values long service.
""")

page("maintenance_desk.md", "Maintenance Desk", "maintenance_desk", "goop.md", 1, ["maintenance_desk"], """
# Maintenance Desk

<BlockImage id="middlemanagement:maintenance_desk" scale="2" />

Hold a worn tool, weapon or armor piece and use the desk to have Facilities repair it, paid in goop from your
inventory (Goop Blocks count as nine). A full repair costs about a tenth of the item's value: a worn-out netherite
pickaxe is around 130 goop. It works on anything that takes damage.

<RecipeFor id="middlemanagement:maintenance_desk" />
""")

# ------------------------------------------------------------------ equipment
page("equipment.md", "Office Equipment", "goop_canister", None, 1, [], """
# Office Equipment

Machines and furniture you can build for your own base. Satellite offices are encouraged. The company likes to be
close to its people.

<SubPages />
""", position=5)

page("goop_canister.md", "Goop Canister", "goop_canister", "equipment.md", 1, ["goop_canister"], """
# Goop Canister

<BlockImage id="middlemanagement:goop_canister" scale="2" />

Put it next to a Transit Pad (any side, or under it) and the pad burns one goop from it per trip. Right-click with goop
to fill it (sneak to pour the whole stack), empty-handed to read the gauge.

Pipes can fill or drain it as [Liquid Goop](liquid_goop.md) (125 mB per goop), and buckets work on it too. That makes
a canister the easy way to get goop into a tank, or tank goop to a pad.

<RecipeFor id="middlemanagement:goop_canister" />
""")

page("branch_charter.md", "Branch Charter", "branch_charter", "equipment.md", 4, ["branch_charter"], """
# Branch Charter

<ItemImage id="middlemanagement:branch_charter" scale="2" />

*Clearance: Level 4*

Buy a Branch Charter once from the BENEFITS tab, then use it on the ground to build a small branch office there: a
satellite of the company, with its own pad. Branch office pads give free trips.
""")

page("company_camera.md", "Company Camera", "company_camera", "equipment.md", 1, ["company_camera"], """
# Company Camera

<BlockImage id="middlemanagement:company_camera" scale="2" />

A Company Camera looks the way you were facing when you placed it. Its feed is watched from the **CAMERAS** tab of your
desk. Some outreach assignments ask you to place cameras in a village.

A Signal Jammer nearby turns the feed to static.

<RecipeFor id="middlemanagement:company_camera" />
""")

page("company_bookshelf.md", "Company Bookshelf", "company_bookshelf", "equipment.md", 1, ["company_bookshelf"], """
# Company Bookshelf

<BlockImage id="middlemanagement:company_bookshelf" scale="2" />

Reading material for the community. Powers an enchanting table just like any bookshelf. Some outreach assignments ask
you to add reading material to a village.

<RecipeFor id="middlemanagement:company_bookshelf" />
""")

# ------------------------------------------------------------------ travel
page("travel.md", "Travel", "speeder", None, 1, [], """
# Travel

Travel is part of the job. The company keeps you moving.

<SubPages />
""", position=6)

page("transit_pads.md", "Transit Pads", "transit_pad", "travel.md", 1, ["transit_pad", "privacy_module"], """
# Transit Pads

<Row>
  <BlockImage id="middlemanagement:transit_pad" scale="2" />
  <ItemImage id="middlemanagement:privacy_module" scale="2" />
</Row>

Right-click a pad to pick a destination from every pad you can reach.

* Company pads (tower lobbies, village kiosks) and branch office pads: free trips.
* A pad you build is public: anyone can use it, for one goop a trip from a [Goop Canister](goop_canister.md) next to it.
* Fit a **Privacy Module** and the pad asks for a code, then shows that code's private list of destinations.

<RecipeFor id="middlemanagement:transit_pad" />
<RecipeFor id="middlemanagement:privacy_module" />
""")

page("vehicles.md", "Company Vehicles", "speeder", "travel.md", 3, ["speeder", "carrier", "freighter"], """
# Company Vehicles

<Row>
  <ItemImage id="middlemanagement:speeder" scale="2" />
  <ItemImage id="middlemanagement:carrier" scale="2" />
  <ItemImage id="middlemanagement:freighter" scale="2" />
</Row>

| Vehicle | Level | Seats | Notes |
| --- | --- | --- | --- |
| Speeder | 3 | 1 | Quick and nimble |
| Carrier | 5 | 6 | Passengers need no keycard |
| Freighter | 6 | 2 | A double chest of cargo in the back |

Vehicles run on goop, bio fuel or Enriched Goop: a full tank is fifteen minutes of flight, and fuel only burns while
you're moving. One goop adds a minute and a half, one Enriched Goop seven and a half. Right-click with fuel to open the
tank. Driving needs keycard clearance (3, 5 or 6); passengers need none. Each vehicle is issued at its level, and the
shop sells more. Vehicles can't be damaged. Sneak and right-click with an empty hand to pick one up, fuel and cargo
and all.

The company's own ships fly between branches. Wave at the pilots. They don't wave back.
""")

page("reassembler.md", "Temporal Reassembler", "temporal_reassembler", "travel.md", 4, ["temporal_reassembler"], """
# Temporal Reassembler

*Clearance: Level 4*

<ItemImage id="middlemanagement:temporal_reassembler" scale="2" />

The Personal Temporal Reassembler catalogues every cell of the holder, then puts them back together somewhere else.
Right-click to save locations and travel to them. Trips cost credits, more the farther you go. A trip to where you
last died is free once a day.

Most employees report feeling completely normal afterwards.

Sold in the company store.
""")

page("territory_terminal.md", "Territory Terminal", "territory_terminal", "travel.md", 1, ["territory_terminal"], """
# Territory Terminal

<BlockImage id="middlemanagement:territory_terminal" scale="2" />

Stands in the lobby. Lists the company's towers, your Transit Pads and company villages, so you always know where the
company is. Which is everywhere, eventually.

The same places appear on your map as waypoints if your map supports it: your office, every company tower, the pads
you can use and company villages. Type `/company waypoints` for the list in chat; click a line to share it.

<RecipeFor id="middlemanagement:territory_terminal" />
""")

# ------------------------------------------------------------------ outreach
page("outreach.md", "Community Outreach", "access_terminal", None, 1, [], """
# Community Outreach

The company loves this world's villages. Outreach assignments help them get to know us.

<SubPages />
""", position=7)

page("access_terminal.md", "Company Access Terminal", "access_terminal", "outreach.md", 1, ["access_terminal"], """
# Company Access Terminal

<BlockImage id="middlemanagement:access_terminal" scale="2" />

Place an Access Terminal in a village to put it on file as your claim, and give it a name. Your claim covers 50
blocks around the terminal. Only its owner can break it, and it shrugs off explosions.

* Outreach work only counts inside your own claim, and each spot counts once, ever.
* Claims are exclusive: nobody else can claim a village you've claimed.
* You can hold up to fifteen claims.
* **Level 6:** the terminal can start a drill, a real raid, for raid assignments. One per Minecraft day.

You get one free when you accept your first outreach assignment.

<RecipeFor id="middlemanagement:access_terminal" />
""")

page("partnership.md", "Partner Villages", "partnership_charter", "outreach.md", 5, ["partnership_charter", "key_to_the_village"], """
# Partner Villages

*Clearance: Level 5*

<Row>
  <ItemImage id="middlemanagement:partnership_charter" scale="2" />
  <ItemImage id="middlemanagement:key_to_the_village" scale="2" />
</Row>

Use a Partnership Charter on a village bell inside your own claim to sign the village up with the company. Partner
villages are protected by company guards, and the guards are never hostile to villagers.

Every partner village has a mayor with errands for you. Each errand you finish knocks 6% off that village's prices,
up to 30%. Finish them all and you get the Key to the village.

Partner villages count as company grounds, so your promotion perks work there too.
""")

# ------------------------------------------------------------------ benefits
page("benefits.md", "Benefits", "guard_contract", None, 2, [], """
# Benefits

The company takes care of its people. Open the **BENEFITS** tab on your desk.

<SubPages />
""", position=8)

page("benefits_package.md", "The Benefits Package", "pocket_computer", "benefits.md", 4, [], """
# The Benefits Package

*Clearance: Level 4*

| Benefit | What it does |
| --- | --- |
| Life Insurance | Keep everything on one death. Hold up to three policies. |
| Wellness Plan | Regeneration in company territory. |
| Commuter Pass | Half-price Reassembler trips. |
| Flexible Hours | Seven more overtime boards a week. |

Timed benefits last ten hours of time online. Prices are a share of a task's pay at your level.
""")

page("guard_contracts.md", "Guard Contracts", "guard_post", "benefits.md", 2, ["guard_contract", "guard_post"], """
# Guard Contracts

*Clearance: Level 2*

<Row>
  <ItemImage id="middlemanagement:guard_contract" scale="2" />
  <BlockImage id="middlemanagement:guard_post" scale="2" />
</Row>

Buy a Guard Contract from the BENEFITS tab (goop until you have credits). Right-click a **Guard Post** with it to hire
a guard, up to three per post. Right-click the post with goop to pay their upkeep.

Guards start lightly equipped and improve as you're promoted, so contracts cost more as you rise.

<RecipeFor id="middlemanagement:guard_post" />
""")

page("field_drone.md", "Field Drone", "field_drone", "benefits.md", 3, ["field_drone"], """
# Field Drone

*Clearance: Level 3*

<ItemImage id="middlemanagement:field_drone" scale="2" />

A little helper that follows you, picks up what you drop and assists with field scans. Use it on a block to launch it.
One drone out at a time. It reports back to us, but only about the weather.
""")

page("perks.md", "Promotion Perks", "keycard", "benefits.md", 6, [], """
# Promotion Perks

*Clearance: Levels 6 to 12*

Company grounds means a branch, a partner village or your own claims.

| Level | Perk |
| --- | --- |
| 6 | Haste on company grounds |
| 7 | No fall damage on company grounds |
| 9 | Seniority: you mine faster everywhere |
| 10 | Night vision on company grounds |
| 11 | Company property stays with you when you die: anything the company makes, wherever you carry or wear it |
| 12 | Flight on company grounds, and list prices in the shop |

The Founder may be in touch at Level 12.
""")

# ------------------------------------------------------------------ attire
page("attire.md", "Company Attire", "security_chestplate", None, 1, [], """
# Company Attire

Look the part. Company armor comes in three lines, plus badges worn in curio slots (or carried in your inventory).

<SubPages />
""", position=9)

page("company_armor.md", "Company Armor", "riot_chestplate", "attire.md", 3, ["security_helmet", "security_chestplate", "security_leggings", "security_boots", "riot_helmet", "riot_chestplate", "riot_leggings", "riot_boots", "asset_protection_helmet", "asset_protection_chestplate", "asset_protection_leggings", "asset_protection_boots"], """
# Company Armor

<Row>
  <ItemImage id="middlemanagement:security_chestplate" scale="2" />
  <ItemImage id="middlemanagement:riot_chestplate" scale="2" />
  <ItemImage id="middlemanagement:asset_protection_chestplate" scale="2" />
</Row>

| Line | Level | Strength | How to get it |
| --- | --- | --- | --- |
| Security Uniform | 3 | Iron | Issued at Level 3 |
| Riot Gear | 5 | Diamond | The shop |
| Asset Protection | 8 | Netherite | The shop |

The same kit our guards wear. Any company armor piece makes a fine donor for a Synergy Suit later on (see
[Infusion](infusion.md)).
""")

page("alloy_gear.md", "Alloy Gear", "company_alloy_chestplate", "attire.md", 1, ["company_alloy_helmet", "company_alloy_chestplate", "company_alloy_leggings", "company_alloy_boots", "company_alloy_shield", "company_alloy_rifle", "company_alloy_block"], """
# Alloy Gear

<Row>
  <ItemImage id="middlemanagement:company_alloy_chestplate" scale="2" />
  <ItemImage id="middlemanagement:company_alloy_shield" scale="2" />
  <ItemImage id="middlemanagement:company_alloy_rifle" scale="2" />
</Row>

A step up from diamond, a step short of netherite. Every piece is an upgrade at a smithing table: the diamond piece,
a **Goop Block** as the template, and a **Block of Company Alloy** as the addition. Enchantments carry over.

**Armor.** Between diamond and netherite on every count: a little more toughness than diamond, a little knockback
resistance, and more durability. It enchants easily. Repair it with Company Alloy.

**Shield.** Made from a shield. It blocks like any shield, gets back up faster after an axe hit, and it sends arrows
and other projectiles back the way they came.

**Rifle.** Made from a crossbow. Hold right-click and it fires white lasers, three a second. Lasers fly straight and
ignore gravity. It comes with a full cell of 800 shots. When the cell runs dry, press right-click once more and it
recharges from goop you're carrying: Company Goop is 80 shots, Enriched Goop 400, a Goop Blob 8. To top it off early,
right-click goop onto the rifle in your inventory. It takes bow and crossbow
enchantments (Power, Punch, Flame, Piercing, Multishot, Quick Charge, Infinity, Unbreaking, Mending).

<RecipeFor id="middlemanagement:company_alloy_chestplate" />
<RecipeFor id="middlemanagement:company_alloy_shield" />
<RecipeFor id="middlemanagement:company_alloy_rifle" />
""")

page("badges.md", "Badges", "id_badge", "attire.md", 1, ["id_badge", "pedometer", "wristwatch", "pocket_protector", "executive_cufflinks"], """
# Badges

<Row>
  <ItemImage id="middlemanagement:id_badge" />
  <ItemImage id="middlemanagement:pedometer" />
  <ItemImage id="middlemanagement:wristwatch" />
  <ItemImage id="middlemanagement:pocket_protector" />
  <ItemImage id="middlemanagement:executive_cufflinks" />
</Row>

| Badge | Issued | Slot | Effect |
| --- | --- | --- | --- |
| ID Badge | 1 | Necklace | A little more health |
| Pedometer | 3 | Belt | Walk a little faster |
| Wristwatch | 5 | Bracelet | More experience |
| Pocket Protector | 7 | Charm | Shrug off part of every arrow |
| Executive Cufflinks | 9 | Ring | Better luck, and a firmer handshake |

Each badge improves every three levels after it's issued, up to four tiers. Their tooltips show the current numbers.
Special badges come from [Special Projects](special_projects.md).
""")

# ------------------------------------------------------------------ R&D
page("rnd.md", "Research and Development", "synergy_chestplate", None, 4, [], """
# Research and Development

*Clearance: Level 4*

<Row>
  <ItemImage id="middlemanagement:synergy_helmet" scale="2" />
  <ItemImage id="middlemanagement:synergy_chestplate" scale="2" />
  <ItemImage id="middlemanagement:synergy_leggings" scale="2" />
  <ItemImage id="middlemanagement:synergy_boots" scale="2" />
</Row>

Dr. Pike in the cafeteria turns everything the company learns into equipment, and needs volunteers to field-test it.
The program is optional, and well worth your time: it ends with a suit that flies.

<SubPages />
""", position=10)

page("field_tests.md", "The Field Tests", "synergy_boots", "rnd.md", 4, [], """
# The Field Tests

*Clearance: Levels 4 to 10*

| Test | Level | Objective | Reward |
| --- | --- | --- | --- |
| 1 | 4 | Wear four pieces of company armor | Synergy Boots, Golden Parachute, an Armor Station |
| 2 | 5 | Defeat 30 hostile creatures in the boots | Synergy Leggings, Fast Track |
| 3 | 6 | Bring an Echo Shard and a Heart of the Sea | Synergy Helmet, Night Shift |
| 4 | 8 | Defeat an Elder Guardian in three Synergy pieces | Synergy Chestplate, Hazard Pay |
| 5 | 10 | Defeat the Wither in the full suit | Executive Flight |

A teammate's kill within 48 blocks counts. Once a test is passed, Dr. Pike sells spare modules and replacement pieces
for credits.
""")

page("armor_station.md", "Armor Station", "armor_station", "rnd.md", 4, ["armor_station"], """
# Armor Station

*Clearance: Level 4*

<BlockImage id="middlemanagement:armor_station" scale="3" />

The Armor Station services your Synergy Suit. It needs no power. Open it and you'll find four slots:

* **Synergy piece**: the piece you're working on.
* **Donor armor**: any armor piece for the same slot, to [infuse](infusion.md).
* **Module**: a module to install. Removed modules land here too.
* **Fuel**: goop, Enriched Goop, Goop Blocks or bio fuel. It burns into the station's tank (2,000 charge), and the tank
  charges the piece.

Two buttons do the work: **INFUSE** and **INSTALL**. An **X** next to an installed module takes it out. The **CREDIT
BACKUP** button switches [credit billing](suit_power.md) on or off for your account.

Hoppers can feed the fuel slot. Breaking the station drops what's inside, but the tank's charge is lost.

You get one from Dr. Pike with the boots. You can also build more.

<RecipeFor id="middlemanagement:armor_station" />
""")

page("infusion.md", "Infusion", "synergy_chestplate", "rnd.md", 4, [], """
# Infusion

*Clearance: Level 4*

<Row>
  <ItemImage id="minecraft:diamond_chestplate" scale="2" />
  <ItemImage id="middlemanagement:synergy_chestplate" scale="2" />
</Row>

A Synergy piece on its own is only a light frame. **Infusion** gives it real protection. Put the Synergy piece and a
donor armor piece for the same slot in the station and press **INFUSE**:

* The donor is **absorbed** (used up).
* The Synergy piece takes on the donor's armor, toughness and knockback resistance, on top of the frame's own.
* Any armor works: iron, diamond, netherite, company armor, or anything else you find out there.
* A new infusion **replaces** the old one. Two diamond chestplates still make a diamond-strength Synergy chestplate,
  never double. Upgrading is easy: infuse something better.
* Pieces with no protection at all, like an elytra, are refused.

Synergy pieces never break, so an infused piece is better than its donor: same protection, plus the frame, plus
modules, forever.
""")

page("modules.md", "Modules", "module_executive_flight", "rnd.md", 4, ["module_night_shift", "module_risk_assessment", "module_rebreather", "module_executive_flight", "module_hazard_pay", "module_liability_shield", "module_fast_track", "module_career_ladder", "module_golden_parachute", "module_upward_mobility"], """
# Modules

*Clearance: Level 4*

Each Synergy piece holds **two** modules. Install them at the Armor Station, which asks you to remove one first when
the piece is full. Or use a module while wearing the matching piece: on a full piece, that hands back the oldest module
to make room.

| Piece | Module | Effect |
| --- | --- | --- |
| Helmet | Night Shift | Night vision |
| Helmet | Risk Assessment | Hostile creatures within 24 blocks glow |
| Helmet | Rebreather | Breathe underwater |
| Chestplate | Executive Flight | Creative flight |
| Chestplate | Hazard Pay | Immune to fire, half damage from explosions |
| Chestplate | Liability Shield | 20% less damage from everything |
| Leggings | Fast Track | 30% faster walking |
| Leggings | Career Ladder | Jump higher, fall 4 blocks further unharmed |
| Boots | Golden Parachute | No fall damage |
| Boots | Upward Mobility | Step up full blocks, move freely in water |

Modules run on [suit power](suit_power.md). Armor protection never does.
""")

page("suit_power.md", "Suit Power", "enriched_goop", "rnd.md", 4, ["synergy_battery"], """
# Suit Power

*Clearance: Level 4*

Modules run on **charge**. Each Synergy piece holds up to 240 charge, filled at an Armor Station.

* Every installed module draws **1 charge a minute** while you wear the piece.
* Executive Flight draws **4 a minute**, and only while you're actually flying.
* A full piece with two ordinary modules runs for two hours.
* Armor protection never needs charge. A dry suit still protects you.

**Fuel, cheapest first:**

| Fuel | Charge per item |
| --- | --- |
| Enriched Goop | 40 |
| Goop Block | 45 (5 per goop) |
| Company Goop | 5 |
| Bio fuel | 0.5 |
| Credits | 1 charge per 300 CR, billed automatically |

**Credit backup:** when a piece runs dry in the field, the company bills your account one charge at a time so your
modules keep running. You get a message when billing starts. Switch it off at any Armor Station and a dry piece's
modules simply go offline until you refuel.

Enriched Goop at home is the cheap option. Credits are the convenient one.

**Synergy Battery Pack:** put one in the Armor Station's module slot with a Synergy piece and press Install. That piece
now holds **480 charge**. One per piece, it doesn't use a module slot, and it stays put. Made from Company Alloy.

<RecipeFor id="middlemanagement:synergy_battery" />
""")

# ------------------------------------------------------------------ security
page("security.md", "Workplace Security", "signal_jammer", None, 1, [], """
# Workplace Security

The company values privacy, within reason.

<SubPages />
""", position=11)

page("signal_jammer.md", "Signal Jammer", "signal_jammer", "security.md", 1, ["signal_jammer", "detector_module"], """
# Signal Jammer

<Row>
  <BlockImage id="middlemanagement:signal_jammer" scale="2" />
  <ItemImage id="middlemanagement:detector_module" scale="2" />
</Row>

While fuelled, anyone within a 240 by 240 area (full height) can't be found by trackers. The company Locator shows
1, 1, 1, remote viewing fails and cameras show static. It runs on goop only (Company Goop, Goop Blocks or Enriched
Goop), by hand or from a hopper.

Fit a **Detector Module** and it lists and announces everyone who walks into its area.

We provide this out of respect for your privacy. We are, of course, very good at finding things.

<RecipeFor id="middlemanagement:signal_jammer" />
<RecipeFor id="middlemanagement:detector_module" />
""")

page("locator.md", "The Locator", "desk_computer", "security.md", 9, [], """
# The Locator

*Clearance: Level 9*

From your desk you can see where any colleague is, or see through their eyes for a short while, for a fee. Some
people find it a bit much at first, but it really helps with scheduling.

A Signal Jammer near them spoils the view.
""")

page("safety_project.md", "Branch Safety Project", "keycard_reader", "security.md", 6, [], """
# Branch Safety Project

*Clearance: Level 6*

A team project to make your branch blast-proof and badge-only. Visitors without a keycard stay in the lobby. The
company is very protective of its people, and of its property.
""")

page("grounds.md", "Grounds Maintenance", "goop_grass", "security.md", 12, ["goop_grass"], """
# Grounds Maintenance

*Clearance: Level 12*

<ItemImage id="middlemanagement:goop_grass" scale="2" />

Once a branch has a Regional Executive, Facilities takes over grounds maintenance for the surrounding region. You may
notice some changes to the lawn. The new turf is low-maintenance and self-repairing, and it keeps the place tidy:
nothing grows on it that we didn't plan.

* Please don't pick it. If you must, it only comes up whole with Silk Touch. Otherwise you get dirt.
* It's hardy. It thrives wherever something has recently stopped moving.
* Security will relocate wildlife from company grounds. Animals with a name or an owner are exempt.
* Farmland, paths and anything you've built are left exactly as they are.

If you see someone standing out on the lawn after dark, there's no need to approach them.
""")



def main():
    os.makedirs(OUT, exist_ok=True)
    for f in os.listdir(OUT):
        if f.endswith(".md"):
            os.remove(os.path.join(OUT, f))
    positions = {}
    for p in PAGES:
        lines = ["---", "navigation:", f"  title: \"{p['title']}\"", f"  icon: {M}{p['icon']}"]
        if p["parent"]:
            lines.append(f"  parent: {p['parent']}")
            pos = positions.get(p["parent"], 0)
            positions[p["parent"]] = pos + 1
            lines.append(f"  position: {pos}")
        elif p["position"] is not None:
            lines.append(f"  position: {p['position']}")
        if p["items"]:
            lines.append("item_ids:")
            lines += [f"  - {M}{i}" for i in p["items"]]
        lines.append("---")
        with open(os.path.join(OUT, p["file"]), "w") as fh:
            fh.write("\n".join(lines) + "\n\n" + p["body"] + "\n")
    print(f"{len(PAGES)} pages written to {OUT}")


if __name__ == "__main__":
    main()
