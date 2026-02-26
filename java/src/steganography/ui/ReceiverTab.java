package steganography.ui;

import steganography.core.PythonBridge;
import steganography.ui.components.ConsolePanel;
import steganography.ui.components.DropFileHandler;

import javax.swing.*;
import java.awt.*;
import java.io.File;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.swing.filechooser.FileNameExtensionFilter;

import static steganography.ui.MainWindow.*;
import static steganography.ui.SenderTab.*;

/**
 * Receiver Tab — same clean card aesthetic.
 *
 * Section 1: Generate Key Pair
 * Receiver makes keys once, shares public key, keeps secret key
 *
 * Section 2: Decode
 * Load secret key + stego image → recover message
 */
public class ReceiverTab extends JPanel {

    private final ConsolePanel console;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    // Key gen
    private final JTextField keyDirField = inputField("Choose folder to save keys...");
    private final JTextField pkOutField = readOnlyField("Will appear after generation...", ACCENT);
    private final JTextField skOutField = readOnlyField("Will appear after generation...", new Color(0xF39C12));
    private final StatusBadge keyBadge = new StatusBadge();

    // Decode
    private final JTextField skField = inputField("Drop or browse your  .key  file...");
    private final JTextField stegoField = inputField("Drop or browse stego image...");
    private final JTextArea resultArea = resultTextArea();
    private final StatusBadge decBadge = new StatusBadge();
    private final JLabel previewImg = previewBox();

    public ReceiverTab(ConsolePanel console) {
        this.console = console;
        setBackground(BG_DEEP);
        setLayout(new BorderLayout(0, 0));
        build();
        wireDrop();
    }

    private void build() {
        add(titleRow("RECEIVE MESSAGE",
                "Generate your key pair once, then decode messages sent to you."),
                BorderLayout.NORTH);

        JPanel main = new JPanel(new BorderLayout(18, 0));
        main.setBackground(BG_DEEP);
        main.setBorder(BorderFactory.createEmptyBorder(18, 20, 16, 20));

        // Scrollable left column
        JPanel left = new JPanel();
        left.setBackground(BG_DEEP);
        left.setLayout(new BoxLayout(left, BoxLayout.Y_AXIS));

        /* ── Section 1: Keygen ────────────────────────────── */
        JPanel keyContent = new JPanel();
        keyContent.setOpaque(false);
        keyContent.setLayout(new BoxLayout(keyContent, BoxLayout.Y_AXIS));

        keyContent.add(fieldRow("Output Folder", keyDirField, browseDir(), null));
        keyContent.add(vgap(10));
        keyContent.add(fieldRow("Public Key   (share this with senders)", pkOutField, null, null));
        keyContent.add(vgap(6));
        keyContent.add(fieldRow("Secret Key   (keep this private)", skOutField, null, null));
        keyContent.add(vgap(14));
        JPanel keyBtnRow = btnRow(new ProButton("Generate Keys", new Color(0x1A4A8A)), keyBadge);
        ((ProButton) keyBtnRow.getComponent(0)).addActionListener(e -> runKeygen());
        keyContent.add(keyBtnRow);

        left.add(card("STEP 1 — GENERATE KEY PAIR",
                "Do this once. Share public.key with anyone who wants to message you.",
                keyContent));
        left.add(vgap(14));

        /* ── Section 2: Decode ────────────────────────────── */
        JPanel decContent = new JPanel();
        decContent.setOpaque(false);
        decContent.setLayout(new BoxLayout(decContent, BoxLayout.Y_AXIS));

        decContent.add(fieldRow("Your Secret Key File", skField, browse(skField, null), null));
        decContent.add(vgap(10));
        decContent.add(fieldRow("Stego Image  (the image you received)", stegoField,
                browse(stegoField, new String[] { "png", "bmp", "jpg", "jpeg" }), null));
        decContent.add(vgap(14));
        JPanel decBtnRow = btnRow(new ProButton("Decode & Verify", new Color(0x5A2090)), decBadge);
        ((ProButton) decBtnRow.getComponent(0)).addActionListener(e -> runDecode());
        decContent.add(decBtnRow);
        decContent.add(vgap(12));
        decContent.add(new JLabel("RECOVERED MESSAGE") {
            {
                setFont(new Font("SansSerif", Font.BOLD, 10));
                setForeground(DIM);
                setAlignmentX(LEFT_ALIGNMENT);
            }
        });
        decContent.add(vgap(4));
        JScrollPane rScroll = new JScrollPane(resultArea);
        rScroll.setBorder(BorderFactory.createLineBorder(BORDER));
        rScroll.setAlignmentX(LEFT_ALIGNMENT);
        rScroll.setMaximumSize(new Dimension(Integer.MAX_VALUE, 120));
        decContent.add(rScroll);

        left.add(card("STEP 2 — DECODE MESSAGE",
                "Load your secret key and the received stego image to recover the hidden message.",
                decContent));

        // Right: preview
        JPanel right = new JPanel(new BorderLayout(0, 8));
        right.setBackground(BG_DEEP);
        right.setPreferredSize(new Dimension(190, 0));

        JLabel previewTitle = new JLabel("PREVIEW");
        previewTitle.setFont(new Font("SansSerif", Font.BOLD, 10));
        previewTitle.setForeground(DIM);
        right.add(previewTitle, BorderLayout.NORTH);
        right.add(previewImg, BorderLayout.CENTER);

        JScrollPane leftScroll = new JScrollPane(left);
        leftScroll.setBorder(null);
        leftScroll.getViewport().setBackground(BG_DEEP);

        main.add(leftScroll, BorderLayout.CENTER);
        main.add(right, BorderLayout.EAST);
        add(main, BorderLayout.CENTER);
    }

