package incari.client.replay;

import incari.features.replay.format.ReplayHeader;
import incari.features.replay.format.ReplayReader;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import org.jspecify.annotations.Nullable;

/** Where replays are kept: {@code replays/} in the game directory, one {@code .ireplay} file each. */
final class ReplayFiles {

    static final String EXTENSION = ".ireplay";

    private ReplayFiles() {}

    /**
     * One saved replay, as the list shows it.
     *
     * @param header null if the file can't be read, {@code problem} says why
     */
    record Saved(Path file, @Nullable ReplayHeader header, String problem, long size) {}

    static Path folder(Minecraft minecraft) {
        return minecraft.gameDirectory.toPath().resolve("replays");
    }

    /** The saved replays, newest first. Reads only each file's header. */
    static List<Saved> list(Minecraft minecraft) {
        Path folder = folder(minecraft);
        List<Saved> saved = new ArrayList<>();
        if (!Files.isDirectory(folder)) {
            return saved;
        }
        try (Stream<Path> files = Files.list(folder)) {
            for (Path file : (Iterable<Path>) files::iterator) {
                if (!file.getFileName().toString().endsWith(EXTENSION) || !Files.isRegularFile(file)) {
                    continue;
                }
                long size = sizeOf(file);
                try (InputStream in = Files.newInputStream(file)) {
                    saved.add(new Saved(file, ReplayReader.header(in), "", size));
                } catch (IOException e) {
                    saved.add(new Saved(file, null, e.getMessage() != null ? e.getMessage() : "Can't be read", size));
                }
            }
        } catch (IOException e) {
            return saved;
        }
        saved.sort(Comparator.comparingLong(
                        (Saved s) -> s.header() != null ? s.header().startedAt() : 0)
                .reversed()
                .thenComparing(s -> s.file().getFileName().toString()));
        return saved;
    }

    private static long sizeOf(Path file) {
        try {
            return Files.size(file);
        } catch (IOException e) {
            return 0;
        }
    }

    /** The file's name without its extension. */
    static String title(Path file) {
        String name = file.getFileName().toString();
        return name.endsWith(EXTENSION) ? name.substring(0, name.length() - EXTENSION.length()) : name;
    }

    /** {@code text} as part of a file name: letters, digits, spaces, dots and dashes, short. */
    static String safeName(String text) {
        StringBuilder name = new StringBuilder(Math.min(text.length(), 40));
        for (int i = 0; i < text.length() && name.length() < 40; i++) {
            char c = text.charAt(i);
            boolean plain = (c >= 'a' && c <= 'z')
                    || (c >= 'A' && c <= 'Z')
                    || (c >= '0' && c <= '9')
                    || c == ' '
                    || c == '.'
                    || c == '-'
                    || c == '_';
            name.append(plain ? c : '_');
        }
        String trimmed = name.toString().trim();
        return trimmed.isEmpty() || trimmed.startsWith(".") ? "world" : trimmed;
    }
}
