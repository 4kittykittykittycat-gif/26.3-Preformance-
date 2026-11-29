package incari.features.clearfog;

import incari.framework.Category;
import incari.framework.Module;
import incari.framework.event.Events;
import incari.framework.setting.BooleanSetting;

/**
 * Clear Fog: water, lava and powder snow see as far as the render distance, on this client only
 * ({@code Game.clearFog}). Resource packs that do this change the game's shaders, which the browser
 * build can't run; this module gives the same view in every build. Blindness and darkness keep
 * their fog.
 */
public final class ClearFog extends Module {

    final BooleanSetting water =
            settings().bool("water", "Water", true).describedAs("See as far underwater as on land.");
    final BooleanSetting lava =
            settings().bool("lava", "Lava", true).describedAs("See through lava instead of an orange wall.");
    final BooleanSetting powderSnow = settings()
            .bool("powder-snow", "Powder snow", true)
            .describedAs("See out of powder snow while stuck in it.");

    /** Clear Fog, off until the player turns it on. */
    public ClearFog() {
        super(
                "clearfog",
                "Clear Fog",
                "No fog in water, lava and powder snow, as clear-water packs do.",
                Category.VISUAL);
        on(Events.TICK, this::apply);
    }

    private void apply() {
        system().game().clearFog(water.get(), lava.get(), powderSnow.get());
    }

    @Override
    protected void onEnable() {
        apply();
    }

    @Override
    protected void onDisable() {
        system().game().clearFog(false, false, false);
    }
}
