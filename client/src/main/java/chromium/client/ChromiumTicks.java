package chromium.client;

import chromium.client.legacy.LegacyRules;
import chromium.client.net.ServerConnections;
import chromium.client.render.mesher.ChestBaking;
import chromium.client.singleplayer.QuickWorlds;
import chromium.client.ui.ScreenHooks;
import net.minecraft.client.Minecraft;

/**
 * What the client does once a tick, from one hook in {@code Minecraft.tick} (after the GUI's tick,
 * before key bindings): the legacy behaviour layer follows the server's version, chests baked into
 * terrain follow the level, and the benchmark's quick worlds are made and left. The first tick also
 * adds the server-list choices (Via, Wisp). Game thread.
 */
public final class ChromiumTicks {

    private ChromiumTicks() {}

    public static void tick(Minecraft minecraft) {
        ScreenHooks.start();
        // A join that reached a world: a kick from here on isn't a refusal of its version.
        ServerConnections.tick(minecraft);
        // First: the rest of the tick moves the player by the rules of the server it's on.
        LegacyRules.update(minecraft);
        ChestBaking.tick(minecraft.level);
        QuickWorlds.tick(minecraft);
    }
}
