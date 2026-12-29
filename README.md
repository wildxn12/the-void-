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
