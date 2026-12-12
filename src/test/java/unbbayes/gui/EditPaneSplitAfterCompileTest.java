package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeFalse;

import java.awt.GraphicsEnvironment;
import java.io.File;

import javax.swing.JDesktopPane;
import javax.swing.JFrame;
import javax.swing.JSplitPane;
import javax.swing.LookAndFeel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.UnsupportedLookAndFeelException;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;

import unbbayes.controller.CompilationThread;
import unbbayes.io.NetIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * Checks the split pane of the edit mode (CPT editor above, canvas below) after the
 * window has been compiled and brought back to edit mode (issue #100). Needs a display:
 * run with {@code xvfb-run} on a machine without one; skipped when headless.
 */
public class EditPaneSplitAfterCompileTest {

	private JFrame frame;
	private NetworkWindow window;
	/** The look and feel before the test, put back afterwards for the other tests. */
	private LookAndFeel originalLaf;

	@Before
	public void setUp() throws Exception {
		assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO()
				.load(new File(getClass().getResource("/ChestClinic2.net").toURI()));
		onEdt(() -> {
			originalLaf = UIManager.getLookAndFeel();
			FlatLightLaf.setup();
			window = new NetworkWindow(net);
			JDesktopPane desktop = new JDesktopPane();
			frame = new JFrame("EditPaneSplitAfterCompileTest");
			frame.setContentPane(desktop);
			frame.setBounds(0, 0, 1280, 800);
			desktop.add(window);
			frame.setVisible(true);
			try {
				window.setMaximum(true);
			} catch (java.beans.PropertyVetoException e) {
				throw new RuntimeException(e);
			}
			frame.validate();
		});
	}

	@After
	public void tearDown() throws Exception {
		if (frame != null) {
			onEdt(() -> {
				window.dispose();
				frame.dispose();
				try {
					UIManager.setLookAndFeel(originalLaf);
				} catch (UnsupportedLookAndFeelException e) {
					throw new RuntimeException(e);
				}
			});
			// let repaints and layout requested by the mode switches finish, so they do
			// not run during the next test class (some GUI tests call Swing off the EDT)
			Thread.sleep(300);
			onEdt(() -> {
			});
		}
	}

	/** The scenario of #100: theme switched while compiled, then edit mode and a node click. */
	@Test
	public void canvasStaysVisibleAfterThemeSwitchWhileCompiled() throws Exception {
		compile();
		onEdt(() -> {
			FlatDarkLaf.setup();
			FlatLaf.updateUI();
		});
		layout();
		backToEditAndShowTable("Dyspnoea");
		assertCanvasVisible();
	}

	/** Compile and back without a theme switch: the canvas must stay visible too. */
	@Test
	public void canvasStaysVisibleAfterCompileAndBack() throws Exception {
		compile();
		backToEditAndShowTable("Dyspnoea");
		assertCanvasVisible();
	}

	/**
	 * After compile and back, the table area must not be squashed to its header: it keeps
	 * the size it had before compiling.
	 */
	@Test
	public void tableAreaKeepsItsSizeAfterCompileAndBack() throws Exception {
		showTable("Dyspnoea");
		int before = divider();
		compile();
		onEdt(() -> window.getNetWindowCompilation().getEditMode().doClick());
		layout();
		assertEquals("divider before compiling and after coming back", before, divider());
	}

	/**
	 * Showing a node's table must not keep a divider that hides the canvas, whatever put
	 * it there (the second half of #100: each click used to put it back at the bottom).
	 */
	@Test
	public void showingATableDoesNotKeepAHiddenCanvas() throws Exception {
		onEdt(() -> {
			JSplitPane split = window.getNetWindowEdition().getCenterPanel();
			split.setDividerLocation(split.getMaximumDividerLocation() + 50);
		});
		layout();
		showTable("Dyspnoea");
		assertCanvasVisible();
	}

	private void compile() throws Exception {
		onEdt(() -> window.getNetWindowEdition().getBtnCompile().doClick());
		// the compile button compiles on a background thread
		CompilationThread.t.join(30000);
		layout();
		assertTrue(window.isCompiled());
	}

	private void backToEditAndShowTable(String node) throws Exception {
		onEdt(() -> window.getNetWindowCompilation().getEditMode().doClick());
		layout();
		showTable(node);
	}

	private void showTable(String name) throws Exception {
		onEdt(() -> {
			Node n = window.getNet().getNode(name);
			window.getGraphPane().selectNode(n);
			window.getGraphPane().showCPT(n);
		});
		layout();
	}

	private void assertCanvasVisible() throws Exception {
		JSplitPane split = window.getNetWindowEdition().getCenterPanel();
		int[] sizes = new int[2];
		onEdt(() -> {
			sizes[0] = split.getHeight();
			sizes[1] = split.getBottomComponent().getHeight();
		});
		assertTrue("canvas height " + sizes[1] + " of " + sizes[0] + " (divider " + divider() + ")",
				sizes[1] >= sizes[0] / 2);
	}

	private int divider() throws Exception {
		int[] d = new int[1];
		onEdt(() -> d[0] = window.getNetWindowEdition().getCenterPanel().getDividerLocation());
		return d[0];
	}

	/** Lays the frame out twice, as a real event queue would after the change. */
	private void layout() throws Exception {
		for (int i = 0; i < 2; i++) {
			onEdt(() -> {
				frame.validate();
				frame.getRootPane().paintImmediately(frame.getRootPane().getBounds());
			});
		}
	}

	private static void onEdt(Runnable r) throws Exception {
		SwingUtilities.invokeAndWait(r);
	}
}
