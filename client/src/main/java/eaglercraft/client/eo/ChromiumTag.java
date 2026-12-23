package eaglercraft.client.eo;

import com.mojang.logging.LogUtils;
import eaglercraft.client.profile.PlayerName;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityAttachment;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

/**
 * The Chromium tag: the logo before the names of people who play on Chromium Client, in the tab list, in chat and over
 * heads. Red for the owner, pink for media, gray for others. The page asks the account server who is on this server
 * ({@code eo.ts}); a private realm's code never leaves it. The player's own name always has the logo, also in
 * singleplayer and without an account.
 */
public final class ChromiumTag {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Map<String, Component> LOGOS = Map.of(
            "owner", logo("\uE001"),
            "media", logo("\uE002"),
            "player", logo("\uE003"));
    /** Chat formats are long, but the sender is never further in than this. */
    private static final int SEARCHED = 160;
    /** How near after the sender's name the end of the "who" part is, past a level or a title. */
    private static final int NEAR = 40;

    private static final Pattern LEGACY_COLOR = Pattern.compile("(?i)\u00a7[0-9A-FK-ORX]");
    private static final Pattern PRIVATE_MESSAGE =
            Pattern.compile("(?i)^/?(?:tell|msg|w|m|whisper|message|pm|dm|t)\\s+(\\w{2,16})(?:\\s.*)?$");
    private static final Pattern NAME = Pattern.compile("(?<!\\w)\\w{2,16}(?!\\w)");

    /** What comes after a name in the game's own news about a player ("maz_35 joined the game"), not in chat. */
    private static final Pattern NEWS = Pattern.compile("(?i)^ (?:has )?(?:joined|left|quit|was|died|has|made|completed|"
            + "reached|fell|drowned|burned|blew|hit|tried|went|walked|suffocated|starved|froze|withered|discovered|"
            + "experienced|didn't|connected|disconnected|logged|voted|is now|earned|unlocked)\\b.*");

    /** Kind of logo by lower-case name: who the account server says is here, and the player. */
    private static Map<String, String> here = Map.of();

    private static String answer = "";
    private static int ticks;

    private ChromiumTag() {}

    private static Component logo(String glyph) {
        return Component.literal(glyph)
                .withStyle(Style.EMPTY
                        .withFont(new FontDescription.Resource(
                                Identifier.fromNamespaceAndPath("eaglercraft", "chromium_tag")))
                        .withColor(0xFFFFFF)
                        .withItalic(false)
                        .withoutShadow());
    }

    static void tick(Minecraft minecraft) {
        if (ticks++ % 10 != 0) {
            return;
        }
        String address = "";
        LocalPlayer player = minecraft.player;
        if (player != null) {
            ServerData server = minecraft.getCurrentServer();
            address = server != null ? server.ip : RealmHostScreen.Realm.now().address();
        }
        String me = player == null
                ? PlayerName.name()
                : player.getGameProfile().name();
        String text = EoPage.get().call("eoTag", address, me);
        if (text.equals(answer)) {
            return;
        }
        answer = text;
        Map<String, String> read = new HashMap<>();
        for (String line : text.split("\n", -1)) {
            int colon = line.indexOf(':');
            if (colon > 0) {
                read.put(line.substring(0, colon), line.substring(colon + 1));
            }
        }
        here = read;
    }

    /** The logo for {@code name}, or null if they aren't known to play on Chromium Client. */
    public static @Nullable Component of(@Nullable String name) {
        if (name == null || here.isEmpty()) {
            return null;
        }
        String kind = here.get(name.toLowerCase(Locale.ROOT));
        return kind == null ? null : LOGOS.get(kind);
    }

    /** {@code shown} with {@code name}'s logo before it, or {@code shown}. */
    public static Component before(@Nullable String name, Component shown) {
        Component logo = of(name);
        return logo == null
                ? shown
                : Component.empty().append(logo).append(" ").append(shown);
    }

    /**
     * {@code PlayerTabOverlay}: the entry of the player called {@code name}, shown as {@code shown}. A list a server
     * makes up has entries of its own ("slot_3"): there the name is in what it shows.
     */
    public static Component inTabList(@Nullable String name, Component shown) {
        if (here.isEmpty()) {
            return shown;
        }
        if (of(name) != null) {
            return before(name, shown);
        }
        Matcher words = NAME.matcher(plain(shown));
        while (words.find()) {
            if (of(words.group()) != null) {
                return before(words.group(), shown);
            }
        }
        return shown;
    }

