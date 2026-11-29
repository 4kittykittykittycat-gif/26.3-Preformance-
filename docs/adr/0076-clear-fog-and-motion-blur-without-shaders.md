# ADR 0076: Clear Fog and Motion Blur without shaders of Incari's own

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

Translating GLSL in the page needs a compiler there (rejected in ADR 0007), and a shader of
Incari's own needs a new entry in the translated set and a second path on the desktop.

## Decision

| Look | How | Where |
| --- | --- | --- |
| Clear Fog | The fog's values, not its shader: after the game's fog environment fills `FogData`, water's, lava's and powder snow's distances are moved out to the render distance. Blindness and darkness keep theirs | `features/clearfog`, `ModuleEffects.fog`, hook in `FogRenderer.setupFog` |
| Motion Blur | The game's own `animate_sprite_interpolate` pipeline, which mixes two textures by a factor read from the first vertex's index: after the level and its post effects, before the GUI, the frame is mixed with the last mixed one and copied back. Factor `strength^(60·frameSeconds)`, so the trail is the same at any frame rate | `features/motionblur`, `client/.../render/MotionBlur` |

## Consequences

- Both work the same in every build, with nothing new to translate or download.
- Packs still can't change shaders in the browser; Clear Fog covers the most asked-for case only.
- Motion Blur costs one full-screen pass and one full-screen copy a frame while on (off by default),
  and blurs the hand with the world; the HUD and menus stay sharp.
