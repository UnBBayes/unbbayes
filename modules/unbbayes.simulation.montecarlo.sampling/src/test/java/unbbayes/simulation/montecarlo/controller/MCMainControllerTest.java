package unbbayes.simulation.montecarlo.controller;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assume.assumeFalse;

import java.awt.GraphicsEnvironment;
import java.io.File;
import java.io.IOException;

import javax.swing.JFileChooser;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.controller.FileHistoryController;
import unbbayes.simulation.montecarlo.sampling.MatrixMonteCarloSampling;

/**
 * Starting a sampling module without choosing a network (#477). Monte Carlo, likelihood
 * weighting and Gibbs sampling all start through this controller.
 */
public class MCMainControllerTest {

	/** Folders for the file window test. */
	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

	/** A controller whose file chooser is answered by the test. */
	private static class Answered extends MCMainController {
		int asked;

		Answered() {
			super(new MatrixMonteCarloSampling());
		}

		@Override
		protected boolean loadNet() {
			asked++;
			return false; // the user cancelled the file chooser (or loading failed)
		}
	}

	/** Cancelling the file chooser ends quietly: no exception, no parameter window. */
	@Test
	public void testCancelledFileChooserEndsQuietly() {
		Answered controller = new Answered();
		assertEquals("the user was asked for a network once", 1, controller.asked);
		assertNull(controller.getPn());
	}

	/** Starting the parameters without a network is still refused for API callers. */
	@Test(expected = IllegalStateException.class)
	public void testStartupWithoutNetworkIsRefused() {
		new MCMainController(new MatrixMonteCarloSampling(), false).startupParameters();
	}

	/**
	 * The file window starts in the folder that File &gt; Open uses, not in the folder UnBBayes was started
	 * from, and the folder the user goes to is where the next one starts (#2958).
	 */
	@Test
	public void testFileWindowSharesTheFolderOfFileOpen() throws IOException {
		assumeFalse("a file window needs a display", GraphicsEnvironment.isHeadless());
		FileHistoryController history = FileHistoryController.getInstance();
		File before = history.getCurrentDirectory();
		try {
			MCMainController controller = new MCMainController(new MatrixMonteCarloSampling(), false);
			// canonical paths: on macOS the temporary folder is behind a symbolic link
			File first = folder.newFolder("first").getCanonicalFile();
			File second = folder.newFolder("second").getCanonicalFile();
			history.setCurrentDirectory(first);
			JFileChooser chooser = controller.createFileChooser();
			assertEquals(first, chooser.getCurrentDirectory().getCanonicalFile());

			chooser.setCurrentDirectory(second); // the user goes to another folder and opens a file there
			controller.rememberFolder(chooser);
			assertEquals("File > Open's folder", second, history.getCurrentDirectory().getCanonicalFile());
			assertEquals("the next file window", second,
					controller.createFileChooser().getCurrentDirectory().getCanonicalFile());
		} finally {
			history.setCurrentDirectory(before);
		}
	}
}
