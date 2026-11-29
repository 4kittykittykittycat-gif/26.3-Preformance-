package incari.client.render;

import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Optional;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.SpriteContents;
import org.joml.Matrix4f;
import org.jspecify.annotations.Nullable;

/**
 * Motion blur (the Motion Blur module): each frame of the world is mixed with the blurred frame
 * before it, so what moves leaves a trail. The HUD and menus are drawn after, sharp.
 *
 * <p>The mix is the game's own animated-sprite pipeline, which mixes two textures by a factor: the
 * browser build already has it translated (ADR 0007), so no shader of Incari's is needed. Its
 * vertex shader reads the factor from the first vertex's index, in thousandths, as the game's
 * sprite animations pass it. One full-screen pass and one copy a frame while it's on; nothing
 * while it's off.
 *
 * <p>The factor follows the frame time, so the trail lasts as long at 30 frames a second as at 144:
 * the strength is the share of the last frame kept at 60.
 *
 * <p>Render thread only.
 */
public final class MotionBlur {

    private static final float MAX_STRENGTH = 0.95F;

    private static float strength;
    private static boolean valid;
    private static long lastNanos;
    private static @Nullable TextureTarget history;
    private static @Nullable TextureTarget mixed;
    private static @Nullable GpuBuffer screenQuad;

    private MotionBlur() {}

    /** {@code Game.motionBlur}'s: 0 turns it off and frees its textures. */
    public static void strength(float value) {
        strength = Math.clamp(value, 0, MAX_STRENGTH);
        if (strength == 0) {
            free();
        }
    }

    /**
     * Hook ({@code GameRenderer.render}, after the level and its post effects, before the GUI):
     * blurs the world on {@code main}.
     */
    public static void apply(RenderTarget main) {
        if (strength == 0) {
            return;
        }
        long now = System.nanoTime();
        float frameSeconds = Math.clamp((now - lastNanos) / 1.0E9F, 0.001F, 0.25F);
        lastNanos = now;

        GpuTextureView screen = main.getColorTextureView();
        GpuTexture screenTexture = main.getColorTexture();
        if (screen == null || screenTexture == null) {
            return;
        }
        TextureTarget kept = target(history, main, "Incari motion blur");
        TextureTarget out = target(mixed, main, "Incari motion blur mix");
        history = kept;
        mixed = out;
        GpuTextureView keptView = kept.getColorTextureView();
        GpuTexture keptTexture = kept.getColorTexture();
        GpuTextureView outView = out.getColorTextureView();
        GpuTexture outTexture = out.getColorTexture();
        if (keptView == null || keptTexture == null || outView == null || outTexture == null) {
            return;
        }
        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        if (!valid) {
            // Nothing to mix with yet: the first frame is kept as it is.
            encoder.copyTextureToTexture(screenTexture, keptTexture, 0, 0, 0, 0, 0, main.width, main.height);
            valid = true;
            return;
        }

        float keep = (float) Math.pow(strength, frameSeconds * 60);
        int thousandths = Math.clamp(Math.round(keep * 1000), 0, 1000);
        try (RenderPass pass = encoder.createRenderPass(() -> "Incari motion blur", outView, Optional.empty())) {
            RenderSystem.bindDefaultUniforms(pass);
            pass.setPipeline(RenderSystem.getCompiledPipeline(RenderPipelines.ANIMATE_SPRITE_INTERPOLATE));
            GpuSampler sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
            pass.setUniform("CurrentSprite", screen, sampler);
            pass.setUniform("NextSprite", keptView, sampler);
            pass.setUniform("SpriteAnimationInfo", screenQuad());
            pass.draw(6, 1, thousandths << 3, 0);
        }
        encoder.copyTextureToTexture(outTexture, screenTexture, 0, 0, 0, 0, 0, main.width, main.height);
        // The mix is next frame's history; the old history is next frame's mix target.
        history = out;
        mixed = kept;
    }

    /** Hook ({@code GameRenderer.render}): a frame without the level, so the next starts afresh. */
    public static void skip() {
        valid = false;
    }

    private static TextureTarget target(@Nullable TextureTarget current, RenderTarget main, String label) {
        if (current != null && current.width == main.width && current.height == main.height) {
            return current;
        }
        if (current != null) {
            current.destroyBuffers();
        }
        valid = false;
        return new TextureTarget(label, main.width, main.height, GpuFormat.RGBA8_UNORM, null);
    }

    /** The sprite pipeline's uniforms for one quad over the whole target, made once. */
    private static GpuBuffer screenQuad() {
        GpuBuffer buffer = screenQuad;
        if (buffer == null) {
            ByteBuffer data = ByteBuffer.allocateDirect(SpriteContents.UBO_SIZE).order(ByteOrder.nativeOrder());
            Std140Builder.intoBuffer(data)
                    .putMat4f(new Matrix4f().ortho2D(0, 1, 0, 1))
                    .putMat4f(new Matrix4f())
                    .putFloat(0)
                    .putFloat(0)
                    .putInt(0);
            data.rewind();
            buffer = RenderSystem.getDevice()
                    .createBuffer(() -> "Incari motion blur quad", GpuBuffer.USAGE_UNIFORM, data);
            screenQuad = buffer;
        }
        return buffer;
    }

    private static void free() {
        valid = false;
        if (history != null) {
            history.destroyBuffers();
            history = null;
        }
        if (mixed != null) {
            mixed.destroyBuffers();
            mixed = null;
        }
        if (screenQuad != null) {
            screenQuad.close();
            screenQuad = null;
        }
    }
}
