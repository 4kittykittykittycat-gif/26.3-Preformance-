package chromium.client.ui;

import chromium.client.net.DirectJoinVia;
import chromium.client.net.WispServers;
import net.minecraft.client.gui.screens.DirectJoinServerScreen;
import net.minecraft.client.gui.screens.ManageServerScreen;

/**
 * The only edits made to the game's screens: the Wisp choice on the edit-server screen and the Via
 * choice on Direct Connect. Everything else is the game's own.
 */
public final class ScreenHooks {

    private static boolean started;

    private ScreenHooks() {}

    /** From the first client tick. */
    public static void start() {
        if (started) {
            return;
        }
        started = true;
        ScreenEdits.edit(ManageServerScreen.class, WispServers::editServerScreen);
        ScreenEdits.edit(DirectJoinServerScreen.class, DirectJoinVia::edit);
    }
}
