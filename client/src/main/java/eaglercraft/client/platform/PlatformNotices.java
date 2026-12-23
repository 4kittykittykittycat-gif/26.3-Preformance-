package eaglercraft.client.platform;

import eaglercraft.client.lang.Lang;
import eaglercraft.platform.api.PlatformNotice;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.screens.AlertScreen;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * Shows the player what the platform says they must know ({@link PlatformNotice}): mostly that their
 * game isn't being saved. Also the browser's one hint about Ctrl+W, which closes a windowed tab.
 */
public final class PlatformNotices {

    /** Long enough to read twice: these change what happens to the player's game. */
    private static final SystemToast.SystemToastId SAVES = new SystemToast.SystemToastId(12_000L);

    private static final SystemToast.SystemToastId HINT = new SystemToast.SystemToastId(10_000L);

    /** The Ctrl+W hint was shown, or isn't needed: once a page load. */
    private static boolean hinted;

    /** Why this page keeps nothing, or null when it saves. */
    private static @Nullable PlatformNotice keepsNothing;

    private PlatformNotices() {}

    /**
     * What "Singleplayer" opens: the worlds, but in a page that can't save first the reason. A second tab is refused (it
     * would show the worlds as they were and lose everything built in them); without storage the player may go on.
     */
    public static Screen singleplayer(Screen title) {
        Minecraft minecraft = Minecraft.getInstance();
        if (keepsNothing == PlatformNotice.SAVES_HELD_ELSEWHERE) {
            return new AlertScreen(
                    () -> minecraft.gui.setScreen(title),
                    Component.literal(Lang.tr("The game is open in another tab")),
                    Component.literal(Lang.tr(
                            "Worlds only open in one tab at a time, so that none gets lost. Close the other tab, then reload this one.")),
                    CommonComponents.GUI_BACK,
                    true);
        }
        if (keepsNothing == PlatformNotice.SAVES_UNAVAILABLE) {
            return new ConfirmScreen(
                    yes -> minecraft.gui.setScreen(yes ? new SelectWorldScreen(title) : title),
                    Component.literal(Lang.tr("Worlds won't be saved")),
                    Component.literal(Lang.tr(
                            "This browser gives the game no storage. Is this a private window? Everything is gone when you close the tab.")),
                    Component.literal(Lang.tr("Play anyway")),
                    CommonComponents.GUI_BACK);
        }
        return new SelectWorldScreen(title);
    }

    /** A notice from {@code pollEvents}; shown once the game's tasks run (the toasts exist by then). */
    public static void show(Minecraft minecraft, PlatformNotice notice) {
        if (notice != PlatformNotice.SAVE_FAILED) {
            keepsNothing = notice;
        }
        Component title;
        Component message;
        switch (notice) {
            case SAVES_HELD_ELSEWHERE -> {
                title = Component.literal(Lang.tr("Nothing here will be saved"));
                message = Component.literal(
                        Lang.tr("The game is open in another tab. Close the other tab, then reload this one."));
            }
            case SAVES_UNAVAILABLE -> {
                title = Component.literal(Lang.tr("Nothing will be saved"));
                message = Component.literal(Lang.tr("This browser gives the game no storage (a private window?)."));
            }
            case SAVE_FAILED -> {
                title = Component.literal(Lang.tr("Saving failed"));
                message = Component.literal(Lang.tr("The disk may be full. The game keeps trying; free some space."));
            }
            default -> {
                return;
            }
        }
        minecraft.execute(() -> SystemToast.addOrUpdate(minecraft.gui.toastManager(), SAVES, title, message));
    }

    /**
     * Every frame: the first time the player is in a world in a browser tab that isn't fullscreen,
     * with sprint on Ctrl, says that Ctrl+W there asks to close the tab (only fullscreen lets the
     * page have it), and how to avoid it.
     */
    public static void tick(Minecraft minecraft) {
        if (hinted || minecraft.level == null || minecraft.player == null) {
            return;
        }
        hinted = true;
        if ("desktop".equals(ClientPlatform.get().buildKind())
                || minecraft.getWindow().platformWindow().isFullscreen()
                || !minecraft.options.keySprint.saveString().endsWith(".control")) {
            return;
        }
        SystemToast.addOrUpdate(
                minecraft.gui.toastManager(),
                HINT,
                Component.literal(Lang.tr("Ctrl+W asks to close the tab")),
                Component.literal(
                        Lang.tr("Turn on Fullscreen in Video Settings so sprinting with Ctrl+W stays in the game.")));
    }
}
