# motionblur: Motion Blur

Blurs the world as you turn and move, for you only: each frame is mixed with the ones before it.
The HUD and menus stay sharp. The trail lasts as long at any frame rate. It costs one full-screen
pass and one copy a frame, so on a slow Chromebook expect a few frames a second less.

| Setting | Kind | Default |
| --- | --- | --- |
| Strength | 10-90% | 50%: how much of the last frame stays |

```sh
./gradlew :features:motionblur:check
```
