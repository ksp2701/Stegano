package steganography;

import steganography.ui.MainWindow;

import javax.swing.*;

/**
 * Application entry point.
 * Launches the dark-themed Swing GUI on the Event Dispatch Thread.
 */
public class Main {
    public static void main(String[] args) {
        // Use the cross-platform (Metal) L&F as a dark-paint-friendly base
        try {
            UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
        } catch (Exception ignored) {
        }

        // Dark defaults for standard Swing dialogs
        UIManager.put("OptionPane.background", new java.awt.Color(0x1A1A2E));
        UIManager.put("Panel.background", new java.awt.Color(0x1A1A2E));
        UIManager.put("OptionPane.messageForeground", new java.awt.Color(0xEAEAEA));

        SwingUtilities.invokeLater(() -> new MainWindow().setVisible(true));
    }
}
