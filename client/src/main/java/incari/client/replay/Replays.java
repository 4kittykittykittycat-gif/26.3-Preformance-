package incari.client.replay;

import incari.features.replay.ReplayClock;
import incari.framework.game.Replay;
import java.io.IOException;
import java.nio.file.Path;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Replays as the Replay module sees them ({@link Replay}, ADR 0078): recording through {@link
 * ReplayTap}, and the replay being watched, if any ({@link ReplayPlayback}). Game thread.
 */
public final class Replays implements Replay {

    /** The one there is. */
    public static final Replays INSTANCE = new Replays();

    private static final Logger LOGGER = LoggerFactory.getLogger(Replays.class);
    private static final SystemToast.SystemToastId PROBLEM = new SystemToast.SystemToastId();

    /** One clock for every replay: the speed carries over. */
    private final ReplayClock clock = new ReplayClock();

    private @Nullable ReplayPlayback playback;

    /** Whether the player just left a replay: the multiplayer screen it leaves to becomes the list. */
    private boolean leftReplay;

    private Replays() {}

    /** Once a client tick (IncariTicks): the recording, then the replay being watched. */
    public static void tick(Minecraft minecraft) {
        ReplayTap.tick(minecraft);
        INSTANCE.tickPlayback(minecraft);
    }

    private void tickPlayback(Minecraft minecraft) {
        if (leftReplay) {
            leftReplay = false;
            // Leaving a replay from the pause menu goes where leaving a server does: back to the list instead.
            if (minecraft.gui.screen() instanceof JoinMultiplayerScreen) {
                minecraft.gui.setScreen(new ReplayListScreen(new TitleScreen()));
            }
        }
        ReplayPlayback current = playback;
        if (current == null) {
            return;
        }
        if (current.left()) {
            playback = null;
            current.close();
            leftReplay = true;
            return;
        }
        try {
            current.tick(minecraft);
        } catch (IOException e) {
            // Damaged from here on: it stays where it got to.
            LOGGER.warn("Couldn't read on in the replay {}", current.file(), e);
            tell(minecraft, "Replay damaged here", e.getMessage() != null ? e.getMessage() : "It can't be read on.");
            current.close();
            current.stopReading();
        }
    }

    /**
     * Starts watching the replay in {@code file}, leaving the world the player is in. Not from
     * within a tick: from a screen.
     *
     * @return null if it started, else why not, to show
     */
    public @Nullable String watch(Minecraft minecraft, Path file) {
        ReplayPlayback previous = playback;
        playback = null;
        if (previous != null) {
            previous.close();
        }
        try {
            playback = ReplayPlayback.open(minecraft, file, clock, 0, null);
            return null;
        } catch (IOException e) {
            LOGGER.warn("Couldn't watch the replay {}", file, e);
            return e.getMessage() != null ? e.getMessage() : "It can't be read.";
        }
    }

    @Override
    public void record(boolean servers, boolean singleplayer) {
        ReplayTap.record(servers, singleplayer);
    }

    @Override
    public boolean recording() {
        return ReplayTap.recording() != null;
    }

    @Override
    public long recordedMillis() {
        ReplayRecorder current = ReplayTap.recording();
        return current != null ? current.millis() : 0;
    }

    @Override
    public boolean watching() {
        return playback != null;
    }

    @Override
    public long position() {
        return clock.position();
    }

    @Override
    public long length() {
        return clock.length();
    }

    @Override
    public boolean paused() {
        return clock.paused();
    }

    @Override
    public boolean seeking() {
        return clock.seeking();
    }

    @Override
    public float speed() {
        return clock.speed();
    }

    @Override
    public void setPaused(boolean paused) {
        if (playback == null) {
            return;
        }
        if (!paused && clock.length() > 0 && clock.position() >= clock.length()) {
            // Play at the end: from the start again.
            seek(0);
        }
        clock.setPaused(paused);
    }

    @Override
    public void setSpeed(float speed) {
        clock.setSpeed(speed);
    }

    @Override
    public void seek(long millis) {
        ReplayPlayback current = playback;
        if (current == null || !clock.seek(millis)) {
            return;
        }
        // Back: the replay again from the start, caught up fast. Joining anew mid-tick would pull
        // the world out from under the rest of the tick, so it waits for the next.
        Minecraft minecraft = Minecraft.getInstance();
        double[] camera = ReplayPlayback.camera(minecraft);
        // Catching up from now: the timeline shows the target, not the time being left.
        clock.restartAt(Math.max(0, millis));
        minecraft.schedule(minecraft.wrapRunnable(() -> restart(minecraft, current, Math.max(0, millis), camera)));
    }

    private void restart(Minecraft minecraft, ReplayPlayback from, long millis, double @Nullable [] camera) {
        if (playback != from) {
            return;
        }
        from.close();
        playback = null;
        try {
            playback = ReplayPlayback.open(minecraft, from.file(), clock, millis, camera);
        } catch (IOException e) {
            LOGGER.warn("Couldn't jump back in the replay {}", from.file(), e);
            tell(minecraft, "Couldn't jump back", e.getMessage() != null ? e.getMessage() : "");
        }
    }

    @Override
    public void openReplays() {
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.gui.setScreen(new ReplayListScreen(minecraft.gui.screen()));
    }

    @Override
    public void openTimeline() {
        Minecraft minecraft = Minecraft.getInstance();
        if (playback != null) {
            minecraft.gui.setScreen(new ReplayTimelineScreen(this));
        }
    }

    private static void tell(Minecraft minecraft, String title, String message) {
        SystemToast.addOrUpdate(
                minecraft.gui.toastManager(), PROBLEM, Component.literal(title), Component.literal(message));
    }
}
