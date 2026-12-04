package engine;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;

import currency.PlayerAssetsState;
import entity.ShipSkin;
import entity.ShipType;
import screen.ShopScreen.View;
import shop.PermanentUpgrade;
import shop.ShopController.SaveStatus;
import shop.ShopProduct;
import shop.ShopProduct.Category;
import shop.ShopProducts;
import vfx.Icon;
import vfx.ShipSprites;

/** Draws the active catalog tab, its visible rows, and the selected product. */
final class ShopRenderer {
    private static final int MARGIN = 24;
    private static final int LIST_TOP = 122;
    private static final int ROW_HEIGHT = 26;
    private static final int DETAIL_TOP = LIST_TOP + View.VISIBLE_ROWS * ROW_HEIGHT + 10;
    private static final Color PANEL = new Color(21, 25, 47);
    private static final Color DIVIDER = new Color(48, 56, 83);
    private static final Color SELECTED = new Color(24, 57, 52);
    private static final Color MUTED = new Color(155, 167, 194);
    private static final Color WARNING = new Color(255, 193, 109);
    private static final Font BODY = new Font(Font.SANS_SERIF, Font.PLAIN, 13);
    private static final Font LABEL = BODY.deriveFont(Font.BOLD);
    private static final Font SMALL = BODY.deriveFont(11f);
    private static final Font PRODUCT_TITLE = LABEL.deriveFont(17f);

    private final DrawContext context;

    ShopRenderer(final DrawContext context) {
        this.context = context;
    }

    void drawShop(final int width, final int height, final View view) {
        Graphics graphics = context.graphics();

        drawText(graphics, "SHOP", MARGIN, 43, width / 2 - MARGIN,
                context.bigFont(), GameColors.HIGHLIGHT);
        String credits = view.assets().getBalance() + " Credits";
        int creditsWidth = graphics.getFontMetrics(LABEL).stringWidth(credits);
        int creditsX = width - MARGIN - creditsWidth;
        context.drawIcon(Icon.COIN, creditsX - Icon.COIN.getWidth() - 7, 31, 1);
        drawText(graphics, credits, creditsX, 41, creditsWidth, LABEL, GameColors.TEXT);

        if (view.category() == null) {
            drawText(graphics, "No products available.", MARGIN, LIST_TOP + 24,
                    width - 2 * MARGIN, BODY, MUTED);
        } else {
            drawTabs(graphics, width, view);
            drawProducts(graphics, width, view);
            drawDetails(graphics, width, height - 60, view.products().get(view.selectedIndex()), view.assets());
        }
        drawFooter(graphics, width, height, view);
    }

    private void drawTabs(Graphics graphics, int width, View view) {
        int gap = 5;
        int available = width - 2 * MARGIN - gap * (view.categories().size() - 1);
        for (int index = 0; index < view.categories().size(); index++) {
            Category tab = view.categories().get(index);
            boolean active = tab == view.category();
            int x = MARGIN + (index * available / view.categories().size()) + index * gap;
            int tabWidth = (index + 1) * available / view.categories().size()
                    - index * available / view.categories().size();
            graphics.setColor(active ? SELECTED : PANEL);
            graphics.fillRect(x, 63, tabWidth, 30);
            if (active) {
                graphics.setColor(GameColors.HIGHLIGHT);
                graphics.fillRect(x, 91, tabWidth, 2);
            }
            String label = tab.getLabel();
            int labelWidth = graphics.getFontMetrics(LABEL).stringWidth(label);
            drawText(graphics, label, x + Math.max(6, (tabWidth - labelWidth) / 2), 82,
                    tabWidth - 12, LABEL, active ? GameColors.HIGHLIGHT : MUTED);
        }
    }

