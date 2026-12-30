package unbbayes.gui.table;

import java.util.prefs.Preferences;

/**
 * How many cases a page of a table in pages has in the window of Core 5.0 (#2039). The user's number is remembered for all
 * tables.
 */
public final class CasesPerPage {

	private static final String KEY = "casesOnAPage";

	private static final int FIRST = 100;

	private static Preferences store;

	private CasesPerPage() {
	}

	/** @return the number of cases on a page: 100 until the user chooses another */
	public static synchronized int get() {
		return Math.max(1, store().getInt(KEY, FIRST));
	}

	/** @param cases the user's number; less than 1 changes nothing */
	public static synchronized void set(int cases) {
		if (cases >= 1) {
			store().putInt(KEY, cases);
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
