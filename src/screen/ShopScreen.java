package screen;

import audio.AudioManager;
import currency.PlayerAssetsState;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import shop.PermanentUpgrade;
import shop.PurchaseResult;
import shop.ShopController;
import shop.ShopController.SaveStatus;
import shop.ShopProduct;
import shop.ShopProduct.Category;

/** Displays products using the shared session controller. */
public class ShopScreen extends Screen {
    public record View(List<Category> categories, Category category, List<ShopProduct> products,
            int selectedIndex, int firstVisible, PlayerAssetsState assets, String feedback,
            boolean purchaseSucceeded, SaveStatus saveStatus) {
        public static final int VISIBLE_ROWS = 6;
    }

    private final ShopController controller;
    private final Map<Category, List<ShopProduct>> productsByCategory = new EnumMap<>(Category.class);
    private final Map<Category, Integer> selectedRows = new EnumMap<>(Category.class);
    private PlayerAssetsState assets;
    private List<Category> categories = List.of();
    private Category category;
    private int firstVisible;
    private PurchaseResult lastResult;
    private boolean lastProductAvailableByDefault;
    private String lastUnlockSourceFeedback;
    private boolean upHeld;
    private boolean downHeld;
    private boolean leftHeld;
    private boolean rightHeld;
    private boolean confirmHeld;
    private boolean backHeld;
    private boolean retryHeld;

    public ShopScreen(int width, int height, int fps, ShopController controller) {
        super(validateArguments(width, height, fps, controller), height, fps);
        this.controller = controller;
        this.nextDestination = Destination.TITLE;
    }

    private void refreshProducts() {
        List<ShopProduct> previousProducts = currentProducts();
        ShopProduct previousSelection = previousProducts.isEmpty() ? null : previousProducts.get(selectedIndex());
        productsByCategory.clear();
        for (ShopProduct product : controller.getProducts()) {
            productsByCategory.computeIfAbsent(product.getCategory(), ignored -> new ArrayList<>()).add(product);
        }
        categories = List.copyOf(productsByCategory.keySet());
        if (categories.isEmpty()) {
            category = null;
            firstVisible = 0;
            return;
        }
        if (category == null || !categories.contains(category)) category = categories.get(0);
        for (Category tab : categories) {
            int index = selectedRows.getOrDefault(tab, 0);
            selectedRows.put(tab, Math.min(index, productsByCategory.get(tab).size() - 1));
        }
        if (previousSelection != null && previousSelection.getCategory() == category) {
            List<ShopProduct> products = currentProducts();
            PermanentUpgrade upgrade = PermanentUpgrade.forProduct(previousSelection.getId());
            for (int index = 0; index < products.size(); index++) {
                String id = products.get(index).getId();
                if (id.equals(previousSelection.getId())
                        || (upgrade != null && upgrade == PermanentUpgrade.forProduct(id))) {
                    selectedRows.put(category, index);
                    break;
                }
            }
        }
        revealSelection();
    }

    private List<ShopProduct> currentProducts() {
        return productsByCategory.getOrDefault(category, List.of());
    }

    private int selectedIndex() {
        return selectedRows.getOrDefault(category, 0);
    }

    private void revealSelection() {
        int selected = selectedIndex();
        int lastStart = Math.max(0, currentProducts().size() - View.VISIBLE_ROWS);
        firstVisible = Math.min(firstVisible, lastStart);
        if (selected < firstVisible) {
            firstVisible = selected;
        } else if (selected >= firstVisible + View.VISIBLE_ROWS) {
            firstVisible = selected - View.VISIBLE_ROWS + 1;
        }
    }

    private static int validateArguments(int width, int height, int fps, ShopController controller) {
        if (width <= 0 || height <= 0 || fps <= 0 || controller == null) {
            throw new IllegalArgumentException("Shop requires positive dimensions/FPS and a controller.");
        }
        return width;
    }

    @Override
    public void initialize() {
        category = null;
        selectedRows.clear();
        firstVisible = 0;
        refreshProducts();
        assets = controller.snapshot();
        lastResult = null;
        lastProductAvailableByDefault = false;
        lastUnlockSourceFeedback = null;
        inputDelay.reset();

        AudioManager.playBGM("audio/bgm/music_shop.wav");

        // Consume held state on entry, including a confirm key from the Main Menu.
        processInput(false);
    }

