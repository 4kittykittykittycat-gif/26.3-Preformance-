package eaglercraft.client.credits;

import com.viaversion.viaversion.util.VersionInfo;
import eaglercraft.client.EaglercraftBuild;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;

/**
 * What the credits screen lists: Eaglercraft and the third-party software it adds to the game, in
 * every build. Minecraft's own libraries are Mojang's to credit, which the vanilla screen beside
 * this one does.
 *
 * <p>A build adds what only it contains (the browser build: TeaVM's runtime) with {@link #add},
 * at start-up, before the game's first screen. Adding a library to every build means adding it to
 * {@code COMMON} here.
 */
public final class Credits {

    /**
     * Eaglercraft's public source (eaglercraft.properties' {@code eaglercraft.repository}). GPL-3.0's source offer
     * for every build points here.
     */
    public static final URI EAGLERCRAFT_SOURCE = URI.create(EaglercraftBuild.REPOSITORY);


    public static final URI GPL_3 = URI.create("https://www.gnu.org/licenses/gpl-3.0.html");
    public static final URI APACHE_2 = URI.create("https://www.apache.org/licenses/LICENSE-2.0");
    public static final URI BSD_3_CLAUSE = URI.create("https://opensource.org/license/bsd-3-clause");

    /** What this client was made from. Its licence asks for this line. */
    private static final Credit BASE = new Credit(
            "Incari Client",
            null,
            "The Incari Client contributors",
            "GPL-3.0-or-later, with an exception for Minecraft",
            URI.create(EAGLERCRAFT_SOURCE + "/blob/main/LICENSE-EXCEPTION.txt"),
            EAGLERCRAFT_SOURCE);

    private static final List<Credit> COMMON = List.of(
            // VERSION is a constant, so these are the versions the client was compiled against,
            // which are the ones the build bundles.
            new Credit(
                    "ViaVersion",
                    VersionInfo.VERSION,
                    "ViaVersion and contributors",
                    "GPL-3.0",
                    GPL_3,
                    URI.create("https://github.com/ViaVersion/ViaVersion")),
            new Credit(
                    "ViaBackwards",
                    com.viaversion.viabackwards.utils.VersionInfo.VERSION,
                    "ViaVersion and contributors",
                    "GPL-3.0",
                    GPL_3,
                    URI.create("https://github.com/ViaVersion/ViaBackwards")),
            // Microsoft sign-in's TLS, and the browser build's AES, RSA and chat signing (ADR 0070).
            new Credit(
                    "Bouncy Castle",
                    null,
                    "The Legion of the Bouncy Castle Inc.",
                    "MIT",
                    URI.create("https://www.bouncycastle.org/about/license/"),
                    URI.create("https://github.com/bcgit/bc-java")));

    // Written at start-up, read by the screen later on the same thread.
    private static final List<Credit> added = new ArrayList<>();

    private Credits() {}

    /** Adds software only this build contains. */
    public static void add(Credit credit) {
        added.add(credit);
    }

    /** Everything this build credits. */
    public static List<Credit> all() {
        List<Credit> all = new ArrayList<>(COMMON);
        all.addAll(added);
        all.add(BASE);
        return List.copyOf(all);
    }
}
