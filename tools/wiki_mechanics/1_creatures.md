---
title: Creatures and enemies
summary: Every mob the mod adds, what it does, its numbers and what it drops.
---

Everything the mod puts in the world that moves. Health is in half-hearts (20 = ten hearts), like the game's own
numbers.

## At a glance

| Creature | Where | Fights you? | Health | Drops |
|---|---|---|---|---|
| Company Guard | Towers, guard posts, partner villages | Only if you hurt an employee | 30 to 60 | Nothing |
| Company Employee | Out in the world near towers | Only if hit | 30 | 5 XP |
| Coworker | Floor 1 desks, 8:30 AM to 5 PM | Never, and can't be hurt | 20 | Nothing |
| Dr. Pike | The cafeteria, then the R&D Annex lab | Never | 20 | Nothing |
| Auditor | Reception, during a surprise audit | Never, and can't be hurt | 20 | Nothing |
| Living Goop | Goop grass, from Level 8 | Only if hit | Like a slime | 0 to 1 goop blob (small ones) |
| Goop Cow, Pig, Sheep, Chicken | Goop lawns, from Level 8 | Never | As the animal | 1 to 3 goop blobs |
| Goop Drifter | Over goop land at night | Never | 4 | 0 to 1 goop blob |
| Goopified Zombie, Skeleton, Spider, Creeper, Enderman | Goop grass, from Level 8; the final fight | Only if hit (Herobrine's: yes) | 20 to 40 | 0 to 2 goop blobs (Herobrine's: nothing) |
| The Founder | Goop grass at night, during the takeover | Never, and can't be hurt | 20 | Nothing |
| Brian (Herobrine) | The goop pyramid | Yes | 1,000 | See below |

## Company staff

**Company Guard.** Guards stand posts at their tower and stay within 48 blocks of it (`guards.protectionRadius`). They
shoot hostile mobs that come near, and anyone who hurts an employee, players included unless the server turns that off.
Their gear improves with the branch: a suit and crossbow at first, then Security Uniform (Level 3), Riot Gear (Level 5)
and Asset Protection (Level 8). Health goes 30, 40, 50, 60 with it. They fire a bolt every half second for 30%, 50%,
75% and then 100% of 17 damage. Bolts fly straight, ignore armor and the half-second of protection after a hit, and pass
through other staff, so three guards together drop a Warden in about five seconds. Goop blocks never digest them. During
the takeover they also shoot animals in range, but never tamed, leashed or name-tagged ones.

**Company Employee.** Field staff. Once a minute, each player within 1,000 blocks of a tower has a 20% chance of one
turning up 24 to 48 blocks away, never more than 2 near anyone, and never after dark. From 9 to 5 they're busy. After 5
they trade for goop, and they'll point you to their branch. They have 30 health, light armor and hit for 5. They never
start a fight, but nearby colleagues join in if you hit one, and none of them will trade with you for the rest of the
shift. After a day and a half they go home in a puff of purple when nobody's watching. After dark they head for company
property (see Office life).

**Coworker.** Each tower has its own roster of 8 named coworkers. They arrive at 8:30, stand at the spare floor 1 desks,
eat lunch in the cafeteria from noon to 1, and leave at 5. They remember you: how often you've talked, goop you gave
them, packages you delivered and whether you hit them. They can't be hurt. They also don't stay. See Office life.

**Dr. Pike** runs the prototype program from the cafeteria, and moves into the R&D Annex's top-floor lab once it's built.
He doesn't move about.

**Auditor.** Turns up at reception for a surprise audit and stays five minutes. Three questions each, drawn from handbook
pages you've unlocked. Can't be hurt or pushed.

## Goop creatures

**Living Goop.** The goop grass getting up. It behaves like a slime: it hops, splits when killed, and the small ones are
harmless. It appears once goop grass is spreading (Level 8): every 5 seconds each player has a 1 in 3 chance of one
rising on goop grass 16 to 40 blocks away, until there are 4 within 48 blocks of them (`takeover.livingGoopPerPlayer`).
Two in three are medium, one in three large. It leaves players alone until one hits it. Then it, and every living goop
within 16 blocks, goes after that player for 30 seconds. It hunts monsters that are hostile by default (witches, cave
spiders, slimes, pillagers and the like), and never touches passive or neutral mobs, villagers, staff, golems, pets or
named or leashed animals. It keeps rising after the ending: the grass stops growing, but it doesn't
stop being alive. A World Seed is the cure.

