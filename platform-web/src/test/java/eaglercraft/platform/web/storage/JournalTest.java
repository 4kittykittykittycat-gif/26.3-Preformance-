package eaglercraft.platform.web.storage;

import static eaglercraft.platform.web.storage.TreeFileSystemTest.bytes;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.teavm.runtime.fs.VirtualFile;
import org.teavm.runtime.fs.VirtualFileAccessor;

/** What a flush tells the store, for the ways the game changes its files. */
class JournalTest {

    private TreeFileSystem files;

    @BeforeEach
    void setUp() throws IOException {
        files = new TreeFileSystem(
                new Journal("/eaglercraft", List.of("/eaglercraft/dropped", "/eaglercraft/classpath")), () -> 1_000);
        files.load("/eaglercraft/game", true, 1, null);
        files.load("/eaglercraft/dropped", true, 1, null);
        files.collectChanges();
    }

    @Test
    void aNewFileIsSentWholeOnce() throws IOException {
        game().createFile("options.txt");
        write("/eaglercraft/game/options.txt", "fov:90\n");
        write("/eaglercraft/game/options.txt", "fov:100\n");
        assertThat(describe(files.collectChanges())).containsExactly("write /eaglercraft/game/options.txt 8 @0 fov:100\n");
        assertThat(files.hasChanges()).isFalse();
        assertThat(files.collectChanges()).isEmpty();
    }

    @Test
    void writesToAnExistingFileSendOnlyWhatChanged() throws IOException {
        files.load("/eaglercraft/game/r.0.0.mca", false, 1, bytes("0123456789"));
        VirtualFileAccessor region = files.getFile("/eaglercraft/game/r.0.0.mca").createAccessor(true, true, false);
        region.seek(2);
        region.write(bytes("ab"), 0, 2);
        region.seek(6);
        region.write(bytes("cd"), 0, 2);
        assertThat(describe(files.collectChanges())).containsExactly("write /eaglercraft/game/r.0.0.mca 10 @2 ab45cd");
        region.resize(4);
        assertThat(describe(files.collectChanges())).containsExactly("write /eaglercraft/game/r.0.0.mca 4 @0 -");
    }

    @Test
    void aFileTheStoreFailedToKeepIsSentWholeAgain() throws IOException {
        files.load("/eaglercraft/game/r.0.0.mca", false, 1, bytes("0123456789"));
        VirtualFileAccessor region = files.getFile("/eaglercraft/game/r.0.0.mca").createAccessor(true, true, false);
        region.seek(2);
        region.write(bytes("ab"), 0, 2);
        files.collectChanges();
        // That range never reached the store: what's sent now must cover it too.
        files.resend("/eaglercraft/game/r.0.0.mca");
        assertThat(describe(files.collectChanges())).containsExactly("write /eaglercraft/game/r.0.0.mca 10 @0 01ab456789");
    }

    @Test
    void aDeleteTheStoreFailedToKeepIsSentAgain() throws IOException {
        files.resend("/eaglercraft/game/gone.txt");
        assertThat(describe(files.collectChanges())).containsExactly("delete /eaglercraft/game/gone.txt");
    }

    @Test
    void writesFarApartAreSentApart() throws IOException {
        // A region file's write: the chunk's offset in the header, then its sectors much further on.
        files.load("/eaglercraft/game/r.0.0.mca", false, 1, new byte[20_000]);
        VirtualFileAccessor region = files.getFile("/eaglercraft/game/r.0.0.mca").createAccessor(true, true, false);
        region.seek(16_384);
        region.write(bytes("chunk"), 0, 5);
        region.seek(8);
        region.write(bytes("hd"), 0, 2);
        assertThat(describe(files.collectChanges()))
                .containsExactly(
                        "write /eaglercraft/game/r.0.0.mca 20000 @8 hd", "write /eaglercraft/game/r.0.0.mca 20000 @16384 chunk");
    }

    @Test
    void theServerListsSafeReplaceLeavesTheNewFileInPlace() throws IOException {
        files.load("/eaglercraft/game/servers.dat", false, 1, bytes("old"));
        // Util.safeReplaceFile: a temporary file, the old one moved to a backup, then the rename.
        game().createFile("servers42.dat");
        write("/eaglercraft/game/servers42.dat", "new");
        game().adopt(files.getFile("/eaglercraft/game/servers.dat"), "servers.dat_old");
        game().adopt(files.getFile("/eaglercraft/game/servers42.dat"), "servers.dat");
        assertThat(describe(files.collectChanges()))
                .containsExactly(
                        "write /eaglercraft/game/servers.dat 3 @0 new",
                        "write /eaglercraft/game/servers.dat_old 3 @0 old",
                        "delete /eaglercraft/game/servers42.dat");
    }

