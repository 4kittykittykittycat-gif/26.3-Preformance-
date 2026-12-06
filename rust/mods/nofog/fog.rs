// The frame's fog, after the game and every setting made it: the air's lifted to the render
// distance while No Fog is on. Once a frame; no allocation.
fn incari_nofog_fog(
    game: &crate::game::Game<'_>,
    fog_type: horizon_client::fog::FogType,
    fog: &mut horizon_client::fog::FogData,
) {
    use crate::game::{incari_client as c, incari_nofog as m};
    if !c::on(m::ID) {
        return;
    }
    // Blindness or darkness: their fog, not the air's (FogRenderer's environments' order).
    let mut effect_fog = false;
    let mut i = 0;
    while let Some(e) = game.native_effect(i) {
        effect_fog |= e.id == "blindness" || e.id == "darkness";
        i += 1;
    }
    let air = fog_type == horizon_client::fog::FogType::Atmospheric;
    if m::lifts(air, effect_fog) {
        // setup_fog's render distance in blocks, the end of its own fog.
        [fog.environmental_start, fog.environmental_end] = m::lifted(fog.render_distance_end);
    }
}