    // ── Actions ────────────────────────────────────────────────────────────────

    private void runKeygen() {
        String dir = keyDirField.getText().trim();
        if (dir.isEmpty() || dir.startsWith("Choose")) {
            JOptionPane.showMessageDialog(this, "Please choose an output folder first.", "Input Required",
                    JOptionPane.WARNING_MESSAGE);
            return;
        }
        keyBadge.setState("working");
        console.clear();
        console.log("[INFO] Generating CRYSTALS-Kyber512 key pair...");

        executor.submit(() -> {
            try {
                PythonBridge.ExecutionResult r = PythonBridge.runScript(
                        "sender.py",
                        new String[] { "keygen", "--output-dir", dir },
                        console::log);
                SwingUtilities.invokeLater(() -> {
                    if (r.success) {
                        String pk = r.data.getOrDefault("pk_path", "");
                        String sk = r.data.getOrDefault("sk_path", "");
                        pkOutField.setText(pk);
                        skOutField.setText(sk);
                        skField.setText(sk); // auto-fill decode section
                        keyBadge.setState("ok");
                        JOptionPane.showMessageDialog(this,
                                "Keys generated!\n\nShare this file with senders:\n" + pk,
                                "Keys Ready", JOptionPane.INFORMATION_MESSAGE);
                    } else {
                        keyBadge.setState("fail");
                        JOptionPane.showMessageDialog(this,
                                r.error != null ? r.error : "Unknown error.",
                                "Key Generation Failed", JOptionPane.ERROR_MESSAGE);
                    }
                });
            } catch (Exception ex) {
                SwingUtilities.invokeLater(() -> {
                    keyBadge.setState("fail");
                    console.log("[ERROR] " + ex.getMessage());
                });
            }
        });
    }

