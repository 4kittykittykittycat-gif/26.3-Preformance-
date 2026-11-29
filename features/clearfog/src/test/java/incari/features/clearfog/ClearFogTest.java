package incari.features.clearfog;

import static org.assertj.core.api.Assertions.assertThat;

import incari.framework.testing.TestGame;
import org.junit.jupiter.api.Test;

class ClearFogTest {

    private final ClearFog module = new ClearFog();
    private final TestGame game = new TestGame(module);

    @Test
    void clearsTheChosenFogsWhileOnAndGivesTheGamesBack() {
        assertThat(game.clearWaterFog).isFalse();
        module.setEnabled(true);
        assertThat(game.clearWaterFog).isTrue();
        assertThat(game.clearLavaFog).isTrue();
        assertThat(game.clearSnowFog).isTrue();

        module.lava.set(false);
        game.tick();
        assertThat(game.clearWaterFog).isTrue();
        assertThat(game.clearLavaFog).isFalse();

        module.setEnabled(false);
        assertThat(game.clearWaterFog).isFalse();
        assertThat(game.clearSnowFog).isFalse();
    }
}
