# Middle Management quest chapter (FTB Quests)

A quest book chapter for packs that use FTB Quests, such as All the Mods 10. It covers the mod's items and the basics of getting a job. It doesn't touch the story.

Regenerate it with `python3 tools/quests.py`.

## Installing it in a pack

Do this with the game closed, in the pack's instance folder (the one with `mods/` and `config/` in it).

1. Copy `chapters/middle_management.snbt` into `config/ftbquests/quests/chapters/`.
2. Copy `lang/en_us/chapters/middle_management.snbt` into `config/ftbquests/quests/lang/en_us/chapters/`.
3. Open `config/ftbquests/quests/lang/en_us/chapter.snbt` and paste the line from `chapter_title_line.txt` just before the final `}`.
4. On a server, do steps 1 to 3 in the server's folder too, or the chapter only shows in single player.

The chapter sits outside the pack's chapter groups, at the top of the list. In game, an operator can drag it into a group from the quest book's edit mode.

If the chapter shows `quest.4D4D4D...title` instead of names, step 2 or 3 was missed.

Pack updates can replace `chapter.snbt`. If the chapter title disappears after an update, redo step 3.
