package steganography.ui;

import steganography.core.PythonBridge;
import steganography.ui.components.ConsolePanel;
import steganography.ui.components.DropFileHandler;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.io.File;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.swing.filechooser.FileNameExtensionFilter;

import static steganography.ui.MainWindow.*;

/**
 * Sender Tab — clean card-based layout matching professional dark UI aesthetic.
 *
 * The Sender only needs:
 * • Receiver's public key
 * • A cover image
 * • Output path
 * • Their secret message
 */
public class SenderTab extends JPanel {

    private final ConsolePanel console;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    private final JTextField pkField = inputField("Drop or browse  .key  file...");
    private final JTextField coverField = inputField("Drop or browse image file...");
    private final JTextField outputField = inputField("Drop folder or click Save As...");
    private final JTextArea msgArea = msgTextArea();
    private final StatusBadge badge = new StatusBadge();
    private final JLabel previewImg = previewBox();

    public SenderTab(ConsolePanel console) {
        this.console = console;
        setBackground(BG_DEEP);
        setLayout(new BorderLayout(0, 0));
        build();
        wireDrop();
    }

    private void build() {
        // Page title row
        JPanel titleRow = titleRow("SEND MESSAGE",
                "Encrypt and hide a message inside a cover image using the receiver's public key.");
        add(titleRow, BorderLayout.NORTH);

        // Main layout: form left, preview right
        JPanel main = new JPanel(new BorderLayout(18, 0));
        main.setBackground(BG_DEEP);
        main.setBorder(BorderFactory.createEmptyBorder(18, 20, 16, 20));

        // Left: stacked cards
        JPanel left = new JPanel();
        left.setBackground(BG_DEEP);
        left.setLayout(new BoxLayout(left, BoxLayout.Y_AXIS));

        left.add(card("PUBLIC KEY", "The receiver's public key file (.key)",
                fileRow(pkField, "Browse", false)));
        left.add(vgap(12));
        left.add(card("COVER IMAGE", "The image to hide the message inside (PNG/BMP)",
                fileRow(coverField, "Browse", true)));
        left.add(vgap(12));
        left.add(card("OUTPUT IMAGE", "Where to save the resulting stego image",
                fileRow(outputField, "Save As", false)));
        left.add(vgap(12));
        left.add(msgCard());
        left.add(vgap(16));
        left.add(actionRow());

        // Right: preview
        JPanel right = new JPanel(new BorderLayout(0, 8));
        right.setBackground(BG_DEEP);
        right.setPreferredSize(new Dimension(190, 0));

        JLabel previewTitle = new JLabel("PREVIEW");
        previewTitle.setFont(new Font("SansSerif", Font.BOLD, 10));
        previewTitle.setForeground(DIM);
        right.add(previewTitle, BorderLayout.NORTH);
        right.add(previewImg, BorderLayout.CENTER);

        main.add(left, BorderLayout.CENTER);
        main.add(right, BorderLayout.EAST);
        add(main, BorderLayout.CENTER);
    }

    private JPanel msgCard() {
        JPanel card = baseCard();
        card.setLayout(new BorderLayout(0, 8));
        card.setBorder(cardBorder("SECRET MESSAGE", "Your private text to send"));

        JScrollPane scroll = new JScrollPane(msgArea);
        scroll.setBorder(BorderFactory.createLineBorder(BORDER));
        scroll.setBackground(BG_INPUT);
        scroll.getViewport().setBackground(BG_INPUT);
        card.add(scroll, BorderLayout.CENTER);
        return card;
    }

