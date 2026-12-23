package eaglercraft.client;

import eaglercraft.client.eagler.EaglerVoice;
import eaglercraft.client.eo.EoLook;
import eaglercraft.client.legacy.LegacyRules;
import eaglercraft.client.look.Looks;
import eaglercraft.client.net.ServerConnections;
import eaglercraft.client.render.mesher.ChestBaking;
import eaglercraft.client.singleplayer.QuickWorlds;
import net.minecraft.client.Minecraft;

/** What the client does once a tick, from {@code Minecraft.tick}. */
public final class EaglercraftTicks {

    private EaglercraftTicks() {}

    public static void tick(Minecraft minecraft) {
        Looks.start(minecraft);
        // A join that reached a world: a kick from here on isn't a refusal of its version.
        ServerConnections.tick(minecraft);
        // First: the rest of the tick moves the player by the rules of the server it's on.
        LegacyRules.update(minecraft);
        // Push to talk works with no screen open, as other keys do, and while chat is closed.
        boolean pushToTalk = minecraft.gui.screen() == null && EaglercraftKeys.PUSH_TO_TALK.isDown();
        EaglerVoice.tick(minecraft, pushToTalk);
        ChestBaking.tick(minecraft.level);
        QuickWorlds.tick(minecraft);
        EoLook.tick(minecraft);
    }
}
