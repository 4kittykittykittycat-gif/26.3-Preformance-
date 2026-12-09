package chromium.client.eagler;

import net.minecraft.client.gui.layouts.GridLayout;

/** What the pause menu shows of an Eagler server: its own buttons (its pause_menu.yml). */
public final class PauseMenuHooks {

    private PauseMenuHooks() {}

    /** {@code PauseScreen}, in the button grid below the row of icon buttons: the server's own buttons. */
    public static void addButtons(GridLayout.RowHelper row) {
        ServerPauseMenu.addButtons(row);
    }

    /**
     * {@code PauseScreen.getCustomAdditions}: whether the server sent pause menu buttons of its
     * own, which take the Server Links button's place.
     */
    public static boolean replacesServerLinks() {
        return ServerPauseMenu.active();
    }
}
