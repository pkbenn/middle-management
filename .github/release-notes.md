## What's new in 0.9.3: rush jobs, a keycard slot, and no more patrol lag

- **Ornithopter patrols are gone.** They could pile up around towers and lag the area. Old patrols in your world delete themselves (and their crews) the first time they load. Company ornithopters now fly the same tower-to-tower routes as the cargo ships instead, landing on the dock pads. Your own ornithopter is unchanged.
- **Rush jobs.** About one board task in three is a rush job, marked with its time limit (5 to 30 real minutes, about 12 for 64 items). The clock starts when you accept it and only runs while you're online. Finish on time for +50% pay. Miss it and the job is taken back.
- **Task tracker:** shows each rush job's countdown and "New tasks in m:ss" until the board refreshes. It now sits under the JJK sorcerer HUD when there is one (top-left otherwise). Players can move it to the bottom-left in `config/middlemanagement-client.toml`.
- **Paperwork is a challenge now:** form codes are about 40 characters, and you have 20 seconds to type them. Run out and the form is pulled. Open it again for another go.
- **Read your mail.** New memos (promotions, the board, Dr. Pike) must be read to the last line before you can take new tasks or directives. The inbox shows "(N NEW)". Mail already in someone's inbox before this update counts as read.
- **"Are you sure?"** before dropping a task.
- **Keycard slot:** the keycard has its own Curios slot. It opens doors, readers, pads and cabinets from there, it's raised at the lobby terminal there, and it stays put when you die.
- **Vehicles pocket themselves:** step off your own vehicle with nobody else aboard and it goes back into your inventory (at your feet if you're full).
- **Lost Interns give directions:** they now tell you roughly where the nearest branch is. It's within 350 blocks of the spot they name, so you're searching a 700 by 700 block square.
- **Guards leave JJK curses alone** (the server add-on makes curses leave guards and villagers alone in return).
- Keycard reader and Company Door beeps are half as loud.

## Is it safe on an existing world?

Yes. Back up first, as always. Levels, credits, desks, towers and tasks carry over. Old ornithopter patrols vanish on their own. Tasks already on boards or in progress have no rush timer. Paperwork codes already issued stay short.

Server owners: also run `/gamerule mobExplosionDropDecay false` once if you want creeper blasts to drop every block they break.

Full guide: [Middle Management wiki](https://claude.ai/artifact/Ts9mjrcMW3Xc9rQsVEwL3X)

_This mod was vibe coded with Claude._
