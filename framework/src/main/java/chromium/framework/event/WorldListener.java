package chromium.framework.event;

import chromium.framework.hud.WorldCanvas;

/** Receives {@link Events#WORLD}. */
@FunctionalInterface
public interface WorldListener {

    /** Adds to the world drawn this frame. Hot path: don't allocate. */
    void onWorld(WorldCanvas canvas);
}
