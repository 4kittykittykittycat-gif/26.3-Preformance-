# Eaglercraft Online 26.3 WASM: progress and bugs

Branch `chromium-v1`. The build is encrypted (tools/ci/build-cert.txt). Not published anywhere: Incari's okay is missing.
Statuses: **tested** (seen in the finished build), **only compiled**, **not done**.

## Bugs

| # | Status | What happens | Cause and fix | Checked in build |
|---|---|---|---|---|
| W-001 | only compiled | The font is thin and hard to read | Incari's own font was the default, at a GUI one step smaller than the game's "Auto". Now Minecraft's font and the game's own Auto size; the other fonts are still in the Theme Editor | - |
| W-002 | open | "UUID of added entity already exists" in the log, mobs are thrown away | - | - |
| W-003 | only compiled | "Done" covers Private and Public on the Realms screen | Placed at height / 4 + 144, which is above the middle on a big screen or small GUI. Now never higher than under the last button. A double click on "Close Realm" can't open a new realm | - |
| W-004 | only compiled | Multiplayer shows "Scanning for games on your local network" and logs an error | A browser can't scan. The row and the scan are gone | - |
| W-005 | only compiled | "isn't banned" after unbanning somebody | TeaVM's `TreeSet.remove` always answers false. It asks with `contains` first | - |
