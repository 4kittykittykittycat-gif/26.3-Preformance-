package incari.features.motionblur;

import incari.framework.Category;
import incari.framework.Module;
import incari.framework.event.Events;
import incari.framework.setting.IntSetting;

/**
 * Motion Blur: each frame of the world is mixed with the ones before it ({@code Game.motionBlur}),
 * so turning and moving leave a trail. The HUD stays sharp. It costs a full-screen pass a frame, so
 * it's off until the player turns it on.
 */
public final class MotionBlurModule extends Module {

    final IntSetting strength = settings()
            .integer("strength", "Strength", 10, 90, 50)
            .formattedAs(percent -> percent + "%")
            .describedAs("How much of the last frame stays on screen: more is a longer trail.");

    /** Motion Blur, off until the player turns it on. */
    public MotionBlurModule() {
        super(
                "motionblur",
                "Motion Blur",
                "Blurs the world as you turn and move. Costs some frame rate.",
                Category.VISUAL);
        on(Events.TICK, this::apply);
    }

    private void apply() {
        system().game().motionBlur(strength.get() / 100F);
    }

    @Override
    protected void onEnable() {
        apply();
    }

    @Override
    protected void onDisable() {
        system().game().motionBlur(0);
    }
}
