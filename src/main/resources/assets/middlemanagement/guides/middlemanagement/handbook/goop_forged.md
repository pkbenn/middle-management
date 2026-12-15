---
navigation:
  title: "Goop-Forged Gear"
  icon: middlemanagement:goop_forged_pickaxe
  parent: attire.md
  position: 2
item_ids:
  - middlemanagement:goop_forged_pickaxe
  - middlemanagement:goop_forged_axe
  - middlemanagement:goop_forged_shovel
  - middlemanagement:goop_forged_sword
  - middlemanagement:energy_siphon
  - middlemanagement:severance_pulse
---

# Goop-Forged Gear

<Unlock when="item:company_alloy">

<Row>
  <ItemImage id="middlemanagement:goop_forged_pickaxe" scale="2" />
  <ItemImage id="middlemanagement:goop_forged_axe" scale="2" />
  <ItemImage id="middlemanagement:goop_forged_shovel" scale="2" />
  <ItemImage id="middlemanagement:goop_forged_sword" scale="2" />
</Row>

R&D's answer to netherite. Each tool is an upgrade at a smithing table: the netherite tool, a **Block of Enriched Goop**
as the template and a **Block of Company Alloy** as the addition. Enchantments carry over. They outlast netherite, dig
faster and hit harder, and they don't burn.

* **Pickaxe:** mines 3 x 3. Ores sometimes give up a little goop, now and then Enriched Goop.
* **Shovel:** digs 3 x 3.
* **Axe:** brings the whole tree down, up to 96 logs.
* **Sword:** dissolves armor. Every hit wears each armor piece down and adds goop damage that armor and Protection
  don't stop, so even armor that can't break won't save its owner.

Sneak to use any of them one block at a time.

## Energy Siphon

<ItemImage id="middlemanagement:energy_siphon" scale="2" />

A pocket vacuum for power. Hold use while pointing at someone up to 12 blocks away and it pulls the power out of
everything they carry and wear: batteries, powered suits, Synergy charge. Point it at a battery or a powered block and
it empties that instead, which is how you starve a shield or a force field. It holds 10 million FE. Sneak-use on a
block to pour it back out. Other employees can only be drained where the server allows fighting.

## Severance Pulse

<BlockImage id="middlemanagement:severance_pulse" scale="2" />

A one-use EMP. Right-click it or give it a redstone signal and it counts down five seconds. Then everything within 16
blocks loses its power: batteries and machines that let power out, everything anyone carries or wears, and every
Synergy Suit, which stays offline for 30 seconds even on credit billing. Anyone flying comes down, gently. It doesn't
check whose side you're on.

**Power:** none of these need any. The Siphon is charged by what it steals, and the Pulse brings its own.

<RecipeFor id="middlemanagement:goop_forged_pickaxe" />
<RecipeFor id="middlemanagement:energy_siphon" />
<RecipeFor id="middlemanagement:severance_pulse" />

</Unlock>
