package unbbayes.gui.mebn.plugin;

import unbbayes.prs.mebn.exception.MEBNException;

/**
 * A tool that a plug-in adds to the tool bar of the MEBN 2.0 editor (extension point <code>EditorTool</code>). It stays on
 * until the user chooses another one. The class needs a public constructor without parameters.
 * <p>
 * A new node type needs no tool: the editor offers it by itself. See {@link EditorContextAware}.
 * <p>
 * <b>Not yet public API:</b> nothing in MEBN 1.x uses it, and it may change until MEBN 2.0 ships.
 */
public interface EditorTool {

	/**
	 * The user clicked an empty place on the canvas while the tool was on. A double click counts once. It isn't called while
	 * editing is paused.
	 *
	 * @throws MEBNException if it can't be done; the editor shows the message in its status line
	 */
	void use(EditorContext context, double x, double y) throws MEBNException;
}
