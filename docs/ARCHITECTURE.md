# Architecture and research (checked 2026-12-30)

## Layers
- `core/`: plain Java, no Minecraft imports, SI units, testable in seconds.
- `forge/`: adapters only (blocks, items, commands, later networking and rendering).

## Technology decisions
| Candidate | Finding | Decision |
|---|---|---|
| Valkyrien Skies 2 | Forge 1.20.1 releases exist (2.4.11); Apache-2.0 per a third-party listing, verify in its repo | Prototype as the moving-structure and collision backend |
| Voxy | All Rights Reserved, Fabric-first; 1.20.1 Forge needs a translation layer | Do not depend on it |
| Distant Horizons | LGPL, has a 1.20.1 Forge build | Possible optional companion, untested |
| Jolt | Would need natives and custom collision/entity integration | Not pursued while VS2 is viable |

## Design choices
- Orbits are analytic (universal variables), so time warp is cheap and does not drift.
- Ships live in a body-centred double-precision frame, separate from block coordinates.
  The Minecraft world only needs to hold the ship interior and the local terrain.
- Planets are not one-to-one block spheres: a local terrain patch per landing region,
  plus a rendered sphere from orbit.
- Server authoritative: core state should be ticked on the logical server only.

## Main risks, in order
1. VS2 integration: who owns ship physics. VS2 has its own solver; core/flight must drive it
   through forces, not overwrite its transforms. Prototype this before any ship content.
2. Surface-to-orbit handoff (dimension change with a VS2 ship and riding players).
3. Planet rendering alongside shader mods.
4. Room simulation cost: scan on block change, cache rooms, tick gases at 1 Hz.
5. Walking and microgravity inside moving ships.

## Known simplifications
Two-body gravity only, circular coplanar transfers, isothermal atmospheres, no planetary
rotation in drag, orifice gas flow without choking, approximate radiation shielding law.
