package unbbayes.learning.gui.page;

import javax.swing.JComponent;

/**
 * One step of a task on the {@link LearningPage}: a name in the list at the left, one line about what was chosen, and the
 * page of the step. A step keeps its component for as long as the task lives, so going back loses nothing.
 * <p>
 * <b>Not yet public API:</b> it may change until Learning 2.0 ships.
 */
public interface LearningStep {

	/** @return the step's name, as in the list at the left */
	String name();

	/** @return the page of the step, always the same object */
	JComponent component();

	/** @return one line about what was chosen, or null while there is nothing to say */
	String line();

	/** @return why the next step can't be opened yet, or null when it can */
	default String problem() {
		return null;
	}

	/** @param changed to run when {@link #line()} or {@link #problem()} changed */
	/** @return what the status line says while this step shows and has no problem, or null for <i>Ready.</i> */
	default String status() {
		return null;
	}

	/** @return whether closing the page would lose something the person did in this step */
	default boolean hasChanges() {
		return false;
	}

	default void onChange(Runnable changed) {
	}
}
