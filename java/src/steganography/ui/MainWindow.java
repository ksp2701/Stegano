package steganography.ui;

import steganography.core.Config;
import steganography.ui.components.ConsolePanel;

import javax.swing.*;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.geom.RoundRectangle2D;

/**
 * Main application window — sidebar navigation, dark pro theme.
 *
 * Palette
 * -------
 * BG_DEEP #080A14 window background
 * BG_SIDEBAR #0C0F1E left nav strip
 * BG_CARD #111528 card/content panels
 * ACCENT #4F8EF7 blue accent
 * ACCENT2 #7B5EA7 purple accent
 * TEXT #E1E5EC primary text
 * DIM #4E566A muted text
 * BORDER #1C2135 subtle border
 */
public class MainWindow extends JFrame {

    // ── Palette ────────────────────────────────────────────────────────────────
    static final Color BG_DEEP = new Color(0x080A14);
    static final Color BG_SIDEBAR = new Color(0x0C0F1E);
    static final Color BG_CARD = new Color(0x111528);
    static final Color BG_INPUT = new Color(0x0A0C18);
    static final Color ACCENT = new Color(0x4F8EF7);
    static final Color ACCENT2 = new Color(0x7B5EA7);
    static final Color SUCCESS = new Color(0x2ECC71);
    static final Color DANGER = new Color(0xE74C3C);
    static final Color TEXT = new Color(0xE1E5EC);
    static final Color DIM = new Color(0x4E566A);
    static final Color BORDER = new Color(0x1C2135);

    private final ConsolePanel console = new ConsolePanel();
    private final CardLayout cards = new CardLayout();
    private final JPanel content = new JPanel(cards);

    // Nav buttons
    private NavButton senderBtn;
    private NavButton receiverBtn;

