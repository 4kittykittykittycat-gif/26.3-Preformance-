package eaglercraft.client.eagler;

import eaglercraft.client.eo.EoLook;
import java.util.function.Consumer;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.layouts.GridLayout;
import net.minecraft.client.gui.screens.Screen;

/**
 * What Eaglercraft adds to the pause menu: Eaglercraft Settings' button, an Eagler server's own buttons and
 * icons, and voice chat.
 */
public final class PauseMenuHooks {

    private PauseMenuHooks() {}

    /**
     * {@code PauseScreen}, in the button grid: Realms in a world of the player's own, then an Eagler
     * server's own buttons.
     */
    public static void addButtons(GridLayout.RowHelper row) {
        EoLook.addPauseButton(row);
        ServerPauseMenu.addButtons(row);
    }

    /**
     * {@code PauseScreen.getCustomAdditions}: whether the server sent pause menu buttons of its
     * own, which take the Server Links button's place.
     */
    public static boolean replacesServerLinks() {
        return ServerPauseMenu.active();
    }

    /** {@code PauseScreen}, after its widgets: the icons over the server's buttons. */
    public static void addOverlays(Screen screen, Consumer<Renderable> addRenderable) {
        ServerPauseMenu.addIcons(screen, addRenderable);
    }
}
