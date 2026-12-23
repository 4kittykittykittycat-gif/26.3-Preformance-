package eaglercraft.client.resources;

import eaglercraft.client.net.WispServers;
import eaglercraft.net.wisp.WispAddress;
import eaglercraft.net.wisp.WispConnection;
import eaglercraft.platform.api.net.NetConnection;
import eaglercraft.platform.api.net.PlatformNetwork;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import net.minecraft.client.Minecraft;
import org.jspecify.annotations.Nullable;

/**
 * An {@code http://} download through the region's relay, the way the game reaches the server itself. A page on https may
 * not load http at all, and many servers have their resource packs there.
 */
final class RelayDownload {

    private static final int TIMEOUT_SECONDS = 180;

    private RelayDownload() {}

    /** An answer: the body, or where the file has moved to. */
    record Answer(byte @Nullable [] body, @Nullable String movedTo) {}

    /** The body of {@code url}; follows redirects as long as they stay on http, else returns where they lead. */
    static Answer get(PlatformNetwork network, String url, int maxBytes) throws IOException {
        String at = url;
        for (int hop = 0; hop < 6; hop++) {
            Answer answer = one(network, at, maxBytes);
            String to = answer.movedTo();
            if (to == null) {
                return answer;
            }
            if (to.startsWith("/")) {
                String rest = at.substring(7);
                int slash = rest.indexOf('/');
                at = "http://" + (slash < 0 ? rest : rest.substring(0, slash)) + to;
            } else if (to.regionMatches(true, 0, "http://", 0, 7)) {
                at = to;
            } else {
                return answer;
            }
        }
        throw new IOException(url + " redirects too often");
    }

    private static Answer one(PlatformNetwork network, String url, int maxBytes) throws IOException {
        String rest = url.substring(7);
        int hash = rest.indexOf('#');
        rest = hash < 0 ? rest : rest.substring(0, hash);
        int slash = rest.indexOf('/');
        String authority = slash < 0 ? rest : rest.substring(0, slash);
        String path = slash < 0 ? "/" : rest.substring(slash);
        int colon = authority.lastIndexOf(':');
        String host = colon < 0 ? authority : authority.substring(0, colon);
        int port;
        try {
            port = colon < 0 ? 80 : Integer.parseInt(authority.substring(colon + 1));
        } catch (NumberFormatException e) {
            throw new IOException("Not a web address: " + url, e);
        }
        String request = "GET " + path + " HTTP/1.1\r\nHost: " + authority + "\r\nConnection: close\r\n\r\n";
        Exchange exchange = new Exchange(request.getBytes(StandardCharsets.UTF_8), maxBytes);
        // Sockets belong to the game's thread.
        Minecraft.getInstance().execute(() -> {
            try {
                exchange.attach(WispConnection.open(
                        network, new WispAddress(WispServers.signInProxy(), host, port), exchange));
            } catch (RuntimeException e) {
                exchange.closed(e);
            }
        });
        try {
            return parse(exchange.result.get(TIMEOUT_SECONDS, TimeUnit.SECONDS), maxBytes);
        } catch (ExecutionException e) {
            Throwable cause = e.getCause();
            throw new IOException("Couldn't fetch " + url + ": " + (cause == null ? e : cause).getMessage(), e);
        } catch (TimeoutException e) {
            throw new IOException(url + " took too long", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Interrupted", e);
        } finally {
            Minecraft.getInstance().execute(exchange::close);
        }
    }

    /** An HTTP/1.1 answer that ended with its connection, or with its Content-Length. */
    static Answer parse(byte[] answer, int maxBytes) throws IOException {
        int end = headEnd(answer, answer.length);
        if (end < 0) {
            throw new IOException("No answer");
        }
        String head = new String(answer, 0, end, StandardCharsets.ISO_8859_1);
        String[] status = head.split(" ", 3);
        int code;
        try {
            code = Integer.parseInt(status.length > 1 ? status[1].trim() : "");
        } catch (NumberFormatException e) {
            throw new IOException("No status", e);
        }
        String location = field(head, "location");
        if (code >= 300 && code < 400 && location != null) {
            return new Answer(null, location);
        }
        if (code < 200 || code >= 300) {
            throw new IOException("Answered " + code);
        }
        int start = end + 4;
        byte[] body;
        if ("chunked".equalsIgnoreCase(field(head, "transfer-encoding"))) {
            body = chunks(answer, start);
        } else {
            String length = field(head, "content-length");
            int size = length == null ? answer.length - start : Integer.parseInt(length);
            if (answer.length - start < size) {
                throw new IOException("Cut off");
            }
            body = Arrays.copyOfRange(answer, start, start + size);
        }
        if (body.length > maxBytes) {
            throw new IOException("Larger than " + maxBytes + " bytes");
        }
        return new Answer(body, null);
    }

    private static byte[] chunks(byte[] answer, int start) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream(answer.length - start);
        int at = start;
        while (true) {
            int line = at;
            while (line + 1 < answer.length && !(answer[line] == '\r' && answer[line + 1] == '\n')) {
                line++;
            }
            if (line + 1 >= answer.length) {
                throw new IOException("Cut off");
            }
            String text = new String(answer, at, line - at, StandardCharsets.ISO_8859_1);
            int extension = text.indexOf(';');
            int size;
            try {
                size = Integer.parseInt((extension < 0 ? text : text.substring(0, extension)).trim(), 16);
            } catch (NumberFormatException e) {
                throw new IOException("Bad chunk", e);
            }
            at = line + 2;
            if (size == 0) {
                return out.toByteArray();
            }
            if (size < 0 || answer.length - at < size + 2) {
                throw new IOException("Cut off");
            }
            out.write(answer, at, size);
            at += size + 2;
        }
    }

