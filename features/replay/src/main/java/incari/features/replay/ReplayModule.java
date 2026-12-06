package incari.features.replay;

import incari.framework.Category;
import incari.framework.Module;
import incari.framework.game.Replay;
import incari.framework.hud.Anchor;
import incari.framework.hud.HudCanvas;
import incari.framework.hud.HudElement;
import incari.framework.hud.TextElement;
import incari.framework.hud.Tone;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.IntSetting;
import incari.framework.setting.Key;
import incari.framework.setting.KeySetting;
import org.jspecify.annotations.Nullable;

/**
 * Replay (ADR 0078): while it's on, each world joined is recorded as the client heard it, and the
 * saved replays can be watched again from a free camera, as the Replay Mod does. Recording and
 * playing are the client's ({@link Replay}); this module says what to record, and gives the
 * player keys, a recording light and a timeline while watching.
 */
public final class ReplayModule extends Module {

    /** Scancodes (USB HID) of the default keys. */
    static final int KEY_B = 5;

    static final int KEY_K = 14;
    static final int RIGHT = 79;
    static final int LEFT = 80;
    static final int DOWN = 81;
    static final int UP = 82;

    final BooleanSetting servers = settings()
            .bool("servers", "Record servers", true)
            .describedAs("Records each server you join, from the moment you're in.");
    final BooleanSetting singleplayer = settings()
            .bool("singleplayer", "Record singleplayer", false)
            .describedAs("Records your singleplayer worlds too.");
    final IntSetting skip = settings()
            .integer("skip", "Jump by (seconds)", 1, 60, 10)
            .describedAs("How far the back and forward keys jump while watching.");
    final KeySetting pause = settings()
            .key("pause", "Play/pause key", Key.keyboard(KEY_K))
            .describedAs("Pauses or plays the replay you're watching.");
    final KeySetting back = settings()
            .key("back", "Back key", Key.keyboard(LEFT))
            .describedAs("Jumps back in the replay you're watching.");
    final KeySetting forward = settings()
            .key("forward", "Forward key", Key.keyboard(RIGHT))
            .describedAs("Jumps forward in the replay you're watching.");
    final KeySetting faster = settings()
            .key("faster", "Faster key", Key.keyboard(UP))
            .describedAs("Plays the replay you're watching faster, up to 4x.");
    final KeySetting slower = settings()
            .key("slower", "Slower key", Key.keyboard(DOWN))
            .describedAs("Plays the replay you're watching slower, down to 0.25x.");
    final KeySetting timeline = settings()
            .key("timeline", "Timeline key", Key.keyboard(KEY_B))
            .describedAs("Opens the timeline of the replay you're watching, to jump with the mouse.");

    /** Replay, off until the player turns it on. */
    @SuppressWarnings("this-escape") // Listeners and HUD are registered before the system holds it.
    public ReplayModule() {
        super("replay", "Replay", "Record what you play and watch it again from any angle.", Category.UTILITY);
        settings()
                .action("open", "Saved replays", "Open", () -> replay().openReplays())
                .describedAs("Lists your replays, to watch, download or delete.");
        menuButton("replays", "Replays", "replay", () -> replay().openReplays());
        servers.onChange(this::applyRecording);
        singleplayer.onChange(this::applyRecording);
        pause.onPress(() -> {
            Replay replay = replay();
            if (replay.watching()) {
                replay.setPaused(!replay.paused());
            }
        });
        back.onPress(() -> jump(-1));
        forward.onPress(() -> jump(1));
        faster.onPress(() -> {
            Replay replay = replay();
            if (replay.watching()) {
                replay.setSpeed(ReplayClock.step(replay.speed(), true));
            }
        });
        slower.onPress(() -> {
            Replay replay = replay();
            if (replay.watching()) {
                replay.setSpeed(ReplayClock.step(replay.speed(), false));
            }
        });
        timeline.onPress(() -> {
            Replay replay = replay();
            if (replay.watching()) {
                replay.openTimeline();
            }
        });
        hud(new RecordingLight());
        hud(new Timeline());
    }

    @Override
    protected void onEnable() {
        applyRecording();
    }

    @Override
    protected void onDisable() {
        replay().record(false, false);
    }

    private void applyRecording() {
        if (isEnabled()) {
            replay().record(servers.get(), singleplayer.get());
        }
    }

    private Replay replay() {
        return system().game().replay();
    }

    private void jump(int direction) {
        Replay replay = replay();
        if (replay.watching()) {
            replay.seek(Math.max(0, replay.position() + direction * 1000L * skip.get()));
        }
    }

    /** "REC 1:23" in the top left while recording. */
    final class RecordingLight extends TextElement {

        private long shownSecond = -1;
        private String text = "";

        RecordingLight() {
            super("recording", "Recording light", Anchor.TOP_LEFT, 4, 4);
        }

        @Override
        protected @Nullable String text(HudCanvas canvas) {
            Replay replay = replay();
            if (!replay.recording()) {
                return canvas.editing() ? "REC 0:00" : null;
            }
            long second = replay.recordedMillis() / 1000;
            if (second != shownSecond) {
                shownSecond = second;
                text = "REC " + ReplayTimes.format(second * 1000);
            }
            return text;
        }

        @Override
        protected Tone tone() {
            return Tone.NEGATIVE;
        }

        @Override
        protected String widest() {
            return "REC 00:00";
        }
    }

    /** While watching: how far along the replay is, its time, speed and whether it's paused. */
    final class Timeline extends HudElement {

        static final int WIDTH = 220;
        static final int BAR = 3;

        private long shownSecond = -1;
        private long shownLength = -1;
        private float shownSpeed = -1;
        private int shownState = -1;
        private String left = "";
        private String right = "";

        Timeline() {
            super("timeline", "Timeline", Anchor.BOTTOM, 0, 6);
        }

        @Override
        public boolean isVisible() {
            return replay().watching();
        }

        @Override
        public int width(HudCanvas canvas) {
            return WIDTH;
        }

        @Override
        public int height(HudCanvas canvas) {
            return canvas.lineHeight() + BAR + 9;
        }

        @Override
        public void draw(HudCanvas canvas) {
            Replay replay = replay();
            boolean sample = !replay.watching();
            long position = sample ? 83_000 : replay.position();
            long length = sample ? 300_000 : replay.length();
            float speed = sample ? 1 : replay.speed();
            int state = sample ? 0 : replay.seeking() ? 2 : replay.paused() ? 1 : 0;
            long second = position / 1000;
            if (second != shownSecond || length != shownLength) {
                shownSecond = second;
                shownLength = length;
                left = ReplayTimes.format(position) + (length > 0 ? " / " + ReplayTimes.format(length) : "");
            }
            if (speed != shownSpeed || state != shownState) {
                shownSpeed = speed;
                shownState = state;
                String status = state == 2 ? "Catching up" : state == 1 ? "Paused" : "";
                right = status.isEmpty() ? ReplayTimes.speed(speed) : status + "  " + ReplayTimes.speed(speed);
            }
            int height = height(canvas);
            canvas.fill(0, 0, WIDTH, height, Tone.BACKGROUND);
            canvas.text(left, 4, 3, Tone.TEXT);
            canvas.text(right, WIDTH - 4 - canvas.textWidth(right), 3, state == 0 ? Tone.MUTED : Tone.WARNING);
            int barY = height - BAR - 3;
            canvas.fill(4, barY, WIDTH - 8, BAR, Tone.EDGE);
            if (length > 0) {
                int filled = (int) ((WIDTH - 8) * Math.min(1, position / (double) length));
                canvas.fill(4, barY, filled, BAR, Tone.ACCENT);
            }
        }
    }
}
