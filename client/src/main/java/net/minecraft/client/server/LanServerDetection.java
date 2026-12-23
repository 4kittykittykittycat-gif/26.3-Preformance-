package net.minecraft.client.server;

import java.net.InetAddress;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * Games on the local network: none. A browser can't listen for their announcements, so the game's scan only failed
 * with an error; the multiplayer screen's "Scanning" row is left out by {@code eaglercraft.client.net.ServerHeading}.
 */
public class LanServerDetection {

    /** Never finds anything and runs nothing. */
    public static class LanServerDetector {
        public LanServerDetector(LanServerList serverList) {}

        public void start() {}

        public void interrupt() {}
    }

    /** Stays empty. */
    public static class LanServerList {
        public @Nullable List<LanServer> takeDirtyServers() {
            return null;
        }

        public void addServer(String pingData, InetAddress socketAddress) {}
    }
}
