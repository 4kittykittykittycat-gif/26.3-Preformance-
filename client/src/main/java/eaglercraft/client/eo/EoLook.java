package eaglercraft.client.eo;

import eaglercraft.client.singleplayer.WorldRealm;
import eaglercraft.client.ui.EditedScreen;
import eaglercraft.client.ui.ScreenEdits;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.layouts.GridLayout;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/** Eaglercraft Online's edits to the game's own screens, and what it does each client tick. */
public final class EoLook {

    private EoLook() {}

    public static void start() {
        ScreenEdits.edit(JoinMultiplayerScreen.class, EoLook::multiplayer);
    }

    public static void tick(Minecraft minecraft) {
        // The first start's question about the narrator, which a browser doesn't have. Ticks run while the game loads,
        // before it picks its first screen.
        minecraft.options.onboardAccessibility = false;
        EoAccounts.tick(minecraft);
        WorldRealm.tick(minecraft);
        ChromiumTag.tick(minecraft);
    }

    /**
     * The game's Friends key and buttons: Realms are how friends play together here. Always true: Mojang's friends
     * never open.
     */
    public static boolean openFriends(@Nullable Screen parent) {
        Minecraft minecraft = Minecraft.getInstance();
        if (parent != null && WorldRealm.available()) {
            minecraft.gui.setScreen(new RealmHostScreen(parent));
        } else if (parent instanceof TitleScreen) {
            minecraft.gui.setScreen(new RealmsScreen(parent));
        }
        return true;
    }

    /** The pause menu's Realms, in a world of the player's own that can be opened. */
    public static boolean addPauseButton(GridLayout.RowHelper row) {
        if (!WorldRealm.available()) {
            return false;
        }
        row.addChild(
                Button.builder(Component.literal("Realms"), _ -> {
                            Minecraft minecraft = Minecraft.getInstance();
                            var pause = minecraft.gui.screen();
                            if (pause != null) {
                                minecraft.gui.setScreen(new RealmHostScreen(pause));
                            }
                        })
                        .width(204)
                        .build(),
                2);
        return true;
    }

    /** The Regions chip in the corner, and the title clear of it in a narrow window. */
    private static void multiplayer(EditedScreen<JoinMultiplayerScreen> edited) {
        for (AbstractWidget widget : edited.widgets()) {
            if (widget instanceof StringWidget && widget.getY() < 33 && widget.getX() < 154) {
                widget.setX(154);
            }
        }
        edited.add(new Chip(edited.screen()));
    }

    private static final class Chip extends AbstractWidget {
        private final JoinMultiplayerScreen screen;

        Chip(JoinMultiplayerScreen screen) {
            super(4, 3, 142, 28, Component.literal("Regions"));
            this.screen = screen;
        }

        @Override
        protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
            Regions.chip(graphics, Minecraft.getInstance().font, isHovered());
        }

        @Override
        public void onClick(MouseButtonEvent event, boolean doubleClick) {
            Minecraft.getInstance().gui.setScreen(new RegionsScreen(screen));
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }
}
