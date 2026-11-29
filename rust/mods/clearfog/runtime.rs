// Incari's Clear Fog for the Rust build (ADR 0068, 0069), as features/clearfog does it: water,
// lava and powder snow seen as far as the render distance, on this client only. Its settings are
// the module's in `incari_core::modules`. Blindness and darkness keep their fog. No game types:
// rust/lib.rs tests it.

/// The module's id, as the Java client's profiles name it.
pub const ID: &str = "clearfog";

/// What the camera is in, as the fog's environment sees it (Horizon's `FogType` past air).
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum Fluid {
    Water,
    Lava,
    PowderSnow,
}

/// Whether the fog in `fluid` is lifted, with the module's three settings. `effect_fog` is
/// blindness or darkness: vanilla's lava and powder snow environments come before theirs
/// (`FogRenderer.FOG_ENVIRONMENTS`), so only water's gives way to them, and only there do they
/// keep their fog.
pub fn clears(fluid: Fluid, [water, lava, powder_snow]: [bool; 3], effect_fog: bool) -> bool {
    match fluid {
        Fluid::Water => water && !effect_fog,
        Fluid::Lava => lava,
        Fluid::PowderSnow => powder_snow,
    }
}

/// The fog's environmental start and end, sky end and cloud end once lifted, for `render`
/// blocks of render distance. Java sets all four to it; Horizon keeps a frame's fog only while its
/// end is past its start, so the end is a block further (past the render distance's own fog, so
/// no difference on screen).
pub fn lifted(render: f32) -> [f32; 4] {
    [render, render + 1.0, render, render]
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn lifts_each_fluid_by_its_setting() {
        let all = [true; 3];
        assert!(clears(Fluid::Water, all, false));
        assert!(clears(Fluid::Lava, all, false));
        assert!(clears(Fluid::PowderSnow, all, false));
        assert!(!clears(Fluid::Water, [false, true, true], false));
        assert!(!clears(Fluid::Lava, [true, false, true], false));
        assert!(!clears(Fluid::PowderSnow, [true, true, false], false));
    }

    #[test]
    fn blindness_keeps_its_fog_underwater_only() {
        assert!(!clears(Fluid::Water, [true; 3], true));
        assert!(clears(Fluid::Lava, [true; 3], true));
        assert!(clears(Fluid::PowderSnow, [true; 3], true));
    }

    #[test]
    fn lifts_to_the_render_distance() {
        let [start, end, sky, cloud] = lifted(192.0);
        assert_eq!((start, sky, cloud), (192.0, 192.0, 192.0));
        assert!(end > start);
    }
}
