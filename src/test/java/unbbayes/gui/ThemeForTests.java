package unbbayes.gui;

/** Sets up the look of UnBBayes for tests in other packages. */
public final class ThemeForTests {

	private ThemeForTests() {
	}

	public static void setUp(boolean dark) {
		Theme.setup(dark);
	}
}
