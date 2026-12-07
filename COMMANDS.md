# Middle Management commands

Two kinds of command:

- **`/company`** works for every player.
- **`/middlemanagement`** is for operators only (permission level 2). On a single-player world, turn on
  "Allow Cheats" to use them.

`<player>` takes a name or a selector like `@s` (yourself) or `@p` (nearest player).

## For everyone

| Command | What it does |
| --- | --- |
| `/company waypoints` | Once you are hired: lists the company towers (your office marked), your transit pads and claimed villages in chat, and sends them to your map again. |

## Careers (operators)

| Command | What it does |
| --- | --- |
| `/middlemanagement career info <player>` | Shows the player's level, title, points, credits, tasks done, active tasks, banked directives and desk. |
| `/middlemanagement career hire <player>` | Hires the player at Level 1 without the interview. |
| `/middlemanagement career reset <player>` | Wipes the player's career back to unhired. Can't be undone. |
| `/middlemanagement career setlevel <player> <0-12>` | Sets the player's level. 0 means unhired. Setting 12 starts the ending if it is enabled in the server settings. |
| `/middlemanagement career addpoints <player> <1-1000>` | Adds promotion points, which can promote them. Hires the player first if needed. |
| `/middlemanagement career addcredits <player> <amount>` | Adds credits. A negative amount takes credits away (never below 0). |

## World (operators)

| Command | What it does |
| --- | --- |
| `/middlemanagement tower place` | Builds an office tower where you stand. Takes a few seconds. Handy if none spawned near your base. |
| `/middlemanagement transit on` | Company cargo ships fly between towers. |
| `/middlemanagement transit off` | Ships in the air head home and no new ones come. |
| `/middlemanagement transit status` | Says whether ship traffic is on or off. |
| `/middlemanagement values unpriced` | Writes `middlemanagement-unpriced.txt` listing every item with no company value, so you can price them in a data pack. |

## The ending (operators, spoilers)

| Command | What it does |
| --- | --- |
| `/middlemanagement takeover start` | Starts (or resumes) the Level 12 ending: goop grass spreading out from the towers. |
| `/middlemanagement takeover stop` | Pauses it. The goop grass stays where it is. |
| `/middlemanagement takeover status` | Says whether it is running or paused, how far it has spread, and who started it. |
| `/middlemanagement takeover undo` | Stops it and turns goop grass back into grass, a few chunks at a time around online players. Walk around the area to clean it all. |
| `/middlemanagement takeover founder` | Spawns a Founder sighting near you, for testing. |

## Quick test setup

In a creative world with cheats on:

```
/middlemanagement tower place
/middlemanagement career setlevel @s 4
/middlemanagement career addcredits @s 100000
/middlemanagement career info @s
```

Level 4 is where credits and the company store open up.

Server settings and data packs: see [SERVER_GUIDE.md](SERVER_GUIDE.md).
