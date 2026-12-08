package unbbayes.actions;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import javax.swing.undo.AbstractUndoableEdit;
import javax.swing.undo.UndoManager;

import org.junit.Test;

/**
 * {@link StepUndo} takes back one particular step of a shared history and nothing else (issue
 * #702): the assistant's Undo link must never undo an edit the user made after its change.
 */
public class StepUndoTest {

	/** An edit that counts how often it is undone and redone. */
	private static final class Counted extends AbstractUndoableEdit {
		private static final long serialVersionUID = 1L;
		int undos;
		int redos;

		@Override
		public void undo() {
			super.undo();
			undos++;
		}

		@Override
		public void redo() {
			super.redo();
			redos++;
		}
	}

	@Test
	public void undoesTheStepWhenItIsLast() {
		UndoManager history = new UndoManager();
		Counted step = new Counted();
		history.addEdit(step);
		assertTrue(StepUndo.undo(history, step));
		assertTrue(StepUndo.isUndone(step));
		assertTrue(StepUndo.redo(history, step));
		assertFalse(StepUndo.isUndone(step));
	}

	/** The user edited after the step: nothing changes, and their edit is still done. */
	@Test
	public void refusesWhenAnotherEditCameAfter() {
		UndoManager history = new UndoManager();
		Counted step = new Counted();
		Counted users = new Counted();
		history.addEdit(step);
		history.addEdit(users);
		assertFalse(StepUndo.undo(history, step));
		assertFalse(StepUndo.isUndone(step));
		assertFalse(StepUndo.isUndone(users));
		assertTrue("the user's edit is next again", history.canUndo());
		assertTrue(history.getUndoPresentationName() != null);
		assertTrue(users.undos == 1 && users.redos == 1); // it was undone and put straight back
		assertTrue(step.undos == 0);
	}

	/** After the step is undone, a new edit drops it from the redo list: redo refuses. */
	@Test
	public void redoRefusesOnceTheHistoryMovedOn() {
		UndoManager history = new UndoManager();
		Counted step = new Counted();
		history.addEdit(step);
		assertTrue(StepUndo.undo(history, step));
		history.addEdit(new Counted());
		assertFalse(StepUndo.redo(history, step));
		// the history dropped it: it can be neither undone nor redone any more
		assertFalse(step.canRedo() || step.canUndo());
	}

	@Test
	public void nullAndAlreadyUndoneAreNoOps() {
		UndoManager history = new UndoManager();
		assertFalse(StepUndo.undo(history, null));
		assertFalse(StepUndo.redo(history, null));
		assertFalse(StepUndo.isUndone(null));
		Counted step = new Counted();
		history.addEdit(step);
		assertFalse("not undone yet", StepUndo.redo(history, step));
		assertTrue(StepUndo.undo(history, step));
		assertFalse("already undone", StepUndo.undo(history, step));
	}

	/** A session's step remembers it was undone after the history dropped it. */
	@Test
	public void aSessionStepRemembersItWasUndone() {
		NetworkSession session = new NetworkSession();
		ActionRegistry registry = ActionRegistry.standard();
		registry.run(session, "new_network", new org.json.JSONObject("{\"name\": \"N\"}"));
		session.beginGroup("Assistant change");
		registry.run(session, "add_node", new org.json.JSONObject("{\"name\": \"A\", \"states\": [\"y\", \"n\"]}"));
		assertTrue(session.endGroup());
		javax.swing.undo.UndoableEdit step = session.getLastStep();
		assertTrue(step instanceof NetworkSession.Step);
		assertTrue(session.undoStep(step));
		registry.run(session, "add_node", new org.json.JSONObject("{\"name\": \"B\", \"states\": [\"y\", \"n\"]}"));
		assertTrue(StepUndo.isGone(step));
		assertTrue(StepUndo.isUndone(step));
		assertFalse(session.redoStep(step));
	}
}
