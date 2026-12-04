package screen;

import java.awt.Color;
import java.awt.event.KeyEvent;
import java.util.List;

import audio.AudioManager;
import engine.Core;
import entity.ShipSkin;
import entity.ShipType;
import shop.ShopController;
import shop.ShopController.SaveStatus;

/**
 * Lets the player equip owned skin themes independently for each ship hull
 * and customize the Default hull color.
 */
public class HangarScreen extends Screen {

    public static final int ROW_SHIP = 0;
    public static final int ROW_SKIN = 1;
    public static final int ROW_COLOR = 2;
    private static final int ROW_COUNT = 3;

    /** Immutable render snapshot for the Hangar customization screen. */
    public record View(
            ShipType viewedShip,
            boolean shipAvailable,
            ShipSkin equippedSkin,
            ShipSkin previewSkin,
            boolean skinUnlocked,
            Color defaultColor,
            String defaultColorName,
            int focusedRow,
            String feedback,
            boolean feedbackPositive,
            SaveStatus saveStatus) {
    }

    private final ShopController shopController;
    private final ShipType[] shipTypes = ShipType.values();
    private int shipIndex;
    private int skinIndex;
    private int focusedRow;
    private String feedback = "";
    private boolean feedbackPositive;

    private boolean upHeld;
    private boolean downHeld;
    private boolean leftHeld;
    private boolean rightHeld;
    private boolean confirmHeld;
    private boolean backHeld;
    private boolean retryHeld;

    public HangarScreen(final int width, final int height, final int fps) {
        this(width, height, fps, ShipType.STANDARD, resolveShopController());
    }

    public HangarScreen(final int width, final int height, final int fps,
            final ShipType initialShip, final ShopController shopController) {
        super(width, height, fps);

        this.shopController = shopController;
        this.nextDestination = Destination.HANGAR_MENU;
        this.shipIndex = indexOfShip(initialShip);
        this.focusedRow = ROW_SKIN;
        syncSkinSelectionToEquipped();
    }

    private static ShopController resolveShopController() {
        try {
            return Core.getShopController();
        } catch (IllegalStateException e) {
            return null;
        }
    }

    private int indexOfShip(final ShipType target) {
        if (target == null) {
            return 0;
        }
        for (int i = 0; i < shipTypes.length; i++) {
            if (shipTypes[i] == target) {
                return i;
            }
        }
        return 0;
    }

    @Override
    public void initialize() {
        super.initialize();
        this.nextDestination = Destination.HANGAR_MENU;
        this.feedback = "";
        this.feedbackPositive = false;
        syncSkinSelectionToEquipped();
        // Consume held state on entry, including confirm from the Hangar menu.
        processInput(false);
    }

    @Override
    protected void update() {
        super.update();
        processInput(this.inputDelay.checkFinished());
        draw();
    }

    /** Edge-triggered input handling so held keys never double-step or re-equip. */
    void processInput(final boolean acceptsInput) {
        boolean up = inputManager.isKeyDown(KeyEvent.VK_UP) || inputManager.isKeyDown(KeyEvent.VK_W);
        boolean down = inputManager.isKeyDown(KeyEvent.VK_DOWN) || inputManager.isKeyDown(KeyEvent.VK_S);
        boolean left = inputManager.isKeyDown(KeyEvent.VK_LEFT) || inputManager.isKeyDown(KeyEvent.VK_A);
        boolean right = inputManager.isKeyDown(KeyEvent.VK_RIGHT) || inputManager.isKeyDown(KeyEvent.VK_D);
        boolean confirm = inputManager.isKeyDown(KeyEvent.VK_SPACE) || inputManager.isKeyDown(KeyEvent.VK_ENTER);
        boolean back = inputManager.isKeyDown(KeyEvent.VK_ESCAPE);
        boolean retry = inputManager.isKeyDown(KeyEvent.VK_R);

        boolean moveUp = up && !upHeld;
        boolean moveDown = down && !downHeld;
        boolean moveLeft = left && !leftHeld;
        boolean moveRight = right && !rightHeld;
        boolean select = confirm && !confirmHeld;
        boolean leave = back && !backHeld;
        boolean retryPressed = retry && !retryHeld;

        upHeld = up;
        downHeld = down;
        leftHeld = left;
        rightHeld = right;
        confirmHeld = confirm;
        backHeld = back;
        retryHeld = retry;

        if (!acceptsInput) {
            return;
        }

        if (leave) {
            this.nextDestination = Destination.HANGAR_MENU;
            this.isRunning = false;
            AudioManager.playSFX("audio/sfx/menu_back.wav");
        } else if (moveUp || moveDown) {
            this.focusedRow = Math.floorMod(this.focusedRow + (moveUp ? -1 : 1), ROW_COUNT);
            this.feedback = "";
            AudioManager.playSFX("audio/sfx/menu_move.wav");
        } else if (moveLeft || moveRight) {
            changeCurrentRowValue(moveLeft ? -1 : 1);
        } else if (retryPressed && shopController != null
                && shopController.getSaveStatus() == SaveStatus.FAILED) {
            shopController.retrySave();
            AudioManager.playSFX("audio/sfx/menu_select.wav");
        } else if (select) {
            equipPreviewedSkin();
        }
    }

