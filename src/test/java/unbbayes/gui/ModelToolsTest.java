package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeFalse;

import java.awt.Component;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Locale;

import javax.imageio.ImageIO;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.LookAndFeel;
import javax.swing.UIManager;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;

import unbbayes.controller.MainController;
import unbbayes.io.NetIO;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.ProbabilisticNetwork;

/** The tools with words above the canvas in the new window of Core 5.0 (#2985). */
public class ModelToolsTest {

	private UnBBayesFrame frame;
	private NetworkWindow window;
	private String styleBefore;
	private LookAndFeel lookBefore;

	@Before
	public void setUp() {
		assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		styleBefore = System.getProperty(WindowStyle.PROPERTY);
		lookBefore = UIManager.getLookAndFeel();
	}

	@After
	public void tearDown() throws Throwable {
		if (GraphicsEnvironment.isHeadless()) {
			return;
		}
		if (styleBefore == null) {
			System.clearProperty(WindowStyle.PROPERTY);
		} else {
			System.setProperty(WindowStyle.PROPERTY, styleBefore);
		}
		close();
		EdtTestSupport.runOnEdt(() -> {
			FlatLaf.setGlobalExtraDefaults(null);
			UIManager.setLookAndFeel(lookBefore);
		});
	}

	private void close() throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			if (frame != null) {
				frame.dispose();
			}
		});
		EdtTestSupport.settle();
	}

	private void open(String style, FlatLaf look, ProbabilisticNetwork network) throws Throwable {
		System.setProperty(WindowStyle.PROPERTY, style);
		EdtTestSupport.runOnEdt(() -> {
			FlatLaf.setGlobalExtraDefaults(Theme.uiOverrides(look.isDark(), WindowStyle.current()));
			UIManager.setLookAndFeel(look);
			frame = new MainController().getScreen();
			frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
			window = new NetworkWindow(network);
			frame.addWindow(window);
			window.setVisible(true);
			frame.validate();
		});
		EdtTestSupport.settle();
		EdtTestSupport.settle();
	}

	private static ProbabilisticNetwork empty() {
		return new ProbabilisticNetwork(Locale.getDefault().getLanguage().equals("pt") ? "Nova rede" : "New network");
	}

	private void click(Component to, int x, int y) {
		for (int id : new int[] {MouseEvent.MOUSE_PRESSED, MouseEvent.MOUSE_RELEASED, MouseEvent.MOUSE_CLICKED}) {
			to.dispatchEvent(new MouseEvent(to, id, System.currentTimeMillis(),
					id == MouseEvent.MOUSE_PRESSED ? java.awt.event.InputEvent.BUTTON1_DOWN_MASK : 0, x, y, 1, false, MouseEvent.BUTTON1));
		}
	}

	private boolean isPortuguese() {
		return Locale.getDefault().getLanguage().equals("pt");
	}

	private WordTool tool(GraphAction action) {
		for (Component each : window.getNetWindowEdition().getModelTools().getComponents()) {
			if (action.name().equals(each.getName())) {
				return (WordTool) each;
			}
		}
		throw new AssertionError(action);
	}

	private WordTool chosen() {
		for (Component each : window.getNetWindowEdition().getModelTools().getComponents()) {
			if (each instanceof WordTool && ((WordTool) each).isSelected()) {
				return (WordTool) each;
			}
		}
		return null;
	}

	private void press(GraphAction action, int clicks) {
		for (int i = 1; i <= clicks; i++) {
			tool(action).doClick(0);
			tool(action).dispatchEvent(new MouseEvent(tool(action), MouseEvent.MOUSE_CLICKED, System.currentTimeMillis(), 0, 5, 5, i, false,
					MouseEvent.BUTTON1));
		}
	}

	private void check(GraphAction action, int nodes) throws Throwable {
		EdtTestSupport.settle();
		EdtTestSupport.settle();
		EdtTestSupport.runOnEdt(() -> {
			assertEquals(action, window.getGraphPane().getAction());
			assertEquals(tool(action), chosen());
			assertEquals(nodes, window.getSingleEntityNetwork().getNodeCount());
		});
	}

	@Test
	public void aToolIsPutDownAfterOneNode() throws Throwable {
		open("new", new FlatLightLaf(), empty());
		check(GraphAction.NONE, 0);
		GraphAction[] all = {GraphAction.CREATE_PROBABILISTIC_NODE, GraphAction.CREATE_DECISION_NODE, GraphAction.CREATE_UTILITY_NODE};
		for (int i = 0; i < all.length; i++) {
			GraphAction action = all[i];
			int x = 100 + 150 * i;
			EdtTestSupport.runOnEdt(() -> press(action, 1));
			check(action, i);
			EdtTestSupport.runOnEdt(() -> click(window.getGraphPane(), x, 100));
			check(GraphAction.NONE, i + 1);
			EdtTestSupport.runOnEdt(() -> assertEquals("the new node is selected",
					window.getSingleEntityNetwork().getNodeAt(window.getSingleEntityNetwork().getNodeCount() - 1),
					window.getGraphPane().getSelected()));
		}
	}

	@Test
	public void aDoubleClickKeepsATool() throws Throwable {
		open("new", new FlatLightLaf(), empty());
		EdtTestSupport.runOnEdt(() -> press(GraphAction.CREATE_PROBABILISTIC_NODE, 2));
		for (int i = 0; i < 3; i++) {
			int x = 100 + 150 * i;
			check(GraphAction.CREATE_PROBABILISTIC_NODE, i);
			EdtTestSupport.runOnEdt(() -> click(window.getGraphPane(), x, 100));
		}
		EdtTestSupport.runOnEdt(() -> window.getGraphPane().update());
		check(GraphAction.CREATE_PROBABILISTIC_NODE, 3);
		EdtTestSupport.runOnEdt(() -> press(GraphAction.NONE, 1));
		check(GraphAction.NONE, 3);
	}

	/** The text field of the node's panel that has this name. */
	private javax.swing.JTextField field(String name) {
		javax.swing.JTextField found = field(window, name);
		assertNotNull(name, found);
		return found;
	}

	private static javax.swing.JTextField field(java.awt.Container in, String name) {
		for (Component part : in.getComponents()) {
			if (part instanceof javax.swing.JTextField && name.equals(part.getName())) {
				return (javax.swing.JTextField) part;
			}
			javax.swing.JTextField found = part instanceof java.awt.Container ? field((java.awt.Container) part, name) : null;
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	private void enter(Component to) {
		key(to, java.awt.event.KeyEvent.VK_ENTER, '\n');
	}

	private void key(Component to, int code, char letter) {
		for (int id : new int[] {java.awt.event.KeyEvent.KEY_PRESSED, java.awt.event.KeyEvent.KEY_RELEASED}) {
			to.dispatchEvent(new java.awt.event.KeyEvent(to, id, System.currentTimeMillis(), 0, code, letter));
		}
	}

	/** What Space does on the tool. Not with key events: the tool asks for the focus, and Java holds the second one back until it comes. */
	private void space(GraphAction action) {
		WordTool tool = tool(action);
		for (boolean released : new boolean[] {false, true}) {
			Object what = tool.getInputMap(javax.swing.JComponent.WHEN_FOCUSED)
					.get(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_SPACE, 0, released));
			tool.getActionMap().get(what).actionPerformed(
					new java.awt.event.ActionEvent(tool, java.awt.event.ActionEvent.ACTION_PERFORMED, null));
		}
	}

	/** Design review of #4460: as a double-click. */
	@Test
	public void spaceOnTheChosenToolKeepsIt() throws Throwable {
		open("new", new FlatLightLaf(), empty());
		EdtTestSupport.runOnEdt(() -> {
			space(GraphAction.CREATE_PROBABILISTIC_NODE);
			assertEquals(GraphAction.CREATE_PROBABILISTIC_NODE, window.getGraphPane().getAction());
			click(window.getGraphPane(), 100, 100);
		});
		check(GraphAction.NONE, 1);
		EdtTestSupport.runOnEdt(() -> {
			space(GraphAction.CREATE_DECISION_NODE);
			space(GraphAction.CREATE_DECISION_NODE);
			click(window.getGraphPane(), 250, 100);
		});
		check(GraphAction.CREATE_DECISION_NODE, 2);
		EdtTestSupport.runOnEdt(() -> {
			space(GraphAction.CREATE_UTILITY_NODE); // another tool isn't kept
			click(window.getGraphPane(), 400, 100);
		});
		check(GraphAction.NONE, 3);
	}

	/** Design review of #4460. */
	@Test
	public void escapePutsAToolDown() throws Throwable {
		open("new", new FlatLightLaf(), empty());
		for (GraphAction action : new GraphAction[] {GraphAction.CREATE_PROBABILISTIC_NODE, GraphAction.CREATE_EDGE}) {
			for (int clicks = 1; clicks <= 2; clicks++) { // chosen, and kept
				for (boolean onTheCanvas : new boolean[] {true, false}) {
					int times = clicks;
					EdtTestSupport.runOnEdt(() -> press(action, times));
					check(action, 0);
					EdtTestSupport.runOnEdt(() -> key(onTheCanvas ? window.getGraphPane() : tool(action),
							java.awt.event.KeyEvent.VK_ESCAPE, (char) 27));
					check(GraphAction.NONE, 0);
				}
			}
		}
	}

	/** Without this, the rest of the drag would move the node. */
	@Test
	public void escapeWaitsWhileAnArcIsDrawn() throws Throwable {
		open("new", new FlatLightLaf(), empty());
		for (int i = 0; i < 2; i++) {
			int x = 100 + 250 * i;
			EdtTestSupport.runOnEdt(() -> {
				press(GraphAction.CREATE_PROBABILISTIC_NODE, 1);
				click(window.getGraphPane(), x, 150);
			});
			check(GraphAction.NONE, i + 1);
		}
		EdtTestSupport.runOnEdt(() -> {
			press(GraphAction.CREATE_EDGE, 1);
			unbbayes.draw.UShape from = window.getGraphPane().getNodeUShape(window.getSingleEntityNetwork().getNodeAt(0));
			java.awt.geom.Point2D before = window.getSingleEntityNetwork().getNodeAt(0).getPosition();
			double x = before.getX();
			mouse(from, MouseEvent.MOUSE_PRESSED, 0);
			mouse(from, MouseEvent.MOUSE_DRAGGED, 120);
			key(window.getGraphPane(), java.awt.event.KeyEvent.VK_ESCAPE, (char) 27);
			assertEquals(GraphAction.CREATE_EDGE, window.getGraphPane().getAction());
			mouse(from, MouseEvent.MOUSE_DRAGGED, 250);
			mouse(from, MouseEvent.MOUSE_RELEASED, 250);
			assertEquals("the node didn't move", x, window.getSingleEntityNetwork().getNodeAt(0).getPosition().getX(), 0);
			assertEquals(1, window.getSingleEntityNetwork().getEdges().size());
		});
		check(GraphAction.NONE, 2);
	}

	private void mouse(Component to, int id, int right) {
		to.dispatchEvent(new MouseEvent(to, id, System.currentTimeMillis(),
				id == MouseEvent.MOUSE_RELEASED ? 0 : java.awt.event.InputEvent.BUTTON1_DOWN_MASK, to.getWidth() / 2 + right,
				to.getHeight() / 2, 1, false, MouseEvent.BUTTON1));
	}

	@Test
	public void theTooltipsSayThatAToolCanBeKept() throws Throwable {
		open("new", new FlatLightLaf(), empty());
		EdtTestSupport.runOnEdt(() -> {
			String several = isPortuguese() ? "Clique duas vezes aqui" : "Double-click here";
			for (GraphAction action : new GraphAction[] {GraphAction.CREATE_PROBABILISTIC_NODE, GraphAction.CREATE_DECISION_NODE,
					GraphAction.CREATE_UTILITY_NODE, GraphAction.CREATE_EDGE}) {
				assertTrue(action.name(), tool(action).getToolTipText().contains(several));
			}
			assertEquals(null, tool(GraphAction.NONE).getToolTipText());
		});
	}

	/** Design review of #4395. */
	@Test
	public void enterOnTheCanvasAddsANodeInTheMiddle() throws Throwable {
		open("new", new FlatLightLaf(), empty());
		EdtTestSupport.runOnEdt(() -> enter(window.getGraphPane()));
		check(GraphAction.NONE, 0);
		double[] zooms = {1, 2};
		for (int i = 0; i < zooms.length; i++) {
			double zoom = zooms[i];
			int before = i;
			EdtTestSupport.runOnEdt(() -> {
				window.getGraphPane().setZoom(zoom);
				// out of the middle, which stays where it is now that the table takes no height from the canvas (#2987)
				for (int node = 0; node < before; node++) {
					window.getSingleEntityNetwork().getNodeAt(node).setPosition(40, 40);
				}
				press(GraphAction.CREATE_DECISION_NODE, 1);
				java.awt.Rectangle seen = window.getGraphPane().getVisibleRect();
				enter(window.getGraphPane());
				isAround(window.getSingleEntityNetwork().getNodeAt(before), seen.getCenterX() / zoom, seen.getCenterY() / zoom);
			});
			check(GraphAction.NONE, i + 1);
		}
		EdtTestSupport.runOnEdt(() -> {
			press(GraphAction.CREATE_UTILITY_NODE, 2);
			enter(window.getGraphPane());
		});
		check(GraphAction.CREATE_UTILITY_NODE, 3); // the canvas has told the node its place by now
		EdtTestSupport.runOnEdt(() -> {
			java.awt.Rectangle seen = window.getGraphPane().getVisibleRect();
			enter(window.getGraphPane());
			unbbayes.prs.Node added = window.getSingleEntityNetwork().getNodeAt(3);
			double aside = added.getPosition().getX() + added.getWidth() / 2 - seen.getCenterX() / 2;
			isAround(added, seen.getCenterX() / 2 + aside, seen.getCenterY() / 2 + aside);
			assertTrue("one or two steps aside: " + aside, Math.abs(aside - 20) <= 1 || Math.abs(aside - 40) <= 1); // two, if the canvas changed its size meanwhile
			for (int i = 0; i < 3; i++) {
				java.awt.geom.Point2D other = window.getSingleEntityNetwork().getNodeAt(i).getPosition();
				assertTrue("not on top of " + i, other.distance(added.getPosition()) >= 10);
			}
			window.getGraphPane().getUndoManager().undo();
			assertEquals("one step each", 3, window.getSingleEntityNetwork().getNodeCount());
		});
	}

	private static void isAround(unbbayes.prs.Node node, double x, double y) {
		assertEquals(x, node.getPosition().getX() + node.getWidth() / 2, 1);
		assertEquals(y, node.getPosition().getY() + node.getHeight() / 2, 1);
	}

	/** The first node jumped by half its size, because the card that goes away draws the canvas again. */
	@Test
	public void everyNodeIsAroundItsClick() throws Throwable {
		open("new", new FlatLightLaf(), empty());
		for (int i = 0; i < 2; i++) {
			int x = 200 + 250 * i;
			EdtTestSupport.runOnEdt(() -> {
				press(GraphAction.CREATE_PROBABILISTIC_NODE, 1);
				click(window.getGraphPane(), x, 150);
			});
			check(GraphAction.NONE, i + 1);
			int which = i;
			EdtTestSupport.runOnEdt(() -> isAround(window.getSingleEntityNetwork().getNodeAt(which), x, 150));
		}
	}

	/** Design review of #4395: as chance nodes. */
	@Test
	public void decisionsAndUtilitiesTakeAFullNameToo() throws Throwable {
		ProbabilisticNetwork network = empty();
		open("new", new FlatLightLaf(), network);
		GraphAction[] all = {GraphAction.CREATE_DECISION_NODE, GraphAction.CREATE_UTILITY_NODE};
		String[][] names = {{"Drill?", "Drill"}, {"Profit, in dollars", "Profit_in_dollars"}};
		for (int i = 0; i < all.length; i++) {
			int which = i;
			EdtTestSupport.runOnEdt(() -> {
				press(all[which], 1);
				click(window.getGraphPane(), 100 + 200 * which, 100);
			});
			check(GraphAction.NONE, i + 1);
			EdtTestSupport.runOnEdt(() -> {
				assertEquals("ready to type", unbbayes.draw.NamesPreference.fullNameOf(network.getNodeAt(which)),
						field("nodeName").getSelectedText());
				field("nodeName").setText(names[which][0]);
				field("nodeName").postActionEvent();
				assertEquals(names[which][1], network.getNodeAt(which).getName());
				assertEquals(names[which][0], network.getNodeAt(which).getDescription());
				assertFalse("now it has a name of its own", window.getController().nameNewNode(network.getNodeAt(which), "Other?"));
			});
		}
	}

	/** Review of #4460: a script or a saved case may use these short names. */
	@Test
	public void nodesFromAFileKeepTheirShortNames() throws Throwable {
		ProbabilisticNetwork network = empty();
		unbbayes.prs.Node[] nodes = {new unbbayes.prs.bn.ProbabilisticNode(), new unbbayes.prs.id.DecisionNode(),
				new unbbayes.prs.id.UtilityNode()};
		String[] names = {"C1", "D2", "U3"};
		for (int i = 0; i < nodes.length; i++) {
			nodes[i].setName(names[i]);
			nodes[i].setDescription(names[i]);
			network.addNode(nodes[i]);
		}
		open("new", new FlatLightLaf(), network);
		EdtTestSupport.runOnEdt(() -> {
			for (int i = 0; i < nodes.length; i++) {
				assertFalse(names[i], window.getController().nameNewNode(nodes[i], "Rain?"));
				assertEquals(names[i], nodes[i].getName());
				assertEquals(names[i], nodes[i].getDescription());
			}
		});
	}

	/** Review of #4460: with no tool to put down, Esc goes on to the window. */
	@Test
	public void escapeWithoutAToolDoesWhatItDid() throws Throwable {
		open("new", new FlatLightLaf(), empty());
		int[] heard = new int[1];
		EdtTestSupport.runOnEdt(() -> {
			window.getInputMap(javax.swing.JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT)
					.put(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ESCAPE, 0), "heard");
			window.getActionMap().put("heard", new javax.swing.AbstractAction() {
				private static final long serialVersionUID = 1L;

				@Override
				public void actionPerformed(java.awt.event.ActionEvent e) {
					heard[0]++;
				}
			});
			for (Component from : new Component[] {window.getGraphPane(), tool(GraphAction.CREATE_PROBABILISTIC_NODE)}) {
				heard[0] = 0;
				press(GraphAction.CREATE_PROBABILISTIC_NODE, 1);
				key(from, java.awt.event.KeyEvent.VK_ESCAPE, (char) 27);
				assertEquals("the tool took it", 0, heard[0]);
				key(from, java.awt.event.KeyEvent.VK_ESCAPE, (char) 27);
				assertEquals("nothing to put down", 1, heard[0]);
			}
		});
	}

	@Test
	public void aNewNetworkIsCalledSo() throws Throwable {
		for (String style : new String[] {"new", "classic"}) {
			open(style, new FlatLightLaf(), empty());
			EdtTestSupport.runOnEdt(() -> frame.getController().newPN());
			EdtTestSupport.settle();
			EdtTestSupport.runOnEdt(() -> {
				String name = ((NetworkWindow) frame.getSelectedWindow()).getSingleEntityNetwork().getName();
				assertEquals(style.equals("new") ? isPortuguese() ? "Nova rede" : "New network" : isPortuguese() ? "Nova BN" : "New BN", name);
			});
			close();
		}
	}

	@Test
	public void theyComeBackFromTheBeliefs() throws Throwable {
		comeBackFromTheBeliefs(false);
	}

	/** With the cards of #2989, the canvas of <i>Model</i> stays where it is. */
	@Test
	public void theyComeBackFromTheCards() throws Throwable {
		comeBackFromTheBeliefs(true);
	}

	/** @param cards false for an algorithm without cards, whose compiled network shows on the canvas of <i>Model</i> */
	private void comeBackFromTheBeliefs(boolean cards) throws Throwable {
		open("new", new FlatLightLaf(),
				(ProbabilisticNetwork) new NetIO().load(new File(getClass().getResource("/testCases/asia.net").toURI())));
		EdtTestSupport.runOnEdt(() -> {
			press(GraphAction.CREATE_PROBABILISTIC_NODE, 2);
			if (!cards) {
				window.getController().setInferenceAlgorithm(new unbbayes.prs.bn.JunctionTreeAlgorithm() {
					@Override
					public boolean takesNewProbabilities() {
						return true; // so it has no cards
					}
				});
			}
			assertTrue(window.getController().compileNetwork());
			window.changeToPNCompilationPane();
		});
		check(GraphAction.NONE, 8);
		EdtTestSupport.runOnEdt(() -> {
			assertEquals(cards, window.getBeliefs().isOpen());
			if (cards) {
				assertTrue(window.getNetWindowEdition().hasCanvas(window.getJspGraph()));
			} else {
				assertFalse(window.getNetWindowEdition().hasCanvas(window.getJspGraph()));
			}
			window.changeToPNEditionPane();
			assertTrue(window.getNetWindowEdition().hasCanvas(window.getJspGraph()));
		});
		check(GraphAction.NONE, 8);
	}

	@Test
	public void theyFollowTheButtonsOfToday() throws Throwable {
		open("new", new FlatLightLaf(), empty());
		EdtTestSupport.runOnEdt(() -> {
			unbbayes.gui.util.SplitToggleButton types = window.getNetWindowEdition().getTbEdition().getBtnAddPluginButton();
			assertEquals("only with plug-in nodes", types.getMenu().getComponentCount() > 0, tool(GraphAction.ADD_PLUGIN_NODE).isVisible());
			assertTrue(tool(GraphAction.ADD_PLUGIN_NODE).isEnabled());
			window.getNetWindowEdition().getTbEdition().getBtnAddEdge().setVisible(false); // as Naive Bayes does
			window.getNetWindowEdition().setEditingEnabled(false); // while the network compiles
			assertFalse(tool(GraphAction.CREATE_PROBABILISTIC_NODE).isEnabled());
			window.getNetWindowEdition().setEditingEnabled(true);
			assertTrue(tool(GraphAction.CREATE_PROBABILISTIC_NODE).isEnabled());
			window.getNetWindowEdition().getTbEdition().getBtnAddDecisionNode().doClick();
		});
		check(GraphAction.CREATE_DECISION_NODE, 0);
		EdtTestSupport.runOnEdt(() -> assertFalse(tool(GraphAction.CREATE_EDGE).isVisible()));
	}

	@Test
	public void theClassicWindowDoesNotChange() throws Throwable {
		open("classic", new FlatLightLaf(), empty());
		EdtTestSupport.runOnEdt(() -> {
			PNEditionPane pane = window.getNetWindowEdition();
			assertEquals(null, pane.getModelTools());
			assertEquals(window.getJspGraph(), pane.getCenterPanel().getBottomComponent());
			assertTrue("in the tool bar", javax.swing.SwingUtilities.isDescendingFrom(pane.getTbEdition(), pane));
			pane.getTbEdition().getBtnAddProbabilisticNode().doClick();
			click(window.getGraphPane(), 100, 100);
			assertEquals("the tool stays", GraphAction.CREATE_PROBABILISTIC_NODE, window.getGraphPane().getAction());
		});
	}

	/** Not a check: pictures for the pull request. */
	@Test
	public void pictures() throws Throwable {
		for (FlatLaf look : new FlatLaf[] {new FlatLightLaf(), new FlatDarkLaf()}) {
			open("new", look, empty());
			String end = (look.isDark() ? "-dark-" : "-light-") + Locale.getDefault().getLanguage();
			EdtTestSupport.runOnEdt(() -> frame.setSize(1280, 800));
			EdtTestSupport.settle();
			EdtTestSupport.runOnEdt(() -> {
				window.setSize(frame.getContentPane().getSize());
				frame.validate();
				picture("tools" + end);
			});
			close();
		}
	}

	private void picture(String name) throws Exception {
		BufferedImage image = new BufferedImage(frame.getContentPane().getWidth() * 2, frame.getContentPane().getHeight() * 2,
				BufferedImage.TYPE_INT_RGB);
		Graphics2D g = image.createGraphics();
		g.scale(2, 2);
		frame.getContentPane().printAll(g);
		g.dispose();
		File pictures = new File("target/screenshots");
		pictures.mkdirs();
		ImageIO.write(image, "png", new File(pictures, name + ".png"));
	}
}
