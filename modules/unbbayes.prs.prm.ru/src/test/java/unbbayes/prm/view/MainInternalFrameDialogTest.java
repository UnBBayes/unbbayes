package unbbayes.prm.view;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import unbbayes.prm.extension.PRMWindowBuilder;
import unbbayes.util.extension.UnBBayesModule;

/**
 * Building the PRM (RU) window asks for nothing; it asks for its data source only when it is
 * first shown (#2034).
 * <p>
 * The core builds every module, PRM (RU) included, only to read its file types for the filters
 * of File &gt; Open, then disposes of it. Before #2034 the constructor opened the modal "New
 * data source" dialog, so File &gt; Open showed that dialog before the file chooser.
 * <p>
 * The tests replace the dialog with a counter ({@link #askForDataSourceUrl()} is the one place
 * that shows it), so they run without a screen.
 */
public class MainInternalFrameDialogTest {

	/** A PRM (RU) window whose data-source question is counted instead of shown. */
	static final class CountingFrame extends MainInternalFrame {
		private static final long serialVersionUID = 1L;

		/** How many times the window asked for a data source. */
		int asked = 0;

		CountingFrame() {
			super("PRM - RU");
		}

		/** Counts the question; the user cancels, so no database is opened. */
		@Override
		protected String askForDataSourceUrl() {
			asked++;
			return null;
		}
	}

	/** Building the window, as the core does for the File &gt; Open filters, asks nothing. */
	@Test
	public void buildingTheWindowAsksNothing() {
		CountingFrame frame = new CountingFrame();
		assertEquals("the constructor must not ask for a data source", 0, frame.asked);
	}

	/** The core hides the modules it inspects (getUnBBayesModulesByFile): that asks nothing. */
	@Test
	public void hidingTheWindowAsksNothing() {
		CountingFrame frame = new CountingFrame();
		frame.setVisible(false);
		assertEquals(0, frame.asked);
	}

	/** Showing the window (File &gt; New &gt; PRM - RU) asks once; cancelling closes it. */
	@Test
	public void showingAsksOnceAndCancelCloses() {
		CountingFrame frame = new CountingFrame();
		frame.setVisible(true);
		assertEquals("showing the window asks for the data source", 1, frame.asked);
		assertFalse("cancelled: the window is not shown", frame.isVisible());
		assertTrue("cancelled: the window is closed", frame.isClosed());

		// showing it again does not ask a second time
		frame.setVisible(true);
		assertEquals(1, frame.asked);
	}

	/**
	 * The builder the plug-in registers builds the window without asking. Before #2034 this
	 * built the modal dialog: without a screen that throws, and with one it waits for a click.
	 */
	@Test
	public void builderBuildsWithoutADialog() {
		UnBBayesModule module = new PRMWindowBuilder().buildUnBBayesModule();
		assertTrue(module instanceof MainInternalFrame);
		assertFalse(module.isVisible());
		module.dispose();
	}
}
