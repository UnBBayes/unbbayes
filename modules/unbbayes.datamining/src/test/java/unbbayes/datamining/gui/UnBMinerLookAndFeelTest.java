package unbbayes.datamining.gui;

import static org.junit.Assert.assertEquals;

import java.util.ArrayList;
import java.util.List;

import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.SwingUtilities;

import org.junit.Assume;
import org.junit.Test;

/**
 * UnBMiner's look and feel menu. A later Java removes Motif, so UnBMiner no
 * longer offers it (#3122).
 */
public class UnBMinerLookAndFeelTest {

	@Test
	public void menuOffersMetalAndWindowsOnly() throws Exception {
		Assume.assumeFalse(java.awt.GraphicsEnvironment.isHeadless());
		final List<String> found = new ArrayList<String>();
		SwingUtilities.invokeAndWait(new Runnable() {
			public void run() {
				// false: the frame must not change the look and feel of the test run
				UnBMinerFrame frame = new UnBMinerFrame(false);
				for (int i = 0; i < frame.getJMenuBar().getMenuCount(); i++) {
					collect(frame.getJMenuBar().getMenu(i), found);
				}
				frame.dispose();
			}
		});
		assertEquals(java.util.Arrays.asList("Metal", "Windows"), found);
	}

	/** Adds the look and feel names among the items under this menu. */
	private static void collect(JMenu menu, List<String> found) {
		for (int i = 0; i < menu.getItemCount(); i++) {
			JMenuItem item = menu.getItem(i);
			if (item instanceof JMenu) {
				collect((JMenu) item, found);
			} else if (item != null && item.getText().matches("Metal|Motif|Windows")) {
				found.add(item.getText());
			}
		}
	}
}
