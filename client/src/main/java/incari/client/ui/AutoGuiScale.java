package incari.client.ui;

import com.mojang.blaze3d.platform.Window;

/** The GUI scale "Auto" picks, which is also the default: the game's own, the largest that fits, as in 1.14.4. */
public final class AutoGuiScale {

    private AutoGuiScale() {}

    /** The scale for the {@code guiScale} option's value: {@code 0} is Auto, others pass through. */
    public static int of(Window window, int option, boolean enforceUnicode) {
        return window.calculateScale(option, enforceUnicode);
    }
}
