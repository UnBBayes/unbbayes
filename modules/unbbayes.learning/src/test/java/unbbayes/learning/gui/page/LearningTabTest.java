package unbbayes.learning.gui.page;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.GraphicsEnvironment;
import java.util.Locale;

import javax.swing.JFrame;
import javax.swing.JInternalFrame;
import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

import unbbayes.controller.MainController;
import unbbayes.gui.PageWindow;
import unbbayes.gui.UnBBayesFrame;
import unbbayes.gui.WindowStyle;
import unbbayes.learning.gui.extension.LearningModule;
import unbbayes.learning.gui.extension.LearningPageModule;
import unbbayes.util.extension.UnBBayesModule;

/** <i>Tools › Learning</i> in the new window opens one tab with the page (#1155). Needs a display. */
public class LearningTabTest {

	private String style;
	private final Locale locale = Locale.getDefault();
	private UnBBayesFrame frame;

	@Before
	public void newWindow() throws Exception {
		Assume.assumeFalse("Needs a display", GraphicsEnvironment.isHeadless());
		Locale.setDefault(Locale.US);
		style = System.getProperty(WindowStyle.PROPERTY);
		System.setProperty(WindowStyle.PROPERTY, "new");
		SwingUtilities.invokeAndWait(() -> {
			frame = new MainController().getScreen();
			frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
		});
	}

	@After
	public void close() throws Exception {
		if (frame == null) {
			return;
		}
		SwingUtilities.invokeAndWait(frame::dispose);
		Locale.setDefault(locale);
		if (style == null) {
			System.clearProperty(WindowStyle.PROPERTY);
		} else {
			System.setProperty(WindowStyle.PROPERTY, style);
		}
	}

	@Test
	public void learningOpensOnePageAndSaveIsOffThere() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			frame.addWindow((UnBBayesModule) new LearningModule());
			LearningPageModule first = (LearningPageModule) frame.getSelectedWindow();
			assertNotNull(first.getPage());
			assertTrue(first.isVisible());
			assertEquals("Learning", first.getTitle());
			assertEquals("Open the network first, then save it.", ((PageWindow) first).getSaveOffReason());

			frame.addWindow((UnBBayesModule) new LearningModule());
			int windows = 0;
			for (JInternalFrame window : frame.getDesktop().getAllFrames()) {
				windows += window instanceof LearningModule || window instanceof LearningPageModule ? 1 : 0;
			}
			assertEquals("one page, and the module that opened it is gone", 1, windows);
			assertEquals(first, frame.getSelectedWindow());

			assertNull("nothing to lose yet", first.getCloseQuestion());
			first.open(new java.io.File("no-such-file.txt"));
			assertEquals("Your choices for Learn a network are not kept. Continue?", first.getCloseQuestion());
		});
	}
}
