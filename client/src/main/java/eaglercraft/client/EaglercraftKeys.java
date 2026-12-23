package eaglercraft.client;

import net.minecraft.client.KeyMapping;

/** The key the client adds to the game's own. */
public final class EaglercraftKeys {

    /** Voice chat on Eagler servers: held to talk. B, as in Eagler's clients. */
    public static final KeyMapping PUSH_TO_TALK =
            new KeyMapping("Voice - Push to Talk", 5, KeyMapping.Category.MULTIPLAYER); // lang

    private EaglercraftKeys() {}
}
