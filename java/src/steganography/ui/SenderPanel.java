package steganography.ui;

import steganography.core.PythonBridge;
import steganography.ui.components.ConsolePanel;
import steganography.ui.components.StyledButton;

import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;
import java.io.File;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static steganography.ui.KeygenPanel.*;

/**
 * Encode tab — sender pipeline: embed encrypted message into a cover image.
 */
public class SenderPanel extends JPanel {

    private static final Color BG = new Color(0x1A1A2E);
    private static final Color ACCENT = new Color(0x00D4FF);

    private final ConsolePanel console;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    private final JTextField pkField = styledField();
    private final JTextField coverField = styledField();
    private final JTextField outputField = styledField();
    private final JTextArea msgArea = styledTextArea();
    private final JLabel statusIcon = new JLabel("●");
    private final JLabel previewLabel = new JLabel();

    public SenderPanel(ConsolePanel console) {
        this.console = console;
        setBackground(BG);
        setLayout(new BorderLayout());
        build();
    }

    private void build() {
        add(header("ENCODE & EMBED",
                "Encrypt your message with Kyber512 + AES-256-GCM and hide it inside a cover image."),
                BorderLayout.NORTH);

        JPanel card = card();
        card.setLayout(new GridBagLayout());
        GridBagConstraints c = defaultGBC();

        // Public key
        c.gridy = 0;
        card.add(label("Public Key File (.key)"), c);
        c.gridy = 1;
        c.insets = new Insets(2, 20, 10, 20);
        card.add(fileBrowseRow(pkField, null), c);
        c.insets = new Insets(6, 20, 4, 20);

        // Cover image + preview
        c.gridy = 2;
        card.add(label("Cover Image (PNG/BMP recommended, ≥ 512×512)"), c);
        c.gridy = 3;
        c.insets = new Insets(2, 20, 10, 20);
        card.add(fileBrowseRow(coverField, new String[] { "png", "bmp", "jpg", "jpeg" }), c);
        c.insets = new Insets(6, 20, 4, 20);

        // Output path
        c.gridy = 4;
        card.add(label("Output Stego Image Path"), c);
        c.gridy = 5;
        c.insets = new Insets(2, 20, 10, 20);
        card.add(saveBrowseRow(outputField), c);
        c.insets = new Insets(6, 20, 4, 20);

        // Message
        c.gridy = 6;
        card.add(label("Secret Message"), c);
        c.gridy = 7;
        c.insets = new Insets(2, 20, 14, 20);
        JScrollPane msgScroll = new JScrollPane(msgArea);
        msgScroll.setBorder(BorderFactory.createLineBorder(new Color(0x2A2A4A)));
        msgScroll.setPreferredSize(new Dimension(0, 80));
        card.add(msgScroll, c);

        // Button row
        c.gridy = 8;
        c.insets = new Insets(0, 20, 20, 20);
        JPanel btnRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        btnRow.setOpaque(false);
        StyledButton encBtn = new StyledButton("🔒  Encode & Embed",
                new Color(0x006622), new Color(0x009933));
        statusIcon.setFont(new Font("SansSerif", Font.BOLD, 18));
        statusIcon.setForeground(new Color(0x888899));
        encBtn.addActionListener(e -> runEncode());
        btnRow.add(encBtn);
        btnRow.add(statusIcon);
        card.add(btnRow, c);

        // Preview - right side
        previewLabel.setHorizontalAlignment(SwingConstants.CENTER);
        previewLabel.setPreferredSize(new Dimension(160, 160));
        previewLabel.setForeground(new Color(0x444466));
        previewLabel.setText("<html><center>Cover image<br>preview</center></html>");
        previewLabel.setBorder(BorderFactory.createLineBorder(new Color(0x2A2A4A)));
        previewLabel.setBackground(new Color(0x0D0D1A));
        previewLabel.setOpaque(true);

        // Listen to cover field changes for preview
        coverField.addActionListener(e -> loadPreview(coverField.getText().trim()));

        JPanel right = new JPanel(new BorderLayout());
        right.setBackground(new Color(0x16213E));
        right.setBorder(BorderFactory.createEmptyBorder(24, 0, 24, 24));
        right.add(previewLabel, BorderLayout.NORTH);

        JPanel center = new JPanel(new BorderLayout());
        center.setOpaque(false);
        center.add(card, BorderLayout.CENTER);
        center.add(right, BorderLayout.EAST);
        add(center, BorderLayout.CENTER);
    }

