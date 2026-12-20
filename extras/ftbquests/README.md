# Middle Management quest chapters (FTB Quests)

Two quest book chapters for packs that use FTB Quests, such as All the Mods 10:

- **Middle Management**: the mod's items and the basics of getting a job, with a little goop as a reward on each quest. It doesn't touch the story.
- **Middle Management: Achievements**: one quest per mod advancement, ticked off automatically when you earn it, with a reward to claim.

Regenerate both with `python3 tools/quests.py`. Quest ids are hashed from each quest's key, so regenerating keeps everyone's progress. The script refuses to run if an advancement has no reward set.

## Installing them in a pack

Copy both files from `chapters/` into `config/ftbquests/quests/chapters/`, with the game or server stopped. On a server, the server's copy is the one that counts: players get the quests when they join.

The text is written into the chapter files, so there are no language files to copy. The chapters sit outside the pack's chapter groups, at the top of the list. An operator can drag them into a group from the quest book's edit mode.
