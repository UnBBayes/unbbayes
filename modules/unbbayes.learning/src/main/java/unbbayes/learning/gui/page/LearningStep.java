package unbbayes.learning.gui.page;

import javax.swing.Action;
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

	/** @return what the status line says while this step shows and has no problem, or null for <i>Ready.</i> */
	default String status() {
		return null;
	}

	/** @return the step's own main button, at the right of the status line, or null; asked for at each change */
	default Action mainAction() {
		return null;
	}

	/** @return whether the step is at work: the page offers only {@link #mainAction()}, and no other step opens */
	default boolean busy() {
		return false;
	}

	/** @return whether <i>Continue to</i> the next step shows beside this one's own button: false until it leads somewhere */
	default boolean offersNext() {
		return true;
	}

	/** @return whether <i>Back</i> stayed inside the step, which had a page of its own open */
	default boolean back() {
		return false;
	}

	/** The page is about to show the step. */
	default void shown() {
	}

	/** The task is left or the page closed: stops what runs. */
	default void close() {
	}

	/** @return whether closing the page would lose something the person did in this step */
	default boolean hasChanges() {
		return false;
	}

	/** What the step holds now is in a network that was opened: it is no longer something to lose (#3137). */
	default void kept() {
	}

	/** The network that was opened was closed without being saved: what it held is to be lost again. */
	default void lost() {
	}

	/** @param changed to run when {@link #line()} or {@link #problem()} changed */
	default void onChange(Runnable changed) {
	}
}
