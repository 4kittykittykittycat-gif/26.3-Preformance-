package eaglercraft.client.net;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.multiplayer.ServerSelectionList;
import net.minecraft.network.chat.Component;

/**
 * "Top servers" and "Your servers" in the multiplayer screen's list, each over its servers. A kind of
 * LAN header, so the screen's buttons treat it as one: nothing to join, edit or delete.
 */
public final class ServerHeading extends ServerSelectionList.LANHeader {

    private static final int GOLD = 0xFFFFC54A;
    private static final int GRAY = 0xFFA0A0A0;
    private static final int LINE = 0x60FFFFFF;
    private static final int HEIGHT = 18;

    private final String title;
    private final int color;
    private final String right;
    private final String below;

    private ServerHeading(String title, int color, String right, String below) {
        this.title = title;
        this.color = color;
        this.right = right;
        this.below = below;
    }

    /** Hook ({@code ServerSelectionList.refreshEntries}): the headings, when there are Top servers. */
    public static void addTo(List<ServerSelectionList.Entry> rows) {
        rows.removeIf(row -> row instanceof ServerSelectionList.LANHeader); // a browser can't scan the local network
        int top = 0;
        int online = 0;
        for (ServerSelectionList.Entry row : rows) {
            if (row instanceof ServerSelectionList.OnlineServerEntry server) {
                online++;
                if (FeaturedServers.is(server.getServerData())) {
                    top++;
                }
            }
        }
        if (top == 0) {
            return;
        }
        String none = online == top ? "Servers you add show up here." : "";
        rows.add(top, new ServerHeading("Your servers", 0xFFFFFFFF, "", none));
        rows.add(0, new ServerHeading("Top servers", GOLD, "Picked by Eaglercraft Online", ""));
    }

    /** Hook ({@code ServerSelectionList.addEntry}): a row's height, {@code usual} for a server. */
    public static int height(ServerSelectionList.Entry row, int usual) {
        if (!(row instanceof ServerHeading heading)) {
            return usual;
        }
        return heading.below.isEmpty() ? HEIGHT : HEIGHT + 14;
    }

    /** Hook ({@code OnlineServerEntry}): {@code row}'s place in the server list, headings not counted. */
    public static int index(List<ServerSelectionList.Entry> rows, ServerSelectionList.Entry row) {
        int index = 0;
        for (ServerSelectionList.Entry each : rows) {
            if (each == row) {
                return index;
            }
            if (!(each instanceof ServerHeading)) {
                index++;
            }
        }
        return -1;
    }

    /** Hook ({@code OnlineServerEntry.swap}): the row of the server at {@code index}. */
    public static int row(List<ServerSelectionList.Entry> rows, int index) {
        for (int row = 0; row < rows.size(); row++) {
            if (!(rows.get(row) instanceof ServerHeading) && index-- == 0) {
                return row;
            }
        }
        return rows.size() - 1;
    }

    @Override
    public void extractContent(GuiGraphicsExtractor graphics, int mouseX, int mouseY, boolean hovered, float a) {
        Font font = Minecraft.getInstance().font;
        int x = getContentX();
        int y = getContentY() + 3;
        int end = getContentRight();
        graphics.text(font, title, x, y, color);
        if (!right.isEmpty()) {
            end -= font.width(right);
            graphics.text(font, right, end, y, GRAY);
            end -= 5;
        }
        int line = x + font.width(title) + 5;
        if (line < end) {
            graphics.fill(line, y + 4, end, y + 5, LINE);
        }
        if (!below.isEmpty()) {
            graphics.text(font, below, x, y + 13, GRAY);
        }
    }

    @Override
    public Component getNarration() {
        return Component.literal(below.isEmpty() ? title : title + ". " + below);
    }

    @Override
    protected boolean matches(ServerSelectionList.Entry other) {
        return other instanceof ServerHeading heading && heading.title.equals(title);
    }
}
