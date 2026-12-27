package unbbayes.gui;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/**
 * #1440: {@code java.awt.Taskbar} is Java 9, so the core sets the Dock icon by reflection; it must never throw.
 */
public class TaskbarIconTest {

	@Test
	public void taskbarIconNeverThrows() {
		// headless, Java 8 or an unsupported desktop: it must just do nothing
		UnBBayesFrame.setTaskbarIcon(new java.awt.image.BufferedImage(16, 16, java.awt.image.BufferedImage.TYPE_INT_ARGB));
	}

	/** The packaged Mac app keeps its own icon (#3917); the ZIP on a Mac, and every other system, get the program's. */
	@Test
	public void onlyThePackagedMacAppKeepsItsOwnIcon() {
		assertHasOwnDockIcon(true, "Mac OS X", "/Applications/UnBBayes.app/Contents/MacOS/UnBBayes");
		assertHasOwnDockIcon(false, "Mac OS X", null);
		assertHasOwnDockIcon(false, "Windows 11", "C:\\Program Files\\UnBBayes\\UnBBayes.exe");
		assertHasOwnDockIcon(false, "Linux", "/opt/unbbayes/bin/UnBBayes");
		assertHasOwnDockIcon(false, "Linux", null);
	}

	private static void assertHasOwnDockIcon(boolean expected, String system, String appPath) {
		String systemBefore = System.getProperty("os.name");
		String pathBefore = System.getProperty("jpackage.app-path");
		try {
			set("os.name", system);
			set("jpackage.app-path", appPath);
			assertEquals(system + ", " + appPath, expected, UnBBayesFrame.hasOwnDockIcon());
		} finally {
			set("os.name", systemBefore);
			set("jpackage.app-path", pathBefore);
		}
	}

	private static void set(String property, String value) {
		if (value == null) {
			System.clearProperty(property);
		} else {
			System.setProperty(property, value);
		}
	}
}
