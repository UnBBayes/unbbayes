package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeFalse;

import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.text.NumberFormat;
import java.util.Collections;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicReference;

import javax.imageio.ImageIO;
import javax.swing.JComponent;
import javax.swing.JDesktopPane;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.TreePath;

import org.json.JSONObject;
import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.actions.ActionRegistry;
import unbbayes.actions.ActionResult;
import unbbayes.actions.NetworkSession;
import unbbayes.controller.CompilationThread;
import unbbayes.io.NetIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.numeric.NumericParser;
import unbbayes.prs.bn.numeric.NumericPart;
import unbbayes.prs.bn.numeric.NumericTables;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.bn.numeric.ParentTypes;
import unbbayes.prs.bn.TreeVariable;

/**
 * The bounds display under the evidence tree (#2589, C4): a finding set through the window's evidence tree, by a
 * synthetic double-click as a user's, changes the bounds when it is propagated, together with the beliefs (#2867); a "not" finding is refused by name, as the {@code bounds}
 * action refuses it; a network saved without ranges never shows the display. This is the Uber TL's acceptance test
 * carried from #2588.
 * <p>
 * The network is the design note's known-answer example (prevalence in [0.005, 0.02], sensitivity in [0.85, 0.95],
 * false-positive rate in [0.03, 0.08]), built and saved through the actions, so its ranges are in the side file
 * the desktop reads. Needs a display; run it with the window-placement agent in {@code JAVA_TOOL_OPTIONS} and
 * {@code -Dapple.awt.UIElement=true} so the window stays off the main screen. The picture of the display is
 * painted with {@code printAll} into {@code target/bounds-panel.png}, never captured from the screen.
 */
public class BoundsPanelTest {

	private static final double EPS = 1e-6;
	/** How long to wait for the background computation of the bounds. */
	private static final long WAIT_MS = 30000;

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private JFrame frame;
	private NetworkWindow window;

	/** Builds the disease and test network with or without ranges and saves it; returns the .net file. */
	static File saveNetwork(File folder, boolean withRanges) {
		ActionRegistry actions = ActionRegistry.standard();
		NetworkSession session = new NetworkSession();
		String range = withRanges ? ", 'source': 'literature', 'reference': 'study', 'range': [0.005, 0.02]" : "";
		String[][] calls = { { "new_network", "{'name': 'DiseaseTest'}" },
				{ "add_node", "{'name': 'Disease', 'states': ['yes', 'no']}" },
				{ "add_node", "{'name': 'Test', 'states': ['positive', 'negative']}" },
				{ "add_edge", "{'from': 'Disease', 'to': 'Test'}" },
				{ "set_cpt", "{'node': 'Disease', 'probabilities': [0.01, 0.99]" + range + "}" },
				{ "set_cpt", withRanges
						? "{'node': 'Test', 'source': 'literature', 'reference': 'study', 'rows': ["
								+ "{'given': {'Disease': 'yes'}, 'probabilities': [0.9, 0.1], 'range': [0.85, 0.95]},"
								+ "{'given': {'Disease': 'no'}, 'probabilities': [0.05, 0.95], 'range': [0.03, 0.08]}]}"
						: "{'node': 'Test', 'probabilities': [[0.9, 0.1], [0.05, 0.95]]}" } };
		for (String[] call : calls) {
			ActionResult result = actions.run(session, call[0], new JSONObject(call[1].replace('\'', '"')));
			assertTrue(call[0] + ": " + result, result.isOk());
		}
		File file = new File(folder, withRanges ? "ranged.net" : "plain.net");
		assertTrue(actions.run(session, "save_network", new JSONObject().put("path", file.getAbsolutePath())).isOk());
		assertEquals("a side file only with ranges", withRanges, new File(file.getPath() + ".provenance.json").isFile());
		return file;
	}

	/** Opens the file in a window, as File > Open does (the window knows its file), and compiles it. */
	private void openAndCompile(File file) throws Exception {
		assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		final ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(file);
		onEdt(() -> {
			window = new NetworkWindow(net);
			window.setFile(file);
			JDesktopPane desktop = new JDesktopPane();
			frame = new JFrame("BoundsPanelTest");
			frame.setContentPane(desktop);
			frame.setBounds(0, 0, 1100, 750);
			desktop.add(window);
			window.setBounds(0, 0, 1100, 750);
			frame.setVisible(true);
		});
		onEdt(() -> window.getNetWindowEdition().getBtnCompile().doClick());
		CompilationThread.t.join(30000); // the compile button compiles on a background thread
		EdtTestSupport.settle();
		assertTrue("compiled", call(() -> window.isCompiled()));
	}

