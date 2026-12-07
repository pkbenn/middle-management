# Middle Management

A NeoForge mod for Minecraft 1.21.1. Rare, endless office towers appear in the world, and they are hiring. Take the
interview, get a desk, work through daily assignments and twelve promotions, earn credits to spend in the company
store, and slowly find out who you are really working for.

## Download

Get the latest jar from the [Releases page](../../releases/latest). No GitHub
account needed.

## Requirements

- Minecraft 1.21.1
- NeoForge 21.1.200 or newer (All the Mods 10 works)
- Java 21
- Optional: GuideME, for the in-game Employee Handbook (it ships in All the Mods 10)

## Install

1. Download `middlemanagement-<version>.jar` from the latest release.
2. Put it in the `mods` folder of your game instance.
3. On a server, put it in the server's `mods` folder too. Every player needs the same jar.

Server owners: see [SERVER_GUIDE.md](SERVER_GUIDE.md) for settings, and [COMMANDS.md](COMMANDS.md) for every command.

## Wiki

Everything in the mod, with recipes: https://claude.ai/artifact/Ts9mjrcMW3Xc9rQsVEwL3X

## For developers

You need JDK 21. `./gradlew build` puts the jar in `build/libs/`, `./gradlew runClient` starts the game with the
mod, and `./gradlew runGameTestServer` runs the game tests. Publishing a GitHub release tagged `v<mod_version>` (from
`gradle.properties`) builds, tests and attaches the jar to it.

This mod was vibe coded with Claude.
