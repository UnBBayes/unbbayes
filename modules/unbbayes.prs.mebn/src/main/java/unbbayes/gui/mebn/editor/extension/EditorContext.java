package unbbayes.gui.mebn.editor.extension;

import java.util.List;

import unbbayes.prs.Node;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.exception.MEBNException;

/**
 * What a plug-in gets from the MEBN 2.0 editor (#2877): the model, what is selected, the commands that change it, and
 * whether editing is paused. It is a facade: the editor's window, panels and controller stay the editor's own, so that
 * they can change without breaking a plug-in.
 * <p>
 * There is one for each open editor. Use it on the interface thread, like Swing components.
 * <p>
 * <b>Not yet public API:</b> nothing in MEBN 1.x uses it, and it may change until MEBN 2.0 ships.
 */
public interface EditorContext {

	/** @return the model that is being edited. Change it with the commands here, or inside {@link #edit(Runnable)} */
	MultiEntityBayesianNetwork getModel();

	/** @return the MFrag on the canvas, or null if the model has none */
	MFrag getCurrentMFrag();

	/** @return the selected nodes, all of the current MFrag; empty if none is. The list doesn't change later */
	List<Node> getSelectedNodes();

	/** Shows an MFrag of the model on the canvas, with none of its nodes selected. */
	void showMFrag(MFrag mfrag);

	/** Shows a node in its MFrag and selects it. A node that isn't in the model is ignored. */
	void selectNode(Node node);

	/**
	 * Puts a new node in the current MFrag and selects it. A resident node keeps the name it was made with. A plug-in's
	 * node gets this context and is told of its MFrag, as when the user draws one.
	 *
	 * @param node a node that is in no MFrag yet: a plug-in's, or a resident, input or context node or a variable that was
	 *             made for {@link #getCurrentMFrag()}
	 * @param x    where it goes on the canvas
	 * @param y    where it goes on the canvas
	 * @throws MEBNException         if there is no MFrag, or the node's name is taken or reserved; the model is as it was
	 * @throws IllegalStateException if {@linkplain #isEditingPaused() editing is paused}
	 */
	void addNode(Node node, double x, double y) throws MEBNException;

	/**
	 * Changes the model in a way that has no command here, and then brings the editor up to date.
	 *
	 * @param change what to do. It runs before this method returns. What it throws comes out of this method
	 * @throws IllegalStateException if {@linkplain #isEditingPaused() editing is paused}
	 */
	void edit(Runnable change);

	/** Opens the window with a resident node's probability table. */
	void openTable(ResidentNode node);

	/** Shows one line of text in the editor's status line, such as what a command did. */
	void say(String text);

	/** @return whether nobody may change the model now, because a question about it is being answered */
	boolean isEditingPaused();

	/** @param listener is told of changes for as long as the editor is open, or until it is removed */
	void addListener(EditorContextListener listener);

	/** Takes a listener away. */
	void removeListener(EditorContextListener listener);

	/** @param handler is asked about what the user drops on the canvas, after the ones that were added before it */
	void addDropHandler(CanvasDropHandler handler);

	/** Takes a drop handler away. */
	void removeDropHandler(CanvasDropHandler handler);
}