	@After
	public void tearDown() throws Exception {
		if (frame != null) {
			onEdt(() -> {
				window.dispose();
				frame.dispose();
			});
			EdtTestSupport.settle();
		}
	}

	/** The display; call it on the Swing thread (inside {@link #call} or {@link #onEdt}). */
	private BoundsPanel panel() {
		return window.getNetWindowCompilation().getBoundsPanel();
	}

	/** Waits until the display shows an answer whose evidence is {@code findings} (as JSON text), or a refusal. */
	private ActionResult waitForAnswer(String wanted) throws Exception {
		long deadline = System.currentTimeMillis() + WAIT_MS;
		while (System.currentTimeMillis() < deadline) {
			EdtTestSupport.settle();
			ActionResult shown = call(() -> panel().getShown());
			if (shown != null && (wanted == null ? !shown.isOk()
					: shown.isOk() && shown.getData().getJSONObject("evidence").similar(new JSONObject(wanted)))) {
				return shown;
			}
			Thread.sleep(50);
		}
		throw new AssertionError("the bounds display did not show " + (wanted == null ? "a refusal" : wanted)
				+ "; it shows " + call(() -> panel().getShown()));
	}

	/**
	 * Double-clicks the row of {@code state} under {@code node} in the evidence tree, with synthetic mouse events, as
	 * a user sets a finding; {@code not} holds Ctrl for a "not in this state" finding.
	 */
	@SuppressWarnings("deprecation") // the tree reads the old BUTTON1_MASK through getModifiers()
	private void doubleClickState(String node, String state, boolean not) throws Exception {
		onEdt(() -> {
			EvidenceTree tree = window.getEvidenceTree();
			DefaultMutableTreeNode root = (DefaultMutableTreeNode) tree.getModel().getRoot();
			for (int i = 0; i < root.getChildCount(); i++) {
				DefaultMutableTreeNode row = (DefaultMutableTreeNode) root.getChildAt(i);
				Node mapped = tree.getNodeMap(row);
				if (mapped == null || !mapped.getName().equals(node)) {
					continue;
				}
				TreePath parent = new TreePath(row.getPath());
				tree.expandPath(parent);
				DefaultMutableTreeNode leaf = (DefaultMutableTreeNode) row.getChildAt(stateIndex(mapped, state));
				TreePath path = new TreePath(leaf.getPath());
				tree.scrollPathToVisible(path);
				Rectangle r = tree.getPathBounds(path);
				assertNotNull("the row of " + node + " = " + state + " is laid out", r);
				int modifiers = InputEvent.BUTTON1_MASK | (not ? InputEvent.CTRL_MASK : 0);
				tree.dispatchEvent(new MouseEvent(tree, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(), modifiers,
						r.x + r.width / 2, r.y + r.height / 2, 2, false, MouseEvent.BUTTON1));
				return;
			}
			throw new AssertionError("no row for " + node);
		});
	}

	private void propagate() throws Exception {
		onEdt(() -> window.getNetWindowCompilation().getPropagate().doClick());
	}

	private static int stateIndex(Node node, String state) {
		for (int i = 0; i < node.getStatesSize(); i++) {
			if (node.getStateAt(i).equals(state)) {
				return i;
			}
		}
		throw new AssertionError(node.getName() + " has no state " + state);
	}