    @Test
    void aNewFolderIsSentWithEverythingInIt() throws IOException {
        game().createDirectory("resourcepacks");
        files.getFile("/eaglercraft/game/resourcepacks").createFile("pack.zip");
        write("/eaglercraft/game/resourcepacks/pack.zip", "PK");
        assertThat(describe(files.collectChanges()))
                .containsExactly(
                        "mkdir /eaglercraft/game/resourcepacks", "write /eaglercraft/game/resourcepacks/pack.zip 2 @0 PK");
    }

    @Test
    void aMovedFolderIsSentWholeAtItsNewPathAndDeletedAtItsOld() throws IOException {
        files.load("/eaglercraft/game/saves/A/level.dat", false, 1, bytes("L"));
        files.getFile("/eaglercraft/game/saves").adopt(files.getFile("/eaglercraft/game/saves/A"), "B");
        assertThat(describe(files.collectChanges()))
                .containsExactly(
                        "mkdir /eaglercraft/game/saves/B",
                        "write /eaglercraft/game/saves/B/level.dat 1 @0 L",
                        "delete /eaglercraft/game/saves/A");
    }

    @Test
    void aDeletedFolderIsOneDelete() throws IOException {
        files.load("/eaglercraft/game/saves/A/level.dat", false, 1, bytes("L"));
        files.getFile("/eaglercraft/game/saves/A/level.dat").delete();
        files.getFile("/eaglercraft/game/saves/A").delete();
        assertThat(describe(files.collectChanges())).containsExactly("delete /eaglercraft/game/saves/A");
    }

    @Test
    void aFileCreatedAndDeletedInOneFrameStillDeletesWhateverWasStored() throws IOException {
        game().createFile("tmp");
        write("/eaglercraft/game/tmp", "x");
        files.getFile("/eaglercraft/game/tmp").delete();
        // The store may have a file there from before; deleting nothing is harmless.
        assertThat(describe(files.collectChanges())).containsExactly("delete /eaglercraft/game/tmp");
    }

    @Test
    void transientFoldersAndPathsOutsideTheRootArentSent() throws IOException {
        files.getFile("/eaglercraft/dropped").createDirectory("1");
        files.getFile("/eaglercraft/dropped/1").createFile("pack.zip");
        write("/eaglercraft/dropped/1/pack.zip", "PK");
        files.getFile("/").createDirectory("tmp");
        files.getFile("/tmp").createFile("x");
        assertThat(files.collectChanges()).isEmpty();
    }

    @Test
    void aFileCopiedOutOfATransientFolderIsSent() throws IOException {
        files.load("/eaglercraft/dropped/1/pack.zip", false, 1, bytes("PK"));
        files.getFile("/eaglercraft/game").createDirectory("resourcepacks");
        files.getFile("/eaglercraft/game/resourcepacks").adopt(files.getFile("/eaglercraft/dropped/1/pack.zip"), "pack.zip");
        assertThat(describe(files.collectChanges()))
                .containsExactly(
                        "mkdir /eaglercraft/game/resourcepacks", "write /eaglercraft/game/resourcepacks/pack.zip 2 @0 PK");
    }

    @Test
    void settingATimeSendsNoBytes() throws IOException {
        files.load("/eaglercraft/game/level.dat", false, 1, bytes("L"));
        files.getFile("/eaglercraft/game/level.dat").setLastModified(99);
        assertThat(files.collectChanges()).singleElement().satisfies(op -> {
            assertThat(op.data()).isNull();
            assertThat(op.lastModified()).isEqualTo(99);
            assertThat(op.size()).isEqualTo(1);
        });
    }

    private VirtualFile game() {
        return files.getFile("/eaglercraft/game");
    }

    private void write(String path, String text) throws IOException {
        VirtualFileAccessor accessor = files.getFile(path).createAccessor(false, true, false);
        byte[] bytes = bytes(text);
        accessor.write(bytes, 0, bytes.length);
        accessor.close();
    }

    private static List<String> describe(List<StoreOp> ops) {
        return ops.stream()
                .map(op -> switch (op.kind()) {
                    case MKDIR -> "mkdir " + op.path();
                    case DELETE -> "delete " + op.path();
                    case WRITE -> {
                        byte[] data = op.data();
                        yield "write " + op.path() + " " + op.size() + " @" + op.at() + " "
                                + (data == null ? "-" : new String(data, StandardCharsets.UTF_8));
                    }
                })
                .toList();
    }
}
