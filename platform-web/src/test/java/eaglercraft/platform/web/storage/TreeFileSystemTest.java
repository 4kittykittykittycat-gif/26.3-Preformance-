package eaglercraft.platform.web.storage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.teavm.runtime.fs.VirtualFile;
import org.teavm.runtime.fs.VirtualFileAccessor;

/** The tree as TeaVM's file classes use it, through {@code VirtualFile} and its accessors. */
class TreeFileSystemTest {

    private long time = 1_000;
    private TreeFileSystem files;

    @BeforeEach
    void setUp() throws IOException {
        files = new TreeFileSystem(new Journal("/eaglercraft", List.of("/eaglercraft/dropped")), () -> time);
        files.setWorkingDirectory("/eaglercraft/game");
    }

    @Test
    void pathsAreNormalizedAndRelativeOnesStartAtTheWorkingDirectory() {
        assertThat(files.normalize("/a//b/./c/../d/")).isEqualTo("/a/b/d");
        assertThat(files.normalize("/..")).isEqualTo("/");
        assertThat(files.normalize("options.txt")).isEqualTo("/eaglercraft/game/options.txt");
        assertThat(files.canonicalize("../x")).isEqualTo("/eaglercraft/x");
        assertThat(files.getUserDir()).isEqualTo("/eaglercraft/game");
        assertThat(files.getFile("/").isDirectory()).isTrue();
    }

    @Test
    void filesAreCreatedWrittenAndRead() throws IOException {
        VirtualFile game = files.getFile("/eaglercraft/game");
        assertThat(game.createFile("options.txt")).isTrue();
        assertThat(game.createFile("options.txt")).isFalse();
        write("/eaglercraft/game/options.txt", "fov:90");
        assertThat(read("/eaglercraft/game/options.txt")).isEqualTo("fov:90");
        assertThat(files.getFile("options.txt").length()).isEqualTo(6);
        assertThat(game.listFiles()).containsExactly("options.txt");
        assertThat(files.getFile("/eaglercraft/game/options.txt").isFile()).isTrue();
        assertThat(files.getFile("/eaglercraft/game/options.txt/x").exists()).isFalse();
    }

    @Test
    void writingWithoutReadingReplacesTheContentsButReadWriteKeepsThem() throws IOException {
        files.getFile("/eaglercraft/game").createFile("f");
        write("/eaglercraft/game/f", "hello world");
        // RandomAccessFile(file, "rw"): TeaVM's own file system empties the file here, the JDK doesn't.
        VirtualFileAccessor both = files.getFile("/eaglercraft/game/f").createAccessor(true, true, false);
        assertThat(both.size()).isEqualTo(11);
        both.seek(6);
        both.write(bytes("there"), 0, 5);
        both.close();
        assertThat(read("/eaglercraft/game/f")).isEqualTo("hello there");
        // FileOutputStream(file): a new file's worth.
        write("/eaglercraft/game/f", "hi");
        assertThat(read("/eaglercraft/game/f")).isEqualTo("hi");
        // FileOutputStream(file, true): appended.
        VirtualFileAccessor append = files.getFile("/eaglercraft/game/f").createAccessor(false, true, true);
        append.write(bytes("!"), 0, 1);
        assertThat(read("/eaglercraft/game/f")).isEqualTo("hi!");
    }

    @Test
    void aSeekPastTheEndLeavesZerosAndAShrinkForgetsWhatWasCut() throws IOException {
        files.getFile("/eaglercraft/game").createFile("f");
        VirtualFileAccessor file = files.getFile("/eaglercraft/game/f").createAccessor(true, true, false);
        file.write(bytes("abcdef"), 0, 6);
        file.resize(2);
        file.seek(4);
        file.write(bytes("z"), 0, 1);
        assertThat(file.size()).isEqualTo(5);
        byte[] all = new byte[5];
        file.seek(0);
        assertThat(file.read(all, 0, 5)).isEqualTo(5);
        assertThat(all).containsExactly('a', 'b', 0, 0, 'z');
        assertThat(file.read(all, 0, 5)).isZero();
    }

    @Test
    void foldersAreMadeListedAndDeletedWhenEmpty() {
        VirtualFile game = files.getFile("/eaglercraft/game");
        assertThat(game.createDirectory("saves")).isTrue();
        assertThat(game.createDirectory("saves")).isFalse();
        assertThat(files.getFile("/eaglercraft/game/saves").createDirectory("World")).isTrue();
        assertThat(files.getFile("/eaglercraft/game/saves").delete()).isFalse();
        assertThat(files.getFile("/eaglercraft/game/saves/World").delete()).isTrue();
        assertThat(files.getFile("/eaglercraft/game/saves").delete()).isTrue();
        assertThat(files.getFile("/eaglercraft/game/saves").exists()).isFalse();
        assertThat(files.getFile("/").delete()).isFalse();
    }