	/**
	 * With no finding the display shows the prior range of Disease = yes, [0.5 %, 2 %]; after a double-click on
	 * Test = positive and a propagation it shows the known answer, [0.050686, 0.392562], exact from 8 corners, in its table too.
	 */
	@Test
	public void aPropagatedFindingChangesTheBounds() throws Exception {
		openAndCompile(saveNetwork(folder.getRoot(), true));
		ActionResult prior = waitForAnswer("{}");
		assertEquals(0.005, prior.getData().getJSONArray("lower").getDouble(0), 1e-4);
		assertEquals(0.02, prior.getData().getJSONArray("upper").getDouble(0), 1e-4);
		assertTrue("visible for a network with ranges", call(() -> panel().isVisible()));
		assertEquals("Disease", call(() -> panel().getNodeBox().getSelectedItem()));

		doubleClickState("Test", "positive", false);
		propagate();
		ActionResult after = waitForAnswer("{'Test': 'positive'}".replace('\'', '"'));
		assertEquals(0.0506857483602, after.getData().getJSONArray("lower").getDouble(0), EPS);
		assertEquals(0.3925619834711, after.getData().getJSONArray("upper").getDouble(0), EPS);
		NumberFormat percent = NumberFormat.getPercentInstance();
		percent.setMinimumFractionDigits(2);
		percent.setMaximumFractionDigits(2);
		assertEquals(percent.format(0.0506857483602), call(() -> panel().getTable().getValueAt(0, 1)));
		assertEquals(percent.format(0.3925619834711), call(() -> panel().getTable().getValueAt(0, 2)));
		assertEquals(BoundsPanel.methodText(after.getData()), call(() -> panel().getMessage().getText()));
		assertTrue(call(() -> panel().getMessage().getText()), call(() -> panel().getMessage().getText()).contains("8"));
		assertTrue("a window with a side file copies to compute", call(() -> panel().getCopies()) > 0);
		paint(new File("target/bounds-panel.png"));
	}

	/**
	 * A finding that isn't propagated yet doesn't change the bounds, also when another node is chosen: the beliefs don't
	 * include it either, and Disease = yes at 1 % would show outside [5.07 %, 39.26 %] (#2867).
	 */
	@Test
	public void theBoundsWaitForThePropagation() throws Exception {
		openAndCompile(saveNetwork(folder.getRoot(), true));
		waitForAnswer("{}");
		assertBeliefInsideItsBounds("before the finding");
		doubleClickState("Test", "positive", false);
		assertStillWithoutFindings("after the double-click");
		for (String node : new String[] { "Test", "Disease" }) {
			onEdt(() -> panel().getNodeBox().setSelectedItem(node));
			assertStillWithoutFindings("with " + node + " chosen");
		}
		assertBeliefInsideItsBounds("before the propagation");

		propagate();
		waitForAnswer("{'Test': 'positive'}".replace('\'', '"'));
		assertBeliefInsideItsBounds("after the propagation");

		// a second finding that waits doesn't take the first one out, and a reset takes back both
		doubleClickState("Disease", "yes", false);
		onEdt(() -> panel().getNodeBox().setSelectedItem("Test"));
		onEdt(() -> panel().getNodeBox().setSelectedItem("Disease"));
		Thread.sleep(500);
		waitForAnswer("{'Test': 'positive'}".replace('\'', '"'));
		onEdt(() -> window.getNetWindowCompilation().getReset().doClick());
		waitForAnswer("{}");
		assertBeliefInsideItsBounds("after the reset");
	}

	/** Gives a wrong background answer time to arrive, then looks at the findings of the answer. */
	private void assertStillWithoutFindings(String when) throws Exception {
		Thread.sleep(500);
		EdtTestSupport.settle();
		ActionResult shown = call(() -> panel().getShown());
		assertTrue(when + ": " + shown, shown.isOk() && shown.getData().getJSONObject("evidence").isEmpty());
	}

	/** The belief in Disease = yes is one of the probabilities between the bounds shown for it. */
	private void assertBeliefInsideItsBounds(String when) throws Exception {
		assertEquals(when, "Disease", call(() -> panel().getNodeBox().getSelectedItem()));
		double belief = call(() -> (double) ((TreeVariable) window.getNet().getNode("Disease")).getMarginalAt(0));
		JSONObject data = call(() -> panel().getShown()).getData();
		double lower = data.getJSONArray("lower").getDouble(0);
		double upper = data.getJSONArray("upper").getDouble(0);
		assertTrue(when + ": " + belief + " in [" + lower + ", " + upper + "]", belief >= lower && belief <= upper);
	}

