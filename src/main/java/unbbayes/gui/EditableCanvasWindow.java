package unbbayes.gui;

/**
 * A window whose canvas the <i>Edit</i> menu works on (issue #3373): <i>Undo, Redo, Cut, Copy, Paste, Delete</i> and
 * <i>Select All</i>. {@link NetworkWindow} is one; the window of another editor implements it to get the menu too.
 * <p>
 * <b>Not yet public API:</b> it may change until MEBN 2.0 ships.
 *
 * @see EditMenu
 */
public interface EditableCanvasWindow {

	/**
	 * Asked each time the menu opens and each time a command runs, so the answer can change.
	 *
	 * @return the canvas to edit now; null when nothing can be edited, such as while a compiled network shows its beliefs
	 */
	GraphPane getEditableCanvas();
}
