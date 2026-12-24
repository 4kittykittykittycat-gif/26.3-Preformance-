# Eaglercraft Online 26.3 WASM: progress and bugs

Branch `chromium-v1`. The build is encrypted (tools/ci/build-cert.txt). Not published anywhere: the okay of Incari, whose GPL client this is made from, is missing.
Statuses: **tested** (seen in the finished build), **only compiled**, **not done**.

## Bugs

| # | Status | What happens | Cause and fix | Checked in build |
|---|---|---|---|---|
| W-001 | tested | The font is thin and hard to read | Incari's own font was the default, at a GUI one step smaller than the game's "Auto". Now Minecraft's font and the game's own Auto size; the other fonts are still in the Theme Editor | 06ec004: menus, world, 854x480, 640x480, 320x240 |
| W-002 | tested | "UUID of added entity already exists" in the log, one mob per chunk, every time a chunk loads | TeaVM's stream reader (`TSimpleStreamSpliterator.tryAdvance`) says "here is one" once more after the last element, so the last mob in the list was made twice and the copy thrown away. No mob was lost. Any list read that way saw its last entry twice. Fixed in tools/teavm-patches | 06ec004: 0 lines in a new world (old build: 22 in the first minute). Old build, before and after opening the world again: cows 8/8, pigs 7/7, sheep 19/19, chickens 10/10, horses 4/4, chest minecarts 3/3 |
| W-003 | tested | "Done" covers Private and Public on the Realms screen | Placed at height / 4 + 144, which is above the middle on a big screen or small GUI. Now never higher than under the last button. A double click on "Close Realm" can't open a new realm | 06ec004: 854x480, 640x480, 320x240 |
| W-004 | tested | Multiplayer shows "Scanning for games on your local network" and logs an error | A browser can't scan. The row and the scan are gone | 06ec004 |
| W-005 | tested | "isn't banned" after unbanning somebody | The TeaVM of the 1.12.2 version answers false from `TreeSet.remove`. This version's TeaVM is newer and looks right; it now asks with `contains` first either way | d986b4a: ban, unban and join again, Rust guest |
| W-006 | tested | A new player gets a name with "Incari" in it | Names now come from the word list of our other versions | 06ec004 |
| W-007 | tested | "Internal Exception: java.lang.IllegalStateException: Protocol error" on every server with online mode | The login asks for the charset `ISO_8859_1`; TeaVM knew only `ISO-8859-1`. Fixed in tools/teavm-patches (`TCharset`) | d986b4a: Mojang's own 26.3 server with online mode, 10 of 10 |
| W-008 | tested | The Chromium tag is an empty box in chat and the tab list | Its two files were missing from the pack's list `files.txt` | d986b4a: chat, tab list, heads |
| W-009 | tested | A mistyped or offline address shows "Internal Exception: java.io.IOException: The Wisp proxy lost the connection" | Plain sentences now ("Couldn't reach the server. Check the address, or try again later.") | d986b4a: a mistyped and an offline address |
| W-010 | tested | Signed in with Java, you see Alex or Steve instead of your own skin | The own skin was only worn without a sign-in token | d986b4a: own skin in the world and in Edit Profile |
| W-011 | tested | The first start asks about the narrator, which the browser does not have | No longer asked | d986b4a: first start with new data |
| W-012 | tested | World list and chat dates are hours off (always GMT) | TeaVM's time zone detection is off by default; the browser now names its zone (`TTimeZone`, `DateTimeZoneProvider` in tools/teavm-patches) | b08b286: the world list shows the local time |
| W-013 | tested | A tab that crashes or is killed loses up to 5 minutes | Closing the tab saved already; now the world also saves every 45 s of real time (`WorkerServer`) | b08b286: browser killed 53 s after placing blocks, blocks, items and place all kept |
| W-014 | tested | "1 tries left" | "1 try left" (`RealmGate`) | 34557eb: Rust guest, wrong password twice, then the right one |
| W-015 | tested | "Incari Chat" in the chat box, the friends icon of the pause menu and two buttons in Settings lead to "Chat isn't available" | That service is not in our build. The buttons are gone; the friends icon opens Realms (`ChatMenu`) | f494672: no chat button; the icon is greyed out |
| W-016 | tested | A second tab opens the same world, and everything done in it is lost | It never saved (no world gets damaged), but the warning was gone after 12 seconds. Singleplayer now says to close the other tab; without any storage (private window) it warns before the world list (`PlatformNotices`) | f494672: second tab refused with the reason |
| W-017 | tested | A server's resource pack on `http://` never downloads | A page on https may not load it. It now comes through the region's relay (`RelayDownload`); `https://` packs still need a host that allows other sites | 34557eb: a pack on http:// loads after "Yes" |
| W-018 | tested | Storage full: chunks are not saved and nobody says so; "Saving world" stays for minutes | Every chunk that failed wrote three error reports. Now one line, the "Saving failed" notice, and the chunk is tried again with the next save (`WorkerServer.reportChunkSaveFailure`) | ca45356: the notice appears, leaving takes 15 s instead of 3 minutes, the world opens again |
| W-019 | tested | Sound goes on when the tab is in the background | Quiet while the tab is out of sight (`AudioJs`) | ca45356: sound stops and comes back |
| W-020 | tested | Chromium tag missing: chat formats like `name ➜ hi`, a colour on every letter, nicknames, singleplayer, and every game opened without a signed-in launcher account | The sender is the first player here in the line, by a clickable name or by its words, with all colours removed (`ChromiumTag.sender`, with tests). The own name always has the logo, in the colour the account server gave last; it shows over the head in F5, and the tab list opens in singleplayer | 445f48e: seven formats, three lines without a logo, tab list, F5, none in the inventory, realm: red, gray, pink |

