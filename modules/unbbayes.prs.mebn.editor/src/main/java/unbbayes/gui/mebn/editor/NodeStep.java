package unbbayes.gui.mebn.editor;

import javax.swing.undo.AbstractUndoableEdit;

import unbbayes.prs.mebn.ResidentNode;

/**
 * A change of one resident node, as a step of <i>Undo</i> and <i>Redo</i> (#4151). It brings back all that went away with the change: states,
 * limits, the table and observations. Text that was typed in the table and not applied is brought back too, if the change took it away.
 */
final class NodeStep extends AbstractUndoableEdit {

	private static final long serialVersionUID = 1L;

	/** Shows what the step changed in the model. */
	interface Host {

		/** @return the text in the node's table that isn't in the model, or null if there is none or its table isn't open */
		String typedIn(ResidentNode node);

		/**
		 * The node is what it was before the step, or after it.
		 *
		 * @param undone       whether the step was taken back; else it was done again
		 * @param tableChanged whether the open table shows another text now; else what is typed there stays
		 * @param typed        the text to show in the table that isn't in the model, or null; only if the table changed
		 * @return false if that text couldn't be shown, because the user stayed with the text of another table
		 */
		boolean restored(NodeStep step, boolean undone, boolean tableChanged, String typed);
	}

	private final transient ResidentNode node;
	private final transient NodeState before, after;
	private final String name, said;
	private final boolean replacesTable;
	private final transient Host host;
	private String typedBefore, typedAfter;
	/** Whether the text of the last Undo or Redo wasn't shown, so that the step is the only one that has it. */
	private boolean waits;

	/**
	 * @param name        what the change is called in the menu
	 * @param said        what the status line says when it was done; null for nothing
	 * @param replacesTable whether what was typed in the table went into the model or away with this change
	 * @param typedBefore the text that the change took out of the table, or null
	 */
	NodeStep(ResidentNode node, NodeState before, NodeState after, String name, String said, boolean replacesTable, String typedBefore, Host host) {
		this.node = node;
		this.before = before;
		this.after = after;
		this.name = name;
		this.said = said;
		this.replacesTable = replacesTable;
		this.typedBefore = typedBefore;
		this.host = host;
	}

	ResidentNode getNode() {
		return node;
	}

	String getSaid() {
		return said;
	}

	/** @return whether the step added or removed observations, and nothing else */
	boolean isAboutObservations() {
		return before.isSameButObservations(after);
	}

	@Override
	public String getPresentationName() {
		return name;
	}

	@Override
	public void undo() {
		super.undo();
		typedAfter = typedNow(typedAfter); // typed since then: Redo shows it again
		before.restore();
		waits = !host.restored(this, true, replacesTable, typedBefore);
	}

	private String typedNow(String shownLast) {
		String typed = host.typedIn(node);
		return typed == null && waits ? shownLast : typed;
	}

	@Override
	public void redo() {
		super.redo();
		typedBefore = typedNow(typedBefore);
		after.restore();
		waits = !host.restored(this, false, replacesTable, typedAfter);
	}
}
