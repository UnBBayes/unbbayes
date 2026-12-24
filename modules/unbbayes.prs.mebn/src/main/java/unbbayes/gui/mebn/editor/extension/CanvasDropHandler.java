package unbbayes.gui.mebn.editor.extension;

import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;

/**
 * Takes what the user drags from a plug-in's panel to the MFrag on the canvas, such as an OWL property that becomes a
 * resident node.
 * <p>
 * <b>Not yet public API:</b> nothing in MEBN 1.x uses it, and it may change until MEBN 2.0 ships.
 *
 * @see EditorContext#addDropHandler(CanvasDropHandler)
 */
public interface CanvasDropHandler {

	/** @return whether this handler takes data in one of these forms. It is asked often, while the user drags */
	boolean accepts(DataFlavor[] flavors);

	/**
	 * Uses what was dropped. It isn't called while editing is paused, or when there is no MFrag.
	 *
	 * @param x where on the canvas it was dropped, as for {@link EditorContext#addNode}
	 * @param y where on the canvas it was dropped
	 * @return whether it was used
	 * @throws Exception if it can't be; the editor shows the message in its status line
	 */
	boolean drop(Transferable data, double x, double y) throws Exception;
}
