package incari.client.look;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import incari.client.ui.Logo;
import incari.client.ui.MenuBackdrop;
import incari.client.ui.RoundRects;
import incari.client.ui.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

/**
 * The loading screen in the client's look: the menus' photo ({@link MenuBackdrop}), Incari's mark
 * in a soft glow, and a loading bar drawn as the mark's comet, an ice-blue trail with a bright head.
 * The game's {@code LoadingOverlay} stays the overlay and keeps its timing (when it fades in and
 * out); two hooks hand its backdrop and its logo and bar over to this.
 *
 * <p>It draws during the first resource reload, so it uses nothing a reload loads: no text (the
 * fonts aren't there yet), only the photo and the mark, read from the class path, and the look's
 * painted shapes. The same screen starts the title, so the fade out into it changes nothing behind.
 *
 * <p>Render thread.
 */
public final class LoadingLook {

    /** The backdrop when the player asked for a dark loading screen (Monochrome Logo). */
    private static final int DARK = 0xFF0C131B;

    private LoadingLook() {}

    /** {@code LoadingOverlay}'s backdrop, over the whole screen at {@code alpha} (0 to 255). */
    public static void background(GuiGraphicsExtractor graphics, int width, int height, int alpha) {
        float fade = Math.max(0, Math.min(255, alpha)) / 255.0F;
        if (Minecraft.getInstance().options.darkMojangStudiosBackground().get()) {
            graphics.fill(0, 0, width, height, ARGB.multiplyAlpha(DARK, fade));
            return;
        }
        graphics.fill(0, 0, width, height, ARGB.multiplyAlpha(0xFFEF323D, fade)); // Mojang Studios' red
    }

    /**
     * {@code LoadingOverlay}'s logo and bar: the mark at {@code markAlpha} (0 to 1) and the bar
     * toward {@code progress} (0 to 1) at {@code barAlpha}, for {@code owner}, the overlay. Returns
     * false: the game draws its own logo and bar.
     */
    @SuppressWarnings("ReferenceEquality") // the overlay object, not an equal one
    public static boolean content(
            Object owner, GuiGraphicsExtractor graphics, float markAlpha, float progress, float barAlpha) {
        return false;
    }
}