## The base client is gone (2026-12-23, asked for by maz_35)
Gone: all modules and their settings, the module menu (Right Shift), profiler (F9), recorder (F8), emotes, cosmetics, chat, accounts, usage counts,
update notices, replays, the look with its fonts, the snowy loading page, Reconnect / Auto Reconnect / Details on the disconnect screen, the icon
row in the pause menu, the resource pack entry, the brand. The code, files, console lines, storage and download names are `eaglercraft` now.
The page shows the game's own red loading screen from the first picture, with one bar for the page's and the game's loading.
Kept because the GPL asks for it: `LICENSE.txt` beside the build and the last entry of Credits & Attribution > Open Source.
Saved worlds, settings, skins and sign-ins move from the old folder at the first start (`moveFolder` in storage-worker.js); a move that is cut off
goes on next time, and nothing is saved before it is complete. `app-desktop` (the old project's development app) was not carried over and does not compile.

| Checked in 445f48e (`boot.js` and `sw.js` are newer: see the commit after it) | Result |
|---|---|
| The old name in the build | only in LICENSE.txt and that one entry; 0 lines in the console |
| Old version, then this one, in the same browser | world, name and settings there; old folder and downloads gone |
| Right Shift, G, F8, F9 | nothing |
| Every settings page, all key binds, pause menu in a world and on a server | no gaps, nothing left over |
| Mouse tests M1 to M8, M10, M12, M13 | passed |
| Online-mode server | 10 of 10, chat both ways, leaving, kick reason |
| Realm, blocks placed, page reloaded | kept |
| Play test, 22.6 minutes: travel, settings pages, Nether, End, mobs, save and open again | 0 errors, 0 deaths, 0 lines with the old name |

## Common bugs, checked in b08b286 (26.3 WASM)
Keyboard: no key reaches the page (F1, F3, F5, Tab, Space, Backspace, arrows, /), copy and paste with the outside, accents and other
alphabets, sprinting with double W: passed. Worlds: killed browser, export (Edit World, Open World Folder and Make Backup), import (drop
the zip on the world list), delete, damaged and empty level.dat: passed. Lost graphics: message, world saved, Reload works: passed.
Broken resource packs: ignored, passed. Look: chest, ender chest, shulker box, heads, painting, item frame, armor stand, charged creeper,
glowing outline, torch light at night, rain, portals: passed. Sound with test tones: clean, sliders right and kept: passed.
In f494672: two tabs, tab completion, trading, book, lingering potion, fireball, boat, TNT, water, crops, kick reason, a server that dies,
mouse free on the next screen, 320x240 to 1366x700: passed.
In 34557eb: blocked storage (says before the world list that worlds won't be saved), no WebGL, a browser that is too old: clear messages, passed.

## Final checks in ca45356
| What | Result |
|---|---|
| Starts: normal, a 1.12 settings file, a damaged one | 0 page errors |
| Online-mode server (Mojang's own 26.3, run locally) | 10 of 10, chat both ways, leaving, kick reason |
| Placed, saved, page reloaded, opened again, 3 times | blocks, chest contents and inventory kept |
| Long test, 77.2 minutes | 0 errors, 0 deaths; page process 1.27 to 1.78 GB, 1.27 GB again after a reload |
| Game speed | 640 ticks in 32.1 s |
| Slow mouse: 200 moves of 0.4 | 11.9 degrees: this version never had the bug of 1.12.2 and Rust |
| M11: no raw movement, no mouse lock | normal lock; starts, 0 page errors |

Not repeated in ca45356 (passed in d986b4a, see above): sign-in, the 9 Realms points, M1 to M10, M12, M13. Realm login with a Rust guest: 34557eb.
Not tested: 10 minutes in the background, sound by ear, a real graphics card, guests from older versions.

## One HTML file (24 Dec)

`SingleFile` packs the folder into one page: 5,045 files, 108 MB, all effects as smaller sounds, no music or discs. The packed page couldn't load `eo.js` from the disk (no accounts, no tag); `offline.ts` now starts it from the embedded files, before `boot.js`.
Tested from `file://` with fake accounts and a local hub: start, new worlds, save and restart of the browser, tab closed without saving, tag, realm between two copies, sign-in, 10 of 10 online joins, kick, mouse tests, Nether, End, all settings pages, 14.6 minutes of play with 0 errors. Not tested: sound by ear, a real graphics card.