    private void drawProducts(Graphics graphics, int width, View view) {
        int count = view.products().size();
        int end = Math.min(count, view.firstVisible() + View.VISIBLE_ROWS);
        int right = width - MARGIN;
        boolean scrolls = count > View.VISIBLE_ROWS;
        int rowRight = scrolls ? right - 12 : right;
        drawText(graphics, "PRODUCT", MARGIN + 10, LIST_TOP - 7, 100, SMALL, MUTED);
        String range = (view.firstVisible() + 1) + "-" + end + " of " + count;
        drawRight(graphics, range, rowRight - 10, LIST_TOP - 7, 100, SMALL, MUTED);

        for (int index = view.firstVisible(); index < end; index++) {
            int y = LIST_TOP + (index - view.firstVisible()) * ROW_HEIGHT;
            ShopProduct product = view.products().get(index);
            PermanentUpgrade upgrade = PermanentUpgrade.forProduct(product.getId());
            boolean selected = index == view.selectedIndex();
            graphics.setColor(selected ? SELECTED : PANEL);
            graphics.fillRect(MARGIN, y, rowRight - MARGIN, ROW_HEIGHT - 2);
            if (selected) {
                graphics.setColor(GameColors.HIGHLIGHT);
                graphics.fillRect(MARGIN, y, 3, ROW_HEIGHT - 2);
            }
            drawProductIcon(graphics, product, upgrade, MARGIN + 17, y + 13);

            String status = rowStatus(product, upgrade, view.assets());
            int statusWidth = Math.min(156, graphics.getFontMetrics(SMALL).stringWidth(status));
            int statusX = rowRight - 10 - statusWidth;
            String name = upgrade == null ? product.getName() : upgrade.getName();
            drawText(graphics, name, MARGIN + 32, y + 18, statusX - MARGIN - 42,
                    selected ? LABEL : BODY, GameColors.TEXT);
            drawRight(graphics, status, rowRight - 10, y + 18, statusWidth, SMALL, MUTED);
        }

        if (scrolls) {
            int track = View.VISIBLE_ROWS * ROW_HEIGHT - 2;
            int thumb = Math.max(16, track * View.VISIBLE_ROWS / count);
            int offset = (track - thumb) * view.firstVisible() / (count - View.VISIBLE_ROWS);
            graphics.setColor(DIVIDER);
            graphics.fillRect(right - 4, LIST_TOP, 4, track);
            graphics.setColor(MUTED);
            graphics.fillRect(right - 4, LIST_TOP + offset, 4, thumb);
        }
    }

    private void drawDetails(Graphics graphics, int width, int bottom, ShopProduct product,
            PlayerAssetsState assets) {
        int panelWidth = width - 2 * MARGIN;
        graphics.setColor(PANEL);
        graphics.fillRect(MARGIN, DETAIL_TOP, panelWidth, bottom - DETAIL_TOP);
        graphics.setColor(DIVIDER);
        graphics.drawLine(MARGIN, DETAIL_TOP, width - MARGIN - 1, DETAIL_TOP);

        PermanentUpgrade upgrade = PermanentUpgrade.forProduct(product.getId());
        int x = MARGIN + 14;
        int textWidth = panelWidth - 28;
        int actionY = bottom - 12;
        String name = upgrade == null ? product.getName() : upgrade.getName() + " Upgrade";
        int y = drawWrapped(graphics, name, x, DETAIL_TOP + 24, textWidth, 2, 18, PRODUCT_TITLE,
                GameColors.TEXT);

        boolean isSkin = product.getCategory() == Category.SKIN || product.getFitsLabel() != null;
        if (isSkin) {
            String meta = skinMetaLine(product);
            drawText(graphics, meta, x, y, textWidth, SMALL, GameColors.TEXT);
            y += 16;
            int previewSpace = product.getShipSkin() != null ? 44 : 0;
            int descriptionBottom = actionY - 15 - previewSpace;
            int lines = y <= descriptionBottom ? (descriptionBottom - y) / 16 + 1 : 0;
            y = drawWrapped(graphics, product.getDescription(), x, y, textWidth, Math.max(1, lines), 16, BODY, MUTED);
            if (product.getShipSkin() != null) {
                drawSkinHullPreviews(graphics, product, x, y + 4, textWidth);
            }
        } else {
            String description = upgrade == null ? product.getDescription() : upgradeDetails(upgrade, assets);
            int descriptionBottom = actionY - 15;
            int lines = y <= descriptionBottom ? (descriptionBottom - y) / 16 + 1 : 0;
            drawWrapped(graphics, description, x, y, textWidth, lines, 16, BODY, MUTED);
        }

        String action;
        Color color = GameColors.HIGHLIGHT;
        if (product.getCategory() == Category.CONSUMABLE && ShopProducts.consumableTypeOf(product) == null) {
            action = "Unavailable";
            color = MUTED;
        } else if (product.isAvailableByDefault()) {
            action = "Available in Hangar";
            color = MUTED;
        } else if (product.getCategory() != Category.CONSUMABLE
                && assets.getUnlockedContentIds().contains(product.getId())) {
            action = upgrade != null ? "Max level reached"
                    : (isSkin ? "Already owned  ·  Equip in Hangar" : "Already owned");
            color = MUTED;
        } else if (!product.isPurchasable()) {
            action = product.getUnlockSourceLabel() == null
                    ? "Unavailable" : "Unlock via " + product.getUnlockSourceLabel();
            color = MUTED;
        } else if (assets.getBalance() < product.getPrice()) {
            action = "Need " + (product.getPrice() - assets.getBalance()) + " more Credits";
            color = WARNING;
        } else {
            action = "Enter / Space   Buy for " + product.getPrice() + " C";
        }
        drawText(graphics, action, x, actionY, textWidth, LABEL, color);
    }