    private JPanel actionRow() {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0));
        row.setOpaque(false);

        ProButton encBtn = new ProButton("Encode & Hide", ACCENT);
        encBtn.addActionListener(e -> runEncode());
        row.add(encBtn);
        row.add(badge);
        return row;
    }

    // ── Action ────────────────────────────────────────────────────────────────

    private void runEncode() {
        String pk = pkField.getText().trim();
        String cover = coverField.getText().trim();
        String output = outputField.getText().trim();
        String msg = msgArea.getText().trim();

        if (pk.isEmpty() || pk.startsWith("Drop") ||
                cover.isEmpty() || cover.startsWith("Drop") ||
                output.isEmpty() || output.startsWith("Drop") ||
                msg.isEmpty()) {
            badge.setState("fail");
            JOptionPane.showMessageDialog(this, "Please fill in all fields.", "Input Required",
                    JOptionPane.WARNING_MESSAGE);
            return;
        }
        loadPreview(cover);
        badge.setState("working");
        console.clear();
        console.log("[INFO] Starting encode pipeline...");

        executor.submit(() -> {
            try {
                PythonBridge.ExecutionResult r = PythonBridge.runScript(
                        "sender.py",
                        new String[] { "encode", "--pk", pk, "--cover", cover, "--output", output, "--message", msg },
                        console::log);
                SwingUtilities.invokeLater(() -> {
                    if (r.success) {
                        badge.setState("ok");
                        loadPreview(output);
                        JOptionPane.showMessageDialog(this,
                                "Stego image saved:\n" + r.data.getOrDefault("stego_path", output),
                                "Success", JOptionPane.INFORMATION_MESSAGE);
                    } else {
                        badge.setState("fail");
                        JOptionPane.showMessageDialog(this,
                                r.error != null ? r.error : "Encoding failed.",
                                "Error", JOptionPane.ERROR_MESSAGE);
                    }
                });
            } catch (Exception ex) {
                SwingUtilities.invokeLater(() -> {
                    badge.setState("fail");
                    console.log("[ERROR] " + ex.getMessage());
                });
            }
        });
    }

    // ── Drag-and-drop ─────────────────────────────────────────────────────────

    private void wireDrop() {
        DropFileHandler.attach(pkField, null);
        DropFileHandler.attach(coverField, () -> loadPreview(coverField.getText()));
        DropFileHandler.attach(outputField, null);
    }

    private void loadPreview(String path) {
        if (path == null || path.isEmpty())
            return;
        File f = new File(path);
        if (!f.exists())
            return;
        try {
            ImageIcon icon = new ImageIcon(
                    new ImageIcon(path).getImage().getScaledInstance(175, 175, Image.SCALE_SMOOTH));
            previewImg.setIcon(icon);
            previewImg.setText("");
        } catch (Exception ignored) {
        }
    }

    // ── UI factories ──────────────────────────────────────────────────────────

    private JPanel fileRow(JTextField field, String btnLabel, boolean isImage) {
        JPanel row = new JPanel(new BorderLayout(8, 0));
        row.setOpaque(false);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        ProButton btn = new ProButton(btnLabel, new Color(0x1C2340));
        btn.setForeground(new Color(0x9EC5FF));
        btn.addActionListener(e -> {
            JFileChooser fc = new JFileChooser(new File(System.getProperty("user.home")));
            if (isImage)
                fc.setFileFilter(new FileNameExtensionFilter("Images", "png", "bmp", "jpg", "jpeg"));
            if ("Save As".equals(btnLabel)) {
                fc.setFileFilter(new FileNameExtensionFilter("PNG", "png"));
                fc.setSelectedFile(new File("stego_output.png"));
                if (fc.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
                    String p = fc.getSelectedFile().getAbsolutePath();
                    if (!p.toLowerCase().endsWith(".png"))
                        p += ".png";
                    field.setText(p);
                }
            } else {
                if (fc.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
                    field.setText(fc.getSelectedFile().getAbsolutePath());
                    if (field == coverField)
                        loadPreview(field.getText());
                }
            }
        });
        row.add(field, BorderLayout.CENTER);
        row.add(btn, BorderLayout.EAST);
        return row;
    }

    // ── Shared factory methods (package-visible) ──────────────────────────────

    static JTextField inputField(String placeholder) {
        JTextField f = new JTextField() {
            @Override
            public void paintComponent(Graphics g) {
                super.paintComponent(g);
                if (getText().isEmpty()) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setColor(DIM);
                    g2.setFont(getFont().deriveFont(Font.ITALIC));
                    g2.drawString(placeholder, 8, getHeight() / 2 + 5);
                    g2.dispose();
                }
            }
        };
        f.setBackground(BG_INPUT);
        f.setForeground(TEXT);
        f.setCaretColor(ACCENT);
        f.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER),
                BorderFactory.createEmptyBorder(6, 10, 6, 10)));
        f.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        f.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        return f;
    }

    private static JTextArea msgTextArea() {
        JTextArea ta = new JTextArea(4, 30);
        ta.setBackground(BG_INPUT);
        ta.setForeground(TEXT);
        ta.setCaretColor(ACCENT);
        ta.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
        ta.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        ta.setLineWrap(true);
        ta.setWrapStyleWord(true);
        return ta;
    }

    static JPanel titleRow(String title, String sub) {
        JPanel p = new JPanel(new BorderLayout()) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                GradientPaint gp = new GradientPaint(
                        0, 0, new Color(0x0D1130),
                        getWidth(), 0, new Color(0x0D0A1E));
                g2.setPaint(gp);
                g2.fillRect(0, 0, getWidth(), getHeight());
                g2.setColor(BORDER);
                g2.fillRect(0, getHeight() - 1, getWidth(), 1);
                g2.dispose();
            }
        };
        p.setOpaque(false);
        p.setBorder(BorderFactory.createEmptyBorder(14, 22, 14, 22));

        JLabel t = new JLabel(title);
        t.setFont(new Font("SansSerif", Font.BOLD, 18));
        t.setForeground(TEXT);

        JLabel s = new JLabel(sub);
        s.setFont(new Font("SansSerif", Font.PLAIN, 11));
        s.setForeground(DIM);

        JPanel col = new JPanel();
        col.setOpaque(false);
        col.setLayout(new BoxLayout(col, BoxLayout.Y_AXIS));
        col.add(t);
        col.add(Box.createVerticalStrut(2));
        col.add(s);
        p.add(col, BorderLayout.WEST);
        return p;
    }

    static JPanel card(String title, String subtitle, JPanel content) {
        JPanel card = baseCard();
        card.setLayout(new BorderLayout(0, 8));
        card.setBorder(cardBorder(title, subtitle));
        card.add(content, BorderLayout.CENTER);
        return card;
    }

    static JPanel baseCard() {
        JPanel card = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(BG_CARD);
                g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), 10, 10));
                g2.dispose();
            }
        };
        card.setOpaque(false);
        card.setAlignmentX(LEFT_ALIGNMENT);
        return card;
    }

    static javax.swing.border.Border cardBorder(String title, String subtitle) {
        javax.swing.border.TitledBorder tb = BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(BORDER, 1, true), " " + title + " ");
        tb.setTitleColor(ACCENT);
        tb.setTitleFont(new Font("SansSerif", Font.BOLD, 11));
        return BorderFactory.createCompoundBorder(
                tb, BorderFactory.createEmptyBorder(6, 12, 10, 12));
    }

    static Component vgap(int h) {
        return Box.createRigidArea(new Dimension(0, h));
    }

    static JLabel previewBox() {
        JLabel l = new JLabel(
                "<html><center><span style='color:#4E566A'>Drop or browse<br>an image</span></center></html>");
        l.setHorizontalAlignment(SwingConstants.CENTER);
        l.setVerticalAlignment(SwingConstants.CENTER);
        l.setPreferredSize(new Dimension(175, 175));
        l.setMinimumSize(new Dimension(175, 175));
        l.setMaximumSize(new Dimension(175, 175));
        l.setBackground(BG_CARD);
        l.setOpaque(false);
        l.setBorder(BorderFactory.createLineBorder(BORDER, 1));
        return l;
    }

    // ── StatusBadge ────────────────────────────────────────────────────────────

    static class StatusBadge extends JLabel {
        StatusBadge() {
            setState("idle");
            setFont(new Font("SansSerif", Font.BOLD, 12));
        }

        void setState(String s) {
            switch (s) {
                case "ok" -> {
                    setText("  Done");
                    setForeground(SUCCESS);
                }
                case "fail" -> {
                    setText("  Failed");
                    setForeground(DANGER);
                }
                case "working" -> {
                    setText("  Running...");
                    setForeground(new Color(0xF39C12));
                }
                default -> {
                    setText("");
                    setForeground(DIM);
                }
            }
        }
    }

    // ── ProButton ─────────────────────────────────────────────────────────────

    static class ProButton extends JButton {
        private final Color base;

        ProButton(String label, Color base) {
            super(label);
            this.base = base;
            setFocusPainted(false);
            setBorderPainted(false);
            setContentAreaFilled(false);
            setForeground(Color.WHITE);
            setFont(new Font("SansSerif", Font.BOLD, 12));
            setBorder(BorderFactory.createEmptyBorder(8, 20, 8, 20));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Color c = getModel().isPressed() ? base.darker() : getModel().isRollover() ? base.brighter() : base;
            g2.setColor(c);
            g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), 8, 8));
            g2.dispose();
            super.paintComponent(g);
        }
    }
}