	/**
	 * Likelihood evidence that is propagated is in the ranges as it is in the beliefs. It lives in an evidence node, which the
	 * copy behind the display needs, and which isn't offered as a node to choose (#3972).
	 */
	@Test
	public void likelihoodEvidenceIsInTheBounds() throws Exception {
		openAndCompile(saveNetwork(folder.getRoot(), true));
		waitForAnswer("{}");
		String before = call(() -> panel().getShown()).getData().getJSONArray("upper").toString();
		onEdt(() -> {
			((TreeVariable) window.getNet().getNode("Test")).addLikeliHood(new float[] { .9f, .01f });
			window.getController().propagate();
		});
		long deadline = System.currentTimeMillis() + WAIT_MS;
		String now = before;
		while (now.equals(before) && System.currentTimeMillis() < deadline) { // another thread calculates the ranges
			Thread.sleep(20);
			EdtTestSupport.settle();
			ActionResult shown = call(() -> panel().getShown());
			now = shown != null && shown.isOk() ? shown.getData().getJSONArray("upper").toString() : before;
		}
		assertBeliefInsideItsBounds("after the likelihood evidence");
		double belief = call(() -> (double) ((TreeVariable) window.getNet().getNode("Disease")).getMarginalAt(0));
		assertTrue("the belief is above the range without evidence: " + belief, belief > .021);
		assertEquals("Disease and Test", 2, (int) call(() -> panel().getNodeBox().getItemCount()));
	}

	/** A "not" finding (Ctrl + double-click) is refused with the reason, never read as a hard finding. */
	@Test
	public void aNotFindingIsRefusedByName() throws Exception {
		openAndCompile(saveNetwork(folder.getRoot(), true));
		waitForAnswer("{}");
		doubleClickState("Test", "positive", true);
		propagate();
		ActionResult refused = waitForAnswer(null);
		assertEquals("bounds_finding_not_hard", refused.getError().getCode());
		assertEquals(BoundsPanel.refusalText(refused, null), call(() -> panel().getMessage().getText()));
		assertEquals("no numbers for a refused question", 0, (int) call(() -> panel().getTable().getRowCount()));
	}

	/** The copy behind the display keeps a number, so its bounds are refused here as the action refuses them (#2803, part 6). */
	@Test
	public void aNumberIsRefusedByName() throws Exception {
		File file = saveNetwork(folder.getRoot(), true);
		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(file);
		ProbabilisticNode size = new ProbabilisticNode();
		size.setName("Size");
		size.appendState("?");
		size.getProbabilityFunction().addVariable(size);
		net.addNode(size);
		size.setNumericPart(NumericPart.numeric(NumericType.REAL,
				NumericParser.numeric("normal(3, 2)", NumericType.REAL, ParentTypes.of(Collections.emptyMap(), Collections.emptyMap())), Collections.<Double>emptyList(), 6));
		NumericTables.compute(net);
		new NetIO().save(file, net);

		openAndCompile(file);
		ActionResult refused = waitForAnswer(null);
		assertTrue(refused.toString(), refused.getError().getMessage().contains("Size"));
		java.util.ResourceBundle texts = unbbayes.util.ResourceController.newInstance()
				.getBundle(unbbayes.gui.resources.GuiResources.class.getName());
		// the window's own words, in its language: the action's sentence is only in English (#4031)
		String reason = java.text.MessageFormat.format(texts.getString("boundsRefused.number"), "Size");
		assertEquals(java.text.MessageFormat.format(texts.getString("boundsRefused"), reason),
				call(() -> panel().getMessage().getText()));
		assertEquals("no numbers for a refused question", 0, (int) call(() -> panel().getTable().getRowCount()));
	}

	/**
	 * A network saved without ranges (so with no side file) never shows the display, and never copies the network
	 * to look: a finding click costs nothing on a large network without ranges (review of #2821).
	 */
	@Test
	public void aNetworkWithoutRangesHidesTheDisplay() throws Exception {
		openAndCompile(saveNetwork(folder.getRoot(), false));
		doubleClickState("Test", "positive", false);
		Thread.sleep(500); // give a wrong background answer time to arrive
		EdtTestSupport.settle();
		assertFalse("hidden without ranges", call(() -> panel().isVisible()));
		assertNull(call(() -> panel().getShown()));
		assertEquals("no copy of a network without a side file", 0, (int) call(() -> panel().getCopies()));
	}

