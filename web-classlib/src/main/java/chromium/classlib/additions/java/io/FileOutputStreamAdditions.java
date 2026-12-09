package chromium.classlib.additions.java.io;

import chromium.classlib.InstanceMethod;
import chromium.classlib.nio.FileChannels;
import chromium.classlib.substitutes.java.nio.channels.TFileChannel;
import java.io.FileOutputStream;

/** {@code java.io.FileOutputStream} methods TeaVM lacks. */
public final class FileOutputStreamAdditions {

    private FileOutputStreamAdditions() {}

    /**
     * The stream's channel, which writes through the stream and so shares its position. TeaVM's
     * stream hides its file handle, so the channel can't seek or size the file (see
     * {@code chromium.classlib.nio.StreamFileChannel}); locking works.
     */
    @InstanceMethod
    public static TFileChannel getChannel(FileOutputStream self) {
        return FileChannels.of(self);
    }
}
