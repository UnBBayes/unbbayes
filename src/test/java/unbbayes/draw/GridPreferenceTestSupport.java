package unbbayes.draw;

import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;

/**
 * Lets tests outside this package store {@link GridPreference} in a throw-away preference
 * node, so running the tests never changes, or depends on, the user's real "Show Grid"
 * choice (issue #32).
 */
public final class GridPreferenceTestSupport {

	private static Preferences scratch;

	private GridPreferenceTestSupport() {
	}

	/** Stores the grid setting in a new, empty node (the grid is then on, the default). */
	public static synchronized void useScratchNode() {
		scratch = Preferences.userRoot().node("unbbayes-tests/grid-" + System.nanoTime());
		GridPreference.useNodeForTests(scratch);
	}

	/** The value saved in the scratch node, or the default if none was saved. */
	public static synchronized boolean storedValue() {
		return scratch.getBoolean(GridPreference.KEY, GridPreference.DEFAULT);
	}

	/** Goes back to the real user preferences and deletes the scratch node. */
	public static synchronized void restore() throws BackingStoreException {
		GridPreference.useNodeForTests(null);
		if (scratch != null) {
			scratch.removeNode();
			scratch = null;
		}
	}
}
