# replay: Replay

Records what you play and lets you watch it again from any angle, as the Replay Mod does
(ADR 0078). While it's on, each world you join is recorded from the moment you're in until you
leave, and a red "REC" shows in the corner. Watch from **Replays** on the title screen or the pause
menu: you fly around as a spectator, through walls. Left-click a player to see what they saw, and
sneak to come back out.

| Setting | Kind | Default |
| --- | --- | --- |
| Record servers | on/off | On: servers, Via servers, LAN and shared worlds |
| Record singleplayer | on/off | Off |
| Jump by (seconds) | 1-60 | 10 |
| Play/pause key | key | K |
| Back key, Forward key | key | Left, Right |
| Faster key, Slower key | key | Up, Down: 0.25x, 0.5x, 1x, 2x, 4x |
| Timeline key | key | B: a bar to click or drag to jump, and buttons |
| Saved replays | button | Opens the list: watch, save (download) or delete |

| HUD element | Shows |
| --- | --- |
| Recording light | "REC 1:23" while recording |
| Timeline | Time, length, speed and a progress bar while watching |

- Files are `replays/<date> <world>.ireplay` in the game folder. A recording cut off (the game
  closed) still plays up to a few seconds before the end. A replay plays only in the game version
  that recorded it.
- Paused, or with the pause menu open, the world stands still and the camera still flies. Jumping
  back plays the replay again from the start, quickly, behind a loading screen.
- Not in a replay: your own footsteps and attack sounds, block-breaking cracks, and server
  resource packs. Nothing about your health, inventory or screens is recorded.

```sh
./gradlew :features:replay:check
./gradlew :app-desktop:smokeReplay   # records singleplayer, watches it back
```
