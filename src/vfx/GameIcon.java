package vfx;

import java.awt.Image;
import java.awt.Taskbar;
import java.awt.Window;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

import engine.GameColors;
import entity.ShipType;

/** Desktop icons drawn from the game's existing player sprite. */
public final class GameIcon {
    private GameIcon() {
    }

    /** Sets window icons before display, and the application icon where supported. */
    public static void applyTo(final Window window) {
        List<Image> icons = new ArrayList<>();
        boolean[][] ship = ShipSprites.forType(ShipType.STANDARD);
        for (int size : new int[] { 16, 24, 32, 48, 64, 128, 256, 512 }) {
            BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
            var graphics = image.createGraphics();
            int scale = Math.max(1, (size - 4) / ship.length);
            int left = (size - ship.length * scale) / 2;
            int top = (size - ship[0].length * scale) / 2;
            graphics.setColor(GameColors.PLAYER);
            for (int x = 0; x < ship.length; x++) {
                for (int y = 0; y < ship[x].length; y++) {
                    if (ship[x][y]) {
                        graphics.fillRect(left + x * scale, top + y * scale, scale, scale);
                    }
                }
            }
            graphics.dispose();
            icons.add(image);
        }
        window.setIconImages(icons);
        try {
            if (Taskbar.isTaskbarSupported()) {
                Taskbar taskbar = Taskbar.getTaskbar();
                if (taskbar.isSupported(Taskbar.Feature.ICON_IMAGE)) {
                    taskbar.setIconImage(icons.get(icons.size() - 1));
                }
            }
        } catch (UnsupportedOperationException | SecurityException ignored) {
            // Window icons remain available when desktop integration is unavailable.
        }
    }
}
