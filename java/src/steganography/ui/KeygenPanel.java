package steganography.ui;

import steganography.core.Config;
import steganography.core.PythonBridge;
import steganography.ui.components.ConsolePanel;
import steganography.ui.components.StyledButton;

import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;
import java.io.File;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Key Setup tab — generates a Kyber512 key pair via sender.py keygen.
 */
public class KeygenPanel extends JPanel {

    // ── Palette ────────────────────────────────────────────────────────────────
    private static final Color BG = new Color(0x1A1A2E);
    private static final Color CARD_BG = new Color(0x16213E);
    private static final Color ACCENT = new Color(0x00D4FF);
    private static final Color TEXT_MAIN = new Color(0xEAEAEA);
    private static final Color TEXT_DIM = new Color(0x888899);

    private final ConsolePanel console;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    // UI fields
    private final JTextField dirField = styledField();
    private final JTextField pkField = styledField();
    private final JTextField skField = styledField();
    private final JLabel statusIcon = new JLabel("●");

    public KeygenPanel(ConsolePanel console) {
        this.console = console;
        setBackground(BG);
        setLayout(new BorderLayout(0, 0));
        build();
    }

    private void build() {
        // ── Header ────────────────────────────────────────────────────────────
        JPanel header = header(
                "KEY SETUP",
                "Generate a CRYSTALS-Kyber512 post-quantum key pair.");
        add(header, BorderLayout.NORTH);

        // ── Content card ──────────────────────────────────────────────────────
        JPanel card = card();
        card.setLayout(new GridBagLayout());
        GridBagConstraints c = defaultGBC();

        // Output directory row
        c.gridy = 0;
        card.add(label("Output Directory"), c);
        c.gridy = 1;
        c.insets = new Insets(2, 20, 12, 20);
        card.add(rowWithBrowse(dirField, JFileChooser.DIRECTORIES_ONLY, null), c);
        c.insets = new Insets(8, 20, 4, 20);

        // Generated paths
        c.gridy = 2;
        card.add(label("Public Key Path (after generation)"), c);
        c.gridy = 3;
        c.insets = new Insets(2, 20, 12, 20);
        pkField.setEditable(false);
        pkField.setForeground(ACCENT);
        card.add(pkField, c);
        c.insets = new Insets(8, 20, 4, 20);

        c.gridy = 4;
        card.add(label("Secret Key Path (after generation)"), c);
        c.gridy = 5;
        c.insets = new Insets(2, 20, 20, 20);
        skField.setEditable(false);
        skField.setForeground(new Color(0xFF9F43));
        card.add(skField, c);

        // Status + button row
        c.gridy = 6;
        c.insets = new Insets(0, 20, 20, 20);
        JPanel btnRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        btnRow.setOpaque(false);
        StyledButton genBtn = new StyledButton("⚡  Generate Keys", new Color(0x0077AA), new Color(0x00AADD));
        statusIcon.setFont(new Font("SansSerif", Font.BOLD, 18));
        statusIcon.setForeground(TEXT_DIM);
        genBtn.addActionListener(e -> runKeygen());
        btnRow.add(genBtn);
        btnRow.add(statusIcon);
        card.add(btnRow, c);

        add(card, BorderLayout.CENTER);
    }

    private void runKeygen() {
        String outDir = dirField.getText().trim();
        if (outDir.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Please select an output directory.", "Input Required",
                    JOptionPane.WARNING_MESSAGE);
            return;
        }
        statusIcon.setForeground(new Color(0xFFD700));
        statusIcon.setText("⟳");
        console.clear();
        console.log("[INFO] Starting key generation...");

        executor.submit(() -> {
            try {
                PythonBridge.ExecutionResult result = PythonBridge.runScript(
                        "sender.py",
                        new String[] { "keygen", "--output-dir", outDir },
                        console::log);
                SwingUtilities.invokeLater(() -> {
                    if (result.success) {
                        pkField.setText(result.data.getOrDefault("pk_path", ""));
                        skField.setText(result.data.getOrDefault("sk_path", ""));
                        statusIcon.setForeground(new Color(0x39FF14));
                        statusIcon.setText("✓");
                    } else {
                        statusIcon.setForeground(new Color(0xFF4C6A));
                        statusIcon.setText("✗");
                        String err = result.error != null ? result.error : "Unknown error.";
                        JOptionPane.showMessageDialog(this, err, "Key Generation Failed", JOptionPane.ERROR_MESSAGE);
                    }
                });
            } catch (Exception ex) {
                SwingUtilities.invokeLater(() -> {
                    statusIcon.setForeground(new Color(0xFF4C6A));
                    statusIcon.setText("✗");
                    console.log("[ERROR] " + ex.getMessage());
                });
            }
        });
    }

    // ── UI helpers ─────────────────────────────────────────────────────────────

    private JPanel rowWithBrowse(JTextField field, int mode, String[] exts) {
        JPanel row = new JPanel(new BorderLayout(6, 0));
        row.setOpaque(false);
        StyledButton browse = new StyledButton("Browse", new Color(0x2C2C4E), new Color(0x3C3C6E));
        browse.setFont(new Font("SansSerif", Font.PLAIN, 12));
        browse.addActionListener(e -> {
            JFileChooser fc = new JFileChooser(new File(System.getProperty("user.home")));
            fc.setFileSelectionMode(mode);
            if (exts != null)
                fc.setFileFilter(new FileNameExtensionFilter("Images", exts));
            if (fc.showOpenDialog(this) == JFileChooser.APPROVE_OPTION)
                field.setText(fc.getSelectedFile().getAbsolutePath());
        });
        row.add(field, BorderLayout.CENTER);
        row.add(browse, BorderLayout.EAST);
        return row;
    }

    static JTextField styledField() {
        JTextField f = new JTextField();
        f.setBackground(new Color(0x0D0D1A));
        f.setForeground(new Color(0xEAEAEA));
        f.setCaretColor(Color.WHITE);
        f.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(0x2A2A4A)),
                BorderFactory.createEmptyBorder(6, 8, 6, 8)));
        f.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        return f;
    }

    static JLabel label(String text) {
        JLabel l = new JLabel(text);
        l.setForeground(new Color(0xAAAABB));
        l.setFont(new Font("SansSerif", Font.PLAIN, 12));
        return l;
    }

    static JPanel header(String title, String subtitle) {
        JPanel p = new JPanel(new BorderLayout());
        p.setBackground(new Color(0x0F0F24));
        p.setBorder(BorderFactory.createEmptyBorder(18, 24, 14, 24));
        JLabel t = new JLabel(title);
        t.setFont(new Font("SansSerif", Font.BOLD, 20));
        t.setForeground(new Color(0x00D4FF));
        JLabel s = new JLabel(subtitle);
        s.setFont(new Font("SansSerif", Font.PLAIN, 12));
        s.setForeground(new Color(0x888899));
        p.add(t, BorderLayout.NORTH);
        p.add(s, BorderLayout.SOUTH);
        return p;
    }

    static JPanel card() {
        JPanel card = new JPanel();
        card.setBackground(new Color(0x16213E));
        card.setBorder(BorderFactory.createEmptyBorder(12, 0, 0, 0));
        return card;
    }

    static GridBagConstraints defaultGBC() {
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.gridy = 0;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.weightx = 1.0;
        c.insets = new Insets(8, 20, 4, 20);
        return c;
    }
}
