package unbbayes.gui;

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
}