    private void changeCurrentRowValue(final int direction) {
        this.feedback = "";
        if (this.focusedRow == ROW_SHIP) {
            this.shipIndex = Math.floorMod(this.shipIndex + direction, this.shipTypes.length);
            syncSkinSelectionToEquipped();
        } else if (this.focusedRow == ROW_SKIN) {
            List<ShipSkin> compatible = compatibleSkins();
            if (!compatible.isEmpty()) {
                this.skinIndex = Math.floorMod(this.skinIndex + direction, compatible.size());
            }
        } else if (this.focusedRow == ROW_COLOR) {
            ShipCustomization.changeColor(direction);
        }
        AudioManager.playSFX("audio/sfx/menu_move.wav");
    }

    private void equipPreviewedSkin() {
        ShipType ship = getViewedShip();
        ShipSkin skin = getPreviewSkin();

        if (!isViewedShipAvailable()) {
            this.feedback = "Unlock " + ship.getName() + " in Shop first.";
            this.feedbackPositive = false;
            AudioManager.playSFX("audio/sfx/shop_purchase_failure.wav");
            return;
        }
        if (!isPreviewSkinUnlocked()) {
            this.feedback = "Unlock via " + skin.getUnlockSourceLabel() + ".";
            this.feedbackPositive = false;
            AudioManager.playSFX("audio/sfx/shop_purchase_failure.wav");
            return;
        }
        if (skin == getEquippedSkinForViewedShip()) {
            this.feedback = skin.getName() + " is already equipped.";
            this.feedbackPositive = true;
            AudioManager.playSFX("audio/sfx/menu_select.wav");
            return;
        }
        if (shopController != null && shopController.equipSkin(ship, skin)) {
            this.feedback = "Equipped " + skin.getName() + " on " + ship.getName() + ".";
            this.feedbackPositive = true;
            AudioManager.playSFX("audio/sfx/menu_select.wav");
        } else {
            this.feedback = "Could not equip " + skin.getName() + ".";
            this.feedbackPositive = false;
            AudioManager.playSFX("audio/sfx/shop_purchase_failure.wav");
        }
    }

    private List<ShipSkin> compatibleSkins() {
        return ShipSkin.compatibleWith(getViewedShip());
    }

    private void syncSkinSelectionToEquipped() {
        List<ShipSkin> compatible = compatibleSkins();
        ShipSkin equipped = getEquippedSkinForViewedShip();
        int index = compatible.indexOf(equipped);
        this.skinIndex = Math.max(index, 0);
    }

    public ShipType getViewedShip() {
        return this.shipTypes[this.shipIndex];
    }

    public ShipSkin getPreviewSkin() {
        List<ShipSkin> compatible = compatibleSkins();
        if (compatible.isEmpty()) {
            return ShipSkin.DEFAULT;
        }
        return compatible.get(Math.min(this.skinIndex, compatible.size() - 1));
    }

    public ShipSkin getEquippedSkinForViewedShip() {
        return shopController == null
                ? ShipSkin.DEFAULT
                : shopController.getEquippedSkin(getViewedShip());
    }

    private boolean isViewedShipAvailable() {
        return shopController == null || shopController.isShipAvailable(getViewedShip());
    }

    private boolean isPreviewSkinUnlocked() {
        ShipSkin preview = getPreviewSkin();
        return shopController == null
                ? preview.isAvailableByDefault()
                : shopController.isSkinUnlocked(preview);
    }

    View buildView() {
        return new View(
                getViewedShip(),
                isViewedShipAvailable(),
                getEquippedSkinForViewedShip(),
                getPreviewSkin(),
                isPreviewSkinUnlocked(),
                ShipCustomization.getColor(),
                ShipCustomization.getColorName(),
                this.focusedRow,
                this.feedback,
                this.feedbackPositive,
                shopController == null ? SaveStatus.NOT_NEEDED : shopController.getSaveStatus());
    }

    protected void draw() {
        this.drawManager.initDrawing(this);
        this.drawManager.drawHangarCustomization(this, buildView());
        this.drawManager.completeDrawing(this);
    }
}
