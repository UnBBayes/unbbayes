package unbbayes.gui.table;

import java.util.prefs.Preferences;

/**
 * How many cases a page of a table in pages has in the window of Core 5.0 (#2039). The user's number is remembered for all
 * tables.
 */
public final class CasesPerPage {

	/** the most cases on a page: every column of a page is built at once, and thousands of them freeze the window */
	public static final int MOST = 500;

	private static final String KEY = "casesOnAPage";

	private static final int FIRST = 100;

	private static Preferences store;

	private CasesPerPage() {
	}

	/** @return the number of cases on a page: 100 until the user chooses another */
	public static synchronized int get() {
		return Math.min(MOST, Math.max(1, store().getInt(KEY, FIRST)));
	}

	/** @param cases the user's number; less than 1 changes nothing, and more than {@link #MOST} is kept as that */
	public static synchronized void set(int cases) {
		if (cases >= 1) {
			store().putInt(KEY, Math.min(MOST, cases));
		}
	}

	/** @param preferences where the number is kept instead, so that a test leaves the user's alone; null for the user's */
	public static synchronized void useNodeForTests(Preferences preferences) {
		store = preferences;
	}

	private static Preferences store() {
		if (store == null) {
			store = Preferences.userNodeForPackage(CasesPerPage.class);
		}
		return store;
	}
}
