package unbbayes.learning;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.Callable;
import java.util.concurrent.Future;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import javax.swing.AbstractButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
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
import unbbayes.draw.UShapeLine;
import unbbayes.gui.LearningPNEditionDialog;
import unbbayes.gui.UnBBayesFrame;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * Tools &gt; Learning's structure step on the tutorial's data, with the dialog's defaults (GES and BIC), through the
 * same windows a user goes through (#1906): the variables, the compacted-file question, the algorithm window, then
 * the core's Edit the Learned Network dialog. GES returns Cance - Fumante and Fumante - Bronquite undirected; the
 * dialog used to refuse to continue ("All arcs must be directed.") until the user clicked each one. Now they come
 * oriented as the Java API orients them (#1672) and drawn dashed, the rebuild button goes on with no click, and the
 * learned arcs are the API's. Reversing a dashed arc within the class is quiet; leaving the class warns.
 * <p>
 * The windows are driven in the test's JVM through their own components (doClick, a dispatched mouse event on a
 * line); nothing touches the real mouse or keyboard. Every window is built, shown and read on the event thread, as
 * in the application (#1924); the test thread only waits and posts. Needs a display; skipped when headless.
 */
public class StructureStepGuiTest {

	/** Ends a test that waits for a window (#5119). */
	@org.junit.Rule
	public final unbbayes.gui.WindowTimeLimit windowLimit = new unbbayes.gui.WindowTimeLimit();

	private static final File DATA = new File("examples/Chest_Clinic.txt");

	/** Warnings that the user's reversals left the class, counted by {@link Learner}. */
	private static final AtomicInteger warnings = new AtomicInteger();

	private static String userHome;

	/** The learning path on the event thread, while a test runs; see {@link #startOnTheEventThread}. */
	private Future<Learner> run;
	/** Records Swing work done off the event thread while a test runs (#1924). */
	private OffTheEventThread offTheEventThread;
	private UnBBayesFrame frame;
	private final AtomicReference<ProbabilisticNetwork> shown = new AtomicReference<ProbabilisticNetwork>();
	private MainController controller;

	/** A user folder of its own, so the main window reads no real configuration. */
	@BeforeClass
	public static void emptyHome() throws Exception {
		userHome = System.getProperty("user.home");
		System.setProperty("user.home", Files.createTempDirectory("structure-step-home").toString());
	}

	@AfterClass
	public static void restoreHome() {
		System.setProperty("user.home", userHome);
	}

	@Before
	public void openTheMainWindow() throws Exception {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		warnings.set(0);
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
		if (run != null) {
			run.cancel(false); // not started yet; never interrupt the event thread
		}
		// closing the dialogs also ends a structure step a failed test left open, which lets the path finish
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

	/** {@link ProbabilisticController} that counts its class warnings instead of showing a message box. */
	static final class Learner extends ProbabilisticController {
		Learner(ArrayList<Node> variables, int[][] matrix, int[] vector, long caseNumber, MainController controller,
				boolean compacted) {
			super(variables, matrix, vector, caseNumber, controller, compacted);
		}

		@Override
		protected void warnLeftTheClass() {
			warnings.incrementAndGet();
		}
	}

	/**
	 * The window path of {@link ConstructionController#ConstructionController(File, MainController)} from the
	 * algorithm window on: the data read with every column, not compacted (what the variables and compacted-file
	 * dialogs give when the user keeps their defaults); the algorithm window's Continue with its defaults; the
	 * learner; then {@link ProbabilisticController}, which runs the core's {@code makeProbabilisticNetwork} and opens
	 * the structure dialog. {@code inTheDialog} runs on the event thread with the dialog's lines, then the rebuild
	 * button is pressed, as a user does.
	 * <p>
	 * The whole path runs on the event thread, as in the application, where it starts from the Tools menu and each
	 * modal window blocks the event thread in its own event loop (#1924). It used to run on a worker thread, so the
	 * structure dialog was built and shown off the event thread while this test read and clicked it from the event
	 * thread; Swing's focus traversal then sorted a component tree that was still changing and failed now and then
	 * with a {@code ClassCastException} in {@code LayoutComparator}. Now this (test) thread only posts the path,
	 * waits for the modal dialog, and drives it with {@code invokeAndWait}, which the dialog's event loop runs.
	 *
	 * @return the learner, once the network is shown
	 */
	private Learner learnThroughTheWindows(final LineAction inTheDialog) throws Exception {
		final Future<Learner> learning = startOnTheEventThread(new Callable<Learner>() {
			public Learner call() throws Exception {
				final ConstructionController data = new ConstructionController(DATA);
				assertTrue(data.isLoaded());
				// built, not shown (it is modal), and continued with its defaults
				OrdenationWindow window = new OrdenationWindow(data.getVariables(), data.getMatrix(), data.getVector(),
						data.getCaseNumber(), data.isCompacted(), false);
				OrdenationInterationController ordenation = window.getController();
				window.getContinueButton().doClick();
				assertEquals("the defaults", java.util.Arrays.asList(LearnerDefaults.PARADIGM, LearnerDefaults.ALGORITHM,
						LearnerDefaults.METRIC), java.util.Arrays.asList(ordenation.getPamp()).subList(0, 3));
				ArrayList<Node> variables = ordenation.getVariables();
				new AlgorithmController(variables, data.getMatrix(), data.getVector(), data.getCaseNumber(),
						ordenation.getPamp(), data.isCompacted());
				// blocks in the structure dialog's event loop until the rebuild button closes it
				return new Learner(variables, data.getMatrix(), data.getVector(), data.getCaseNumber(), controller,
						data.isCompacted());
			}
		});
		final JDialog structure = waitForStructureDialog(learning);
		final AbstractButton rebuild = OrdenationWindowBootstrapGuiTest.onEdt(new Callable<AbstractButton>() {
			public AbstractButton call() {
				inTheDialog.run(lines(structure));
				// the second toolbar button: "Rebuild net structure and return to edit mode"
				return (AbstractButton) toolbar(structure).getComponent(1);
			}
		});
		clickLater(rebuild);
		for (int i = 0; i < 600 && !learning.isDone(); i++) {
			String refusal = closeAnyMessage();
			if (refusal != null) {
				OrdenationWindowBootstrapGuiTest.onEdt(new Callable<Void>() {
					public Void call() {
						structure.dispose();
						return null;
					}
				});
				fail("the structure step refused to continue: " + refusal);
			}
			Thread.sleep(50);
		}
		Learner learner = learning.get(5, TimeUnit.SECONDS);
		assertNotNull("the network was shown", shown.get());
		assertEquals("Swing work off the event thread (#1924)", new ArrayList<String>(), offTheEventThread.calls());
		return learner;
	}

	/**
	 * Runs {@code path} on the event thread, later, and returns at once (#1924): the path opens a modal dialog, so
	 * waiting for it here, as {@code invokeAndWait} would, would wait for the dialog to close. Its result, or its
	 * failure (an assertion included), comes back through the returned future. {@link #close()} cancels it if it has
	 * not started.
	 *
	 * @param path the windows the user goes through, ending with the structure step
	 * @return the path's outcome
	 */
	private Future<Learner> startOnTheEventThread(Callable<Learner> path) {
		FutureTask<Learner> task = new FutureTask<Learner>(path);
		run = task;
		SwingUtilities.invokeLater(task);
		return task;
	}

	/** What the test does in the structure dialog, on the event thread. */
	interface LineAction {
		void run(List<UShapeLine> lines);
	}

	/** The dialog's defaults, no click on a line: it goes on, the dashed arcs are the class's, arcs as the API. */
	@Test(timeout = 120000)
	public void theStructureStepGoesOnWithNoClickAndGivesTheApisArcs() throws Exception {
		final List<String> drawn = new ArrayList<String>();
		final Set<String> dashed = new TreeSet<String>();
		Learner learner = learnThroughTheWindows(new LineAction() {
			public void run(List<UShapeLine> lines) {
				for (UShapeLine line : lines) {
					Edge edge = line.getEdge();
					drawn.add(name(edge) + (edge.hasDirection() ? "" : " (undirected)"));
					if (ReversibleArcMarker.isMarked(line)) {
						dashed.add(name(edge));
						assertEquals(LearningWindows.text("reversibleArcTooltip"), line.getToolTipText());
					}
				}
			}
		});
		for (String edge : drawn) {
			assertTrue("every line has an arrow: " + drawn, !edge.endsWith("(undirected)"));
		}
		ApiRun api = new ApiRun();
		assertEquals("the dashed arcs are the edges the API leaves undirected", api.undirected, dashed);
		assertEquals(new TreeSet<String>(java.util.Arrays.asList("Cance -> Fumante", "Fumante -> Bronquite")), dashed);
		assertEquals("the window's arcs are the API's", api.arcs, arcs(shown.get()));
		assertEquals(dashed, names(learner.getReversibleEdges()));
		assertEquals("no reversal, no warning", 0, warnings.get());
	}

	/** Clicking the dashed Cance -&gt; Fumante reverses it: smoking causes cancer, still in the class, no warning. */
	@Test(timeout = 120000)
	public void reversingADashedArcWithinTheClassIsQuiet() throws Exception {
		learnThroughTheWindows(new LineAction() {
			public void run(List<UShapeLine> lines) {
				click(line(lines, "Cance -> Fumante"));
			}
		});
		Set<String> arcs = arcs(shown.get());
		assertTrue(arcs.toString(), arcs.contains("Fumante -> Cance"));
		assertTrue(arcs.toString(), arcs.contains("Fumante -> Bronquite"));
		assertEquals(0, warnings.get());
	}

	/** Clicking the dashed Fumante -&gt; Bronquite makes Fumante a common effect: out of the class, one warning. */
	@Test(timeout = 120000)
	public void pointingBothDashedArcsAtFumanteWarns() throws Exception {
		learnThroughTheWindows(new LineAction() {
			public void run(List<UShapeLine> lines) {
				click(line(lines, "Fumante -> Bronquite"));
			}
		});
		Set<String> arcs = arcs(shown.get());
		assertTrue(arcs.toString(), arcs.contains("Cance -> Fumante"));
		assertTrue(arcs.toString(), arcs.contains("Bronquite -> Fumante"));
		assertEquals(1, warnings.get());
	}

	/** The Java API on the same data and settings (#1672): its arcs and the edges it draws undirected. */
	static final class ApiRun {
		final Set<String> arcs;
		final Set<String> undirected = new TreeSet<String>();

		ApiRun() throws Exception {
			TextModeConstructionController reader = new TextModeConstructionController(DATA, null);
			TextModeLearningToolkit api = new TextModeLearningToolkit(null, reader.getVariablesList());
			api.setData(reader.getVariablesList(), reader.getMatrix(), reader.getRepeatingRows(),
					reader.getCaseNumber(), reader.isCompacted());
			api.setParadigmAlgorithmMetricParam(
					new String[] { LearnerDefaults.PARADIGM, LearnerDefaults.ALGORITHM, LearnerDefaults.METRIC, "" });
			api.buildNet(true);
			arcs = arcs(api.getLearnedNet());
			for (Edge edge : api.getLearnedNet().getEdges()) {
				if (!edge.hasDirection()) {
					undirected.add(name(edge));
				}
			}
		}
	}

	/** @return every parent link of the network, "parent -&gt; child" */
	static Set<String> arcs(ProbabilisticNetwork net) {
		Set<String> arcs = new TreeSet<String>();
		for (Node child : net.getNodes()) {
			for (Node parent : child.getParents()) {
				arcs.add(parent.getName() + " -> " + child.getName());
			}
		}
		return arcs;
	}

	static String name(Edge edge) {
		return edge.getOriginNode().getName() + " -> " + edge.getDestinationNode().getName();
	}

	private static Set<String> names(Set<Edge> edges) {
		Set<String> names = new TreeSet<String>();
		for (Edge edge : edges) {
			names.add(name(edge));
		}
		return names;
	}

	private static UShapeLine line(List<UShapeLine> lines, String name) {
		for (UShapeLine line : lines) {
			if (name.equals(name(line.getEdge()))) {
				return line;
			}
		}
		throw new AssertionError("no line " + name);
	}

	/** A left click on a line, through its own listeners, as {@code UShapeLine#mouseClicked} receives it. */
	private static void click(UShapeLine line) {
		line.dispatchEvent(new MouseEvent(line, MouseEvent.MOUSE_CLICKED, System.currentTimeMillis(),
				InputEvent.BUTTON1_DOWN_MASK, 2, 2, 1, false, MouseEvent.BUTTON1));
	}

	/** @return the lines of the dialog that draw an edge */
	private static List<UShapeLine> lines(Container root) {
		List<UShapeLine> lines = new ArrayList<UShapeLine>();
		for (Component child : root.getComponents()) {
			if (child instanceof UShapeLine && ((UShapeLine) child).getEdge() != null) {
				lines.add((UShapeLine) child);
			}
			if (child instanceof Container) {
				lines.addAll(lines((Container) child));
			}
		}
		return lines;
	}

	private static JToolBar toolbar(Container root) {
		for (Component child : root.getComponents()) {
			if (child instanceof JToolBar) {
				return (JToolBar) child;
			}
			if (child instanceof Container) {
				JToolBar found = toolbar((Container) child);
				if (found != null) {
					return found;
				}
			}
		}
		return null;
	}

	private static void clickLater(final AbstractButton button) {
		SwingUtilities.invokeLater(new Runnable() {
			public void run() {
				button.doClick();
			}
		});
	}

	/** Waits for the structure dialog; fails if the learning ends, or fails, before it. */
	private static JDialog waitForStructureDialog(Future<?> run) throws Exception {
		for (int i = 0; i < 1200; i++) {
			if (run.isDone()) {
				run.get(); // its failure, if any
				fail("the learning ended before the structure step");
			}
			final JDialog[] found = new JDialog[1];
			OrdenationWindowBootstrapGuiTest.onEdt(new Callable<Void>() {
				public Void call() {
					for (Window window : Window.getWindows()) {
						if (window instanceof LearningPNEditionDialog && window.isShowing()) {
							found[0] = (JDialog) window;
						}
					}
					return null;
				}
			});
			if (found[0] != null) {
				return found[0];
			}
			Thread.sleep(50);
		}
		throw new AssertionError("the structure step did not open");
	}

	/** @return the text of a message box that is showing, which is then closed; null when there is none */
	private static String closeAnyMessage() throws Exception {
		return OrdenationWindowBootstrapGuiTest.onEdt(new Callable<String>() {
			public String call() {
				for (Window window : Window.getWindows()) {
					if (window instanceof JDialog && window.isShowing()) {
						JOptionPane pane = find((JDialog) window, JOptionPane.class);
						if (pane != null) {
							window.dispose();
							return String.valueOf(pane.getMessage());
						}
					}
				}
				return null;
			}
		});
	}

	private static <T> T find(Container root, Class<T> type) {
		for (Component child : root.getComponents()) {
			if (type.isInstance(child)) {
				return type.cast(child);
			}
			if (child instanceof Container) {
				T found = find((Container) child, type);
				if (found != null) {
					return found;
				}
			}
		}
		return null;
	}
}
