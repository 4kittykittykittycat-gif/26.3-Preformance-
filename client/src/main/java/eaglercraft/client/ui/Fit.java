package eaglercraft.client.ui;

import net.minecraft.client.gui.Font;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;

/** Text cut to the room there is for it, and the sizes the game's own menus use. */
public final class Fit {

    /** A button's height. */
    public static final int CONTROL_HEIGHT = 20;
    /** Between two buttons. */
    public static final int GAP = 4;

    private static final String ELLIPSIS = "...";

    private Fit() {}

    /** {@code text} cut to {@code width} with "..." at the end if it's wider; nothing where not even that fits. */
    public static String fit(Font font, String text, int width) {
        if (font.width(text) <= width) {
            return text;
        }
        int dots = font.width(ELLIPSIS);
        return width < dots ? "" : font.plainSubstrByWidth(text, width - dots) + ELLIPSIS;
    }

    /** {@code text} cut to {@code width} with "..." at the end if it's wider, keeping its style. */
    public static FormattedCharSequence fit(Font font, Component text, int width) {
        if (font.width(text) <= width) {
            return text.getVisualOrderText();
        }
        int dots = font.width(ELLIPSIS);
        if (width < dots) {
            return FormattedCharSequence.EMPTY;
        }
        FormattedText kept = font.substrByWidth(text, width - dots);
        return Language.getInstance()
                .getVisualOrder(FormattedText.composite(kept, FormattedText.of(ELLIPSIS, text.getStyle())));
    }
}
