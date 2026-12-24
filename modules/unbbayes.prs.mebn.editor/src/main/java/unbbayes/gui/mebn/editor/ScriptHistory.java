package unbbayes.gui.mebn.editor;

import java.util.ArrayDeque;
import java.util.Deque;

import javax.swing.text.AbstractDocument;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.DocumentFilter;

/**
 * Undo and redo for a script (#2883). Swing's own remembers how the text was split into colours, which are painted again
 * after each change, so its steps wouldn't fit any more. This one remembers only the text. A word that was typed is one step.
 */
final class ScriptHistory extends DocumentFilter {

	private static final int STEPS = 1000;

	private static final class Step {

		int at;
		String removed, added;

		Step(int at, String removed, String added) {
			this.at = at;
			this.removed = removed;
			this.added = added;
		}
	}

	private final AbstractDocument document;
	private final Deque<Step> done = new ArrayDeque<Step>(), undone = new ArrayDeque<Step>();
	/** On while a step is taken back, which is no new one. */
	private boolean moving;

	ScriptHistory(AbstractDocument document) {
		this.document = document;
		document.setDocumentFilter(this);
	}

	/** Forgets all steps: the text is another one now. */
	void clear() {
		done.clear();
		undone.clear();
	}

	/** @return where the cursor goes, or -1 if there is nothing to take back */
	int undo() {
		if (done.isEmpty()) {
			return -1;
		}
		Step step = done.pop();
		undone.push(step);
		move(step.at, step.added.length(), step.removed);
		return step.at + step.removed.length();
	}

	/** @return where the cursor goes, or -1 if there is nothing to do again */
	int redo() {
		if (undone.isEmpty()) {
			return -1;
		}
		Step step = undone.pop();
		done.push(step);
		move(step.at, step.removed.length(), step.added);
		return step.at + step.added.length();
	}

	private void move(int at, int length, String text) {
		moving = true;
		try {
			document.replace(at, length, text, null);
		} catch (BadLocationException e) {
			throw new IllegalStateException(e); // every change since then was taken back before
		} finally {
			moving = false;
		}
	}

	@Override
	public void insertString(FilterBypass by, int at, String text, AttributeSet style) throws BadLocationException {
		by.insertString(at, text, style);
		remember(at, "", text);
	}

	@Override
	public void remove(FilterBypass by, int at, int length) throws BadLocationException {
		String removed = document.getText(at, length);
		by.remove(at, length);
		remember(at, removed, "");
	}

	@Override
	public void replace(FilterBypass by, int at, int length, String text, AttributeSet style) throws BadLocationException {
		String removed = document.getText(at, length);
		by.replace(at, length, text, style);
		remember(at, removed, text == null ? "" : text);
	}

	private void remember(int at, String removed, String added) {
		if (moving || removed.isEmpty() && added.isEmpty()) {
			return;
		}
		undone.clear();
		Step last = done.peek();
		if (last != null && removed.isEmpty() && added.length() == 1 && last.removed.isEmpty() && at == last.at + last.added.length()
				&& !(Character.isWhitespace(last.added.charAt(last.added.length() - 1)) && !Character.isWhitespace(added.charAt(0)))) {
			last.added += added;
		} else if (last != null && added.isEmpty() && removed.length() == 1 && last.added.isEmpty() && at == last.at - 1) {
			last.at = at; // more backspaces
			last.removed = removed + last.removed;
		} else {
			done.push(new Step(at, removed, added));
			if (done.size() > STEPS) {
				done.removeLast();
			}
		}
	}
}