    /** Where the empty line after the headers begins, or -1. */
    private static int headEnd(byte[] data, int length) {
        for (int i = 0; i + 3 < length; i++) {
            if (data[i] == '\r' && data[i + 1] == '\n' && data[i + 2] == '\r' && data[i + 3] == '\n') {
                return i;
            }
        }
        return -1;
    }

    private static @Nullable String field(String head, String name) {
        for (String line : head.split("\r\n", -1)) {
            int colon = line.indexOf(':');
            if (colon > 0 && line.substring(0, colon).trim().toLowerCase(Locale.ROOT).equals(name)) {
                return line.substring(colon + 1).trim();
            }
        }
        return null;
    }

    /** One request and everything that comes back. The connection's events come on the game's thread. */
    private static final class Exchange implements NetConnection.Listener {

        private final byte[] request;
        private final long limit;
        private final ByteArrayOutputStream answer = new ByteArrayOutputStream();
        final CompletableFuture<byte[]> result = new CompletableFuture<>();
        private @Nullable NetConnection connection;
        private boolean connectedEarly;
        /** How long the whole answer is, once its headers said so; -1 before, or if they don't. */
        private long whole = -1;

        private boolean headRead;

        Exchange(byte[] request, int maxBytes) {
            this.request = request;
            this.limit = (long) maxBytes + maxBytes / 64 + (1 << 20);
        }

        void attach(NetConnection opened) {
            connection = opened;
            if (connectedEarly) {
                ask(opened);
            }
        }

        private void ask(NetConnection to) {
            to.send(ByteBuffer.wrap(request));
            to.flush();
        }

        void close() {
            NetConnection current = connection;
            if (current != null) {
                current.close();
            }
        }

        @Override
        public void connected() {
            NetConnection current = connection;
            if (current == null) {
                connectedEarly = true;
            } else {
                ask(current);
            }
        }

        @Override
        public void received(ByteBuffer data) {
            if (result.isDone()) {
                return;
            }
            byte[] bytes = new byte[data.remaining()];
            data.get(bytes);
            answer.write(bytes, 0, bytes.length);
            if (answer.size() > limit) {
                result.completeExceptionally(new IOException("It is too large"));
                return;
            }
            if (!headRead && answer.size() < 1 << 16) {
                byte[] soFar = answer.toByteArray();
                int end = headEnd(soFar, soFar.length);
                if (end >= 0) {
                    headRead = true;
                    String length = field(new String(soFar, 0, end, StandardCharsets.ISO_8859_1), "content-length");
                    try {
                        whole = length == null ? -1 : end + 4 + Long.parseLong(length);
                    } catch (NumberFormatException e) {
                        whole = -1;
                    }
                }
            }
            if (whole >= 0 && answer.size() >= whole) {
                result.complete(answer.toByteArray());
            }
        }

        @Override
        public void closed(@Nullable Throwable cause) {
            if (cause != null && answer.size() == 0) {
                result.completeExceptionally(cause);
            } else {
                result.complete(answer.toByteArray());
            }
        }
    }
}