    static String skinMetaLine(ShopProduct product) {
        String fits = product.getFitsLabel();
        String source = product.getUnlockSourceLabel();
        if (fits != null && source != null) {
            return fits + "   ·   Source: " + source;
        }
        if (fits != null) return fits;
        return source == null ? "" : "Source: " + source;
    }

    private void drawSkinHullPreviews(Graphics graphics, ShopProduct product, int x, int y, int width) {
        ShipSkin skin = product.getShipSkin();
        ShipType[] allTypes = ShipType.values();
        int count = 0;
        for (ShipType type : allTypes) {
            if (product.fits(type)) count++;
        }
        if (count == 0) return;

        int slotWidth = width / count;
        int slot = 0;
        for (ShipType type : allTypes) {
            if (!product.fits(type)) continue;
            int centerX = x + slot * slotWidth + slotWidth / 2;
            Color[][] pixels = ShipSprites.forShip(type, skin);
            if (pixels != null) {
                drawColorSprite(graphics, pixels, centerX - pixels.length, y, 2);
            } else {
                drawMonoSprite(graphics, ShipSprites.forType(type), centerX - 13, y, 2, GameColors.TEXT);
            }
            String hullLabel = shortHullName(type);
            int labelWidth = graphics.getFontMetrics(SMALL).stringWidth(hullLabel);
            drawText(graphics, hullLabel, centerX - labelWidth / 2, y + 30, slotWidth - 4, SMALL, MUTED);
            slot++;
        }
    }

    private static String shortHullName(ShipType type) {
        return switch (type) {
            case STANDARD -> "Standard";
            case SPEEDSTER -> "Speedster";
            case TANK -> "Heavy Tank";
        };
    }

    private String upgradeDetails(PermanentUpgrade upgrade, PlayerAssetsState assets) {
        int level = upgrade.getLevel(assets);
        String effect = upgrade.getEffectName() + "  " + upgrade.formatBonus(level);
        if (level < upgrade.getMaxLevel()) {
            effect += "  →  " + upgrade.formatBonus(level + 1);
        }
        return effect + "   ·   Campaign";
    }

    private String rowStatus(ShopProduct product, PermanentUpgrade upgrade, PlayerAssetsState assets) {
        if (upgrade != null) {
            int level = upgrade.getLevel(assets);
            if (level == upgrade.getMaxLevel()) return "Lv. " + level + "  ·  MAX";
            return "Lv. " + level + "/" + upgrade.getMaxLevel() + "  ·  " + product.getPrice() + " C";
        }
        if (product.getCategory() == Category.CONSUMABLE) {
            return "Owned ×" + assets.getItemQuantities().getOrDefault(product.getId(), 0)
                    + "  ·  " + product.getPrice() + " C";
        }
        if (product.isAvailableByDefault()) return "Included";
        if (assets.getUnlockedContentIds().contains(product.getId())) return "Owned";
        if (!product.isPurchasable()) {
            return product.getUnlockSource() == ShipSkin.UnlockSource.ACHIEVEMENT
                    ? "Achievement" : "Locked";
        }
        return product.getPrice() + " C";
    }

    private void drawProductIcon(Graphics graphics, ShopProduct product, PermanentUpgrade upgrade, int x, int y) {
        if (product.getShipType() != null) {
            boolean[][] sprite = ShipSprites.forType(product.getShipType());
            drawMonoSprite(graphics, sprite, x - sprite.length / 2, y - sprite[0].length / 2, 1, GameColors.TEXT);
            return;
        }
        if (product.getShipSkin() != null) {
            ShipType previewHull = ShipType.STANDARD;
            if (!product.fits(previewHull) && !product.getCompatibleShips().isEmpty()) {
                previewHull = product.getCompatibleShips().iterator().next();
            }
            Color[][] pixels = ShipSprites.forShip(previewHull, product.getShipSkin());
            if (pixels != null) {
                drawColorSprite(graphics, pixels, x - pixels.length / 2, y - pixels[0].length / 2, 1);
                return;
            }
        }
        Icon icon = Icon.SHOP;
        if (upgrade != null) {
            icon = switch (upgrade) {
                case HULL -> Icon.UPGRADE_HULL;
                case ENGINE -> Icon.UPGRADE_ENGINE;
                case RELOADER -> Icon.UPGRADE_RELOADER;
                default -> Icon.SHOP;
            };
        } else if (product.getCategory() == Category.UNLOCKABLE || product.getCategory() == Category.SKIN) {
            icon = Icon.LOCK;
        }
        context.drawIcon(icon, x - icon.getWidth() / 2, y - icon.getHeight() / 2, 1);
    }

