package eaglercraft.client.singleplayer;

import eaglercraft.client.eo.EoPage;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import org.jspecify.annotations.Nullable;

/**
 * The world running in a worker, open as a realm: the page's hub connection ({@code eo.ts}) hands over each guest's bytes,
 * the same stream a TCP client sends, and these go to the worker's server and back. Render thread.
 */
public final class WorldRealm {

    /** Realm guests' numbers start here, so they never meet a relay guest's. */
    static final int FIRST_GUEST = 1_000_000;

    private static boolean shared;
    private static volatile String state = "\t";

    private WorldRealm() {}

    /** Whether a world of the player's own is running that can be opened. */
    public static boolean available() {
        return WorkerWorlds.realmChannel() != null;
    }

    /** Each client tick: tells the page about the world, follows what it asks, and moves guests' bytes. */
    public static void tick(Minecraft minecraft) {
        var channel = WorkerWorlds.realmChannel();
        EoPage page = EoPage.get();
        if (channel == null || minecraft.level == null || minecraft.gameMode == null) {
            if (shared) {
                shared = false;
                state = "\t";
            }
            page.call("eoWorld", "", "", "");
            while (page.bytes("eoGuestNext") != null) {
                // Guests of a world that's gone.
            }
            return;
        }
        String mode = minecraft.gameMode.getPlayerMode().getName().toLowerCase(Locale.ROOT);
        boolean clear = minecraft.gui.screen() == null;
        String open = page.call("eoWorld", mode, shared ? "1" : "", clear ? "1" : "");
        if (!open.isEmpty() != shared) {
            shared = !open.isEmpty();
            channel.send(WorldMessages.REALM, new byte[] {(byte) (shared ? 1 : 0), (byte) (open.equals("secure") ? 1 : 0)}, 0, 2);
        }
        byte[] message;
        while ((message = page.bytes("eoGuestNext")) != null) {
            byte[] bytes = new byte[message.length - 1];
            System.arraycopy(message, 1, bytes, 0, bytes.length);
            WorldMessages.putInt(bytes, 0, WorldMessages.intAt(bytes, 0) + FIRST_GUEST);
            int kind =
                    switch (message[0]) {
                        case 2 -> WorldMessages.REALM_GUEST;
                        case 3 -> WorldMessages.GUEST_MESSAGE;
                        default -> WorldMessages.GUEST_CLOSED;
                    };
            channel.send(kind, bytes, 0, bytes.length);
        }
    }

    /** From the worker: bytes for a guest, or the end of one. */
    static boolean fromWorker(int kind, byte[] bytes) {
        int guest = WorldMessages.intAt(bytes, 0) - FIRST_GUEST;
        if (guest < 0) {
            return false;
        }
        if (kind == WorldMessages.GUEST_SEND) {
            EoPage.get().guestBytes(guest, java.util.Arrays.copyOfRange(bytes, 4, bytes.length));
        } else {
            EoPage.get().call("eoGuestEnd", String.valueOf(guest));
        }
        return true;
    }

    static void stateFromWorker(byte[] bytes) {
        state = new String(bytes, StandardCharsets.UTF_8);
    }

    static boolean shared() {
        return shared;
    }

    /** Players &amp; Bans' buttons and /realm: kick, ban, unban or reset, and a name. */
    public static void command(String command) {
        var channel = WorkerWorlds.realmChannel();
        if (channel != null) {
            byte[] bytes = command.getBytes(StandardCharsets.UTF_8);
            channel.send(WorldMessages.REALM_COMMAND, bytes, 0, bytes.length);
        }
    }

    public static List<String> guests() {
        return names(0);
    }

    public static List<String> banned() {
        return names(1);
    }

    private static List<String> names(int part) {
        String[] parts = state.split("\t", -1);
        @Nullable String names = part < parts.length ? parts[part] : null;
        return names == null || names.isEmpty() ? List.of() : List.of(names.split(",", -1));
    }
}
