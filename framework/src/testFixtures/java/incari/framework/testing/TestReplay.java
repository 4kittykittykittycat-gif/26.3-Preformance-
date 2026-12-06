package incari.framework.testing;

import incari.framework.game.Replay;

/** {@link TestGame}'s replays: what a module asked for, and a replay a test says is being watched. */
public final class TestReplay implements Replay {

    /** Whether servers' worlds are recorded ({@link #record}). */
    public boolean servers;

    /** Whether singleplayer's are. */
    public boolean singleplayer;

    /** Whether a recording is under way, as a test sets it. */
    public boolean recording;

    /** How long it has run. */
    public long recordedMillis;

    /** Whether a replay is being watched, as a test sets it. */
    public boolean watching;

    /** Where in it, as a test sets it or {@link #seek} left it. */
    public long position;

    /** Its length. */
    public long length;

    /** Whether it's paused. */
    public boolean paused;

    /** Whether it's catching up. */
    public boolean seeking;

    /** Its speed. */
    public float speed = 1;

    /** How many times the replay list was opened. */
    public int listsOpened;

    /** How many times the timeline was opened. */
    public int timelinesOpened;

    @Override
    public void record(boolean servers, boolean singleplayer) {
        this.servers = servers;
        this.singleplayer = singleplayer;
    }

    @Override
    public boolean recording() {
        return recording;
    }

    @Override
    public long recordedMillis() {
        return recordedMillis;
    }

    @Override
    public boolean watching() {
        return watching;
    }

    @Override
    public long position() {
        return position;
    }

    @Override
    public long length() {
        return length;
    }

    @Override
    public boolean paused() {
        return paused;
    }

    @Override
    public boolean seeking() {
        return seeking;
    }

    @Override
    public float speed() {
        return speed;
    }

    @Override
    public void setPaused(boolean paused) {
        this.paused = paused;
    }

    @Override
    public void setSpeed(float speed) {
        this.speed = Math.max(0.25F, Math.min(4, speed));
    }

    @Override
    public void seek(long millis) {
        position = Math.max(0, length > 0 ? Math.min(length, millis) : millis);
    }

    @Override
    public void openReplays() {
        listsOpened++;
    }

    @Override
    public void openTimeline() {
        timelinesOpened++;
    }
}
