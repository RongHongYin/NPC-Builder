# NPC Builder (NeoForge)

Minimal fake-player (AFK) helper: spawns a real `ServerPlayer` with a dummy network connection.

## Requirements

- **Java 21**
- **Gradle 8.8+** (or import into IntelliJ IDEA / use NeoForge MDK Gradle wrapper)

> Build-time and runtime are different here:
> - `neo_version` is only the compile dependency and must exist in Maven.
> - `neo_version_range` is the runtime compatibility declaration used by `neoforge.mods.toml`.
> This project compiles on `21.11.42` but declares compatibility with `21.11.x` (`[21.11.0,)`).

## Commands (permission level 2 / OP)

- `/fakeplayer spawn <name> [gamemode]`: spawn at your position + rotation, optionally set mode
- `/fakeplayer spawn <name> <x> <y> <z> [gamemode]`: spawn at coordinates, optionally set mode
- `/fakeplayer kill <name>`: remove a fake player spawned by this mod
- `/fakeplayer list`: list tracked fake players

## Name rules (simple/offline UUID)

Names must match `^[A-Za-z0-9_]+$` and be at most `SharedConstants.MAX_PLAYER_NAME_LENGTH` (16 in vanilla).

## Notes

- Fakes are **not persisted** across restarts (by design).
- This is **not** a full Carpet `/player` clone; it only covers spawning for AFK presence.
