package eaglercraft.client.startup;

/**
 * How long the loading screen takes to fade once the game has loaded. The game fades the
 * logo and progress bar out over a second, then itself out over the screen beneath over another,
 * and only then lets that screen have the mouse and keyboard: two seconds of the title screen's
 * start-up spent on the fade. The browser build fades in a quarter of that, so the title screen
 * takes input half a second after the game is ready. On the desktop it's the game's.
 */
public final class LoadingFade {

    /** The game's: a second for each half of the fade. */
    static final float GAME_MILLIS = 1000.0F;

    private static volatile float millis = GAME_MILLIS;

    /** How far the page's own loading screen, the same picture, filled the bar before the game took it over. */
    private static volatile float filled;

    private LoadingFade() {}

    /** Each half of the fade takes {@code halfMillis} from now on. */
    public static void set(float halfMillis) {
        millis = halfMillis;
    }

    /** Hook: the milliseconds each half of the loading screen's fade-out takes. */
    public static float halfMillis() {
        return millis;
    }

    /** The browser's page filled the start-up screen's bar up to {@code share} (0 to 1). */
    public static void fromPage(float share) {
        filled = share;
    }

    /** Hook: the bar's first fill. {@code reload}: a later loading screen (F3 + T, a new pack), which starts empty. */
    public static float start(boolean reload) {
        return reload ? 0.0F : filled;
    }

    /** Hook: the bar's fill at {@code progress} (0 to 1) of the game's loading. */
    public static float progress(boolean reload, float progress) {
        float from = start(reload);
        return from + (1.0F - from) * progress;
    }
}
