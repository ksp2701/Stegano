package steganography.ui.components;

import javax.swing.*;
import javax.swing.text.*;
import java.awt.*;

/**
 * Dark-themed console / log panel with color-coded output lines.
 *
 * Color coding:
 * [INFO] → cyan #00D4FF
 * [ERROR] → red #FF4C6A
 * [SUCCESS] → green #39FF14
 * Other → light #D0D0D0
 */
public class ConsolePanel extends JPanel {

    private final JTextPane textPane;
    private final StyledDocument doc;

    private static final Color BG = new Color(0x0D0D1A);
    private static final Color INFO_COL = new Color(0x00D4FF);
    private static final Color ERROR_COL = new Color(0xFF4C6A);
    private static final Color OK_COL = new Color(0x39FF14);
    private static final Color DEF_COL = new Color(0xD0D0D0);
    private static final Font FONT = new Font(Font.MONOSPACED, Font.PLAIN, 12);

    public ConsolePanel() {
        super(new BorderLayout());

        textPane = new JTextPane();
        textPane.setEditable(false);
        textPane.setBackground(BG);
        textPane.setFont(FONT);
        textPane.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
        doc = textPane.getStyledDocument();

        JScrollPane scroll = new JScrollPane(textPane);
        scroll.setBorder(BorderFactory.createLineBorder(new Color(0x2A2A4A)));
        scroll.setPreferredSize(new Dimension(0, 160));

        JLabel title = new JLabel("  CONSOLE LOG");
        title.setFont(new Font("SansSerif", Font.BOLD, 11));
        title.setForeground(new Color(0x888888));
        title.setBackground(new Color(0x151525));
        title.setOpaque(true);
        title.setBorder(BorderFactory.createEmptyBorder(4, 6, 4, 0));

        add(title, BorderLayout.NORTH);
        add(scroll, BorderLayout.CENTER);
    }

    /** Append a line to the console (thread-safe, auto-scrolls). */
    public void log(String line) {
        SwingUtilities.invokeLater(() -> {
            Color color = DEF_COL;
            if (line.startsWith("[INFO]"))
                color = INFO_COL;
            else if (line.startsWith("[ERROR]"))
                color = ERROR_COL;
            else if (line.startsWith("[SUCCESS]"))
                color = OK_COL;

            SimpleAttributeSet attrs = new SimpleAttributeSet();
            StyleConstants.setForeground(attrs, color);
            StyleConstants.setFontFamily(attrs, Font.MONOSPACED);
            StyleConstants.setFontSize(attrs, 12);
            try {
                doc.insertString(doc.getLength(), line + "\n", attrs);
            } catch (BadLocationException ignored) {
            }

            // Auto-scroll to bottom
            textPane.setCaretPosition(doc.getLength());
        });
    }

    /** Clear the console. */
    public void clear() {
        SwingUtilities.invokeLater(() -> {
            try {
                doc.remove(0, doc.getLength());
            } catch (BadLocationException ignored) {
            }
        });
    }
}
