// The frame's fog, after the game and every setting made it: water's, lava's and powder snow's
// lifted to the render distance while Clear Fog holds them. Once a frame; no allocation.
fn incari_clearfog_fog(
    game: &crate::game::Game<'_>,
    fog_type: horizon_client::fog::FogType,
    fog: &mut horizon_client::fog::FogData,
) {
    use crate::game::{incari_clearfog as m, incari_client as c};
    use horizon_client::fog::FogType;
    let fluid = match fog_type {
        FogType::Water => m::Fluid::Water,
        FogType::Lava => m::Fluid::Lava,
        FogType::PowderSnow => m::Fluid::PowderSnow,
        FogType::Atmospheric => return,
    };
    let Some(held) = c::settings(m::ID, |s| [s.bool("water"), s.bool("lava"), s.bool("powder-snow")])
    else {
        return;
    };
    // Blindness or darkness: their fog, not water's (FogRenderer's environments' order).
    let mut effect_fog = false;
    let mut i = 0;
    while let Some(e) = game.native_effect(i) {
        effect_fog |= e.id == "blindness" || e.id == "darkness";
        i += 1;
    }
    if m::clears(fluid, held, effect_fog) {
        // setup_fog's render distance in blocks, the end of its own fog.
        let [start, end, sky, cloud] = m::lifted(fog.render_distance_end);
        fog.environmental_start = start;
        fog.environmental_end = end;
        fog.sky_end = sky;
        fog.cloud_end = cloud;
    }
}
