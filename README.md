# Chromium 26.3

made by maz_35

Minecraft: Java Edition 26.3 in the browser, stripped down to the parts that make it run fast. No
modules, no mod menu, no accounts, no cosmetics, no custom look: what you see is vanilla Minecraft.
Underneath, all of the performance work stays on, all the time.

This repository has **no Minecraft code or assets**. The build tool downloads the official game from
Mojang, decompiles it on your machine and applies the patches. You need to own Minecraft: Java
Edition to play.

## What's kept

- **Performance work, always on:** terrain meshed in Web Workers and drawn in a few batched calls,
  instanced entities, items and particles, allocation-free vertex paths, radix-sorted translucency,
  occlusion updates spread over frames, a trimmed memory footprint, device-tier caps on atlases,
  particles and heaps, models loaded after the title screen, faster world generation, and the
  Potato graphics preset as the default.
- **Singleplayer in the browser:** the game's server runs in a Web Worker, and worlds are saved in
  the browser's storage.
- **Multiplayer:** Eaglercraft servers over WebSocket (with their skins), any server from 1.8 up
  through ViaVersion (1.8 combat and movement on 1.8 servers), Wisp proxies and Microsoft sign-in
  for online-mode servers.

## Two pages

| Page | Build |
| --- | --- |
| `index.html` | The Java build, compiled to WebAssembly with TeaVM. It runs Fast (JSPI) where the browser has it and Compatible elsewhere, with no choice to make. |
| `rust.html` | The Rust build: [Horizon](https://github.com/nobuildersnotools/horizon-web), the game rewritten in Rust, drawn with WebGPU. |

Both go straight into the game.

## Don't share builds

Every build contains Minecraft's code and files. Build it yourself and keep it for your own use.

## Getting started

You need JDK 25 or newer, git, Node 24 or newer, and network access to Mojang's download servers and
Maven Central. Compiling the browser build needs about 20 GB of free memory.

```sh
./chromium setup                    # download 26.3, decompile it, apply the patches into work/client
npm ci                            # the TypeScript tooling

./chromium assets                   # once: the game's sounds and languages (~480 MB)
./gradlew :app-desktop:run        # play on the desktop runtime, for debugging

./gradlew :app-web:teavm          # compile the browser build
./gradlew :app-web:serve          # serve it on http://localhost:8080/

./chromium build                    # every build as one folder for your own web server
```

The `Strip` workflow (`.github/workflows/strip.yml`) does the patch work on GitHub's runners:
it applies the patches to a fresh decompile, writes `patches/` back and runs the checks.

## License

GNU GPL version 3 or later, with an additional permission for combining it with Minecraft (see
[`LICENSE`](LICENSE) and [`LICENSE-EXCEPTION.txt`](LICENSE-EXCEPTION.txt)). Based on the Chromium
Client source. Third-party fonts, code and libraries keep their own licences
([`NOTICE.md`](NOTICE.md)). Minecraft is a trademark of Mojang Studios; this project isn't
affiliated with or endorsed by Mojang or Microsoft.
