package eaglercraft.client.net;

import net.minecraft.nbt.CompoundTag;

/** The server list's tags under the name they had before, so choices saved then still count. */
final class OldTags {

    private static final String NOW = "eaglercraft";
    /** Written backwards: the old name, which is nowhere else any more. */
    private static final String BEFORE = "iracni";

    private OldTags() {}

    /** The name to read {@code tag}'s value under: its own, or the old one where only that is saved. */
    static String in(CompoundTag server, String tag) {
        if (server.contains(tag) || !tag.startsWith(NOW)) {
            return tag;
        }
        String old = new StringBuilder(BEFORE).reverse() + tag.substring(NOW.length());
        return server.contains(old) ? old : tag;
    }
}