    private void runDecode() {
        String sk = skField.getText().trim();
        String stego = stegoField.getText().trim();

        if (sk.isEmpty() || sk.startsWith("Drop") || stego.isEmpty() || stego.startsWith("Drop")) {
            JOptionPane.showMessageDialog(this, "Please provide both secret key and stego image.",
                    "Input Required", JOptionPane.WARNING_MESSAGE);
            return;
        }
        loadPreview(stego);
        decBadge.setState("working");
        resultArea.setForeground(DIM);
        resultArea.setText("Decoding...");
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
                        decBadge.setState("ok");
                        resultArea.setForeground(SUCCESS);
                        resultArea.setText(r.message);
                    } else {
                        decBadge.setState("fail");
                        resultArea.setForeground(DANGER);
                        resultArea.setText(r.error != null ? r.error : "Decoding failed.");
                    }
                });
            } catch (Exception ex) {
                SwingUtilities.invokeLater(() -> {
                    decBadge.setState("fail");
                    console.log("[ERROR] " + ex.getMessage());
                });
            }
        });
    }

    // ── Drop wiring ────────────────────────────────────────────────────────────

    private void wireDrop() {
        DropFileHandler.attach(keyDirField, null);
        DropFileHandler.attach(skField, null);
        DropFileHandler.attach(stegoField, () -> loadPreview(stegoField.getText()));
    }

    private void loadPreview(String path) {
        if (path == null || path.isEmpty())
            return;
        if (!new File(path).exists())
            return;
        try {
            previewImg.setIcon(new ImageIcon(
                    new ImageIcon(path).getImage().getScaledInstance(175, 175, Image.SCALE_SMOOTH)));
            previewImg.setText("");
        } catch (Exception ignored) {
        }
    }

    // ── UI helpers ─────────────────────────────────────────────────────────────

    private JPanel fieldRow(String labelText, JTextField field, JButton btn, Object ignored) {
        JPanel col = new JPanel();
        col.setOpaque(false);
        col.setLayout(new BoxLayout(col, BoxLayout.Y_AXIS));
        col.setAlignmentX(LEFT_ALIGNMENT);

        JLabel lbl = new JLabel(labelText);
        lbl.setFont(new Font("SansSerif", Font.PLAIN, 10));
        lbl.setForeground(DIM);
        lbl.setAlignmentX(LEFT_ALIGNMENT);
        col.add(lbl);
        col.add(vgap(4));

        if (btn != null) {
            JPanel row = new JPanel(new BorderLayout(8, 0));
            row.setOpaque(false);
            row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
            row.add(field, BorderLayout.CENTER);
            row.add(btn, BorderLayout.EAST);
            col.add(row);
        } else {
            field.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
            col.add(field);
        }
        return col;
    }

    private ProButton browse(JTextField field, String[] exts) {
        ProButton b = new ProButton("Browse", new Color(0x1C2340));
        b.setForeground(new Color(0x9EC5FF));
        b.addActionListener(e -> {
            JFileChooser fc = new JFileChooser(new File(System.getProperty("user.home")));
            if (exts != null)
                fc.setFileFilter(new FileNameExtensionFilter("Images", exts));
            if (fc.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
                field.setText(fc.getSelectedFile().getAbsolutePath());
                if (field == stegoField)
                    loadPreview(field.getText());
            }
        });
        return b;
    }

    private ProButton browseDir() {
        ProButton b = new ProButton("Browse", new Color(0x1C2340));
        b.setForeground(new Color(0x9EC5FF));
        b.addActionListener(e -> {
            JFileChooser fc = new JFileChooser(new File(System.getProperty("user.home")));
            fc.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
            if (fc.showOpenDialog(this) == JFileChooser.APPROVE_OPTION)
                keyDirField.setText(fc.getSelectedFile().getAbsolutePath());
        });
        return b;
    }

    private static JPanel btnRow(ProButton btn, StatusBadge badge) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0));
        p.setOpaque(false);
        p.setAlignmentX(LEFT_ALIGNMENT);
        p.add(btn);
        p.add(badge);
        return p;
    }

    private static JTextField readOnlyField(String placeholder, Color fg) {
        JTextField f = inputField(placeholder);
        f.setEditable(false);
        f.setForeground(fg);
        return f;
    }

    private static JTextArea resultTextArea() {
        JTextArea ta = new JTextArea(4, 30);
        ta.setEditable(false);
        ta.setBackground(BG_INPUT);
        ta.setForeground(SUCCESS);
        ta.setCaretColor(ACCENT);
        ta.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
        ta.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
        ta.setLineWrap(true);
        ta.setWrapStyleWord(true);
        return ta;
    }
}
