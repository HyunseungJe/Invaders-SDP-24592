package launcher;

import java.awt.Color;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.Taskbar;
import java.awt.Window;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/** A blue launch button, distinct from the game's green ship. */
final class LauncherIcon {
    private LauncherIcon() { }

    static BufferedImage image(int size) {
        BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        var graphics = image.createGraphics();
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        graphics.scale(size / 32.0, size / 32.0);
        graphics.setColor(new Color(120, 200, 255));
        graphics.fillRoundRect(2, 2, 28, 28, 8, 8);
        graphics.setColor(new Color(8, 10, 28));
        graphics.fillPolygon(new int[] { 12, 12, 23 }, new int[] { 8, 24, 16 }, 3);
        graphics.dispose();
        return image;
    }

    static void applyTo(Window window) {
        List<Image> icons = new ArrayList<>();
        for (int size : new int[] { 16, 24, 32, 48, 64, 128, 256, 512 }) icons.add(image(size));
        window.setIconImages(icons);
        try {
            if (Taskbar.isTaskbarSupported()) {
                Taskbar taskbar = Taskbar.getTaskbar();
                if (taskbar.isSupported(Taskbar.Feature.ICON_IMAGE)) taskbar.setIconImage(icons.get(icons.size() - 1));
            }
        } catch (UnsupportedOperationException | SecurityException ignored) {
            // Keep the window icon when application/Dock integration is unavailable.
        }
    }
}
