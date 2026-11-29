// Incari's Motion Blur for the Rust build (ADR 0068, 0069), as features/motionblur and the Java
// client's `MotionBlur` do it: each frame of the world mixed with the blurred frame before it, so
// what moves leaves a trail; the HUD and menus drawn after, sharp. Its settings are the module's
// in `incari_core::modules`. A support module of the renderer (`gfx::native_render`), since the
// frame's picture is the renderer's: the game's `frame` hook hands it the strength here, through
// atomics (the game and the renderer needn't share a thread). No game types: rust/lib.rs tests it.

use std::sync::atomic::{AtomicU32, Ordering};

/// The module's id, as the Java client's profiles name it.
pub const ID: &str = "motionblur";

/// The most of the last frame kept, whatever the setting says (Java's `MAX_STRENGTH`).
const MAX_STRENGTH: f32 = 0.95;

/// The strength, a percent; 0 while the module is off.
static STRENGTH: AtomicU32 = AtomicU32::new(0);
/// The game's frames so far (`frame`), to tell a frame that drew no world.
static FRAMES: AtomicU32 = AtomicU32::new(0);

/// Game side, once a frame: the `strength` setting (a percent), None while the module is off.
pub fn frame(strength: Option<i32>) {
    let percent = strength.map_or(0, |p| p.clamp(0, 100) as u32);
    STRENGTH.store(percent, Ordering::Relaxed);
    FRAMES.fetch_add(1, Ordering::Relaxed);
}

/// Render side: the share of the last frame kept at 60 frames a second, 0 while off.
pub fn strength() -> f32 {
    (STRENGTH.load(Ordering::Relaxed) as f32 / 100.0).clamp(0.0, MAX_STRENGTH)
}

/// Render side: the game's frame count now.
pub fn frames() -> u32 {
    FRAMES.load(Ordering::Relaxed)
}

/// How much of the history this frame keeps, `frame_seconds` after the last: the strength at
/// 60 frames a second, so the trail lasts as long at 30 as at 144.
pub fn keep(strength: f32, frame_seconds: f32) -> f32 {
    strength.powf(frame_seconds.clamp(0.001, 0.25) * 60.0)
}

/// The frames the world was drawn in, to start afresh after one without it (the title screen, a
/// world loading): Java's `MotionBlur.skip`.
#[derive(Default)]
pub struct Run {
    last: Option<u32>,
}

impl Run {
    /// A frame drew the world at game frame `frame`: whether the frame before it did too.
    pub fn follows(&mut self, frame: u32) -> bool {
        let follows = self
            .last
            .is_some_and(|last| matches!(frame.wrapping_sub(last), 0 | 1));
        self.last = Some(frame);
        follows
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn keeps_the_strength_at_sixty_frames_a_second() {
        assert!((keep(0.5, 1.0 / 60.0) - 0.5).abs() < 1e-5);
        assert!((keep(0.5, 1.0 / 30.0) - 0.25).abs() < 1e-5);
        assert!(keep(0.5, 1.0 / 144.0) > 0.5);
        // A stall counts as a quarter of a second, as Java clamps it.
        assert_eq!(keep(0.9, 10.0), keep(0.9, 0.25));
        assert!((keep(0.9, 0.25) - 0.9f32.powi(15)).abs() < 1e-5);
    }

    #[test]
    fn starts_afresh_after_a_frame_without_the_world() {
        let mut run = Run::default();
        assert!(!run.follows(10));
        assert!(run.follows(11));
        assert!(run.follows(11));
        assert!(!run.follows(13));
        assert!(run.follows(14));
        assert!(!run.follows(u32::MAX));
        assert!(run.follows(0));
    }

    #[test]
    fn hands_the_setting_to_the_renderer() {
        frame(Some(50));
        assert_eq!(strength(), 0.5);
        frame(None);
        assert_eq!(strength(), 0.0);
    }
}
