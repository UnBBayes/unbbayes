package unbbayes.gui;

import java.awt.event.ActionEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import javax.swing.AbstractAction;
import javax.swing.InputMap;
import javax.swing.KeyStroke;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.event.UndoableEditEvent;
import javax.swing.text.BadLocationException;
import javax.swing.text.JTextComponent;
import javax.swing.undo.AbstractUndoableEdit;
import javax.swing.undo.UndoManager;
import javax.swing.undo.UndoableEdit;

/**
 * Undo and redo of what is typed in a long text, before it is used (issue #2804). A step is a word, not a letter. The keys belong
 * to the text only while it has a step; without one they are the ones of the network, see {@link EditMenu}.
 */
final class TypingSteps extends UndoManager {

	private static final long serialVersionUID = 1L;

	/** Changes that go back together. */
	private static final class Step extends AbstractUndoableEdit {

		private static final long serialVersionUID = 1L;

		private final List<UndoableEdit> parts = new ArrayList<UndoableEdit>();

		@Override
		public void undo() {
			super.undo();
			for (int i = parts.size() - 1; i >= 0; i--) {
				parts.get(i).undo();
			}
		}

		@Override
		public void redo() {
			super.redo();
			parts.forEach(UndoableEdit::redo);
		}

		@Override
		public void die() {
			super.die();
			parts.forEach(UndoableEdit::die);
		}
	}

	private final JTextComponent text;
	/** runs an undo or redo, so that the owner knows that nobody is typing */
	private final Consumer<Runnable> quietly;
	/** the step that the next letter may still belong to, or null */
	private transient Step open;
	/** the change that the next edit is about; the edit itself doesn't say it on every Java */
	private transient DocumentEvent change;
	private DocumentEvent.EventType lastType;
	/** where the last change ended */
	private int lastEnd;
	private boolean lastWasSpace;

	TypingSteps(JTextComponent text, Consumer<Runnable> quietly) {
		this.text = text;
		this.quietly = quietly;
		text.getDocument().addDocumentListener(new DocumentListener() { // it hears of a change before the edit is made
			@Override
			public void insertUpdate(DocumentEvent e) {
				change = e;
			}

			@Override
			public void removeUpdate(DocumentEvent e) {
				change = e;
			}

			@Override
			public void changedUpdate(DocumentEvent e) {
				// the look of the text
			}
		});
		text.getDocument().addUndoableEditListener(this);
		action(EditMenu.Command.UNDO, this::undo);
		action(EditMenu.Command.REDO, this::redo);
	}

	private void action(EditMenu.Command command, Runnable run) {
		text.getActionMap().put(command, new AbstractAction() {
			private static final long serialVersionUID = 1L;

			@Override
			public void actionPerformed(ActionEvent e) {
				quietly.accept(run);
			}
		});
	}

	@Override
	public void undoableEditHappened(UndoableEditEvent event) {
		boolean insert = change.getType() == DocumentEvent.EventType.INSERT;
		boolean space = insert && isSpace(change);
		boolean together;
		if (insert) {
			together = lastType == DocumentEvent.EventType.REMOVE ? change.getOffset() == lastEnd // something is replaced
					: change.getLength() == 1 && change.getOffset() == lastEnd && (space || !lastWasSpace);
		} else {
			together = lastType == DocumentEvent.EventType.REMOVE && change.getLength() == 1
					&& (change.getOffset() == lastEnd || change.getOffset() == lastEnd - 1);
		}
		if (open == null || !together) {
			open = new Step();
			addEdit(open);
		}
		open.parts.add(event.getEdit());
		lastType = change.getType();
		lastEnd = change.getOffset() + (insert ? change.getLength() : 0);
		lastWasSpace = space;
		bind();
	}

	private static boolean isSpace(DocumentEvent change) {
		try {
			return change.getDocument().getText(change.getOffset(), change.getLength()).trim().isEmpty();
		} catch (BadLocationException e) {
			return false;
		}
	}

	@Override
	public synchronized void undo() {
		open = null;
		super.undo();
		bind();
	}

	@Override
	public synchronized void redo() {
		open = null;
		super.redo();
		bind();
	}

	@Override
	public synchronized void discardAllEdits() {
		open = null;
		super.discardAllEdits();
		if (text != null) {
			bind();
		}
	}

	private void bind() {
		bind(EditMenu.Command.UNDO, canUndo());
		bind(EditMenu.Command.REDO, canRedo());
	}

	private void bind(EditMenu.Command command, boolean possible) {
		InputMap keys = text.getInputMap();
		KeyStroke key = command.getAccelerator();
		if (possible) {
			keys.put(key, command);
		} else {
			keys.remove(key);
		}
	}
}
