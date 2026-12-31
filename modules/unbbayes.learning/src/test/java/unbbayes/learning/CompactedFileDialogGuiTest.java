package unbbayes.learning;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.awt.Component;
import java.awt.Container;
import java.awt.FontMetrics;
import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicReference;

import javax.swing.AbstractButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JToolBar;
import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.AfterClass;
import org.junit.Assume;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import unbbayes.controller.MainController;
import unbbayes.draw.NodeStyle;
import unbbayes.draw.UShape;
import unbbayes.gui.LearningPNEditionDialog;
import unbbayes.gui.UnBBayesFrame;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * Tools &gt; Learning on a compacted file, {@code contact-lenses3.txt} (its last column, {@code tot}, counts each
 * row), through every window a user goes through, keeping each window's defaults (#1857):
 * <ol>
 * <li>the compacted-file question comes first, before any window lists the columns, and Yes is clicked;</li>
 * <li>the frequency window: its title is the Learning title and its Cancel button is in the interface's language
 * (it read "UnbBayes" and "Cancelar" in 1.14.12), and it comes with {@code tot} chosen, not {@code age};</li>
 * <li>the variables window lists the five variables, not {@code tot}, under the "belief network" label;</li>
 * <li>the algorithm window's defaults;</li>
 * <li>Edit the Learned Network draws every name whole: no "ast&hellip;";</li>
 * <li>the learned network weights each row by {@code tot}: P(age = young) is 12%, not the unweighted 33%.</li>
 * </ol>
 * Before the fix the variables window opened first, with {@code tot} among the variables, and the test failed at
 * step 1. The windows are built, shown and driven on the event thread, as in the application (#1924); this thread
 * only waits, reads them through {@code invokeAndWait} and clicks with {@code invokeLater}, because a click that
 * opens the next modal window does not return until that window closes. Nothing touches the real mouse or
 * keyboard. Needs a display; skipped when headless.
 */
public class CompactedFileDialogGuiTest {

	/** Ends a test that waits for a window (#5119). */
	@org.junit.Rule
	public final unbbayes.gui.WindowTimeLimit windowLimit = new unbbayes.gui.WindowTimeLimit();

	private static final File DATA = new File("examples/contact-lenses3.txt");

	private static String userHome;

	private OffTheEventThread offTheEventThread;
	private UnBBayesFrame frame;
	private final AtomicReference<ProbabilisticNetwork> shown = new AtomicReference<ProbabilisticNetwork>();
	private final AtomicReference<Throwable> failure = new AtomicReference<Throwable>();
	private MainController controller;

	/** A user folder of its own, so the main window reads no real configuration. */
	@BeforeClass
	public static void emptyHome() throws Exception {
		userHome = System.getProperty("user.home");
		System.setProperty("user.home", Files.createTempDirectory("compacted-dialog-home").toString());
	}

	@AfterClass
	public static void restoreHome() {
		System.setProperty("user.home", userHome);
	}

	@Before
	public void openTheMainWindow() throws Exception {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		controller = OrdenationWindowBootstrapGuiTest.onEdt(new Callable<MainController>() {
			public MainController call() {
				MainController c = new MainController() {
					@Override
					public void showProbabilisticNetwork(ProbabilisticNetwork net) {
						shown.set(net);
						super.showProbabilisticNetwork(net);
					}
				};
				c.getScreen().setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
				return c;
			}
		});
		frame = controller.getScreen();
		offTheEventThread = OffTheEventThread.install();
	}

	@After
	public void close() throws Exception {
		if (offTheEventThread != null) {
			offTheEventThread.uninstall();
		}
		// closing the dialogs also ends a path a failed test left open
		OrdenationWindowBootstrapGuiTest.onEdt(new Callable<Void>() {
			public Void call() {
				for (Window window : Window.getWindows()) {
					if (window instanceof JDialog && window.isShowing()) {
						window.dispose();
					}
				}
				if (frame != null) {
					frame.dispose();
				}
				return null;
			}
		});
	}

	@Test(timeout = 120000)
	public void aCompactedFileGoesThroughTheDialogWithItsDefaults() throws Exception {
		assertTrue(DATA.getAbsolutePath(), DATA.isFile());
		// Tools > Learning after the file chooser: the path runs on the event thread, as from the menu
		SwingUtilities.invokeLater(new Runnable() {
			public void run() {
				try {
					new ConstructionController(DATA, controller);
				} catch (Throwable t) {
					failure.set(t);
				}
			}
		});

		// 1. the compacted-file question first: no window has listed the columns yet
		final JDialog question = waitFor("CompactFileWindow");
		assertNull("the variables window came before the compacted-file question, listing tot as a variable",
				onEdt(new Callable<String>() {
					public String call() {
						return showing("ChooseVariablesWindow") == null ? null : "shown";
					}
				}));
		clickLater(button(question, LearningWindows.text("yes")));

		// 2. the frequency window: the Learning title, a Cancel in this language, tot chosen
		final JDialog frequency = waitFor("CompactChooseWindow");
		onEdt(new Callable<Void>() {
			public Void call() {
				assertEquals(LearningWindows.title(), frequency.getTitle());
				assertEquals(LearningWindows.text("compactChooseLabel"), label(frequency));
				assertNotNull("Cancel in the interface's language", find(frequency, AbstractButton.class,
						LearningWindows.text("cancel")));
				JComboBox<?> columns = find(frequency, JComboBox.class, null);
				assertEquals("the count column comes chosen", "tot", columns.getSelectedItem());
				return null;
			}
		});
		clickLater(button(frequency, LearningWindows.text("ok")));

		// 3. the variables: the five of the file, not its count
		final JDialog variables = waitFor("ChooseVariablesWindow");
		onEdt(new Callable<Void>() {
			public Void call() {
				assertEquals(LearningWindows.text("chooseVariablesLabel"), label(variables));
				List<String> offered = new ArrayList<String>();
				for (JCheckBox box : all(variables, JCheckBox.class)) {
					offered.add(box.getText());
				}
				assertEquals(Arrays.asList("age", "spectacle", "astigmatism", "tear", "contact"), offered);
				return null;
			}
		});
		clickLater(button(variables, LearningWindows.text("ok")));

		// 4. the algorithm window's defaults
		final JDialog algorithm = waitFor("OrdenationWindow");
		clickLater(button(algorithm, LearningWindows.text("continue")));

		// 5. Edit the Learned Network: every name drawn whole
		final JDialog structure = waitFor(LearningPNEditionDialog.class.getSimpleName());
		final AbstractButton rebuild = onEdt(new Callable<AbstractButton>() {
			public AbstractButton call() {
				List<String> cut = new ArrayList<String>();
				List<String> drawn = new ArrayList<String>();
				for (UShape shape : all(structure, UShape.class)) {
					if (shape.getNode() == null) {
						continue; // a line
					}
					String name = shape.getNode().getName();
					drawn.add(name);
					FontMetrics metrics = shape.getFontMetrics(NodeStyle.labelFont());
					int room = (int) NodeStyle.body(shape.getWidth(), shape.getHeight()).width
							- NodeStyle.LABEL_INSET_LEFT - NodeStyle.LABEL_INSET_RIGHT;
					String label = NodeStyle.fit(metrics, name, room);
					if (!name.equals(label)) {
						cut.add(label);
					}
				}
				assertEquals("the nodes of the dialog", 5, drawn.size());
				assertEquals("names cut off in Edit the Learned Network", new ArrayList<String>(), cut);
				// the second toolbar button: "Rebuild net structure and return to edit mode"
				return (AbstractButton) find(structure, JToolBar.class, null).getComponent(1);
			}
		});
		clickLater(rebuild);

		// 6. the network, weighted by tot
		for (int i = 0; i < 1200 && shown.get() == null && failure.get() == null; i++) {
			failOnAMessage();
			Thread.sleep(50);
		}
		if (failure.get() != null) {
			throw new AssertionError("the learning path failed", failure.get());
		}
		ProbabilisticNetwork net = shown.get();
		assertNotNull("the network was shown", net);
		assertNull("tot is not a node", net.getNode("tot"));
		ProbabilisticNode age = (ProbabilisticNode) net.getNode("age");
		assertEquals("young", age.getStateAt(0));
		// 1+2+...+8 = 36 of the 300 cases: 12%, weighted by tot; unweighted it would be 8 of 24 rows, 33%
		assertEquals("P(age = young), weighted by tot", 0.12, age.getMarginalAt(0), 0.01);
		assertEquals("Swing work off the event thread (#1924)", new ArrayList<String>(), offTheEventThread.calls());
	}

	/** Waits for a showing dialog of the class with this simple name; fails on a message box or the path's error. */
	private JDialog waitFor(final String simpleName) throws Exception {
		for (int i = 0; i < 1200; i++) {
			if (failure.get() != null) {
				throw new AssertionError("the learning path failed before " + simpleName, failure.get());
			}
			failOnAMessage();
			JDialog found = onEdt(new Callable<JDialog>() {
				public JDialog call() {
					return showing(simpleName);
				}
			});
			if (found != null) {
				return found;
			}
			Thread.sleep(50);
		}
		throw new AssertionError(simpleName + " did not open");
	}

	/** @return the showing dialog of the class with this simple name; null if none. On the event thread. */
	private static JDialog showing(String simpleName) {
		for (Window window : Window.getWindows()) {
			if (window instanceof JDialog && window.isShowing()
					&& window.getClass().getSimpleName().equals(simpleName)) {
				return (JDialog) window;
			}
		}
		return null;
	}

	/** Fails, closing it, if a message box shows: none is expected on this path. */
	private static void failOnAMessage() throws Exception {
		String message = onEdt(new Callable<String>() {
			public String call() {
				for (Window window : Window.getWindows()) {
					if (window instanceof JDialog && window.isShowing()) {
						JOptionPane pane = find((JDialog) window, JOptionPane.class, null);
						if (pane != null) {
							window.dispose();
							return String.valueOf(pane.getMessage());
						}
					}
				}
				return null;
			}
		});
		if (message != null) {
			fail("unexpected message: " + message);
		}
	}

	private static <T> T onEdt(Callable<T> task) throws Exception {
		return OrdenationWindowBootstrapGuiTest.onEdt(task);
	}

	private static AbstractButton button(final JDialog dialog, final String text) throws Exception {
		AbstractButton button = onEdt(new Callable<AbstractButton>() {
			public AbstractButton call() {
				return find(dialog, AbstractButton.class, text);
			}
		});
		assertNotNull(dialog.getClass().getSimpleName() + " has no button " + text, button);
		return button;
	}

	/** Clicks later on the event thread: the click opens the next modal window, which blocks until it closes. */
	private static void clickLater(final AbstractButton button) {
		SwingUtilities.invokeLater(new Runnable() {
			public void run() {
				button.doClick();
			}
		});
	}

	/** @return the text of the dialog's first label */
	private static String label(Container root) {
		JLabel label = find(root, JLabel.class, null);
		return label == null ? null : label.getText();
	}

	/**
	 * @return the first component of {@code type} under {@code root}, depth first; with {@code text}, the first
	 *         button with that text
	 */
	private static <T> T find(Container root, Class<T> type, String text) {
		for (T found : all(root, type)) {
			if (text == null || (found instanceof AbstractButton && text.equals(((AbstractButton) found).getText()))) {
				return found;
			}
		}
		return null;
	}

	/** @return every component of {@code type} under {@code root}, depth first, in order */
	private static <T> List<T> all(Container root, Class<T> type) {
		List<T> found = new ArrayList<T>();
		for (Component child : root.getComponents()) {
			if (type.isInstance(child)) {
				found.add(type.cast(child));
			}
			if (child instanceof Container) {
				found.addAll(all((Container) child, type));
			}
		}
		return found;
	}
}
