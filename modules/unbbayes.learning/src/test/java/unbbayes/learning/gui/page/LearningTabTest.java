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
import unbbayes.gui.UnBBayesFrame;
import unbbayes.gui.WindowStyle;
import unbbayes.learning.gui.extension.LearningModule;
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
			LearningModule first = new LearningModule();
			frame.addWindow((UnBBayesModule) first);
			assertNotNull(first.getPage());
			assertTrue(first.isVisible());
			assertEquals("Learning", first.getTitle());
			assertEquals("Open the network first, then save it.", first.getClientProperty(UnBBayesModule.SAVE_OFF));

			LearningModule second = new LearningModule();
			frame.addWindow((UnBBayesModule) second);
			assertNull(second.getPage());
			int pages = 0;
			for (JInternalFrame window : frame.getDesktop().getAllFrames()) {
				pages += window instanceof LearningModule ? 1 : 0;
			}
			assertEquals(1, pages);
			assertEquals(first, frame.getSelectedWindow());
		});
	}
}
