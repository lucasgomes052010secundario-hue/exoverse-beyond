# Exoverse Beyond (0.1.0, foundation)

Minecraft 1.20.1, Forge 47.x, Java 17.

**State:** the simulation core is tested. The Forge layer has never been compiled or run.
This is not yet a playable space mod. See docs/STATUS.md.

## Test the core (JDK 17+ only)
    ./test-core.sh

## Build the mod
Push to GitHub and download the `exoverse-jar` artifact from the Actions tab, or with
Gradle 8.8 and JDK 17 installed run `gradle build` (jar in build/libs/).

## Install
Put the jar in the `mods` folder of a Forge 1.20.1 (47.3+) instance.

## In game
- Atmosphere Analyzer (Tools tab, or craft it): right-click to leak-check the room you are in.
- `/exo orbit <body> <altitude_km>`
- `/exo transfer <from> <to>`

No configuration options and no mod dependencies yet.
