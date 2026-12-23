package eaglercraft.net.wisp;

import java.io.IOException;

/** The relay couldn't connect, or closed the connection. Its message is for the player, as it stands. */
public final class WispException extends IOException {

    private static final long serialVersionUID = 1L;

    WispException(String message) {
        super(message);
    }
}