    private static void drawMonoSprite(Graphics graphics, boolean[][] sprite, int x, int y, int scale, Color color) {
        graphics.setColor(color);
        for (int column = 0; column < sprite.length; column++) {
            for (int row = 0; row < sprite[column].length; row++) {
                if (sprite[column][row]) {
                    graphics.fillRect(x + column * scale, y + row * scale, scale, scale);
                }
            }
        }
    }

    private static void drawColorSprite(Graphics graphics, Color[][] pixels, int x, int y, int scale) {
        for (int column = 0; column < pixels.length; column++) {
            for (int row = 0; row < pixels[column].length; row++) {
                if (pixels[column][row] != null) {
                    graphics.setColor(pixels[column][row]);
                    graphics.fillRect(x + column * scale, y + row * scale, scale, scale);
                }
            }
        }
    }

    private void drawFooter(Graphics graphics, int width, int height, View view) {
        int available = width - 2 * MARGIN;
        if (!view.feedback().isEmpty()) {
            drawText(graphics, view.feedback(), MARGIN, height - 46, available,
                    BODY, view.purchaseSucceeded() ? GameColors.HIGHLIGHT : WARNING);
        }
        if (view.saveStatus() == SaveStatus.FAILED) {
            drawText(graphics, "Save failed. Press R to retry.", MARGIN, height - 30, available, BODY, WARNING);
        } else if (view.saveStatus() == SaveStatus.SAVED) {
            drawText(graphics, "Progress saved.", MARGIN, height - 30, available, SMALL, MUTED);
        }
        if (view.category() != null) {
            String controls = view.categories().size() > 1 ? "← → Category    ↑ ↓ Product" : "↑ ↓ Product";
            drawText(graphics, controls, MARGIN, height - 12, available - 72, SMALL, MUTED);
        }
        drawRight(graphics, "Esc Back", width - MARGIN, height - 12, 72, SMALL, GameColors.TEXT);
    }

    private int drawWrapped(Graphics graphics, String value, int x, int y, int width, int lines,
            int lineHeight, Font font, Color color) {
        FontMetrics metrics = graphics.getFontMetrics(font);
        String remaining = value.trim();
        for (int line = 0; line < lines && !remaining.isEmpty(); line++) {
            if (line == lines - 1 || metrics.stringWidth(remaining) <= width) {
                drawText(graphics, remaining, x, y, width, font, color);
                return y + lineHeight;
            }
            int end = fittedLength(remaining, width, metrics);
            int space = remaining.lastIndexOf(' ', end);
            if (space > 0) end = space;
            drawText(graphics, remaining.substring(0, end), x, y, width, font, color);
            remaining = remaining.substring(end).trim();
            y += lineHeight;
        }
        return y;
    }

    private void drawRight(Graphics graphics, String value, int right, int y, int width, Font font, Color color) {
        int textWidth = Math.min(width, graphics.getFontMetrics(font).stringWidth(value));
        drawText(graphics, value, right - textWidth, y, textWidth, font, color);
    }

    private void drawText(Graphics graphics, String value, int x, int y, int width, Font font, Color color) {
        FontMetrics metrics = graphics.getFontMetrics(font);
        if (width < metrics.stringWidth("…")) return;
        if (metrics.stringWidth(value) > width) {
            int end = fittedLength(value, width - metrics.stringWidth("…"), metrics);
            value = value.substring(0, end).stripTrailing() + "…";
        }
        graphics.setFont(font);
        graphics.setColor(color);
        graphics.drawString(value, x, y);
    }

    private int fittedLength(String value, int width, FontMetrics metrics) {
        int end = 0;
        while (end < value.length()) {
            int next = value.offsetByCodePoints(end, 1);
            if (metrics.stringWidth(value.substring(0, next)) > width) break;
            end = next;
        }
        return end;
    }
}
