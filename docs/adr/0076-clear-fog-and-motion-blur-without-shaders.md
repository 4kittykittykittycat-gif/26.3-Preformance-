# ADR 0076: Clear Fog from the fog's values; Motion Blur as Incari's first own shader

- Status: proposed
- Date: 2026-11-29
- Builds on: ADR 0007 (build-time shaders), ADR 0046 (module framework)

## Context

Players asked for two looks that usually come from shaders:

- **No fog in water and lava.** Packs that do it replace `shaders/core/*` or `include/fog.glsl`. The
  browser build runs only shaders translated at build time (ADR 0007): a pack's shader text is read,
  found to differ, and the vanilla translation is used with a warning. So those packs do nothing in
  the browser.
- **Motion blur.** No pipeline in the game draws it.

Translating GLSL in the page needs a compiler there (rejected in ADR 0007). Blending each frame
with the last one (the first try, with the game's sprite-mixing pipeline) gave ghost copies and a
trail that felt like lag; smooth blur needs a shader that smears each pixel along its own movement.

## Decision

| Look | How | Where |
| --- | --- | --- |
| Clear Fog | The fog's values, not its shader: after the game's fog environment fills `FogData`, water's, lava's and powder snow's distances are moved out to the render distance. Blindness and darkness keep theirs | `features/clearfog`, `ModuleEffects.fog`, hook in `FogRenderer.setupFog` |
| Motion Blur | Incari's own shader (`assets/incari/shaders/post/motion_blur.frag` in Incari's pack, served as `.fsh`, pipeline in `IncariPipelines`): each pixel's depth takes it back to the world with this frame's camera and forward with the last frame's; eight samples along that movement, scaled to a sixtieth of a second times the strength and capped at 8% of the screen. After the level, before the hand. `tools/shaders` translates Incari's pipelines with the game's, so the browser gets it like any game shader | `features/motionblur`, `client/.../render/MotionBlur`, `IncariPipelines` |

## Consequences

- Both work the same in every build. Incari's pack can now hold shaders; `tools/shaders` reads them from its `files.txt` and the pipelines from `IncariPipelines.all()`.
- Packs still can't change shaders in the browser; Clear Fog covers the most asked-for case only.
- Motion Blur costs one full-screen copy and one eight-sample full-screen pass a frame while on (off
  by default). Things moving on their own (mobs, players) blur only by the camera's movement, not
  their own: that would need their velocity drawn into a buffer.
