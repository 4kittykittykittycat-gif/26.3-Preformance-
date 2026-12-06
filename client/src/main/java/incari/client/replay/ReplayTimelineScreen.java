package incari.client.replay;

import com.mojang.blaze3d.platform.InputConstants;
import incari.client.ui.Theme;
import incari.client.ui.Ui;
import incari.features.replay.ReplayClock;
import incari.features.replay.ReplayTimes;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * The timeline of the replay being watched (ADR 0078), over the world, which keeps playing: click
 * or drag along the bar to jump there; buttons to jump 10 seconds, pause and change the speed.
 * Space, the arrow keys and Escape work too.
 */
final class ReplayTimelineScreen extends Screen {

    private static final long STEP = 10_000;
    private static final int PAD = 8;
    private static final int BAR_HEIGHT = 6;
    private static final int BUTTON = 52;

    private final Replays replays;
    private int panelX;
    private int panelY;
    private int panelWidth;
    private int panelHeight;
    private int barX;
    private int barY;
    private int barWidth;
    private boolean dragging;
    private @Nullable Button playButton;

    ReplayTimelineScreen(Replays replays) {
        super(Component.literal("Replay timeline"));
        this.replays = replays;
    }

    @Override
    protected void init() {
        panelWidth = Math.min(this.width - 16, 360);
        panelHeight = PAD + 10 + 4 + BAR_HEIGHT + 6 + Theme.CONTROL_HEIGHT + PAD;
        panelX = (this.width - panelWidth) / 2;
        panelY = this.height - panelHeight - 8;
        barX = panelX + PAD;
        barWidth = panelWidth - 2 * PAD;
        barY = panelY + PAD + 10 + 4;
        int y = barY + BAR_HEIGHT + 6;
        // Six buttons in the panel's width, narrower on the smallest screens.
        int each = Math.min(BUTTON, (barWidth - 5 * 2) / 6);
        int x = panelX + (panelWidth - (6 * each + 5 * 2)) / 2;
        add(Ui.button(Component.literal("-10s"), each, () -> replays.seek(replays.position() - STEP)), x, y);
        x += each + 2;
        playButton = add(Ui.button(playLabel(), each, this::togglePause), x, y);
        x += each + 2;
        add(Ui.button(Component.literal("+10s"), each, () -> replays.seek(replays.position() + STEP)), x, y);
        x += each + 2;
        add(Ui.button(Component.literal("Slower"), each, () -> replays.setSpeed(step(false))), x, y);
        x += each + 2;
        add(Ui.button(Component.literal("Faster"), each, () -> replays.setSpeed(step(true))), x, y);
        x += each + 2;
        add(Ui.button(CommonComponents.GUI_DONE, each, this::onClose), x, y);
    }

    private Button add(Button button, int x, int y) {
        button.setPosition(x, y);
        return addRenderableWidget(button);
    }

    private float step(boolean up) {
        return ReplayClock.step(replays.speed(), up);
    }

    private void togglePause() {
        replays.setPaused(!replays.paused());
    }

    private Component playLabel() {
        return Component.literal(replays.paused() ? "Play" : "Pause");
    }

    @Override
    public void tick() {
        if (!replays.watching()) {
            onClose();
            return;
        }
        Button button = playButton;
        if (button != null) {
            button.setMessage(playLabel());
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        // The replay is what's being looked at: no blur, no tint.
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        graphics.fill(panelX, panelY, panelX + panelWidth, panelY + panelHeight, Theme.GLASS_SOLID);
        long position = replays.position();
        long length = replays.length();
        String time = ReplayTimes.format(position) + (length > 0 ? " / " + ReplayTimes.format(length) : "");
        graphics.text(this.font, time, barX, panelY + PAD, Theme.TEXT, false);
        String state = replays.seeking() ? "Catching up  " : replays.paused() ? "Paused  " : "";
        String right = state + ReplayTimes.speed(replays.speed());
        graphics.text(this.font, right, barX + barWidth - this.font.width(right), panelY + PAD, Theme.MUTED, false);
        graphics.fill(barX, barY, barX + barWidth, barY + BAR_HEIGHT, Theme.BUTTON);
        if (length > 0) {
            int filled = (int) (barWidth * Math.min(1, position / (double) length));
            graphics.fill(barX, barY, barX + filled, barY + BAR_HEIGHT, Theme.ACCENT);
            if (overBar(mouseX, mouseY)) {
                long at = timeAt(mouseX);
                String tip = ReplayTimes.format(at);
                int tipX = Math.max(
                        panelX,
                        Math.min(panelX + panelWidth - this.font.width(tip), mouseX - this.font.width(tip) / 2));
                graphics.text(this.font, tip, tipX, barY - 11, Theme.ACCENT, true);
            }
        }
        super.extractRenderState(graphics, mouseX, mouseY, a);
    }

    private boolean overBar(double x, double y) {
        return x >= barX && x <= barX + barWidth && y >= barY - 3 && y <= barY + BAR_HEIGHT + 3;
    }

    private long timeAt(double x) {
        double fraction = Math.max(0, Math.min(1, (x - barX) / barWidth));
        return (long) (fraction * replays.length());
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT
                && replays.length() > 0
                && overBar(event.x(), event.y())) {
            dragging = true;
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (dragging) {
            dragging = false;
            // One jump, where the drag ended: a jump back means playing from the start again.
            replays.seek(timeAt(event.x()));
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        switch (event.key()) {
            case InputConstants.KEY_SPACE -> togglePause();
            case InputConstants.KEY_LEFT -> replays.seek(replays.position() - STEP);
            case InputConstants.KEY_RIGHT -> replays.seek(replays.position() + STEP);
            case InputConstants.KEY_UP -> replays.setSpeed(step(true));
            case InputConstants.KEY_DOWN -> replays.setSpeed(step(false));
            default -> {
                return super.keyPressed(event);
            }
        }
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
