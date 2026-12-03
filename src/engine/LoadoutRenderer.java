package engine;

import java.awt.Color;
import java.awt.Graphics;
import java.awt.Rectangle;
import screen.LoadoutScreen;
import screen.LoadoutScreen.OwnedItem;

final class LoadoutRenderer {
    private static final int MARGIN = 38;
    private static final int ROW_TOP = 108;
    private static final int ROW_HEIGHT = 51;
    private static final String[] ACTIONS = { "Play", "Back" };

    private final DrawContext context;

    LoadoutRenderer(DrawContext context) {
        this.context = context;
    }

    void draw(LoadoutScreen screen, LoadoutScreen.View view) {
        Graphics graphics = context.graphics();
        graphics.setColor(Color.GREEN);
        context.drawCenteredBigString(screen, "Loadout", screen.getHeight() / 6);

        if (view.items().isEmpty()) {
            graphics.setColor(Color.GRAY);
            context.drawCenteredRegularString(screen, "You have no consumables.", 166);
        }
        for (int i = view.firstVisible(); i < view.visibleEnd(); i++) {
            drawRow(screen, view.items().get(i), i - view.firstVisible(),
                    i == view.focusedIndex(), i == view.equippedIndex());
        }

        for (int i = 0; i < ACTIONS.length; i++) {
            graphics.setColor(focusColor(view.focusedIndex() == view.items().size() + i));
            context.drawCenteredRegularString(screen, ACTIONS[i], actionBaseline(screen, i));
        }
        graphics.setColor(Color.GRAY);
        context.drawCenteredRegularString(screen, "Up/Down: select   Space/Enter: confirm",
                screen.getHeight() - 38);
    }

    int optionAt(LoadoutScreen screen, LoadoutScreen.View view, int x, int y) {
        for (int i = view.firstVisible(); i < view.visibleEnd(); i++) {
            if (rowBounds(screen, i - view.firstVisible()).contains(x, y)) return i;
        }
        for (int i = 0; i < ACTIONS.length; i++) {
            int baseline = actionBaseline(screen, i);
            if (Math.abs(x - screen.getWidth() / 2) <= 40 && y >= baseline - 18 && y <= baseline + 6) {
                return view.items().size() + i;
            }
        }
        return -1;
    }

    private void drawRow(LoadoutScreen screen, OwnedItem entry, int row,
            boolean focused, boolean equipped) {
        Graphics graphics = context.graphics();
        Rectangle bounds = rowBounds(screen, row);
        int nameX = bounds.x + 31;
        int right = bounds.x + bounds.width;
        int y = bounds.y;
        context.drawItemSprite(entry.icon(), bounds.x, y + 9, 1);

        graphics.setFont(context.regularFont());
        graphics.setColor(focusColor(focused));
        graphics.drawString(entry.product().getName(), nameX, y + 19);

        graphics.setFont(context.regularFont().deriveFont(12f));
        graphics.setColor(Color.GRAY);
        drawRightAligned(graphics, "Owned ×" + entry.quantity(), right, y + 19);
        graphics.drawString(entry.product().getDescription(), nameX, y + 38);
        if (equipped) {
            graphics.setColor(Color.GREEN);
            drawRightAligned(graphics, "Equipped", right, y + 38);
        }
    }

    private void drawRightAligned(Graphics graphics, String value, int right, int y) {
        graphics.drawString(value, right - graphics.getFontMetrics().stringWidth(value), y);
    }

    private static Rectangle rowBounds(LoadoutScreen screen, int row) {
        return new Rectangle(MARGIN, ROW_TOP + row * ROW_HEIGHT, screen.getWidth() - 2 * MARGIN, ROW_HEIGHT);
    }

    private static int actionBaseline(LoadoutScreen screen, int action) {
        return screen.getHeight() - 132 + action * 34;
    }

    private static Color focusColor(boolean focused) {
        return focused ? Color.GREEN : Color.WHITE;
    }
}
