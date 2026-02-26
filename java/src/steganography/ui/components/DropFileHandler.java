package steganography.ui.components;

import javax.swing.*;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.awt.dnd.*;
import java.io.File;
import java.util.List;
import java.util.function.Consumer;

/**
 * Enables drag-and-drop of files onto any Swing component.
 *
 * Usage:
 * DropFileHandler.attach(myTextField, path -> myTextField.setText(path));
 * DropFileHandler.attach(myTextField, path -> { myField.setText(path);
 * loadPreview(path); });
 *
 * When a file (or folder) is dropped, the first item's absolute path is passed
 * to the provided Consumer<String>. The component also gets a visual blue
 * border flash during hover to signal drop readiness.
 */
public class DropFileHandler implements DropTargetListener {

    private final JComponent target;
    private final Consumer<String> onDrop;
    private final javax.swing.border.Border originalBorder;
    private static final javax.swing.border.Border HOVER_BORDER = BorderFactory
            .createLineBorder(new java.awt.Color(0x00D4FF), 2);

    private DropFileHandler(JComponent target, Consumer<String> onDrop) {
        this.target = target;
        this.onDrop = onDrop;
        this.originalBorder = target.getBorder();
        new DropTarget(target, DnDConstants.ACTION_COPY, this, true);
    }

    /**
     * Attach drag-and-drop to a JTextField.
     * 
     * @param field    the text field to receive the dropped file path
     * @param afterSet optional callback run after the path is set (may be null)
     */
    public static void attach(JTextField field, Runnable afterSet) {
        new DropFileHandler(field, path -> {
            field.setText(path);
            if (afterSet != null)
                afterSet.run();
        });
    }

    // ── DropTargetListener ──────────────────────────────────────────────────

    @Override
    public void dragEnter(DropTargetDragEvent e) {
        if (isFileDrop(e)) {
            e.acceptDrag(DnDConstants.ACTION_COPY);
            SwingUtilities.invokeLater(() -> target.setBorder(HOVER_BORDER));
        } else {
            e.rejectDrag();
        }
    }

    @Override
    public void dragOver(DropTargetDragEvent e) {
        if (isFileDrop(e))
            e.acceptDrag(DnDConstants.ACTION_COPY);
        else
            e.rejectDrag();
    }

    @Override
    public void dropActionChanged(DropTargetDragEvent e) {
    }

    @Override
    public void dragExit(DropTargetEvent e) {
        SwingUtilities.invokeLater(() -> target.setBorder(originalBorder));
    }

    @Override
    public void drop(DropTargetDropEvent e) {
        SwingUtilities.invokeLater(() -> target.setBorder(originalBorder));
        try {
            e.acceptDrop(DnDConstants.ACTION_COPY);
            Transferable t = e.getTransferable();
            @SuppressWarnings("unchecked")
            List<File> files = (List<File>) t.getTransferData(DataFlavor.javaFileListFlavor);
            if (files != null && !files.isEmpty()) {
                onDrop.accept(files.get(0).getAbsolutePath());
            }
            e.dropComplete(true);
        } catch (Exception ex) {
            e.dropComplete(false);
        }
    }

    // ── Helpers ─────────────────────────────────────────────────────────────

    private static boolean isFileDrop(DropTargetDragEvent e) {
        return e.isDataFlavorSupported(DataFlavor.javaFileListFlavor);
    }
}