    @Test
    void createFileInAMissingFolderFails() {
        assertThatThrownBy(() -> files.getFile("/eaglercraft/nowhere").createFile("x"))
                .isInstanceOf(IOException.class);
    }

    @Test
    void renamesMoveFilesAndReplaceFilesButNotFolders() throws IOException {
        VirtualFile game = files.getFile("/eaglercraft/game");
        game.createFile("servers123.dat");
        write("/eaglercraft/game/servers123.dat", "new");
        game.createFile("servers.dat");
        write("/eaglercraft/game/servers.dat", "old");
        assertThat(game.adopt(files.getFile("/eaglercraft/game/servers123.dat"), "servers.dat"))
                .isTrue();
        assertThat(read("/eaglercraft/game/servers.dat")).isEqualTo("new");
        assertThat(files.getFile("/eaglercraft/game/servers123.dat").exists()).isFalse();

        game.createDirectory("dir");
        files.getFile("/eaglercraft/game/dir").createFile("inside");
        assertThat(game.adopt(files.getFile("/eaglercraft/game/servers.dat"), "dir")).isFalse();
        // A folder can't go inside itself.
        assertThat(files.getFile("/eaglercraft/game/dir").adopt(files.getFile("/eaglercraft/game/dir"), "again"))
                .isFalse();
        assertThat(files.getFile("/eaglercraft").adopt(files.getFile("/eaglercraft/game/dir"), "moved"))
                .isTrue();
        assertThat(files.getFile("/eaglercraft/moved/inside").isFile()).isTrue();
    }

    @Test
    void anOpenFileKeepsWorkingAfterItsDeleted() throws IOException {
        files.getFile("/eaglercraft/game").createFile("f");
        VirtualFileAccessor open = files.getFile("/eaglercraft/game/f").createAccessor(true, true, false);
        assertThat(files.getFile("/eaglercraft/game/f").delete()).isTrue();
        open.write(bytes("still"), 0, 5);
        assertThat(open.size()).isEqualTo(5);
        assertThat(files.getFile("/eaglercraft/game/f").exists()).isFalse();
    }

    @Test
    void timesFollowWrites() throws IOException {
        files.getFile("/eaglercraft/game").createFile("f");
        time = 5_000;
        write("/eaglercraft/game/f", "x");
        assertThat(files.getFile("/eaglercraft/game/f").lastModified()).isEqualTo(5_000);
        assertThat(files.getFile("/eaglercraft/game/f").setLastModified(42)).isTrue();
        assertThat(files.getFile("/eaglercraft/game/f").lastModified()).isEqualTo(42);
    }

    @Test
    void readOnlyFilesRefuseWriters() throws IOException {
        files.getFile("/eaglercraft/game").createFile("f");
        assertThat(files.getFile("/eaglercraft/game/f").setReadOnly(true)).isTrue();
        assertThat(files.getFile("/eaglercraft/game/f").canWrite()).isFalse();
        assertThat(files.getFile("/eaglercraft/game/f").createAccessor(false, true, false))
                .isNull();
        assertThat(files.getFile("/eaglercraft/game/f").createAccessor(true, false, false))
                .isNotNull();
    }

    @Test
    void storedFilesLoadWithoutCountingAsChanges() throws IOException {
        files.load("/eaglercraft/game/servers.dat", false, 77, bytes("stored"));
        files.load("/eaglercraft/game/saves", true, 78, null);
        assertThat(read("/eaglercraft/game/servers.dat")).isEqualTo("stored");
        assertThat(files.getFile("/eaglercraft/game/servers.dat").lastModified()).isEqualTo(77);
        assertThat(files.getFile("/eaglercraft/game/saves").isDirectory()).isTrue();
        assertThat(files.hasChanges()).isFalse();
    }

    private void write(String path, String text) throws IOException {
        VirtualFileAccessor accessor = files.getFile(path).createAccessor(false, true, false);
        byte[] bytes = bytes(text);
        accessor.write(bytes, 0, bytes.length);
        accessor.close();
    }

    private String read(String path) throws IOException {
        VirtualFileAccessor accessor = files.getFile(path).createAccessor(true, false, false);
        byte[] bytes = new byte[accessor.size()];
        int read = accessor.read(bytes, 0, bytes.length);
        accessor.close();
        return new String(bytes, 0, read, StandardCharsets.UTF_8);
    }

    static byte[] bytes(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }
}
