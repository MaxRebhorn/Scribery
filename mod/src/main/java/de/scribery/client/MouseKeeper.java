package de.scribery.client;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

/**
 * Beim Wechsel zwischen Angeboten und Fragefenster schliesst der Server ein Fenster und oeffnet das naechste; dabei
 * springt die Maus in die Mitte. Hier wird ihre Stelle gemerkt und im neuen Fenster wieder gesetzt.
 */
final class MouseKeeper {
    /** So lange nach dem Klick darf das neue Fenster auf sich warten lassen. */
    private static final long LIMIT_MS = 3000;

    private static double x, y;
    private static long since = -1;

    private MouseKeeper() {}

    static void remember() {
        var mouse = Minecraft.getInstance().mouseHandler;
        x = mouse.xpos();
        y = mouse.ypos();
        since = Util.getMillis();
    }

    static void restore() {
        if (since < 0) return;
        boolean fresh = Util.getMillis() - since < LIMIT_MS;
        since = -1;
        if (fresh) GLFW.glfwSetCursorPos(Minecraft.getInstance().getWindow().getWindow(), x, y);
    }
}
