---
navigation:
  title: "Base Security"
  icon: middlemanagement:company_door
  parent: security.md
  position: 1
item_ids:
  - middlemanagement:enriched_company_alloy_block
  - middlemanagement:company_alloy_glass
  - middlemanagement:enriched_company_alloy_glass
  - middlemanagement:company_door
  - middlemanagement:access_card
  - middlemanagement:harmony_projector
  - middlemanagement:override_tablet
  - middlemanagement:alloy_solvent
  - middlemanagement:demolition_charge
---

# Base Security

<Unlock when="hired">

Company materials are built to outlast the people who try to get through them.

## Walls

<BlockImage id="middlemanagement:enriched_company_alloy_block" scale="2" />

**Company Alloy Blocks** shrug off any blast and take as long as obsidian to mine with a diamond pickaxe.
**Enriched Company Alloy Blocks** (an alloy block ringed with eight Enriched Goop) take twice as long. Each has a glass
version, made from the block and any glass, that is just as tough.

<RecipeFor id="middlemanagement:enriched_company_alloy_block" />

## Doors and cards

A **Company Door** ignores redstone. It opens only for an **Access Card** linked to it, and closes itself after five
seconds. Sneak-use the door with a blank card to link the card (owner only). Sneak-use it with a linked card to give
the door a new code, which locks out every old card.

<RecipeFor id="middlemanagement:company_door" />
<RecipeFor id="middlemanagement:access_card" />

## The Harmony Projector

<BlockImage id="middlemanagement:harmony_projector" scale="2" />

Feed it power and, after thirty seconds of warming up, nothing inside twelve blocks can be blown up and nothing inside
can be killed: a blow that would kill leaves the target on its last heart instead, once every thirty seconds each, and
costs the projector a large draw of power. It burns power every tick it runs. Let it run dry and it has to warm up all
over again. Only one projector works in any one spot; place another within thirty-two blocks and it stays dark.

It was rated for ordinary explosives. A nuclear blast goes straight through it. A finished
[Branch Safety Project](safety_project.md) is the only thing that keeps a tower standing through one, and the fallout
still gets in.

<RecipeFor id="middlemanagement:harmony_projector" />

## Getting in anyway

The company does not condone break-ins. It does sell the tools.

- **Override Tablet** (store, Level 8): hold it on a Company Door for ten seconds and the door opens. The owner hears
  about it the moment you start. Take a hit or step away and it fails.
- **Alloy Solvent**: Dr. Pike brews it once his Annex is running, from a Partial Lifeblood Vial and four Enriched Goop.
  One flask eats a plain alloy block, pane or door; an enriched one takes two. Nothing drops.
- **Demolition Charge**: arm it and everyone within ninety-six blocks is told. Twenty seconds later it blows and
  takes every company block within four blocks with it. Inside a Harmony field it fizzles.

<RecipeFor id="middlemanagement:demolition_charge" />

</Unlock>
