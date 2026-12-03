package engine;

import hud.BuffHud;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;
import screen.Screen;

import static org.junit.jupiter.api.Assertions.assertTrue;

class BuffHudRenderingTest {
    private static final int SCREEN_WIDTH = 448;
    private static final int SCREEN_HEIGHT = 160;
    private final DrawManager drawManager = Core.getDrawManager();

    @Test
    void countdownsRenderInNormalAndWarningColors() throws Exception {
        Screen screen = new Screen(SCREEN_WIDTH, SCREEN_HEIGHT, 60);
        List<BuffHud.Indicator> indicators = Arrays.asList(
                BuffHud.buildIndicators(Collections.singletonMap(
                        "Hyperfire", 8L)).get(0),
                BuffHud.buildIndicators(Collections.singletonMap(
                        "Shield", 2L)).get(0));

        drawManager.initDrawing(screen);
        try {
            drawManager.drawBuffs(screen, indicators);

            assertTrue(hasColor(0, 45, SCREEN_WIDTH, 23, Color.CYAN),
                    "An active buff should use the normal HUD color");
            assertTrue(hasColor(0, 65, SCREEN_WIDTH, 23, Color.ORANGE),
                    "A nearly expired buff should use the warning color");
        } finally {
            drawManager.completeDrawing(screen);
        }
    }

    private BufferedImage backBuffer() throws Exception {
        Field field = DrawManager.class.getDeclaredField("backBuffer");
        field.setAccessible(true);
        return (BufferedImage) field.get(null);
    }

    private boolean hasColor(final int x, final int y, final int width,
            final int height, final Color color) throws Exception {
        BufferedImage image = backBuffer();
        for (int pixelX = x; pixelX < x + width; pixelX++) {
            for (int pixelY = y; pixelY < y + height; pixelY++) {
                if (image.getRGB(pixelX, pixelY) == color.getRGB())
                    return true;
            }
        }
        return false;
    }
}
