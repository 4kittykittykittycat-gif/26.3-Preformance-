package eaglercraft.client.resources;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

/** What {@link RelayDownload} makes of a web server's answers. */
class RelayDownloadTest {

    private static byte[] bytes(String text) {
        return text.getBytes(StandardCharsets.ISO_8859_1);
    }

    @Test
    void readsPlainAndChunkedBodies() throws IOException {
        assertThat(RelayDownload.parse(bytes("HTTP/1.1 200 OK\r\nContent-Length: 3\r\n\r\nabcXX"), 10).body())
                .isEqualTo(bytes("abc"));
        assertThat(RelayDownload.parse(bytes("HTTP/1.0 200 OK\r\n\r\nabc"), 10).body())
                .isEqualTo(bytes("abc"));
        assertThat(RelayDownload.parse(
                                bytes("HTTP/1.1 200 OK\r\ntransfer-encoding: chunked\r\n\r\n3;x\r\nabc\r\n2\r\nde\r\n0\r\n\r\n"),
                                10)
                        .body())
                .isEqualTo(bytes("abcde"));
    }

    @Test
    void saysWhereAFileMoved() throws IOException {
        assertThat(RelayDownload.parse(bytes("HTTP/1.1 302 Found\r\nLocation: https://x.y/z\r\n\r\n"), 10)
                        .movedTo())
                .isEqualTo("https://x.y/z");
    }

    @Test
    void refusesErrorsAndHalves() {
        assertThatThrownBy(() -> RelayDownload.parse(bytes("HTTP/1.1 404 Not Found\r\n\r\n"), 10))
                .isInstanceOf(IOException.class);
        assertThatThrownBy(() -> RelayDownload.parse(bytes("HTTP/1.1 200 OK\r\nContent-Length: 9\r\n\r\nabc"), 10))
                .isInstanceOf(IOException.class);
        assertThatThrownBy(() -> RelayDownload.parse(bytes("HTTP/1.1 200 OK\r\n\r\nabcdefghijk"), 10))
                .isInstanceOf(IOException.class);
    }
}
