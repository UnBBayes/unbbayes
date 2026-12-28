package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.awt.GraphicsEnvironment;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;

import javax.swing.JFrame;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.controller.MainController;
import unbbayes.io.DneIO;
import unbbayes.io.LearnedFromFileIO;
import unbbayes.io.LibDAIFactorGraphIO;
import unbbayes.io.NetIO;
import unbbayes.prs.LearnedFromFile;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * The network window's title names the file as it is on disk, upper case included (issue #622): before, it was
 * lower-cased ({@code Threat_Assessment.dne} showed as {@code threat_assessment.dne}) when a file was opened and
 * after Save as.
 */
public class WindowTitleFileNameTest {

	/** Copies of the test network under mixed-case names. */
	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private UnBBayesFrame frame;
	private NetworkWindow window;

	/** Opens a copy of asia.net named {@code Asia_Mixed.net} the way File &gt; Open does. */
	@Before
	public void open() throws Throwable {
		// a real window needs a screen; headless runs skip this test (#403)
		Assume.assumeFalse("Needs a display", GraphicsEnvironment.isHeadless());
		final File file = folder.newFile("Asia_Mixed.net");
		Files.copy(new File(getClass().getResource("/testCases/asia.net").toURI()).toPath(), file.toPath(),
				StandardCopyOption.REPLACE_EXISTING);
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() throws Throwable {
				frame = new MainController().getScreen();
				// closing the main window must not end the test's JVM
				frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
				window = (NetworkWindow) new NetworkWindow(new unbbayes.prs.bn.ProbabilisticNetwork("empty"))
						.openFile(file);
				frame.addWindow(window);
			}
		});
		EdtTestSupport.settle();
	}

	/** Closes the windows. */
	@After
	public void close() throws Throwable {
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() throws Throwable {
				if (window != null) {
					window.dispose();
				}
				if (frame != null) {
					frame.dispose();
				}
			}
		});
	}

	/** File &gt; Open: the title keeps the file name's case. */
	@Test
	public void openKeepsCase() {
		assertTrue(window.getTitle(), window.getTitle().endsWith("[Asia_Mixed.net]"));
	}

	/** Save as: the title names the new file with its case. */
	@Test
	public void saveAsKeepsCase() throws Throwable {
		final File saved = new File(folder.getRoot(), "Asia_Saved.XML");
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() throws Throwable {
				frame.showSavedFileName(window, saved);
			}
		});
		assertTrue(window.getTitle(), window.getTitle().endsWith("[Asia_Saved.XML]"));
	}

	/** Issue #3408: saving from the window and opening keep the note that the network was learned from a file, in every format. */
	@Test
	public void savingKeepsTheNoteOfALearnedNetwork() throws Throwable {
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() throws Throwable {
				LearnedFromFile.add(window.getPersistingGraph(), Arrays.asList("Asia", "Smoking"));
				String note = LearnedFromFile.textOf(window.getPersistingGraph());
				for (String name : new String[] { "a.net", "a.xml" }) {
					File file = new File(folder.getRoot(), name);
					frame.getController().saveNet(file, window);
					assertFalse(name, new File(file.getPath() + ".provenance.json").exists());
					NetworkWindow opened = (NetworkWindow) new NetworkWindow(new ProbabilisticNetwork("empty")).openFile(file);
					assertEquals(name, note, LearnedFromFile.textOf(opened.getPersistingGraph()));
					opened.dispose();
				}
				// a format with no place for it
				frame.getController().saveNet(new File(folder.getRoot(), "a.fg"), window);
				assertTrue(new File(folder.getRoot(), "a.fg.provenance.json").exists());
				// opened with its note beside it
				File netica = new File(folder.getRoot(), "a.dne");
				new DneIO().save(netica, window.getPersistingGraph());
				LearnedFromFileIO.saveBeside(netica, new DneIO(), window.getPersistingGraph());
				NetworkWindow beside = (NetworkWindow) new NetworkWindow(new ProbabilisticNetwork("empty")).openFile(netica);
				assertEquals(note, LearnedFromFile.textOf(beside.getPersistingGraph()));
				beside.dispose();
				// the other way of saving, with one format chosen
				File file = new File(folder.getRoot(), "b.net");
				frame.getController().saveNet(file, new NetIO(), window.getPersistingGraph());
				assertEquals(note, LearnedFromFile.textOf(new NetIO().load(file)));
				file = new File(folder.getRoot(), "b.fg");
				frame.getController().saveNet(file, new LibDAIFactorGraphIO(), window.getPersistingGraph());
				assertTrue(new File(folder.getRoot(), "b.fg.provenance.json").exists());
			}
		});
	}
}
