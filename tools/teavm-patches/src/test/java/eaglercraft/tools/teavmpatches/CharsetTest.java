package eaglercraft.tools.teavmpatches;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.teavm.classlib.java.nio.charset.TCharset;

/**
 * Runs the patched charset lookup on the JVM. {@code Crypt.digestData} asks for {@code ISO_8859_1},
 * which TeaVM didn't know, so no online-mode server could be joined.
 */
class CharsetTest {

    @ParameterizedTest
    @CsvSource({
        "ISO_8859_1, ISO-8859-1",
        "iso8859-1, ISO-8859-1",
        "latin1, ISO-8859-1",
        "UTF8, UTF-8",
        "utf-8, UTF-8",
        "ASCII, US-ASCII",
        "UTF_16LE, UTF-16LE"
    })
    void takesTheJdksOtherNames(String name, String canonical) {
        assertThat(TCharset.forName(name).name()).isEqualTo(canonical);
        assertThat(java.nio.charset.Charset.forName(name).name()).isEqualTo(canonical);
    }
}
