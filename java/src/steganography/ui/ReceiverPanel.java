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
 * Decode tab — receiver pipeline: extract, decrypt, and verify hidden message.
 */
public class ReceiverPanel extends JPanel {

    private static final Color BG = new Color(0x1A1A2E);

    private final ConsolePanel console;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    private final JTextField skField = styledField();
    private final JTextField stegoField = styledField();
    private final JTextArea resultArea = styledResultArea();
    private final JLabel statusIcon = new JLabel("●");
    private final JLabel previewLabel = new JLabel();

    public ReceiverPanel(ConsolePanel console) {
        this.console = console;
        setBackground(BG);
        setLayout(new BorderLayout());
        build();
    }

    private void build() {
        add(header("DECODE & VERIFY",
                "Extract the hidden message and verify post-quantum cryptographic integrity."),
                BorderLayout.NORTH);

        JPanel card = card();
        card.setLayout(new GridBagLayout());
        GridBagConstraints c = defaultGBC();

        // Secret key
        c.gridy = 0;
        card.add(label("Secret Key File (.key)"), c);
        c.gridy = 1;
        c.insets = new Insets(2, 20, 10, 20);
        card.add(fileBrowseRow(skField, null), c);
        c.insets = new Insets(6, 20, 4, 20);

        // Stego image
        c.gridy = 2;
        card.add(label("Stego Image"), c);
        c.gridy = 3;
        c.insets = new Insets(2, 20, 14, 20);
        card.add(fileBrowseRow(stegoField, new String[] { "png", "bmp", "jpg", "jpeg" }), c);
        c.insets = new Insets(6, 20, 4, 20);

        // Button row
        c.gridy = 4;
        c.insets = new Insets(0, 20, 12, 20);
        JPanel btnRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        btnRow.setOpaque(false);
        StyledButton decBtn = new StyledButton("🔓  Decode & Verify",
                new Color(0x6600AA), new Color(0x9900FF));
        statusIcon.setFont(new Font("SansSerif", Font.BOLD, 18));
        statusIcon.setForeground(new Color(0x888899));
        decBtn.addActionListener(e -> runDecode());
        btnRow.add(decBtn);
        btnRow.add(statusIcon);
        card.add(btnRow, c);

        // Recovered message area
        c.gridy = 5;
        c.insets = new Insets(0, 20, 4, 20);
        card.add(label("Recovered Message"), c);
        c.gridy = 6;
        c.insets = new Insets(2, 20, 20, 20);
        JScrollPane resultScroll = new JScrollPane(resultArea);
        resultScroll.setBorder(BorderFactory.createLineBorder(new Color(0x2A2A4A)));
        resultScroll.setPreferredSize(new Dimension(0, 100));
        card.add(resultScroll, c);

        // Preview panel (right)
        previewLabel.setHorizontalAlignment(SwingConstants.CENTER);
        previewLabel.setPreferredSize(new Dimension(160, 160));
        previewLabel.setForeground(new Color(0x444466));
        previewLabel.setText("<html><center>Stego image<br>preview</center></html>");
        previewLabel.setBorder(BorderFactory.createLineBorder(new Color(0x2A2A4A)));
        previewLabel.setBackground(new Color(0x0D0D1A));
        previewLabel.setOpaque(true);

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

    private void runDecode() {
        String sk = skField.getText().trim();
        String stego = stegoField.getText().trim();

        if (sk.isEmpty() || stego.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Please provide both key and stego image.", "Input Required",
                    JOptionPane.WARNING_MESSAGE);
            return;
        }
        loadPreview(stego);
        statusIcon.setForeground(new Color(0xFFD700));
        statusIcon.setText("⟳");
        resultArea.setText("");
        console.clear();
        console.log("[INFO] Starting decode pipeline...");

        executor.submit(() -> {
            try {
                PythonBridge.ExecutionResult r = PythonBridge.runScript(
                        "receiver.py",
                        new String[] { "decode", "--sk", sk, "--stego", stego },
                        console::log);
                SwingUtilities.invokeLater(() -> {
                    if (r.success) {
                        statusIcon.setForeground(new Color(0x39FF14));
                        statusIcon.setText("✓");
                        resultArea.setForeground(new Color(0x39FF14));
                        resultArea.setText(r.message);
                    } else {
                        statusIcon.setForeground(new Color(0xFF4C6A));
                        statusIcon.setText("✗");
                        resultArea.setForeground(new Color(0xFF4C6A));
                        resultArea.setText(r.error != null ? r.error : "Decoding failed.");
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
                if (field == stegoField)
                    loadPreview(field.getText());
            }
        });
        row.add(field, BorderLayout.CENTER);
        row.add(btn, BorderLayout.EAST);
        return row;
    }

    private static JTextArea styledResultArea() {
        JTextArea ta = new JTextArea();
        ta.setEditable(false);
        ta.setBackground(new Color(0x0D0D1A));
        ta.setForeground(new Color(0x39FF14));
        ta.setCaretColor(Color.WHITE);
        ta.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
        ta.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
        ta.setLineWrap(true);
        ta.setWrapStyleWord(true);
        return ta;
    }
}
