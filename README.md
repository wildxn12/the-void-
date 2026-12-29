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
- Press **K** in game (change it in Options > Controls > THE VOID). ESC closes.
- ENTER THE VOID darkens your skin; the Darkness slider sets how much. Press again to leave.
- SKIN COLOR: pick a swatch or RGB, set Intensity, or RESET. The preview shows if the window is wide enough.
- SETTINGS: HUD indicator, share your colors, see others' colors.

## Behavior to know
- Color applies to the whole skin texture, including hair and clothes. Both layers keep their detail.
- On your screen it works on any server. Others see your colors only if the server AND their client have the mod.
- Capes are unchanged. Your head icon in the player list is recolored too.
- Mods that replace player rendering or skins may override it.

## Test checklist
K opens once when held / Steve and Alex skins / hat and jacket layers / first-person arm /
Void on then off restores your color / Reset / relog keeps settings / vanilla server join / two modded players.
