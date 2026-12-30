# Status

## Tested (./test-core.sh, JDK 17)
Orbit propagation, Hohmann transfers, planet constants, 6DOF rigid body with fuel use, drag and
heating estimate, gas flow between rooms, airlock interlock and cycling, leak detection,
radiation dose, suit oxygen and limits, power load shedding and solar output.

## Written but never compiled or run
Everything in `forge/` and the Gradle build: analyzer item, `/exo` commands, recipe, CI workflow.

## Not started
Ship blocks and flight in game, VS2 integration, cockpit HUD, planet dimensions and terrain,
rendering, Jump Drive, microgravity, suits and oxygen in game, base machines, agriculture,
mining and industry, vehicles, drones, weather, communications, PDD, science journal,
audio, textures and models, networking.

## Next, in order
1. Get the CI build green and launch the client once.
2. Persistent room atmospheres in game (saved data, block-change invalidation, airlock blocks).
3. Suits, tanks and vacuum damage, then a Moon dimension with crater terrain.
4. VS2 flight prototype: one engine block applying core thrust and fuel use.