    /**
     * {@code AvatarRenderer.extractRenderState}'s end: the logo in the name over {@code avatar}'s head. The player's
     * own name shows too while they look at themselves (F5).
     */
    public static void overHead(Avatar avatar, AvatarRenderState state, float partialTicks) {
        if (!(avatar instanceof Player player) || here.isEmpty()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (state.nameTag == null
                && player instanceof LocalPlayer
                && isCamera(minecraft, player)
                && !minecraft.options.getCameraType().isFirstPerson()
                && !minecraft.gui.hud.isHidden()
                && !player.isInvisible()
                && !player.isSpectator()) {
            Vec3 at = player.getAttachments()
                    .getNullable(EntityAttachment.NAME_TAG, 0, player.getYRot(partialTicks));
            if (at != null) {
                state.nameTag = player.getDisplayName();
                state.nameTagAttachment = at;
            }
        }
        if (state.nameTag != null) {
            state.nameTag = before(player.getGameProfile().name(), state.nameTag);
        }
    }

    private static boolean isCamera(Minecraft minecraft, Player player) {
        Entity camera = minecraft.getCameraEntity();
        return camera != null && camera.equals(player);
    }

    /** {@code ChatComponent.addMessage}: a chat line with the logo before it when who sent it has one. */
    public static Component chat(Component message) {
        if (here.isEmpty()) {
            return message;
        }
        try {
            ClientPacketListener connection = Minecraft.getInstance().getConnection();
            if (connection == null) {
                return message;
            }
            return before(sender(message, name -> online(connection, name)), message);
        } catch (RuntimeException e) {
            // A line made by a server in a way nobody thought of still shows.
            LOGGER.warn("Couldn't look for a chat line's sender: {}", e.toString());
            return message;
        }
    }

    private static boolean online(ClientPacketListener connection, String name) {
        PlayerInfo player = connection.getPlayerInfoIgnoreCase(name);
        return player != null || here.containsKey(name.toLowerCase(Locale.ROOT));
    }

    /** The name of who sent {@code message}, or null if it isn't a player's chat line. */
    static @Nullable String sender(Component message, Predicate<String> online) {
        if (message.getContents() instanceof TranslatableContents game && !fromPlayer(game.getKey())) {
            return null;
        }
        // Its words without colour codes, and where a clickable name is: chat plugins make "/msg name", or the
        // player's own card, of it. That finds a sender shown under a nickname.
        StringBuilder said = new StringBuilder();
        String[] marked = new String[1];
        int[] at = new int[2];
        message.visit(
                (style, part) -> {
                    int from = said.length();
                    said.append(part.indexOf('\u00a7') < 0 ? part : LEGACY_COLOR.matcher(part).replaceAll(""));
                    if (marked[0] == null && !part.isBlank()) {
                        String name = marked(style);
                        if (name != null && online.test(name)) {
                            marked[0] = name;
                            at[0] = from;
                            at[1] = said.length();
                        }
                    }
                    return Optional.empty();
                },
                Style.EMPTY);
        String line = said.length() > SEARCHED ? said.substring(0, SEARCHED) : said.toString();
        Matcher words = NAME.matcher(line);
        while (words.find()) {
            if (marked[0] != null && at[0] <= words.start()) {
                break;
            }
            if (online.test(words.group())) {
                return isSender(line, words.start(), words.end()) ? words.group() : null;
            }
        }
        return marked[0] != null && isSender(line, at[0], at[1]) ? marked[0] : null;
    }

    /**
     * Whether the name at {@code start} is who sent {@code line}. After the end of somebody else's name
     * ("&lt;someone&gt; ...") only a name with an end of its own is.
     */
    private static boolean isSender(String line, int start, int end) {
        if (start >= line.length()) {
            return false;
        }
        if (ends(line, end, Math.min(line.length(), end + NEAR))) {
            return true;
        }
        return !ends(line, 0, start) && !NEWS.matcher(line.substring(end)).matches();
    }

    /** Whether the game's own line {@code key} is something a player said. */
    private static boolean fromPlayer(String key) {
        return key.startsWith("chat.type.text")
                || key.startsWith("chat.type.team")
                || key.equals("chat.type.announcement")
                || key.equals("chat.type.emote")
                || key.equals("commands.message.display.incoming");
    }

    /** The player's name a piece of text carries: what Shift-click types, its click or its hover. */
    private static @Nullable String marked(Style style) {
        if (style.getHoverEvent() instanceof HoverEvent.ShowEntity shown) {
            Component name = shown.entity().name.orElse(null);
            if (name != null) {
                String text = plain(name).strip();
                if (NAME.matcher(text).matches()) {
                    return text;
                }
            }
        }
        String command = null;
        if (style.getClickEvent() instanceof ClickEvent.SuggestCommand suggest) {
            command = suggest.command();
        } else if (style.getClickEvent() instanceof ClickEvent.RunCommand run) {
            command = run.command();
        }
        if (command != null) {
            Matcher message = PRIVATE_MESSAGE.matcher(command.strip());
            if (message.matches()) {
                return message.group(1);
            }
        }
        String insertion = style.getInsertion();
        return insertion != null && NAME.matcher(insertion).matches() ? insertion : null;
    }

    /** Whether {@code line} has a sign between {@code from} and {@code to} that ends a sender's name. */
    private static boolean ends(String line, int from, int to) {
        for (int i = from; i < to; i++) {
            char c = line.charAt(i);
            // From the arrows to the dingbats: every arrow and pointer chat formats use.
            if (c == ':'
                    || c == '>'
                    || c == '\u00bb'
                    || c == '\u203a'
                    || (c >= '\u2190' && c <= '\u21ff')
                    || (c >= '\u2794' && c <= '\u27be')
                    || (c >= '\u25b6' && c <= '\u25ba')) {
                return true;
            }
        }
        return false;
    }

    /** {@code text}'s words without any colour codes. */
    static String plain(Component text) {
        String said = text.getString();
        return said.indexOf('\u00a7') < 0 ? said : LEGACY_COLOR.matcher(said).replaceAll("");
    }
}
