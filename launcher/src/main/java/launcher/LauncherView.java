package launcher;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.io.InputStream;
import java.util.Locale;

import javax.swing.AbstractButton;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.plaf.basic.BasicButtonUI;
import javax.swing.plaf.basic.BasicCheckBoxUI;
import javax.swing.plaf.basic.BasicGraphicsUtils;
import javax.swing.plaf.basic.BasicProgressBarUI;
import javax.swing.plaf.basic.BasicScrollBarUI;

/** Game branding and update presentation; no network or installation work runs here. */
final class LauncherView extends JPanel {
    // Match engine.GameColors without coupling the independent launcher to the game JAR.
    static final Color BACKGROUND = new Color(8, 10, 28);
    static final Color ACCENT = new Color(72, 220, 120);
    private static final Color SURFACE = new Color(18, 23, 43);
    private static final Color OUTLINE = new Color(50, 61, 83);
    private static final Color TEXT = new Color(232, 234, 246);
    private static final Color MUTED = new Color(161, 174, 198);
    private static final Color WARNING = new Color(255, 202, 108);
    private static final Font BODY = new Font(Font.DIALOG, Font.PLAIN, 14);
    // Standard ship from vfx.ShipSprites; the launcher remains independent of the game JAR.
    private static final String[] SHIP = { "......#......", "......#......", ".....###.....",
            "..#..###..#..", ".###########.", "#############", "###.#####.###", "##.........##" };

    final JButton play = button("Play", true);
    final JButton refresh = button("Check for updates", false);
    final JCheckBox prereleases = new JCheckBox("Include pre-releases");
    final JLabel version = label("Not installed", 13, MUTED);
    final JLabel status = label("Preparing game", 25, TEXT);
    final JTextArea details = new JTextArea(0, 28);
    final JProgressBar progress = new JProgressBar(0, 100);
    final JLabel transfer = label(" ", 12, MUTED);
    private final Hero hero = new Hero();
    private boolean compact;