**Breach goop.** In a containment breach, 3 to 5 small living goop get loose on one floor (on the annex's lower floors
once it's built). Clear them in 3 minutes. Any left slip into the vents and leave Goop Residue behind.

**Goop animals.** Once goop grass is spreading, a cow, pig, sheep or chicken that stands on goop grass for about 16
seconds (near a player) turns into its goop version on the spot, and the lawn grows where it turned by about half its
health in blocks. Babies don't turn, and none turn where 8 goop animals are already within 32 blocks; the grass leaves
those alone rather than eat them. Small herds also turn up on goop lawns: every 10 seconds, a 1 in 8 chance per player,
24 to 48 blocks away, until 6 are around. They can't breed, be milked, sheared or ridden, and ignore everyone. About every
30 seconds a grazing one turns a patch of plain grass next to goop grass into goop grass, but never past where the goop
is allowed to reach yet. Their deaths don't feed the lawn, and the lawn doesn't bite them.

**Goopified monsters.** Once goop grass is spreading, a zombie, husk, skeleton, stray, spider, creeper or enderman that
stands on goop grass for about 16 seconds (near a player) turns goopified on the spot: the same monster under a coat of
white goop with a faint blue light in its eyes. Goop flecks rise off it while it soaks up the goop; stepping off lets it
wear off at the same rate. The lawn grows where it turned, by about half its health in blocks (a zombie turns about 10).
It keeps its armor and weapon, and an enderman drops whatever block it was carrying. Goop *blocks* never count, so goop
block mob farms work exactly as before. Babies and name-tagged mobs never turn, and none turn where 8 goopified are
already within 32 blocks: those get bitten like any other hostile monster.

- They leave you alone until you hit one. Then it and every goopified mob within 16 blocks go after you for 30 seconds.
- They never touch a block: zombies don't break doors, endermen don't pick anything up, and a goopified creeper's burst
  hurts whoever it was after but breaks nothing (and spares villagers, staff and pets). It seeds a little goop grass instead.
- No daylight burning. Skeletons keep their bow, spiders don't give up a fight in daylight, and staring at a goopified
  enderman is fine.
- Like goop animals, they graze goop grass onto plain grass beside it, never past where the goop may reach yet. Their
  deaths don't feed the lawn, guards ignore them, goop grass doesn't bite them and goop blocks don't digest them.
- Health: zombie and skeleton 24, spider and creeper 20, enderman 40. They drop 0 to 2 goop blobs when a player kills
  them, plus a little XP. `takeover.goopifiedMobs = false` turns turning off.
- Until 0.7.2 they rose from monsters that *died* on goop grass (2 in 5). Standing on it is what does it now.

**Goop Drifter.** Small floating jellies, 4 health, harmless to you. At night each player has a 1 in 4 chance every 10
seconds of a flock of 3 to 5 rising out of the goop nearby, up to 8 around. They drift together, roost in Goop Husk
trees and sink back into the goop at sunrise. Nothing hunts them.

They carry the infection. After about 30 seconds of drifting, now and then (about once every 20 seconds) a drifter sets
off for plain ground within 12 blocks that's no more than 4 blocks from goop grass, flies there and sinks into it: that
block and up to four beside it turn to goop grass, and the drifter is gone. The result is a speckle of new patches just
past the lawn's edge that soon join up. They only seed where infection may reach yet (see Goop grass). Swatting them and
breaking nests is how you slow it down.

**Goop Nest (a block).** One in three rotted trees grows a nest where its crown was. After dark, while the goop is
spreading, it lets out drifters (about one a minute), up to 4 within 16 blocks. Breaking one gives a Goop Specimen and angers every living goop within 16 blocks.

<!-- gate: Show the late game (big spoilers) -->

## The late game

**The Founder.** At night, inside the takeover, a figure sometimes stands on the goop grass behind you: about once a
night for someone who stays out in it, never more than once every 10 minutes for the same player. It doesn't move, fight
or take damage, and it's gone the moment you look straight at it for a second, walk toward it, or swing at it.
`takeover.founderSightings` turns it off.

**Herobrine's goopified.** Every 30 seconds Brian raises two goopified monsters at his feet, up to 6 of his at once:
zombies, skeletons and spiders, with creepers and endermen joining in the second phase. Unlike the ones on the lawns,
his go straight for the fighters. Their arrows and bursts can't hurt him, a creeper's burst still breaks no blocks, and
they drop nothing. When he leaves or dies, they go with him.

**Brian, who is Herobrine.** Called up with a Pink Slip on the goop pyramid's crown. He fights everyone in a 64 by 64
arena around the pyramid until he dies or nobody's left standing in it, and goop grass spreads where he walks.

- **Health and toughness.** 1,000 health and 10 armor, and he regrows 3 health a second. Each extra player at the
  start (up to 8) makes every hit count 25% less, and makes his shell and cores bigger.
- **Hit cap.** No single hit does more than 40, and each attacker lands at most one hit every half second, so one-shot
  weapons don't end the fight.
- **Goop Shell.** A second bar, hit first: 1,400, plus 450 per extra player. Four Goop Cores float over the arena (250
  health, plus 75 per extra player), and each one standing regrows the shell 35 a second. Only players can hurt a core,
  30 at most per hit. A broken shell stays down for 15 seconds. Break the cores first.
- **First phase attacks** (armor applies): goop bolt 3.5 (slows), a cone of goop pellets 2.5 each up close, a lobbed
  glob 4.5 that clears walls, a punch 5, a beam 7 (he roots himself for 2 seconds, the aim locks half a second before it fires, and it stops
  at the first block), a 3-second barrage of falling globs 3.5, and an 8-second undertow when nobody can fly and anyone
  high up drifts down slowly. Hide from him for 5 seconds and he appears next to you.
- **Second phase** (half health): four new cores and a full shell. Every hit ignores armor and protection enchantments
  but is small: bolts 2.5 (in threes), pellets 2, falling globs 2.5, and nothing more than 3 (a heart and a half), so
  nothing is a one-hit kill. Shields and blocks still stop it. He absorbs
  his goopified within 12 blocks every 15 seconds (healing 40 each), and lightning finds anyone under open sky.
- **Tuning (0.7.1).** After a playtest in top-tier armor, every attack does half what it did in 0.6 and 0.7, and the
  bigger shell, tougher cores and his regeneration make up for it. The aim is a fight well beyond Botania's Gaia Guardian
  and short of Draconic Evolution's Chaos Guardian.
- **Winning.** One Goop Shard drops per fight, and every fighter gets 5 Level 12 assignments' pay, every time. A
  fighter's first win adds a World Seed and 16 Enriched Goop Blocks. The first win on the server ends the takeover for
  good. Three shards and an Elder Worm Tooth build an Executive Goop Fusion Battery.

<!-- /gate -->
