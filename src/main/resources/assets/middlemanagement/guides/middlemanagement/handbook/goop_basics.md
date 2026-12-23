---
navigation:
  title: "Goop Basics"
  icon: middlemanagement:company_goop
  parent: goop.md
  position: 0
item_ids:
  - middlemanagement:company_goop
  - middlemanagement:goop_block
  - middlemanagement:goop_blob
---

# Goop Basics

<Unlock when="hired">

<Row>
  <ItemImage id="middlemanagement:company_goop" scale="2" />
  <BlockImage id="middlemanagement:goop_block" scale="2" />
  <ItemImage id="middlemanagement:goop_blob" scale="2" />
</Row>

* Goop fills you up like a baked potato.
* Nine make a **Goop Block**, which behaves like honey: sticky, slow and soft to land on.
* Creatures standing on Goop Blocks are gently digested into **Goop Blobs**. A hopper underneath collects them. Bigger
  creatures make more. Players are never digested.
* **Anything that dies on a Goop Block leaves only goop**, whoever lands the last hit. Its drops and experience are
  gone, bosses included. The goop doesn't hurt a boss, but it keeps what's left of one. Fight what you want to loot
  somewhere else.
* Blobs combine back into goop.

There's no cheap way to make goop from scratch. That's what makes it valuable.

## How much a farm pays

| Block | First four stacks (256 goop) an hour | After that |
| --- | --- | --- |
| Goop Block | Pays in full | **Full.** You'll hear it. It still digests, but pays only as it settles |
| Enriched Goop Block, with power | Pays in full | Pays in full, for 2,000 FE a goop |
| Enriched Goop Block, no power | Pays in full | Pays half |

* The hour's allowance is counted for each block on its own, so more blocks under the same farm means more goop.
* Creatures pay the same on every kind of block. Bosses always pay in full, and never use power.
* Breaking a block and putting it back starts its hour again.
* A Facilities employee within 48 blocks raises the allowance by a quarter.

## Powering a farm

* **Cable:** touch any power cable or generator to any side of an Enriched Goop Block. Plain Goop Blocks don't take power.
* **One is enough:** a block with power feeds every Enriched Goop Block within 16 blocks. It doesn't pass from block to
  block, so a farm wider than that needs another cable.
* **Storage:** each block holds 1,000,000 FE, enough for 500 goop. The charge is lost if the block is broken or the server
  restarts, and the cable fills it again.
* **How much:** a farm making 1,000 goop an hour past its allowance uses about 28 FE a tick. One making 10,000 uses about 280.
* **If it runs out:** the farm keeps going at half pay for the rest. If you're within 48 blocks you'll get a message, once an
  hour at most.

<RecipeFor id="middlemanagement:goop_block" />
<RecipesFor id="middlemanagement:company_goop" />

</Unlock>
