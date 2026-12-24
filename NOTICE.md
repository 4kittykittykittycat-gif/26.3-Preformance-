# Third-party notices

This is Eaglercraft Online's version of [Incari Client](https://github.com/incari-client/incari-client), changed in
December 2026: its modules, chat, cosmetics, replays and menus are gone, its names in the code are `eaglercraft`,
and Eaglercraft Online's Realms, Regions, accounts and Chromium tag are added.

Incari Client's own code is licensed under the GNU GPL version 3 or later, with the additional
permission in [`LICENSE-EXCEPTION.txt`](LICENSE-EXCEPTION.txt). That permission covers only
Incari's code. Everything below keeps its own licence.

Minecraft is a trademark of Mojang Studios. Incari is not affiliated with or endorsed by Mojang or
Microsoft. This repository contains no Minecraft code or assets: the build tool downloads the game
from Mojang on your machine.

## In this repository

| What | Where | Licence |
| --- | --- | --- |
| Fixes to [TeaVM](https://github.com/konsoletyper/teavm) 0.17.0, © Alexey Andreev and contributors: TeaVM's own source files with Incari's changes, original headers kept | `tools/teavm-patches/src/main/java/org/teavm/` | Apache-2.0 |
| The Gradle wrapper | `gradlew`, `gradlew.bat`, `gradle/wrapper/` | Apache-2.0 |

## In a build

A build (`./eaglercraft build`) also contains, fetched at build time:

| What | Licence |
| --- | --- |
| [ViaVersion](https://github.com/ViaVersion/ViaVersion) and [ViaBackwards](https://github.com/ViaVersion/ViaBackwards), unmodified | GPL-3.0 |
| [TeaVM](https://github.com/konsoletyper/teavm)'s runtime and class library | Apache-2.0 |
| [ThreeTen Backport](https://github.com/ThreeTen/threetenbp) | BSD-3-Clause |
| [Bouncy Castle](https://www.bouncycastle.org/) (`bcprov`, `bcutil`, `bctls`), unmodified: sign-in's TLS and the browser build's crypto (ADR 0070) | MIT |
| [JZlib](https://github.com/ymnk/jzlib) | BSD-3-Clause |
| Minecraft: Java Edition and the libraries Mojang ships with it, from your own download | Mojang's terms and each library's own |

ViaVersion and ViaBackwards carry no exception for combining them with Minecraft, so a build that
contains them has an open licensing question ([ADR 0002](docs/adr/0002-license-gpl3-with-minecraft-exception.md)).
That is one reason the project distributes no builds, and why
[`docs/self-hosting.md`](docs/self-hosting.md) asks you never to share one.

The client lists these under Credits & Attribution (the copyright line on the title screen).

Development tools (Vineflower, Error Prone, NullAway, ESLint, Prettier, TypeScript and the other
Gradle and npm dependencies) are used to build and check the code and aren't part of a build.
