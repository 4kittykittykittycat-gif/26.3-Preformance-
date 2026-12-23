package eaglercraft.client.eo;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Locale;
import java.util.Set;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

/** Who sent a chat line, in the formats servers use. */
class ChromiumTagTest {

    private static final Set<String> HERE = Set.of("maz_35", "bob");

    private static @Nullable String sender(Component line) {
        return ChromiumTag.sender(line, name -> HERE.contains(name.toLowerCase(Locale.ROOT)));
    }

    private static @Nullable String sender(String line) {
        return sender(Component.literal(line));
    }

    @Test
    void findsTheSenderInAnyFormat() {
        for (String line : new String[] {
            "<maz_35> hi",
            "[VIP] maz_35: hi",
            "[VIP] maz_35 : hi",
            "[Lobby] Owner | maz_35 \u00bb hi",
            "maz_35 \u279c hi",
            "\u2605 maz_35 [Lv. 50] hi",
            "\u00a7c[\u00a74Owner\u00a7c] \u00a7lmaz_35\u00a7r \u00a78\u00bb \u00a7fhi",
            "\u00a7x\u00a7f\u00a7f\u00a70\u00a70\u00a70\u00a70m\u00a71a\u00a72z\u00a73_\u00a743\u00a755 hi",
            "Global > maz_35: hi",
            "maz_35 hi bob"
        }) {
            assertThat(sender(line)).as(line).isEqualTo("maz_35");
        }
    }

    @Test
    void onlyTheSenderCounts() {
        assertThat(sender("<Bob> maz_35 is cool")).isEqualTo("Bob");
        assertThat(sender("<Stranger> maz_35 is cool")).isNull();
        assertThat(sender("[MOD] Stranger: hi maz_35")).isNull();
        assertThat(sender("hello everyone")).isNull();
        assertThat(sender("maz_35 joined the game")).isNull();
        assertThat(sender("[+] maz_35 has joined!")).isNull();
        assertThat(sender("maz_35 was slain by Zombie")).isNull();
        assertThat(sender(Component.translatable("multiplayer.player.joined", "maz_35"))).isNull();
    }

    @Test
    void findsNamesColouredLetterByLetterAndNicknames() {
        MutableComponent rainbow = Component.empty();
        int color = 0;
        for (char c : "maz_35".toCharArray()) {
            rainbow.append(Component.literal(String.valueOf(c)).withColor(0x102030 * ++color));
        }
        assertThat(sender(Component.literal("[Owner] ").append(rainbow).append(" hi"))).isEqualTo("maz_35");

        Component nickname = Component.literal("~The Boss")
                .withStyle(Style.EMPTY.withClickEvent(new ClickEvent.SuggestCommand("/msg maz_35 ")));
        assertThat(sender(Component.literal("[Owner] ").append(nickname).append(" \u00bb hi")))
                .isEqualTo("maz_35");
    }
}
