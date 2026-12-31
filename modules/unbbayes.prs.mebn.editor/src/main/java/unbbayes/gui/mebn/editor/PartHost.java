package unbbayes.gui.mebn.editor;

import java.util.function.Supplier;
import unbbayes.prs.Node;
import unbbayes.prs.mebn.ResidentNode;

/** What the pages of the inspector about a node or an MFrag ask of the editor (#2878). */
interface PartHost extends Appearance.Commands {

	/** Gives an element another name. @return why it can't have it, in words; null if it has it now */
	String rename(Object element, String name);

	/** Shows a node on the canvas and here, also one of another MFrag. */
	void show(Node node);

	void openTable(ResidentNode node);

	/** Draws the arc that makes a node a parent of another. */
	void addParent(Node parent, ResidentNode child);

	/** @return whether a resident node can be an alias of another one, which the options allow */
	boolean allowsAliases();

	/**
	 * Changes the model, unless the user takes it back or editing is paused.
	 *
	 * @param question what is lost, in words; null to change it without asking
	 * @param action   the word on the button that says yes to the question
	 * @param said     what the status line says afterwards
	 * @return whether it was changed
	 */
	boolean edit(String question, String action, Runnable change, String said);

	/**
	 * A change to a condition, or to what an input node stands for, as one step of <i>Undo</i> (#4820). No step when nothing
	 * changes.
	 *
	 * @param step the key of what <i>Undo</i> calls it, which takes the node's name
	 * @return whether the change was made; false while editing is paused
	 */
	boolean editKept(Node node, String step, Runnable change, String said);

	/** As {@link #editKept}, after a question, which says that <i>Undo</i> brings everything back. @param question or null */
	boolean editKept(Node node, String step, String question, String action, Runnable change, String said);

	/** As {@link #editKept}, for what is typed: one visit to the field is one step, until {@link #typedKept()}. */
	boolean typeKept(Node node, String step, Runnable change, String said);

	/** The visit to the field ends. */
	void typedKept();

	/**
	 * Changes one resident node as {@link #edit} does, and as a step of <i>Undo</i> (#4151). The change may touch only the node's states or
	 * number, its table and its observations.
	 *
	 * @param step     what the change is called in the menu, after <i>Undo</i>
	 * @param question what goes away; null to change it without asking
	 */
	boolean editNode(ResidentNode node, String step, Ask question, Runnable change, String said);

	/**
	 * Changes a node's states as a step of <i>Undo</i>, as {@link #editNode} does.
	 *
	 * @param question what goes away, without its last line; null to change it without asking
	 * @param action   the word on the button that says yes to the question
	 * @param said     gives what the status line says, after the change; or null for nothing
	 */
	boolean editStates(ResidentNode node, String question, String action, Runnable change, Supplier<String> said);

	/** A letter of a description was typed or removed: puts the text in the model. */
	void describe(Object element, String text);

	/** The user left a description after typing in it: the visit to the field is one step of <i>Undo</i>. */
	void described();

	/** Puts the page's title, or the element's kind for null, at the top of the inspector. */
	void nameInspector(String title);

	/** A page filled itself, with new controls. They go off while editing is paused, because a question is being answered (#2880). */
	void filled();
}