    @Override
    protected void update() {
        super.update();
        processInput(inputDelay.checkFinished());
        draw();
    }

    /** Track key edges even during the entry delay; never replay a held purchase. */
    void processInput(boolean acceptsInput) {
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
            leaveShop();
        } else if (moveUp || moveDown) {
            moveProduct(moveUp ? -1 : 1);
        } else if (moveLeft || moveRight) {
            moveCategory(moveLeft ? -1 : 1);
        } else if (retryPressed && controller.getSaveStatus() == SaveStatus.FAILED) {
            retrySave();
        } else if (select && category != null) {
            buySelectedProduct();
        }
    }

    private void moveProduct(int direction) {
        int count = currentProducts().size();
        if (count < 2) return;
        int next = Math.floorMod(selectedIndex() + direction, count);
        selectedRows.put(category, next);
        selectionChanged();
    }

    private void moveCategory(int direction) {
        if (categories.size() < 2) return;
        int next = Math.floorMod(categories.indexOf(category) + direction, categories.size());
        category = categories.get(next);
        firstVisible = 0;
        selectionChanged();
    }

    private void selectionChanged() {
        revealSelection();
        lastResult = null;
        lastProductAvailableByDefault = false;
        lastUnlockSourceFeedback = null;
        AudioManager.playSFX("audio/sfx/menu_move.wav");
    }

    private void buySelectedProduct() {
        ShopProduct product = currentProducts().get(selectedIndex());
        lastProductAvailableByDefault = product.isAvailableByDefault();
        lastUnlockSourceFeedback = null;
        lastResult = controller.purchase(product.getId());
        if (lastResult == PurchaseResult.PRODUCT_UNAVAILABLE
                && !product.isPurchasable()
                && product.getUnlockSourceLabel() != null) {
            lastUnlockSourceFeedback = "Unlock via " + product.getUnlockSourceLabel() + ".";
        }
        assets = controller.snapshot();
        refreshProducts();

        if (lastProductAvailableByDefault || lastResult == PurchaseResult.SUCCESS) {
            AudioManager.playSFX("audio/sfx/shop_successful_purchase.wav");
        } else {
            AudioManager.playSFX("audio/sfx/shop_purchase_failure.wav");
        }
    }

    private void retrySave() {
        controller.retrySave();
        assets = controller.snapshot();
        AudioManager.playSFX("audio/sfx/menu_select.wav");
    }

    private void leaveShop() {
        AudioManager.playSFX("audio/sfx/menu_back.wav");
        nextDestination = Destination.TITLE;
        isRunning = false;
    }

    protected void draw() {
        drawManager.initDrawing(this);
        String feedback = lastProductAvailableByDefault
                ? "Available in Hangar. No purchase needed."
                : (lastUnlockSourceFeedback != null ? lastUnlockSourceFeedback : resultMessage(lastResult));
        drawManager.drawShop(this, new View(categories, category, currentProducts(), selectedIndex(), firstVisible, assets,
                feedback,
                lastProductAvailableByDefault || lastResult == PurchaseResult.SUCCESS,
                controller.getSaveStatus()));
        drawManager.completeDrawing(this);
    }

    static String resultMessage(PurchaseResult result) {
        if (result == null) return "";
        switch (result) {
        case SUCCESS: return "Purchase complete.";
        case INSUFFICIENT_FUNDS: return "Not enough credits.";
        case ITEM_LIMIT_REACHED: return "Item quantity limit reached.";
        case ALREADY_AVAILABLE:
        case UNLOCK_FAILED: return "Already owned. No credits spent.";
        case INVALID_PRODUCT_ID: return "Invalid product. Nothing purchased.";
        case UNKNOWN_PRODUCT: return "Unknown product or wrong category.";
        case PREREQUISITE_NOT_MET: return "Buy the prerequisite first.";
        case PRODUCT_UNAVAILABLE: return "This product is unavailable.";
        default: return "Purchase could not be completed.";
        }
    }
}
