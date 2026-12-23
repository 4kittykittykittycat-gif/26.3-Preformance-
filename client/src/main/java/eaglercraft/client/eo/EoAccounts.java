package eaglercraft.client.eo;

import com.mojang.logging.LogUtils;
import eaglercraft.client.skins.OwnSkin;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.core.UUIDUtil;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

/**
 * Who the player is, from the page: the launcher's account in use, or a Java or Offline account of this browser. Java
 * sign-ins go through our account server; only the short-lived Minecraft session comes here, and is never saved or logged.
 */
public final class EoAccounts {

    private static final Logger LOGGER = LogUtils.getLogger();

    record Saved(String id, String kind, String name, boolean active) {}

    private static String revision = "";
    private static volatile @Nullable User user;
    private static String kind = "default";
    private static String error = "";
    private static byte @Nullable [] skin;

    private EoAccounts() {}

    /** The account the game plays as, or null for the name and skin chosen in Edit Profile. */
    public static @Nullable User user() {
        refresh();
        return user;
    }

    /** Whether online-mode servers are joined through the account server: a browser build. */
    public static boolean available() {
        return !EoPage.get().call("eoAccountRev").isEmpty();
    }

    public static boolean java() {
        refresh();
        return kind.equals("java");
    }

    static String error() {
        return error;
    }

    static boolean inLauncher() {
        return EoPage.get().call("eoInLauncher").equals("true");
    }

    private static synchronized void refresh() {
        String now = EoPage.get().call("eoAccountRev");
        if (now.equals(revision)) {
            return;
        }
        revision = now;
        String[] account = EoPage.fields("eoAccountCurrent", 6);
        kind = account[0];
        error = account[5];
        String name = account[1];
        if (name.isEmpty()) {
            user = null;
            return;
        }
        UUID id = account[2].matches("[0-9a-fA-F]{32}")
                ? new UUID(
                        Long.parseUnsignedLong(account[2].substring(0, 16), 16),
                        Long.parseUnsignedLong(account[2].substring(16), 16))
                : UUIDUtil.createOfflinePlayerUUID(name);
        user = new User(name, id, account[3].isEmpty() ? "0" : account[3], Optional.empty(), Optional.empty());
        skin = EoPage.get().bytes("eoAccountSkin");
    }

    /** Each client tick: the account's skin is worn once the game has its folder. */
    static void tick(Minecraft minecraft) {
        refresh();
        byte[] png = skin;
        User account = user;
        if (png == null || account == null) {
            return;
        }
        skin = null;
        try {
            Path file = minecraft.gameDirectory.toPath().resolve("eaglercraft").resolve(account.getName() + ".png");
            Files.createDirectories(file.getParent());
            Files.write(file, png);
            OwnSkin own = OwnSkin.shared();
            for (OwnSkin.Choice choice : own.choices()) {
                if (choice.custom() && choice.label().equals(account.getName())) {
                    own.choose(choice);
                    return;
                }
            }
            own.choose(own.addSkinFile(file));
        } catch (IOException e) {
            LOGGER.warn("Couldn't wear the account's skin: {}", e.toString());
        }
    }

    static List<Saved> saved() {
        List<Saved> saved = new ArrayList<>();
        for (String line : EoPage.get().call("eoAccountsList").split("\n", -1)) {
            String[] part = line.split("\t", -1);
            if (part.length >= 4) {
                saved.add(new Saved(part[0], part[1], part[2], part[3].equals("1")));
            }
        }
        return saved;
    }

    /** "Playing as ..." for the Accounts screen. */
    static String playingAs() {
        User account = user();
        if (account == null || kind.equals("default")) {
            return "Playing with your Eaglercraft Online profile";
        }
        return "Playing as " + account.getName() + (kind.equals("java") ? " (Java)" : " (Offline)");
    }

    /**
     * Joins the online-mode server whose hash is {@code serverHash}: the account server passes it on to Minecraft's
     * session service, which a page can't reach. The status and body it answered, status 0 for none. Blocks: the game's IO
     * pool calls it.
     */
    public static String[] join(String serverHash) {
        User account = user();
        if (account == null) {
            return new String[] {"0", ""};
        }
        String body = "{\"accessToken\":\"" + account.getAccessToken() + "\",\"selectedProfile\":\""
                + account.getProfileId().toString().replace("-", "") + "\",\"serverId\":\"" + serverHash + "\"}";
        String id = EoPage.get().call("eoJoinStart", body);
        for (int i = 0; i < 300; i++) {
            String state = EoPage.get().call("eoJoinState", id);
            if (!state.isEmpty()) {
                return state.split("\t", 2);
            }
            try {
                Thread.sleep(100);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        return new String[] {"0", ""};
    }
}