    private void runEncode() {
        String pk = pkField.getText().trim();
        String cover = coverField.getText().trim();
        String output = outputField.getText().trim();
        String msg = msgArea.getText().trim();

        if (pk.isEmpty() || cover.isEmpty() || output.isEmpty() || msg.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Please fill in all fields.", "Input Required",
                    JOptionPane.WARNING_MESSAGE);
            return;
        }
        loadPreview(cover);
        statusIcon.setForeground(new Color(0xFFD700));
        statusIcon.setText("⟳");
        console.clear();
        console.log("[INFO] Starting encode pipeline...");

        executor.submit(() -> {
            try {
                PythonBridge.ExecutionResult r = PythonBridge.runScript(
                        "sender.py",
                        new String[] { "encode", "--pk", pk, "--cover", cover,
                                "--output", output, "--message", msg },
                        console::log);
                SwingUtilities.invokeLater(() -> {
                    if (r.success) {
                        statusIcon.setForeground(new Color(0x39FF14));
                        statusIcon.setText("✓");
                        loadPreview(output);
                        JOptionPane.showMessageDialog(this,
                                "Stego image saved:\n" + r.data.getOrDefault("stego_path", output),
                                "Encoding Successful", JOptionPane.INFORMATION_MESSAGE);
                    } else {
                        statusIcon.setForeground(new Color(0xFF4C6A));
                        statusIcon.setText("✗");
                        JOptionPane.showMessageDialog(this,
                                r.error != null ? r.error : "Unknown error.",
                                "Encoding Failed", JOptionPane.ERROR_MESSAGE);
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

    private void loadPreview(String path) {
        if (path == null || path.isEmpty())
            return;
        File f = new File(path);
        if (!f.exists())
            return;
        ImageIcon icon = new ImageIcon(
                new ImageIcon(path).getImage().getScaledInstance(155, 155, Image.SCALE_SMOOTH));
        previewLabel.setIcon(icon);
        previewLabel.setText("");
    }

    // ── Field factories ────────────────────────────────────────────────────────

    private JPanel fileBrowseRow(JTextField field, String[] exts) {
        JPanel row = new JPanel(new BorderLayout(6, 0));
        row.setOpaque(false);
        StyledButton btn = new StyledButton("Browse", new Color(0x2C2C4E), new Color(0x3C3C6E));
        btn.setFont(new Font("SansSerif", Font.PLAIN, 12));
        btn.addActionListener(e -> {
            JFileChooser fc = new JFileChooser(new File(System.getProperty("user.home")));
            if (exts != null)
                fc.setFileFilter(new FileNameExtensionFilter("Images", exts));
            if (fc.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
                field.setText(fc.getSelectedFile().getAbsolutePath());
                if (field == coverField)
                    loadPreview(field.getText());
            }
        });
        row.add(field, BorderLayout.CENTER);
        row.add(btn, BorderLayout.EAST);
        return row;
    }

    private JPanel saveBrowseRow(JTextField field) {
        JPanel row = new JPanel(new BorderLayout(6, 0));
        row.setOpaque(false);
        StyledButton btn = new StyledButton("Save As…", new Color(0x2C2C4E), new Color(0x3C3C6E));
        btn.setFont(new Font("SansSerif", Font.PLAIN, 12));
        btn.addActionListener(e -> {
            JFileChooser fc = new JFileChooser(new File(System.getProperty("user.home")));
            fc.setFileFilter(new FileNameExtensionFilter("PNG Image", "png"));
            fc.setSelectedFile(new File("stego_output.png"));
            if (fc.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
                String path = fc.getSelectedFile().getAbsolutePath();
                if (!path.toLowerCase().endsWith(".png"))
                    path += ".png";
                field.setText(path);
            }
        });
        row.add(field, BorderLayout.CENTER);
        row.add(btn, BorderLayout.EAST);
        return row;
    }

    private static JTextArea styledTextArea() {
        JTextArea ta = new JTextArea();
        ta.setBackground(new Color(0x0D0D1A));
        ta.setForeground(new Color(0xEAEAEA));
        ta.setCaretColor(Color.WHITE);
        ta.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
        ta.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        ta.setLineWrap(true);
        ta.setWrapStyleWord(true);
        return ta;
    }
}