    LauncherView(String repository) {
        super(new BorderLayout(0, 22));
        setBackground(BACKGROUND);
        setBorder(BorderFactory.createEmptyBorder(28, 32, 28, 32));
        setPreferredSize(new Dimension(740, 520));
        add(hero, BorderLayout.NORTH);

        JPanel card = panel(new BorderLayout(0, 12), SURFACE);
        card.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(OUTLINE),
                BorderFactory.createEmptyBorder(20, 22, 18, 22)));
        JPanel heading = panel(new BorderLayout(0, 8), SURFACE);
        heading.add(label("GAME STATUS", 11, MUTED), BorderLayout.NORTH);
        status.setFont(BODY.deriveFont(Font.BOLD, 25));
        heading.add(status, BorderLayout.CENTER);
        card.add(heading, BorderLayout.NORTH);
        details.setFont(BODY);
        details.setForeground(MUTED);
        details.setBackground(SURFACE);
        details.setCaretColor(TEXT);
        details.setSelectionColor(new Color(45, 81, 74));
        details.setSelectedTextColor(TEXT);
        details.setEditable(false);
        details.setLineWrap(true);
        details.setWrapStyleWord(true);
        details.setBorder(BorderFactory.createEmptyBorder(2, 2, 2, 2));
        details.addFocusListener(new FocusAdapter() {
            @Override public void focusGained(FocusEvent event) {
                details.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(MUTED),
                        BorderFactory.createEmptyBorder(1, 1, 1, 1)));
            }
            @Override public void focusLost(FocusEvent event) {
                details.setBorder(BorderFactory.createEmptyBorder(2, 2, 2, 2));
            }
        });
        details.setText("Checking your installed game.");
        details.getAccessibleContext().setAccessibleName("Game status details");
        JScrollPane scroll = new JScrollPane(details);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(SURFACE);
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.getVerticalScrollBar().setUI(new BasicScrollBarUI() {
            @Override protected void configureScrollBarColors() {
                thumbColor = OUTLINE;
                trackColor = SURFACE;
            }
            @Override protected JButton createDecreaseButton(int orientation) { return scrollButton(); }
            @Override protected JButton createIncreaseButton(int orientation) { return scrollButton(); }
            private JButton scrollButton() {
                JButton button = new JButton();
                button.setPreferredSize(new Dimension(0, 0));
                return button;
            }
        });
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        card.add(scroll, BorderLayout.CENTER);
        JPanel download = panel(new BorderLayout(0, 8), SURFACE);
        progress.setUI(new BasicProgressBarUI());
        progress.setForeground(ACCENT);
        progress.setBackground(OUTLINE);
        progress.setBorderPainted(false);
        progress.setPreferredSize(new Dimension(100, 8));
        progress.getAccessibleContext().setAccessibleName("Game download progress");
        transfer.setHorizontalAlignment(JLabel.RIGHT);
        download.add(progress, BorderLayout.NORTH);
        download.add(transfer, BorderLayout.SOUTH);
        card.add(download, BorderLayout.SOUTH);
        add(card, BorderLayout.CENTER);

        JPanel footer = panel(new BorderLayout(0, 14), BACKGROUND);
        JPanel settings = panel(new BorderLayout(12, 0), BACKGROUND);
        JPanel installed = panel(new FlowLayout(FlowLayout.LEFT, 0, 4), BACKGROUND);
        installed.add(label("VERSION  ", 11, MUTED));
        installed.add(version);
        settings.add(installed, BorderLayout.CENTER);
        prereleases.setUI(new BasicCheckBoxUI());
        prereleases.setIcon(new CheckIcon());
        prereleases.setFont(BODY.deriveFont(12f));
        prereleases.setForeground(MUTED);
        prereleases.setOpaque(false);
        prereleases.setIconTextGap(8);
        prereleases.setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 4));
        prereleases.setToolTipText("Also check release candidates. Installed releases are never downgraded.");
        visibleFocus(prereleases);
        settings.add(prereleases, BorderLayout.EAST);
        footer.add(settings, BorderLayout.NORTH);
        JPanel actions = panel(new BorderLayout(16, 0), BACKGROUND);
        JPanel secondary = panel(new java.awt.GridBagLayout(), BACKGROUND);
        refresh.setToolTipText("Check game releases from " + repository);
        secondary.add(refresh);
        actions.add(secondary, BorderLayout.WEST);
        play.setPreferredSize(new Dimension(235, 61));
        play.setFont(BODY.deriveFont(Font.BOLD, 21));
        play.setIcon(new PlayIcon());
        play.setIconTextGap(12);
        actions.add(play, BorderLayout.EAST);
        footer.add(actions, BorderLayout.CENTER);
        add(footer, BorderLayout.SOUTH);
    }

    @Override public void doLayout() {
        boolean smaller = getHeight() < 500;
        if (smaller != compact) {
            compact = smaller;
            ((BorderLayout) getLayout()).setVgap(compact ? 14 : 22);
            setBorder(BorderFactory.createEmptyBorder(compact ? 18 : 28, 32, compact ? 18 : 28, 32));
            hero.setPreferredSize(new Dimension(600, compact ? 90 : 123));
        }
        super.doLayout();
    }

    void actions(LauncherState state) {
        play.setEnabled(state.canPlay());
        refresh.setEnabled(state.canCheck());
        prereleases.setEnabled(state.canCheck());
        play.setText(state.running() ? "Game running" : "Play");
    }

    void updating(UpdateProgress activity) {
        String release = activity.version() == null ? "" : "Version " + activity.version() + ". ";
        status.setForeground(TEXT);
        switch (activity.stage()) {
            case CHECKING -> {
                status.setText("Checking for updates");
                details.setText("Looking for a newer game release.");
            }
            case DOWNLOADING -> {
                status.setText("Downloading game");
                details.setText(release + "Your progress will be kept.");
            }
            case VERIFYING -> {
                status.setText("Verifying game");
                details.setText(release + "Checking game files before play.");
            }
            case INSTALLING -> {
                status.setText("Installing game");
                details.setText(release + "Getting your game ready.");
            }
        }
        details.setCaretPosition(0);
        progress.setVisible(true);
        int percent = activity.stage() == UpdateProgress.Stage.DOWNLOADING ? activity.percent() : -1;
        progress.setIndeterminate(percent < 0);
        progress.setValue(Math.max(0, percent));
        transfer.setText(percent < 0 ? "Please wait" : String.format(Locale.ROOT,
                "%.1f / %.1f MiB  ·  %d%%", activity.received() / 1048576.0, activity.total() / 1048576.0, percent));
        progress.getAccessibleContext().setAccessibleDescription(status.getText() + ". " + transfer.getText());
        refresh.setText("Check for updates");
    }

    void ready(Updater.Result result, boolean offline) {
        setVersion(result.installed().version());
        boolean fallback = result.warning() != null;
        settled(offline || fallback ? "Ready to play offline" : "Ready to play",
                fallback ? "Your installed game is available. " + result.warning()
                        : "Press Play to start. Your progress is kept when the game updates.",
                fallback ? WARNING : ACCENT);
        refresh.setText(offline ? "Check game files" : fallback ? "Retry update" : "Check for updates");
    }

    void failed(String message) {
        setVersion(null);
        settled("Unable to prepare game", message, WARNING);
        refresh.setText("Try again");
    }

    void running() {
        settled("Game is running", "Your game is open in a separate window. Close it to return here.", ACCENT);
    }

    void gameClosed(String error) {
        settled(error == null ? "Ready to play" : "Game error",
                error == null ? "Game closed. Ready for another run." : error, error == null ? ACCENT : WARNING);
    }

    private void settled(String title, String message, Color color) {
        status.setText(title);
        status.setForeground(color);
        details.setText(message);
        details.setCaretPosition(0);
        progress.setIndeterminate(false);
        progress.setVisible(false);
        transfer.setText(" ");
    }

    private void setVersion(String value) {
        version.setText(value == null ? "Not installed" : value);
        version.setToolTipText(value);
    }

    private static JPanel panel(java.awt.LayoutManager layout, Color color) {
        JPanel panel = new JPanel(layout);
        panel.setBackground(color);
        return panel;
    }

    private static JLabel label(String text, float size, Color color) {
        JLabel label = new JLabel(text);
        label.setFont(BODY.deriveFont(size));
        label.setForeground(color);
        return label;
    }

    private static void paintShip(Graphics g, int x, int y, int scale) {
        g.setColor(ACCENT);
        for (int row = 0; row < SHIP.length; row++) {
            for (int col = 0; col < SHIP[row].length(); col++) {
                if (SHIP[row].charAt(col) == '#') g.fillRect(x + col * scale, y + row * scale, scale, scale);
            }
        }
    }

    private static void visibleFocus(JComponent component) {
        component.addFocusListener(new FocusAdapter() {
            @Override public void focusGained(FocusEvent event) { component.repaint(); }
            @Override public void focusLost(FocusEvent event) { component.repaint(); }
        });
    }

    private static JButton button(String text, boolean primary) {
        JButton button = new JButton(text) {
            @Override protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                Color fill = primary && isEnabled() ? ACCENT : SURFACE;
                if (isEnabled() && getModel().isRollover()) fill = primary ? ACCENT.brighter() : OUTLINE;
                if (isEnabled() && getModel().isPressed()) fill = fill.darker();
                g.setColor(fill);
                g.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
                g.setColor(hasFocus() ? TEXT : primary && isEnabled() ? ACCENT : OUTLINE);
                g.setStroke(new BasicStroke(hasFocus() ? 2 : 1));
                g.drawRoundRect(2, 2, getWidth() - 5, getHeight() - 5, 8, 8);
                g.dispose();
                super.paintComponent(graphics);
            }
        };
        button.setUI(new BasicButtonUI() {
            @Override protected void paintText(Graphics g, JComponent component, Rectangle bounds, String text) {
                g.setColor(component.isEnabled() ? primary ? BACKGROUND : TEXT : MUTED);
                BasicGraphicsUtils.drawStringUnderlineCharAt(g, text, button.getDisplayedMnemonicIndex(),
                        bounds.x, bounds.y + g.getFontMetrics().getAscent());
            }
        });
        button.setFont(BODY);
        button.setForeground(primary ? BACKGROUND : TEXT);
        button.setContentAreaFilled(false);
        button.setBorder(BorderFactory.createEmptyBorder(12, 18, 12, 18));
        button.setRolloverEnabled(true);
        button.setFocusPainted(false);
        visibleFocus(button);
        return button;
    }

    private static final class PlayIcon implements Icon {
        @Override public int getIconWidth() { return 14; }
        @Override public int getIconHeight() { return 16; }
        @Override public void paintIcon(Component component, Graphics g, int x, int y) {
            g.setColor(component.isEnabled() ? BACKGROUND : MUTED);
            g.fillPolygon(new int[] { x, x, x + 13 }, new int[] { y, y + 16, y + 8 }, 3);
        }
    }

    private static final class CheckIcon implements Icon {
        @Override public int getIconWidth() { return 18; }
        @Override public int getIconHeight() { return 18; }
        @Override public void paintIcon(Component component, Graphics g, int x, int y) {
            AbstractButton button = (AbstractButton) component;
            g.setColor(button.isEnabled() ? MUTED : OUTLINE);
            g.drawRect(x + 2, y + 2, 13, 13);
            if (button.isSelected()) {
                g.setColor(button.isEnabled() ? ACCENT : MUTED);
                g.fillRect(x + 5, y + 5, 8, 8);
            }
            if (button.hasFocus()) {
                g.setColor(TEXT);
                g.drawRect(x, y, 17, 17);
            }
        }
    }

    private static final class Hero extends JPanel {
        Hero() {
            super(new BorderLayout());
            setOpaque(false);
            setPreferredSize(new Dimension(600, 123));
            JPanel name = new JPanel();
            name.setOpaque(false);
            name.setLayout(new BoxLayout(name, BoxLayout.Y_AXIS));
            name.add(label("GAME LAUNCHER", 11, MUTED));
            name.add(Box.createVerticalStrut(18));
            JLabel title = label("SPACE INVADERS", 30, TEXT);
            try (InputStream font = LauncherView.class.getResourceAsStream("/launcher/theme/font.ttf")) {
                if (font != null) title.setFont(Font.createFont(Font.TRUETYPE_FONT, font).deriveFont(30f));
            } catch (Exception ignored) { /* System fonts keep the launcher usable if branding cannot load. */ }
            name.add(title);
            name.add(Box.createVerticalStrut(14));
            name.add(label("DEFEND THE GALAXY", 11, ACCENT));
            add(name, BorderLayout.WEST);
        }

        @Override protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D g = (Graphics2D) graphics.create();
            int right = getWidth() - 160;
            g.setColor(OUTLINE);
            for (int i = 0; i < 16; i++) {
                int x = right + Math.floorMod(i * 59 + 11, 160);
                int y = Math.floorMod(i * 37 + 7, 110);
                g.fillRect(x, y, i % 4 == 0 ? 3 : 2, 2);
            }
            int scale = 7;
            int x = getWidth() - 122;
            int y = 27;
            paintShip(g, x, y, scale);
            g.setColor(new Color(120, 200, 255));
            g.fillRect(x + 2 * scale, y + 9 * scale, scale, scale);
            g.fillRect(x + 10 * scale, y + 9 * scale, scale, scale);
            g.dispose();
        }
    }
}
