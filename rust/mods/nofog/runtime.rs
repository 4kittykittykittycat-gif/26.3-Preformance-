// Incari's No Fog for the Rust build (ADR 0068, 0069), as features/nofog does it: the air seen as
// far as the render distance, on this client only. Its module is in `incari_core::modules`. Water,
// lava, powder snow, blindness and darkness keep their fog. No game types: rust/lib.rs tests it.

/// The module's id, as the Java client's profiles name it.
pub const ID: &str = "nofog";

/// Whether the frame's fog is lifted: only the air's (`air`, Horizon's `FogType::Atmospheric`),
/// and not while blindness or darkness (`effect_fog`) sets it, as their environments come before
/// the air's in `FogRenderer.FOG_ENVIRONMENTS`.
pub fn lifts(air: bool, effect_fog: bool) -> bool {
    air && !effect_fog
}

/// The fog's environmental start and end once lifted, for `render` blocks of render distance.
/// Java sets both to it; Horizon keeps a frame's fog only while its end is past its start, so the
/// end is a block further (past the render distance's own fog, so no difference on screen).
pub fn lifted(render: f32) -> [f32; 2] {
    [render, render + 1.0]
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn lifts_only_the_airs_fog() {
        assert!(lifts(true, false));
        assert!(
            !lifts(false, false),
            "water, lava and powder snow keep theirs"
        );
        assert!(!lifts(true, true), "blindness and darkness keep theirs");
    }

    #[test]
    fn lifts_to_the_render_distance() {
        let [start, end] = lifted(192.0);
        assert_eq!(start, 192.0);
        assert!(end > start);
    }
}
