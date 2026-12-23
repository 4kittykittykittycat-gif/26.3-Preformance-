package eaglercraft.client.look;

import eaglercraft.client.net.DirectJoinVia;
import eaglercraft.client.net.WispServers;
import eaglercraft.client.ui.ScreenEdits;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DirectJoinServerScreen;
import net.minecraft.client.gui.screens.ManageServerScreen;

/** The edits to the game's screens. */
public final class Looks {

    private static boolean started;

    private Looks() {}

    /** From the first client tick, or the title screen's first layout if that comes first. */
    public static void start(Minecraft minecraft) {
        if (started) {
            return;
        }
        started = true;
        eaglercraft.client.eo.EoLook.start();
        ScreenEdits.edit(ManageServerScreen.class, WispServers::editServerScreen);
        ScreenEdits.edit(DirectJoinServerScreen.class, DirectJoinVia::edit);
    }
}
