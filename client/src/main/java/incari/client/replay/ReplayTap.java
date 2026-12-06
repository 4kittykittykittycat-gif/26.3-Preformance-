package incari.client.replay;

import incari.client.singleplayer.ChannelLink;
import incari.client.singleplayer.WorkerWorlds;
import incari.features.replay.format.ReplayHeader;
import incari.framework.lang.Lang;
import io.netty.buffer.ByteBuf;
import io.netty.channel.Channel;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.local.LocalAddress;
import java.net.SocketAddress;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.ProtocolInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.login.ClientboundLoginFinishedPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.component.SwingAnimation;
import org.jspecify.annotations.Nullable;

/**
 * Recording (ADR 0078): which worlds the Replay module wants recorded, and the recording under way.
 * One hook in the game's packet decoder ({@link #decoded}) hands it every packet the client
 * decodes; a recording starts at the server's login reply on a connection of a kind that's
 * recorded, and ends when that connection closes.
 */
public final class ReplayTap {

    private static final SystemToast.SystemToastId SAVED = new SystemToast.SystemToastId();
    private static final DateTimeFormatter FILE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH.mm.ss", Locale.ROOT);

    private static volatile boolean servers;
    private static volatile boolean singleplayer;
    private static volatile @Nullable ReplayRecorder recorder;

    private ReplayTap() {}

    /** Which worlds joined from now are recorded (the module's settings). Game thread. */
    static void record(boolean servers, boolean singleplayer) {
        ReplayTap.servers = servers;
        ReplayTap.singleplayer = singleplayer;
        ReplayRecorder current = recorder;
        if (current != null && !(current.singleplayer() ? singleplayer : servers)) {
            end(current);
        }
    }

    /** The recording under way, or null. */
    static @Nullable ReplayRecorder recording() {
        ReplayRecorder current = recorder;
        return current != null && !current.finished() ? current : null;
    }

    /**
     * Hook ({@code PacketDecoder.decode}, after a packet is decoded): {@code length} bytes just read
     * from {@code input} made {@code packet}. Network thread; a length check when not recording.
     */
    @SuppressWarnings("ReferenceEquality") // the recording's own channel, not an equal one
    public static void decoded(
            ChannelHandlerContext ctx, ProtocolInfo<?> info, Packet<?> packet, ByteBuf input, int length) {
        if (info.flow() != PacketFlow.CLIENTBOUND) {
            return;
        }
        ReplayRecorder current = recorder;
        Channel channel = ctx.channel();
        if (current != null && current.channel() == channel) {
            current.received(info, packet, input, input.readerIndex() - length, length);
            return;
        }
        if (packet instanceof ClientboundLoginFinishedPacket && (servers || singleplayer)) {
            ReplayRecorder started = start(channel);
            if (started != null) {
                started.received(info, packet, input, input.readerIndex() - length, length);
            }
        }
    }

    /**
     * Hook ({@code LivingEntity.swing}, when a swing starts): the client's own player's swings are
     * recorded, as no server sends them back. Game thread.
     */
    public static void swung(LivingEntity entity, InteractionHand hand, SwingAnimation animation) {
        ReplayRecorder current = recorder;
        if (current != null && entity.level().isClientSide()) {
            current.swung(entity, hand, animation);
        }
    }

    /** Once a client tick: the player's own movement into the recording. */
    static void tick(Minecraft minecraft) {
        ReplayRecorder current = recorder;
        if (current == null) {
            return;
        }
        if (current.finished() || !current.channel().isOpen()) {
            end(current);
            return;
        }
        current.tick(minecraft);
    }

    private static @Nullable ReplayRecorder start(Channel channel) {
        SocketAddress address = channel.remoteAddress();
        if (address instanceof ReplayLink.Address) {
            // A replay being watched isn't recorded again.
            return null;
        }
        boolean local = address instanceof ChannelLink.Address || address instanceof LocalAddress;
        if (!(local ? singleplayer : servers)) {
            return null;
        }
        ReplayRecorder previous = recorder;
        if (previous != null) {
            end(previous);
        }
        Minecraft minecraft = Minecraft.getInstance();
        ServerData server = minecraft.getCurrentServer();
        String title = server != null ? server.name : local ? worldName(minecraft) : String.valueOf(address);
        ReplayHeader header = new ReplayHeader(
                SharedConstants.getProtocolVersion(),
                0,
                System.currentTimeMillis(),
                title,
                SharedConstants.getCurrentVersion().name(),
                minecraft.getUser().getName());
        Path file = ReplayFiles.folder(minecraft)
                .resolve(FILE_TIME.format(LocalDateTime.now(ZoneId.systemDefault())) + " " + ReplayFiles.safeName(title)
                        + ReplayFiles.EXTENSION);
        ReplayRecorder started = ReplayRecorder.start(channel, file, header, local);
        if (started == null) {
            return null;
        }
        recorder = started;
        channel.closeFuture().addListener(future -> end(started));
        return started;
    }

    /** The singleplayer world's name: its folder's, in a worker or on the game's own server. */
    private static String worldName(Minecraft minecraft) {
        String folder = WorkerWorlds.worldFolder();
        if (folder != null) {
            return folder;
        }
        IntegratedServer server = minecraft.getSingleplayerServer();
        return server != null ? server.getWorldData().getLevelName() : "Singleplayer";
    }

    private static void end(ReplayRecorder ending) {
        if (recorder == ending) {
            recorder = null;
        }
        if (ending.finished()) {
            return;
        }
        ending.finish();
        String name = ReplayFiles.title(ending.file());
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.execute(() -> SystemToast.addOrUpdate(
                minecraft.gui.toastManager(),
                SAVED,
                Component.literal(Lang.tr("Replay saved")),
                Component.literal(name)));
    }
}
