package unbbayes.gui;

import java.util.Objects;

import javax.swing.undo.AbstractUndoableEdit;
import javax.swing.undo.CannotRedoException;
import javax.swing.undo.CannotUndoException;

import unbbayes.prs.Graph;
import unbbayes.prs.LearnedFromFile;

/**
 * An undoable edit that changed a network's note {@link LearnedFromFile} (issue #3408), as a part of the step that brought the
 * numbers: undo puts the old note back, or takes the note away if there was none.
 */
class LearnedFromFileEdit extends AbstractUndoableEdit {

	private static final long serialVersionUID = 1L;

	private final transient Graph network;
	private final String before;
	private final String after;

	private LearnedFromFileEdit(Graph network, String before, String after) {
		this.network = network;
		this.before = before;
		this.after = after;
	}

	/**
	 * @param network the network, with its note as it is now
	 * @param before {@link LearnedFromFile#textOf(Graph)} from before the change
	 * @return the edit, or null if the note is still the same
	 */
	static LearnedFromFileEdit between(Graph network, String before) {
		String after = LearnedFromFile.textOf(network);
		return Objects.equals(before, after) ? null : new LearnedFromFileEdit(network, before, after);
	}

	@Override
	public void undo() throws CannotUndoException {
		super.undo();
		LearnedFromFile.setText(network, before);
	}

	@Override
	public void redo() throws CannotRedoException {
		super.redo();
		LearnedFromFile.setText(network, after);
	}
}
