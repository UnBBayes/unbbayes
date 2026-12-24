package unbbayes.gui.mebn.editor.extension;

/**
 * Hears what changes in an editor. Each method does nothing by default. They run on the interface thread, after the
 * change: several changes in one step are told once.
 * <p>
 * <b>Not yet public API:</b> nothing in MEBN 1.x uses it, and it may change until MEBN 2.0 ships.
 *
 * @see EditorContext#addListener(EditorContextListener)
 */
public interface EditorContextListener {

	/** Another node or MFrag is selected. */
	default void selectionChanged() {
	}

	/** The model was changed, by the user or by a plug-in. */
	default void modelChanged() {
	}

	/** Editing was paused or resumed; {@link EditorContext#isEditingPaused()} says which. Turn what edits off or on. */
	default void editingPausedChanged() {
	}
}
