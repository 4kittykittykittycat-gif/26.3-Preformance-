# Eaglercraft Online 26.3 WASM: progress and bugs

Branch `chromium-v1`. The build is encrypted (tools/ci/build-cert.txt). Not published anywhere: Incari's okay is missing.
Statuses: **tested** (seen in the finished build), **only compiled**, **not done**.

## Bugs

| # | Status | What happens | Cause and fix | Checked in build |
|---|---|---|---|---|
| W-001 | only compiled | The font is thin and hard to read | Incari's own font was the default, at a GUI one step smaller than the game's "Auto". Now Minecraft's font and the game's own Auto size; the other fonts are still in the Theme Editor | - |
| W-002 | only compiled | "UUID of added entity already exists" in the log, one mob per chunk, every time a chunk loads | TeaVM's stream reader (`TSimpleStreamSpliterator.tryAdvance`) says "here is one" once more after the last element, so the last mob in the list was made twice and the copy thrown away. No mob was lost. Any list read that way saw its last entry twice. Fixed in tools/teavm-patches | seen in the old build, new one - |
| W-003 | only compiled | "Done" covers Private and Public on the Realms screen | Placed at height / 4 + 144, which is above the middle on a big screen or small GUI. Now never higher than under the last button. A double click on "Close Realm" can't open a new realm | - |
| W-004 | only compiled | Multiplayer shows "Scanning for games on your local network" and logs an error | A browser can't scan. The row and the scan are gone | - |
| W-005 | only compiled | "isn't banned" after unbanning somebody | The TeaVM of the 1.12.2 version answers false from `TreeSet.remove`. This version's TeaVM is newer and looks right; it now asks with `contains` first either way | - |
| W-006 | only compiled | A new player gets a name with "Incari" in it | Names now come from the word list of our other versions | - |
| W-007 | only compiled | "Internal Exception: java.lang.IllegalStateException: Protocol error" on every server with online mode | The login asks for the charset `ISO_8859_1`; TeaVM knew only `ISO-8859-1`. Fixed in tools/teavm-patches (`TCharset`) | cause proven: with the name swapped in a test copy, Mojang's own 26.3 server let us in, same key, chat both ways |
| W-008 | only compiled | The Chromium tag is an empty box in chat and the tab list | Its two files were missing from the pack's list `files.txt` | - |
| W-009 | only compiled | A mistyped or offline address shows "Internal Exception: java.io.IOException: The Wisp proxy lost the connection" | Plain sentences now ("Couldn't reach the server. Check the address, or try again later.") | - |
| W-010 | only compiled | Signed in with Java, you see Alex or Steve instead of your own skin | The own skin was only worn without a sign-in token | - |
