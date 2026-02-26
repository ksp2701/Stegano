package steganography.ui.components;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;

/**
 * Reusable dark-themed styled button with hover animation.
 */
public class StyledButton extends JButton {

    private Color normalBg;
    private Color hoverBg;
    private boolean hovered = false;

    public StyledButton(String text, Color normalBg, Color hoverBg) {
        super(text);
        this.normalBg = normalBg;
        this.hoverBg = hoverBg;

        setFont(new Font("SansSerif", Font.BOLD, 13));
        setForeground(Color.WHITE);
        setBackground(normalBg);
        setFocusPainted(false);
        setBorderPainted(false);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setOpaque(true);
        setBorder(BorderFactory.createEmptyBorder(10, 22, 10, 22));

        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                hovered = true;
                repaint();
            }

            @Override
            public void mouseExited(MouseEvent e) {
                hovered = false;
                repaint();
            }
        });
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setColor(hovered ? hoverBg : normalBg);
        g2.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
        g2.dispose();
        super.paintComponent(g);
    }

    @Override
    public boolean isContentAreaFilled() {
        return false;
    }
}
