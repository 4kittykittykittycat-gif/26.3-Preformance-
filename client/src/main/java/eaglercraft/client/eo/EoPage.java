package eaglercraft.client.eo;

import org.jspecify.annotations.Nullable;

/** The page's functions (eo.ts), text in and out. The browser build installs them; elsewhere every answer is empty. */
public interface EoPage {

    /** Calls the page's function {@code name}; "" when there is none or it answers nothing. */
    String call(String name, String... arguments);

    /** The bytes the page's function {@code name} answers, or null. */
    byte @Nullable [] bytes(String name);

    /** Bytes the world wrote for a realm's guest. */
    void guestBytes(int guest, byte[] bytes);

    static void install(EoPage page) {
        Installed.page = page;
    }

    static EoPage get() {
        return Installed.page;
    }

    /** The tab-separated answer of {@code name}, at least {@code fields} long. */
    static String[] fields(String name, int fields) {
        String[] answer = get().call(name).split("\t", -1);
        if (answer.length >= fields) {
            return answer;
        }
        String[] padded = java.util.Arrays.copyOf(answer, fields);
        java.util.Arrays.fill(padded, answer.length, fields, "");
        return padded;
    }

    /** The installed page. */
    final class Installed {
        private static EoPage page = new EoPage() {
            @Override
            public String call(String name, String... arguments) {
                return "";
            }

            @Override
            public byte @Nullable [] bytes(String name) {
                return null;
            }

            @Override
            public void guestBytes(int guest, byte[] bytes) {}
        };

        private Installed() {}
    }
}
