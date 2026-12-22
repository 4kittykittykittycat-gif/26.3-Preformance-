package incari.client.look;

import incari.client.net.ConnectionDetailsScreen;
import incari.client.net.DirectJoinVia;
import incari.client.net.Reconnect;
import incari.client.net.WispServers;
import incari.client.ui.ScreenEdits;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DirectJoinServerScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.ManageServerScreen;

/** Puts the client's look on: the skin ({@link Look}) and the edits to the game's screens. */
public final class Looks {

    private static boolean started;

    private Looks() {}

    /** From the first client tick, or the title screen's first layout if that comes first. */
    public static void start(Minecraft minecraft) {
        if (started) {
            return;
        }
        started = true;
        // No skin: Eaglercraft Online keeps the game's own look (as the 1.14.4 game does).
        incari.client.eo.EoLook.start();
        ScreenEdits.edit(ManageServerScreen.class, WispServers::editServerScreen);
        ScreenEdits.edit(DirectJoinServerScreen.class, DirectJoinVia::edit);
        ScreenEdits.edit(DisconnectedScreen.class, Reconnect::edit);
        ScreenEdits.edit(DisconnectedScreen.class, ConnectionDetailsScreen::edit);
    }
}
