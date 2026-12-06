package incari.features.replay;

import static org.assertj.core.api.Assertions.assertThat;

import incari.framework.setting.BooleanSetting;
import incari.framework.setting.Key;
import incari.framework.testing.TestGame;
import incari.framework.testing.TestReplay;
import org.junit.jupiter.api.Test;

class ReplayModuleTest {

    private final ReplayModule module = new ReplayModule();
    private final TestGame game = new TestGame(module);
    private final TestReplay replay = game.replay;

    @Test
    void recordsServersWhileOnAndStopsWhenOff() {
        assertThat(replay.servers).isFalse();
        module.setEnabled(true);
        assertThat(replay.servers).isTrue();
        assertThat(replay.singleplayer).isFalse();

        ((BooleanSetting) module.settings().get("singleplayer")).set(true);
        assertThat(replay.singleplayer).isTrue();
        ((BooleanSetting) module.settings().get("servers")).set(false);
        assertThat(replay.servers).isFalse();

        module.setEnabled(false);
        assertThat(replay.singleplayer).isFalse();
    }

    @Test
    void settingsChangedWhileOffWaitForItToBeOn() {
        ((BooleanSetting) module.settings().get("singleplayer")).set(true);
        assertThat(replay.singleplayer).isFalse();
        module.setEnabled(true);
        assertThat(replay.singleplayer).isTrue();
    }

    @Test
    void theKeysWorkTheReplayBeingWatched() {
        module.setEnabled(true);
        replay.watching = true;
        replay.length = 120_000;
        replay.position = 30_000;

        press(ReplayModule.KEY_K);
        assertThat(replay.paused).isTrue();
        press(ReplayModule.KEY_K);
        assertThat(replay.paused).isFalse();

        press(ReplayModule.RIGHT);
        assertThat(replay.position).isEqualTo(40_000);
        press(ReplayModule.LEFT);
        press(ReplayModule.LEFT);
        assertThat(replay.position).isEqualTo(20_000);

        press(ReplayModule.UP);
        assertThat(replay.speed).isEqualTo(2);
        press(ReplayModule.DOWN);
        press(ReplayModule.DOWN);
        assertThat(replay.speed).isEqualTo(0.5F);

        press(ReplayModule.KEY_B);
        assertThat(replay.timelinesOpened).isEqualTo(1);
    }

    @Test
    void theKeysDoNothingOutsideAReplay() {
        module.setEnabled(true);
        press(ReplayModule.KEY_K);
        press(ReplayModule.RIGHT);
        press(ReplayModule.KEY_B);
        assertThat(replay.paused).isFalse();
        assertThat(replay.position).isZero();
        assertThat(replay.timelinesOpened).isZero();
    }

    @Test
    void theMenuButtonOpensTheReplays() {
        module.setEnabled(true);
        assertThat(module.menuButtons()).singleElement().satisfies(button -> {
            assertThat(button.label()).isEqualTo("Replays");
            button.action().run();
        });
        assertThat(replay.listsOpened).isEqualTo(1);
    }

    @Test
    void theLightShowsWhileRecording() {
        module.setEnabled(true);
        assertThat(game.drawHud().drawn).noneMatch(line -> line.contains("REC"));
        replay.recording = true;
        replay.recordedMillis = 83_400;
        assertThat(game.drawHud().drawn).anyMatch(line -> line.startsWith("text \"REC 1:23\""));
    }

    @Test
    void theTimelineShowsWhileWatching() {
        module.setEnabled(true);
        assertThat(game.drawHud().drawn).noneMatch(line -> line.contains(" / "));
        replay.watching = true;
        replay.position = 65_000;
        replay.length = 600_000;
        replay.paused = true;
        assertThat(game.drawHud().drawn)
                .anyMatch(line -> line.startsWith("text \"1:05 / 10:00\""))
                .anyMatch(line -> line.startsWith("text \"Paused  1x\""));
    }

    private void press(int scancode) {
        game.press(Key.keyboard(scancode));
        game.tick();
    }
}
