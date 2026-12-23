package eaglercraft.client.look;

import eaglercraft.client.eo.RealmsScreen;
import eaglercraft.client.platform.PlatformNotices;
import eaglercraft.client.profile.PlayerName;
import eaglercraft.client.profile.ProfileScreen;
import java.util.function.Consumer;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CommonButtons;
import net.minecraft.client.gui.components.LogoRenderer;
import net.minecraft.client.gui.components.PlainTextButton;
import net.minecraft.client.gui.components.SplashRenderer;
import net.minecraft.client.gui.components.SpriteIconButton;
import net.minecraft.client.gui.screens.CreditsAndAttributionScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.options.AccessibilityOptionsScreen;
import net.minecraft.client.gui.screens.options.LanguageSelectScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * The title screen, laid out as in the 1.14.4 game: the panorama, Minecraft's logo and splash, Singleplayer, Multiplayer
 * and Realms, then Options and Edit Profile with Language and Accessibility at their sides, and the account in use.
 *
 * <p>The game's {@code TitleScreen} stays the screen (the game checks for it by class): two hooks hand its layout and its
 * drawing over to this. Render thread.
 */
public final class TitleLook {

    /** Eaglercraft Online's update of this version, one up with every build that goes out. */
    public static final String UPDATE = "U1";

    private static final Component COPYRIGHT = Component.translatable("title.credits");
    private static final String SHORT_COPYRIGHT = "Copyright Mojang AB";
    private static final LogoRenderer LOGO = new LogoRenderer(false);

    private static @Nullable Screen laidOut;
    private static @Nullable SplashRenderer splash;

    private TitleLook() {}

    /** {@code TitleScreen.init}: adds the title screen's widgets with {@code add}. */
    public static boolean init(Screen title, Consumer<AbstractWidget> add) {
        Minecraft minecraft = Minecraft.getInstance();
        Looks.start(minecraft);
        laidOut = title;
        if (splash == null) {
            splash = minecraft.gui.splashManager().getSplash();
        }
        int cx = title.width / 2;
        int y = title.height / 4 + 48;
        add.accept(button(Component.translatable("menu.singleplayer"), cx - 100, y, 200, () -> open(PlatformNotices.singleplayer(title))));
        add.accept(button(
                Component.translatable("menu.multiplayer"), cx - 100, y + 24, 200, () -> open(new JoinMultiplayerScreen(title))));
        add.accept(button(Component.literal("Realms"), cx - 100, y + 48, 200, () -> open(new RealmsScreen(title))));
        add.accept(button(
                Component.translatable("menu.options"),
                cx - 100,
                y + 84,
                98,
                () -> open(new OptionsScreen(title, minecraft.options))));
        add.accept(button(Component.literal("Edit Profile"), cx + 2, y + 84, 98, () -> open(ProfileScreen.from(title))));
        SpriteIconButton language = CommonButtons.language(
                20,
                _ -> open(new LanguageSelectScreen(title, minecraft.options, minecraft.getLanguageManager())),
                true);
        language.setPosition(cx - 124, y + 84);
        add.accept(language);
        SpriteIconButton accessibility = CommonButtons.accessibility(
                20, _ -> open(new AccessibilityOptionsScreen(title, minecraft.options)), true);
        accessibility.setPosition(cx + 104, y + 84);
        add.accept(accessibility);

        Font font = minecraft.font;
        boolean fits = font.width(COPYRIGHT) + font.width(version()) + 10 <= title.width;
        Component copyright = fits ? COPYRIGHT : Component.literal(SHORT_COPYRIGHT);
        int width = font.width(copyright);
        add.accept(new PlainTextButton(
                title.width - width - 2,
                title.height - 10,
                width,
                10,
                copyright,
                _ -> open(new CreditsAndAttributionScreen(title)),
                font));
        return true;
    }

    private static String version() {
        return "Minecraft " + SharedConstants.getCurrentVersion().name() + " " + UPDATE + " by maz_35";
    }

    private static Button button(Component label, int x, int y, int width, Runnable press) {
        return Button.builder(label, _ -> press.run()).bounds(x, y, width, 20).build();
    }

    private static void open(Screen screen) {
        Minecraft.getInstance().gui.setScreen(screen);
    }

    /** Whether the title screen is laid out by this, so drawn by {@link #extractBehind} and {@link #extractFront}. */
    @SuppressWarnings("ReferenceEquality") // the title screen object, not an equal one
    public static boolean active(Screen title) {
        return title == laidOut;
    }

    /** {@code TitleScreen.extractRenderState}, before its widgets. */
    public static void extractBehind(Screen title, GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        Minecraft.getInstance().gameRenderer.panorama().extractRenderState(graphics, title.width, title.height);
    }

    /** {@code TitleScreen.extractRenderState}, after its widgets. */
    public static void extractFront(Screen title, GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        Minecraft minecraft = Minecraft.getInstance();
        LOGO.extractRenderState(graphics, title.width, 1.0F);
        SplashRenderer text = splash;
        if (text != null && !minecraft.options.hideSplashTexts().get()) {
            text.extractRenderState(graphics, title.width, minecraft.font, 1.0F);
        }
        graphics.centeredText(
                minecraft.font,
                "Current Account: " + PlayerName.name(),
                title.width / 2,
                title.height / 4 + 156,
                0xFFB070C0);
        graphics.text(minecraft.font, version(), 2, title.height - 10, 0xFFFFFFFF);
    }
}