	/**
	 * Right after compiling, the evidence tree is in sight above the bounds, all rows of this small network included,
	 * and stays so after a finding, after clearing it and after editing and compiling again. The box used to take more
	 * than the whole column until the window was resized (#2937).
	 */
	@Test
	public void theEvidenceTreeStaysInSight() throws Exception {
		openAndCompile(saveNetwork(folder.getRoot(), true));
		waitForAnswer("{}");
		assertTreeInSight("after compiling", 6);
		doubleClickState("Test", "positive", false);
		propagate();
		waitForAnswer("{'Test': 'positive'}".replace('\'', '"'));
		assertTreeInSight("after a finding", 6);
		onEdt(() -> window.getNetWindowCompilation().getReset().doClick());
		waitForAnswer("{}");
		assertTreeInSight("after clearing the evidence", 6);
		onEdt(() -> window.getNetWindowCompilation().getEditMode().doClick());
		EdtTestSupport.settle();
		onEdt(() -> window.getNetWindowEdition().getBtnCompile().doClick());
		CompilationThread.t.join(30000);
		waitForAnswer("{}");
		assertTreeInSight("after compiling again", 6);
	}

	/**
	 * In a small window (1000 x 700) the longest messages, in English and in Portuguese, leave several rows of the tree
	 * and a row of the table in sight; what doesn't fit scrolls (#2937).
	 */
	@Test
	public void aLongMessageInASmallWindowLeavesTheTreeInSight() throws Exception {
		openAndCompile(saveNetwork(folder.getRoot(), true));
		waitForAnswer("{}");
		onEdt(() -> {
			frame.setSize(1000, 700);
			window.setBounds(0, 0, 1000, 700);
		});
		for (java.util.ListResourceBundle texts : new java.util.ListResourceBundle[] {
				new unbbayes.gui.resources.GuiResources(), new unbbayes.gui.resources.GuiResources_pt() }) {
			String longest = "";
			for (String key : texts.keySet()) {
				if (key.startsWith("boundsRefused.") && texts.getString(key).length() > longest.length()) {
					longest = texts.getString(key);
				}
			}
			String text = java.text.MessageFormat.format(texts.getString("boundsRefused"), longest);
			onEdt(() -> {
				panel().getMessage().setText(text);
				panel().revalidate();
			});
			EdtTestSupport.settle();
			assertTreeInSight("with \"" + text + "\"", 4);
			int rows = call(() -> panel().getTable().getVisibleRect().height / panel().getTable().getRowHeight());
			assertTrue("a row of the table is in sight, not " + rows, rows >= 1);
			assertEquals("the message shows its beginning", 0, (int) call(() -> panel().getMessage().getVisibleRect().y));
		}
	}

	/** The tree shows at least this many rows, and it and the bounds share the column without overlapping. */
	private void assertTreeInSight(String when, int rows) throws Exception {
		EdtTestSupport.settle();
		onEdt(() -> {
			int column = panel().getParent().getHeight();
			assertTrue(when + ": the bounds take " + panel().getHeight() + " px of " + column,
					panel().getY() >= 0 && panel().getHeight() <= column / 2);
			EvidenceTree tree = window.getEvidenceTree();
			Rectangle visible = tree.getVisibleRect();
			int shown = 0;
			for (int i = 0; i < tree.getRowCount(); i++) {
				if (visible.contains(tree.getRowBounds(i))) {
					shown++;
				}
			}
			assertTrue(when + ": " + shown + " rows of the evidence tree in sight, " + rows + " expected", shown >= rows);
		});
	}

	/** Paints the evidence side of the compiled pane (tree and bounds) with printAll, never a screen capture. */
	private void paint(File out) throws Exception {
		onEdt(() -> {
			JComponent left = (JComponent) panel().getParent();
			BufferedImage image = new BufferedImage(Math.max(1, left.getWidth()), Math.max(1, left.getHeight()),
					BufferedImage.TYPE_INT_RGB);
			java.awt.Graphics2D g = image.createGraphics();
			left.printAll(g);
			g.dispose();
			try {
				out.getParentFile().mkdirs();
				ImageIO.write(image, "png", out);
			} catch (java.io.IOException e) {
				throw new RuntimeException(e);
			}
		});
	}

	private static void onEdt(Runnable r) throws Exception {
		SwingUtilities.invokeAndWait(r);
	}

	private static <T> T call(Callable<T> c) throws Exception {
		AtomicReference<T> ret = new AtomicReference<T>();
		AtomicReference<Exception> thrown = new AtomicReference<Exception>();
		SwingUtilities.invokeAndWait(() -> {
			try {
				ret.set(c.call());
			} catch (Exception e) {
				thrown.set(e);
			}
		});
		if (thrown.get() != null) {
			throw thrown.get();
		}
		return ret.get();
	}
}
