# The Void (Minecraft 1.20.1, Forge 47.x)

**Status: not yet compiled or tested in game.**

## Build the JAR
Option A, on your PC
1. Install JDK 17 (Eclipse Temurin 17) and make it your JAVA_HOME.
2. Unzip the project and open a terminal in the folder.
3. Windows: `gradlew.bat build`   macOS/Linux: `sh gradlew build`
4. The first build downloads Minecraft and Forge and can take a while.
5. Your mod is `build/libs/thevoid-1.20.1.jar`.

Option B, on GitHub (nothing to install)
1. Create a repository and upload the contents of this folder, including `.github`.
   If `.github` was skipped, add `.github/workflows/build.yml` with "Add file > Create new file".
2. Open Actions > Build mod > Run workflow.
3. Download the `thevoid-jar` artifact from the finished run and unzip it.

## Install
1. Install Forge 47.x for Minecraft 1.20.1.
2. Put `thevoid-1.20.1.jar` in the `mods` folder (Windows: `%appdata%\.minecraft\mods`).
3. Start the Forge 1.20.1 profile.

## Use
- **L**: transform into THE VOID or back (fades over the set duration). **K**: menu.
  Both keys can be changed in Options > Controls > THE VOID.
- L is also vanilla's Advancements key. While both use L, only the transformation runs;
  open Advancements from the Esc menu, or rebind either key.
- ENTER / LEAVE THE VOID in the menu does the same as L.
- VOID POWER: duration (1-10 s), aura, particles, purple energy, sound, screen effects.
- SKIN COLOR and SETTINGS work as before. Void mode is pure black (#000000) and overrides the color.

## Cosmic skills (press once to preview, again to confirm)
| Key | Skill | What it does | Cooldown |
|---|---|---|---|
| R | Cosmic Burst | shockwave, throws mobs away, spherical hole | 12 s |
| G | Black Hole | pulls mobs up into a black hole, bowl crater | 35 s |
| V | Domain: Annihilation | 30 s dome, meteors of cubes, radius 64 | 180 s |
| Z | Void Meteor Rain | 12 meteors, many small craters | 25 s |
| X | Annihilation Ray | beam where you look, carves a 48 block tunnel | 15 s |
| C | Oblivion | mobs dissolve into cubes (needs Mob damage ON; no drops) | 45 s |

Oblivion skips players, villagers, pets, named mobs, the Ender Dragon, Wither and Warden.
K opens a radial menu. X and C are also vanilla's hotbar save/load keys in Creative; rebind if needed.
Shader packs may change how the 3D effects look.

**Back up your world first. Destroyed blocks drop nothing and cannot be undone.**

Terrain destruction and mob damage are OFF until the owner (single-player host, or op level 4) enables them,
in COSMIC SKILLS or with commands:
`/thevoid terrain on|off`, `mobdamage on|off`, `strength 1-5`, `radius 1-128`, `pertick 10-2000`,
`allow <player>`, `revoke <player>`, `protect add|remove <block id>`, `stop`.

- Never removed: bedrock, command/structure blocks, barriers, portals, reinforced deepslate,
  fluids, and any block with stored data (chests, furnaces, signs, spawners).
- Spawn protection, world border, adventure mode and Forge break events are respected.
  A claim mod that does not use Forge break events may not be detected: test before relying on it.
- No neighbor updates: some torches, sand or water can stay floating until something updates them.
- At 300 blocks/tick a full Domain may end before every block in range is processed.
- Cooldowns reset when the server restarts.

## Behavior to know
- Only the skin turns black. Armor, held items, capes and elytra keep their look.
- The hurt flash, fog or a shader pack can tint the black.
- Effects use vanilla particles and sounds and are hidden for invisible or spectating players.
  The game's Particles video setting also limits them.
- Others see your transformation only if the server AND their client have this version.
  Update the server and all players together.

## Test checklist
Steve and Alex: all parts and second layers black / first-person arm / L fades ~3 s both ways /
L pressed repeatedly mid-fade / relog while Void / color restored afterwards / trail in third person /
K menu and VOID POWER sliders / Oculus with and without a shader pack / two modded players.
