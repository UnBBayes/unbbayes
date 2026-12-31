package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.controller.MainController;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/** A network that was just made and has no file, such as a learned one (#3137). Needs a display. */
public class OpenUnsavedTest {

	/** Ends a test that waits for a window (#5119). */
	@org.junit.Rule
	public final WindowTimeLimit windowLimit = new WindowTimeLimit();

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private String style;
	private UnBBayesFrame frame;

	@Before
	public void newWindow() throws Throwable {
		Assume.assumeFalse("Needs a display", GraphicsEnvironment.isHeadless());
		style = System.getProperty(WindowStyle.PROPERTY);
		System.setProperty(WindowStyle.PROPERTY, "new");
		EdtTestSupport.runOnEdt(() -> {
			frame = new MainController().getScreen();
			frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
		});
	}

	@After
	public void close() throws Throwable {
		if (frame == null) {
			return;
		}
		EdtTestSupport.runOnEdt(frame::dispose);
		if (style == null) {
			System.clearProperty(WindowStyle.PROPERTY);
		} else {
			System.setProperty(WindowStyle.PROPERTY, style);
		}
	}

	@Test
	public void itShowsItsBeliefsAndCountsAsUnsavedUntilItIsSaved() throws Throwable {
		File file = new File(folder.getRoot(), "clinic.net");
		NetworkWindow[] window = new NetworkWindow[1];

		EdtTestSupport.runOnEdt(() -> window[0] = frame.openUnsaved(network(), "clinic", folder.getRoot()));
		await(() -> window[0].isCompiled());

		EdtTestSupport.runOnEdt(() -> {
			assertEquals("clinic", window[0].getTitle());
			assertTrue("closing it asks", window[0].hasUnsavedChanges());
			window[0].setSelected(true);
		});
		SwingUtilities.invokeLater(() -> frame.saveSelectedWindow(false)); // File > Save
		JFileChooser[] chooser = new JFileChooser[1];
		await(() -> (chooser[0] = chooser()) != null);

		EdtTestSupport.runOnEdt(() -> {
			assertEquals("Save offers the name, beside the data", file, chooser[0].getSelectedFile());
			chooser[0].approveSelection();
		});

		await(() -> file.length() > 0 && !window[0].hasUnsavedChanges());
		assertFalse(window[0].hasUnsavedChanges());
	}

	/** Two tabs without a file must be told apart, also in the question of closing them. */
	@Test
	public void aNameThatATabHasGetsANumber() throws Throwable {
		List<String> titles = new ArrayList<String>();
		EdtTestSupport.runOnEdt(() -> {
			for (int i = 0; i < 3; i++) {
				NetworkWindow window = frame.openUnsaved(network(), "clinic", null);
				titles.add(window.getTitle());
				assertEquals(window.getTitle(), window.getNet().getName());
			}
		});
		assertEquals(Arrays.asList("clinic", "clinic 2", "clinic 3"), titles);
	}

	private static JFileChooser chooser() {
		for (Window window : Window.getWindows()) {
			if (window instanceof JDialog && window.isShowing()) {
				JFileChooser found = chooser(((JDialog) window).getContentPane());
				if (found != null) {
					return found;
				}
			}
		}
		return null;
	}

	private static JFileChooser chooser(Container in) {
		if (in instanceof JFileChooser) {
			return (JFileChooser) in;
		}
		for (Component part : in.getComponents()) {
			JFileChooser found = part instanceof Container ? chooser((Container) part) : null;
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	private static ProbabilisticNetwork network() {
		ProbabilisticNetwork network = new ProbabilisticNetwork("learned");
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName("smoker");
		node.appendState("yes");
		node.appendState("no");
		node.getProbabilityFunction().addVariable(node);
		node.getProbabilityFunction().setValue(0, 0.5f);
		node.getProbabilityFunction().setValue(1, 0.5f);
		network.addNode(node);
		return network;
	}

	private static void await(java.util.function.BooleanSupplier done) throws Throwable {
		long end = System.currentTimeMillis() + 20000;
		boolean[] now = new boolean[1];
		while (!now[0] && System.currentTimeMillis() < end) {
			Thread.sleep(50);
			EdtTestSupport.runOnEdt(() -> now[0] = done.getAsBoolean());
		}
		assertTrue(now[0]);
	}
}
