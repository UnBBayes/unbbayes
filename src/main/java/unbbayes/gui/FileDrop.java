package unbbayes.gui;

import java.awt.Dialog;
import java.awt.Window;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.awt.dnd.DnDConstants;
import java.awt.dnd.DropTarget;
import java.awt.dnd.DropTargetAdapter;
import java.awt.dnd.DropTargetDragEvent;
import java.awt.dnd.DropTargetDropEvent;
import java.awt.dnd.DropTargetEvent;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;

import unbbayes.util.Debug;

/**
 * Opens the files that are dropped anywhere on the main window (#2992).
 * <p>
 * Swing gives each tree, table and text field a drop target of its own, which refuses files. So while files are dragged over
 * the window, an empty cover lies over everything and takes them. Text that is dragged gets no cover and goes where it did.
 */
final class FileDrop extends DropTargetAdapter {

	private final JComponent cover;
	private final Consumer<File> open;

	private FileDrop(JComponent cover, Consumer<File> open) {
		this.cover = cover;
		this.open = open;
	}

	/**
	 * @param window its glass pane becomes the cover
	 * @param open   opens one file; called on the interface thread after the drop has ended
	 */
	static FileDrop install(JFrame window, Consumer<File> open) {
		JComponent cover = new JComponent() {
			private static final long serialVersionUID = 1L;
		};
		window.setGlassPane(cover);
		FileDrop drop = new FileDrop(cover, open);
		new DropTarget(window, DnDConstants.ACTION_COPY_OR_MOVE, drop, true);
		new DropTarget(cover, DnDConstants.ACTION_COPY_OR_MOVE, drop, true);
		return drop;
	}

	@Override
	public void dragEnter(DropTargetDragEvent e) {
		if (accept(e)) {
			cover.setVisible(true);
		}
	}

	@Override
	public void dragOver(DropTargetDragEvent e) {
		accept(e);
	}

	private static boolean accept(DropTargetDragEvent e) {
		boolean files = e.isDataFlavorSupported(DataFlavor.javaFileListFlavor) && !dialogIsOpen();
		if (files) {
			e.acceptDrag(DnDConstants.ACTION_COPY);
		} else {
			e.rejectDrag();
		}
		return files;
	}

	/** The window's own target is also left when the cover comes; only leaving the cover ends the drag here. */
	@Override
	public void dragExit(DropTargetEvent e) {
		if (e.getDropTargetContext().getComponent() == cover) {
			cover.setVisible(false);
		}
	}

	@Override
	public void drop(DropTargetDropEvent e) {
		cover.setVisible(false);
		if (!e.isDataFlavorSupported(DataFlavor.javaFileListFlavor) || dialogIsOpen()) {
			e.rejectDrop();
			return;
		}
		e.acceptDrop(DnDConstants.ACTION_COPY);
		List<File> files = new ArrayList<File>();
		try {
			for (Object file : (List<?>) e.getTransferable().getTransferData(DataFlavor.javaFileListFlavor)) {
				files.add((File) file);
			}
		} catch (UnsupportedFlavorException | IOException ex) {
			Debug.println(getClass(), "Could not read what was dropped", ex);
		}
		e.dropComplete(!files.isEmpty());
		for (File file : files) {
			SwingUtilities.invokeLater(() -> open.accept(file)); // it can ask something, and the drag must have ended
		}
	}

	/** @return whether a dialog waits for its answer, so that the window takes no input */
	private static boolean dialogIsOpen() {
		for (Window window : Window.getWindows()) {
			if (window instanceof Dialog && window.isShowing() && ((Dialog) window).isModal()) {
				return true;
			}
		}
		return false;
	}
}
