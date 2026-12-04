package unbbayes.draw;

import java.util.prefs.Preferences;

/**
 * The user's choice of whether network canvases show the dot grid (issue #32), remembered
 * in the user preferences ({@link Preferences#userNodeForPackage(Class)} of this package,
 * key {@value #KEY}) so it survives a restart. The grid is on by default.
 * <p>
 * Every {@link UCanvas} follows this setting unless {@link UCanvas#setShowGrid(boolean)}
 * was called on it. The View menu's "Show Grid" item changes it.
 * <p>
 * The value is cached after the first read, because canvases ask for it on every paint.
 */
public final class GridPreference {

	/** Preference key of the setting. */
	public static final String KEY = "showGrid";

	/** Whether the grid is shown when the user never chose. */
	public static final boolean DEFAULT = true;

	/** Where the setting is stored; replaced by tests so they leave the real one alone. */
	private static Preferences node;

	/** Cached value; null until first read. */
	private static volatile Boolean cached;

	private GridPreference() {
	}

	/**
	 * @return true if canvases show the dot grid: the saved choice, or {@link #DEFAULT}
	 */
	public static boolean isShowGrid() {
		Boolean value = cached;
		if (value == null) {
			synchronized (GridPreference.class) {
				value = node().getBoolean(KEY, DEFAULT);
				cached = value;
			}
		}
		return value;
	}

	/**
	 * Saves the choice. Open canvases pick it up when they next paint; callers repaint them
	 * (the View menu repaints every window).
	 *
	 * @param show whether canvases show the dot grid
	 */
	public static synchronized void setShowGrid(boolean show) {
		cached = show;
		node().putBoolean(KEY, show);
	}

	/** The preference node, created on first use. */
	private static synchronized Preferences node() {
		if (node == null) {
			node = Preferences.userNodeForPackage(GridPreference.class);
		}
		return node;
	}

	/**
	 * Stores the setting in another node and forgets the cached value. For tests only.
	 *
	 * @param preferences the node to use; null goes back to the real user preferences
	 */
	static synchronized void useNodeForTests(Preferences preferences) {
		node = preferences;
		cached = null;
	}
}
