package eaglercraft.app.web;

import eaglercraft.client.eo.EoPage;
import org.jspecify.annotations.Nullable;
import org.teavm.jso.JSBody;
import org.teavm.jso.typedarrays.Int8Array;

/** Eaglercraft Online's side of the page ({@code eo.ts}), for the game. */
final class WebEoPage implements EoPage {

    static void install() {
        EoPage.install(new WebEoPage());
    }

    @Override
    public String call(String name, String... arguments) {
        String answer = run(name, String.join("\u0000", arguments), arguments.length);
        return answer == null ? "" : answer;
    }

    @Override
    public byte @Nullable [] bytes(String name) {
        Int8Array answer = take(name);
        return answer == null ? null : answer.copyToJavaArray();
    }

    @Override
    public void guestBytes(int guest, byte[] bytes) {
        send(guest, Int8Array.copyFromJavaArray(bytes));
    }

    @JSBody(
            params = {"name", "joined", "count"},
            script = "var f = globalThis[name]; if (typeof f !== 'function') return '';"
                    + "var r = f.apply(null, count ? joined.split('\\u0000') : []);"
                    + "return r === undefined || r === null ? '' : String(r);")
    private static native @Nullable String run(String name, String joined, int count);

    @JSBody(
            params = "name",
            script = "var f = globalThis[name]; var r = typeof f === 'function' ? f() : null;"
                    + "return r ? new Int8Array(r.buffer, r.byteOffset, r.byteLength) : null;")
    private static native @Nullable Int8Array take(String name);

    @JSBody(
            params = {"guest", "bytes"},
            script = "eoGuestSend(guest, new Uint8Array(bytes.buffer, bytes.byteOffset, bytes.byteLength));")
    private static native void send(int guest, Int8Array bytes);
}
