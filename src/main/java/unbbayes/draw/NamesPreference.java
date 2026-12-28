package unbbayes.draw;

import java.util.prefs.Preferences;
import java.util.regex.Pattern;

import unbbayes.prs.Node;

/**
 * Whether nodes show their full names or their short ones (#2985), remembered in the user preferences
 * ({@link Preferences#userNodeForPackage(Class)} of this package, key {@value #KEY}). Full names until the user chooses.
 * <p>
 * Only the canvases on which {@link UCanvas#setNamesPreferred(boolean)} was called follow it: those of Core's new window.
 * Nothing in the network changes with it, unlike with {@code GraphPane.setLabelUpdaterChain}, which writes the labels.
 */
public final class NamesPreference {

	/** Preference key of the setting. */
	public static final String KEY = "fullNames";

	/** Where the setting is stored; replaced by tests so they leave the real one alone. */
	private static Preferences store;

	/** Cached value, because every paint asks for it; null until first read. */
	private static Boolean cached;

	private NamesPreference() {
	}

	/** @return true if nodes show their full names, false if their short ones */
	public static synchronized boolean isFull() {
		if (cached == null) {
			cached = store().getBoolean(KEY, true);
		}
		return cached;
	}

	/**
	 * Saves the choice. Open canvases follow it when they next paint.
	 *
	 * @param full whether nodes show their full names
	 */
	public static synchronized void setFull(boolean full) {
		cached = full;
		store().putBoolean(KEY, full);
	}

	/** @return the node's name as chosen: {@link #fullNameOf(Node)} or its short name */
	static String nameOf(Node node) {
		return isFull() ? fullNameOf(node) : node.getName();
	}

	/**
	 * @param node a node
	 * @return its full name, whatever was chosen: what the file calls its label, which is read as the node's description;
	 *         a node without one has only its short name. A default name that a rename left behind, such as <i>C0</i> on the node
	 *         <i>Safety</i>, counts as none: many old files have them
	 */
	public static String fullNameOf(Node node) {
		String full = node.getDescription();
		return full == null || full.trim().isEmpty() || DEFAULT_NAME.matcher(full.trim()).matches() ? node.getName() : full.trim();
	}

	/** What the editor calls a new node: C for chance, D for decision, U for utility, and a number. */
	private static final Pattern DEFAULT_NAME = Pattern.compile("[CDU][0-9]+");

	private static Preferences store() {
		if (store == null) {
			store = Preferences.userNodeForPackage(NamesPreference.class);
		}
		return store;
	}

	/**
	 * Stores the setting in another node and forgets the cached value. For tests only.
	 *
	 * @param preferences the node to use; null goes back to the real user preferences
	 */
	static synchronized void useNodeForTests(Preferences preferences) {
		store = preferences;
		cached = null;
	}
}
