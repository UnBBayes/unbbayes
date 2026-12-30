package unbbayes.gui.mebn.plugin;

import java.util.List;

/**
 * What a plug-in has to say about the model, on the model's page of the MEBN 2.0 editor (extension point
 * <code>EditorModelNotes</code>), such as what is missing in the file that was read. The plug-in gives the words and the
 * editor draws every plug-in's notes alike. The class needs a public constructor without parameters.
 * <p>
 * <b>Not yet public API:</b> nothing in MEBN 1.x uses it, and it may change until MEBN 2.0 ships.
 */
public interface ModelNotes {

	/**
	 * Asked each time the model's page is shown or the model changes while it is, so it must answer at once.
	 *
	 * @return the notes for the editor's model, those with the same heading one after another; empty for none
	 */
	List<ModelNote> notes(EditorContext context);
}