    public MainWindow() {
        super("PQ-Steg — Post-Quantum Steganographic Suite");
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        setSize(980, 700);
        setMinimumSize(new Dimension(860, 580));
        setLocationRelativeTo(null);
        setIconImage(buildIcon());
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                Config.getInstance().save();
                System.exit(0);
            }
        });
        build();
    }

    private void build() {
        JPanel root = new JPanel(new BorderLayout(0, 0));
        root.setBackground(BG_DEEP);

        root.add(buildTopBar(), BorderLayout.NORTH);
        root.add(buildSidebar(), BorderLayout.WEST);
        root.add(buildCenter(), BorderLayout.CENTER);
        root.add(buildBottom(), BorderLayout.SOUTH);

        setContentPane(root);
        selectTab("sender"); // default tab
    }

    // ── Top bar ────────────────────────────────────────────────────────────────

    private JPanel buildTopBar() {
        JPanel bar = new JPanel(new BorderLayout(0, 0)) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                // Horizontal gradient: deep blue → dark purple
                GradientPaint gp = new GradientPaint(
                        0, 0, new Color(0x0D1130),
                        getWidth(), 0, new Color(0x1A0D30));
                g2.setPaint(gp);
                g2.fillRect(0, 0, getWidth(), getHeight());
                // Bottom separator line
                g2.setColor(BORDER);
                g2.fillRect(0, getHeight() - 1, getWidth(), 1);
                g2.dispose();
            }
        };
        bar.setOpaque(false);
        bar.setBorder(BorderFactory.createEmptyBorder(0, 20, 0, 20));
        bar.setPreferredSize(new Dimension(0, 52));

        // Logo
        JLabel logo = new JLabel("  PQ-STEG");
        logo.setFont(new Font("SansSerif", Font.BOLD, 16));
        logo.setForeground(ACCENT);
        logo.setIcon(hexIcon());

        // Subtitle / tech tags
        JPanel tags = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        tags.setOpaque(false);
        for (String t : new String[] { "Kyber-512", "AES-256-GCM", "HKDF-SHA256" }) {
            tags.add(pill(t));
        }

        bar.add(logo, BorderLayout.WEST);
        bar.add(tags, BorderLayout.EAST);
        return bar;
    }

    // ── Left sidebar ───────────────────────────────────────────────────────────

    private JPanel buildSidebar() {
        JPanel sb = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                g.setColor(BG_SIDEBAR);
                g.fillRect(0, 0, getWidth(), getHeight());
                // Right border
                g.setColor(BORDER);
                g.fillRect(getWidth() - 1, 0, 1, getHeight());
            }
        };
        sb.setOpaque(false);
        sb.setLayout(new BoxLayout(sb, BoxLayout.Y_AXIS));
        sb.setPreferredSize(new Dimension(140, 0));
        sb.setBorder(BorderFactory.createEmptyBorder(20, 0, 20, 0));

        senderBtn = new NavButton("SENDER", true);
        receiverBtn = new NavButton("RECEIVER", false);

        senderBtn.addActionListener(e -> selectTab("sender"));
        receiverBtn.addActionListener(e -> selectTab("receiver"));

        sb.add(Box.createVerticalStrut(8));
        sb.add(senderBtn);
        sb.add(Box.createVerticalStrut(4));
        sb.add(receiverBtn);
        sb.add(Box.createVerticalGlue());

        return sb;
    }

    // ── Content (CardLayout) ──────────────────────────────────────────────────

    private JPanel buildCenter() {
        content.setBackground(BG_DEEP);
        content.add(new SenderTab(console), "sender");
        content.add(new ReceiverTab(console), "receiver");
        return content;
    }

    // ── Bottom console + settings ─────────────────────────────────────────────

    private JPanel buildBottom() {
        JPanel bottom = new JPanel(new BorderLayout(0, 0));
        bottom.setBackground(BG_DEEP);
        bottom.setBorder(BorderFactory.createEmptyBorder(0, 8, 6, 8));

        // Console
        console.setPreferredSize(new Dimension(0, 110));
        bottom.add(console, BorderLayout.CENTER);

        // Settings strip
        JPanel settings = buildSettingsBar();
        bottom.add(settings, BorderLayout.SOUTH);
        return bottom;
    }

    private JPanel buildSettingsBar() {
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 4));
        bar.setBackground(new Color(0x060810));
        bar.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, BORDER));

        Config cfg = Config.getInstance();

        bar.add(dimLabel("Python:"));
        bar.add(settingsField(cfg.getPythonExecutable(), 14, v -> {
            cfg.setPythonExecutable(v);
            cfg.save();
        }));
        bar.add(Box.createHorizontalStrut(12));
        bar.add(dimLabel("Scripts:"));
        bar.add(settingsField(cfg.getScriptsDirectory(), 30, v -> {
            cfg.setScriptsDirectory(v);
            cfg.save();
        }));
        return bar;
    }

    // ── Tab switching ─────────────────────────────────────────────────────────

    private void selectTab(String name) {
        cards.show(content, name);
        senderBtn.setActive("sender".equals(name));
        receiverBtn.setActive("receiver".equals(name));
    }

    // ── UI factories ──────────────────────────────────────────────────────────

    private JLabel pill(String text) {
        JLabel l = new JLabel(text) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(new Color(0x4F8EF7, false).darker().darker());
                g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), 10, 10));
                g2.dispose();
                super.paintComponent(g);
            }
        };
        l.setForeground(new Color(0x9EC5FF));
        l.setFont(new Font("SansSerif", Font.PLAIN, 10));
        l.setBorder(BorderFactory.createEmptyBorder(3, 8, 3, 8));
        l.setOpaque(false);
        return l;
    }

    private JLabel dimLabel(String text) {
        JLabel l = new JLabel(text);
        l.setForeground(DIM);
        l.setFont(new Font("SansSerif", Font.PLAIN, 11));
        return l;
    }

    private JTextField settingsField(String val, int cols, java.util.function.Consumer<String> onChange) {
        JTextField f = new JTextField(val, cols);
        f.setBackground(new Color(0x0A0C18));
        f.setForeground(new Color(0xBBBBCC));
        f.setCaretColor(Color.WHITE);
        f.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER),
                BorderFactory.createEmptyBorder(2, 5, 2, 5)));
        f.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 11));
        f.addActionListener(e -> onChange.accept(f.getText().trim()));
        return f;
    }

    static ImageIcon hexIcon() {
        int s = 22;
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(s, s,
                java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(ACCENT);
        int[] xs = { 11, 18, 18, 11, 4, 4 };
        int[] ys = { 1, 5, 15, 20, 15, 5 };
        g.fillPolygon(xs, ys, 6);
        g.setColor(new Color(0x080A14));
        g.setFont(new Font("SansSerif", Font.BOLD, 9));
        g.drawString("Q", 7, 14);
        g.dispose();
        return new ImageIcon(img);
    }

    private Image buildIcon() {
        int s = 32;
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(s, s,
                java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        GradientPaint gp = new GradientPaint(0, 0, ACCENT, s, s, ACCENT2);
        g.setPaint(gp);
        g.fillRoundRect(0, 0, s, s, 10, 10);
        g.setColor(Color.WHITE);
        g.setFont(new Font("SansSerif", Font.BOLD, 16));
        g.drawString("Q", 9, 23);
        g.dispose();
        return img;
    }

    // ── NavButton ─────────────────────────────────────────────────────────────

    static class NavButton extends JButton {
        private boolean active;

        NavButton(String label, boolean active) {
            super(label);
            this.active = active;
            setFocusPainted(false);
            setBorderPainted(false);
            setContentAreaFilled(false);
            setFont(new Font("SansSerif", Font.BOLD, 11));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
            setAlignmentX(LEFT_ALIGNMENT);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            updateColors();
        }

        void setActive(boolean a) {
            this.active = a;
            updateColors();
            repaint();
        }

        private void updateColors() {
            setForeground(active ? new Color(0xE1E5EC) : new Color(0x4E566A));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            if (active) {
                // Accent left strip + subtle highlight
                g2.setColor(new Color(0x4F8EF7, false).darker());
                g2.fillRect(0, 0, getWidth(), getHeight());
                g2.setColor(ACCENT);
                g2.fillRoundRect(0, 8, 4, getHeight() - 16, 4, 4);
            } else if (getModel().isRollover()) {
                g2.setColor(new Color(0x151A2E));
                g2.fillRect(0, 0, getWidth(), getHeight());
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }
}
