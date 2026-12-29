package unbbayes.learning.mebn.gui;

/** Where a {@link Step} is (#3017). The resource key of its word is {@code state.} and the lower-case name. */
public enum StepState {
	/** Something before it isn't finished: it can't be opened. */
	LOCKED,
	/** It can be opened, and nothing was done in it yet. */
	AVAILABLE,
	/** The program is running. Only the step that learns has this state, and the next two. */
	RUNNING,
	/** The program stopped with an error, or left no last event. */
	FAILED,
	/** The user stopped the program. */
	CANCELLED,
	/** Finished. It can be opened again. */
	DONE;

	/** @return whether the user can open the step */
	public boolean isOpen() {
		return this != LOCKED;
	}
}
