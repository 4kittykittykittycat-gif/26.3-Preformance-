# clearfog: Clear Fog

No fog in water, lava and powder snow, for you only: you see as far as the render distance, as
clear-water resource packs show it. Those packs change the game's shaders, which the browser build
can't run (ADR 0007), so this module is how to get their view there. Blindness and darkness keep
their fog.

| Setting | Kind | Default |
| --- | --- | --- |
| Water | on/off | on |
| Lava | on/off | on |
| Powder snow | on/off | on |

```sh
./gradlew :features:clearfog:check
```
