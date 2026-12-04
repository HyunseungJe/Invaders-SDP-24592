package vfx;

import java.awt.Color;
import java.awt.Graphics;

/** Pixel art for the oversized Campaign boss. */
public final class StageEightBossSprite {
    private static final int ROW_HEIGHT = 6;
    private static final String[] PIXELS = {
        "......................++++++++++++......................",
        "....................+++oooooooooo+++....................",
        "..................++oooo========oooo++..................",
        "................++ooooo==========ooooo++................",
        "..............+++ooooooo++++++++ooooooo+++..............",
        "..............++ooooooo++======++ooooooo++..............",
        "..++ooooooo++++oooooo+++OOOOOOOO+++oooooo++++ooooooo++..",
        ".++ooooooooooooo+oooo+++OO@@@@OO+++oooo+ooooooooooooo++.",
        ".++==========oooooooo+++OO@@@@OO+++oooooooo==========++.",
        "++OOOOoooo=======oooo++OO@@@@@@OO++oooo=======ooooOOOO++",
        "++OOOOooooOOOOOOOoooo++OO@@@@@@OO++ooooOOOOOOOooooOOOO++",
        "++====----OOOOOOO----++OO@@@@@@OO++----OOOOOOO----====++",
        ".++-----oo=======o---++OOO@@@@OOO++---o=======oo-----++.",
        ".+++-----ooooooo-----+++OO@@@@OO+++-----ooooooo-----+++.",
        "..+++----=======-----++++OOOOOO++++-----=======----+++..",
        "....++---------++..++ooo========ooo++..++---------++....",
        ".....++oooooo++.....+++----------+++.....++oooooo++.....",
        ".......+===+.........++oooooooooo++.........+===+.......",
        "......................++========++......................",
        "........................++OOOO++........................"
    };

    public static final int WIDTH = 416;
    public static final int HEIGHT = PIXELS.length * ROW_HEIGHT;

    static final Color SHADE = new Color(63, 31, 54);
    static final Color HULL = new Color(117, 45, 67);
    static final Color ARMOR = new Color(234, 89, 91);
    private static final Color LIGHT = new Color(255, 138, 88);
    static final Color CORE = new Color(255, 201, 117);
    static final Color GLOW = new Color(255, 241, 188);

    private StageEightBossSprite() {
    }

    public static void draw(final Graphics graphics, final int x, final int y) {
        int columns = PIXELS[0].length();
        for (int row = 0; row < PIXELS.length; row++) {
            for (int column = 0; column < columns; column++) {
                char pixel = PIXELS[row].charAt(column);
                if (pixel == '.')
                    continue;
                graphics.setColor(switch (pixel) {
                    case '-' -> SHADE;
                    case 'o' -> HULL;
                    case '+' -> ARMOR;
                    case '=' -> LIGHT;
                    case 'O' -> CORE;
                    case '@' -> GLOW;
                    default -> throw new IllegalStateException("Unknown boss sprite pixel: " + pixel);
                });
                int left = column * WIDTH / columns;
                int right = (column + 1) * WIDTH / columns;
                graphics.fillRect(x + left, y + row * ROW_HEIGHT, right - left, ROW_HEIGHT);
            }
        }
    }
}
