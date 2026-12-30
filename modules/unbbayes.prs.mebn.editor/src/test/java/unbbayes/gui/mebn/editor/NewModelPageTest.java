package unbbayes.gui.mebn.editor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeFalse;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.util.ArrayList;
import java.util.List;

import javax.swing.AbstractButton;
import javax.swing.JInternalFrame;
import javax.swing.SwingUtilities;

import org.junit.Before;
import org.junit.Test;

import unbbayes.controller.MainController;
import unbbayes.gui.UnBBayesFrame;

/** The page <i>New MTheory</i> (#4747) in the main window: its card makes a model with an MFrag beside it. Needs a display. */
public class NewModelPageTest {

	@Before
	public void needsDisplay() {
		assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
	}

	@Test
	public void theGuidesAreInTheProgramsLanguage() {
		assertTrue(NewModelPage.guide(false, java.util.Locale.ENGLISH).toString().endsWith("/tutorials/mebn/"));
		assertTrue(NewModelPage.guide(true, java.util.Locale.ENGLISH).toString().endsWith("/user-guide/mebn-numbers/"));
		assertTrue(NewModelPage.guide(false, new java.util.Locale("pt", "BR")).toString().endsWith("/pt/mebn/"));
		assertTrue(NewModelPage.guide(true, new java.util.Locale("pt", "BR")).toString().endsWith("/pt/mebn-numeros/"));
	}

	@Test
	public void theFirstCardAddsAnMFragInATabBesideThePage() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			UnBBayesFrame frame = new MainController().getScreen();
			try {
				NewModelPage page = (NewModelPage) new MEBN2Editor().newModel();
				frame.addWindow(page);
				page.setVisible(true);

				List<AbstractButton> buttons = buttons(page.getContentPane());
				AbstractButton add = buttons.get(0);
				assertEquals("Add an MFrag", add.getAccessibleContext().getAccessibleName());
				add.doClick(0);

				MEBNEditorWindow model = null;
				for (JInternalFrame window : frame.getDesktop().getAllFrames()) {
					if (window instanceof MEBNEditorWindow) {
						model = (MEBNEditorWindow) window;
					}
				}
				assertTrue("a model, and the page stays", model != null && !page.isClosed());
				assertEquals(1, model.getEditor().getModel().getDomainMFragList().size());
			} finally {
				frame.dispose();
			}
		});
	}

	private static List<AbstractButton> buttons(Container in) {
		List<AbstractButton> found = new ArrayList<AbstractButton>();
		for (Component c : in.getComponents()) {
			if (c instanceof javax.swing.JScrollBar) {
				continue;
			}
			if (c instanceof AbstractButton) {
				found.add((AbstractButton) c);
			} else if (c instanceof Container) {
				found.addAll(buttons((Container) c));
			}
		}
		return found;
	}
}
