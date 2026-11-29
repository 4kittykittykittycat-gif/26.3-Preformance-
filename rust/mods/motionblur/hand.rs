// After the world and the first-person hand, before post effects, screen effects and the HUD:
// the world blurred with the frames before it while Motion Blur is on.
fn incari_motionblur_hand(hand: &mut crate::gfx::native_render::HandDrawn<'_>) {
    crate::gfx::native_render::incari_motionblur_gpu::apply(hand);
}
