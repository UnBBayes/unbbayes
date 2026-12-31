package unbbayes.gui.oobn;

import static org.junit.Assert.assertTrue;

import javax.swing.SwingUtilities;

import org.junit.Test;

import unbbayes.prs.oobn.impl.DefaultOOBNClass;

/** The panel of the new window has no fields for the nodes of an OOBN class, so their editor keeps the row (#4851). */
public class OobnRowInNewWindowTest {

	@Test
	public void theClassEditorKeepsTheRowWithTheName() throws Exception {
		String before = System.getProperty("unbbayes.window");
		System.setProperty("unbbayes.window", "new");
		try {
			SwingUtilities.invokeAndWait(() -> assertTrue("the row shows", OOBNClassWindow
					.newInstance(DefaultOOBNClass.newInstance("Test")).getNetWindowEdition().getJtbState().isVisible()));
		} finally {
			if (before == null) {
				System.clearProperty("unbbayes.window");
			} else {
				System.setProperty("unbbayes.window", before);
			}
		}
	}
}
