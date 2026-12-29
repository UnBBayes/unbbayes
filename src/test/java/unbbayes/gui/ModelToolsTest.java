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

	private void enter(Component to) {
		to.dispatchEvent(new java.awt.event.KeyEvent(to, java.awt.event.KeyEvent.KEY_PRESSED, System.currentTimeMillis(), 0,
				java.awt.event.KeyEvent.VK_ENTER, '\n'));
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
				press(GraphAction.CREATE_DECISION_NODE, 1);
				java.awt.Rectangle seen = window.getGraphPane().getVisibleRect();
				enter(window.getGraphPane());
				java.awt.geom.Point2D at = window.getSingleEntityNetwork().getNodeAt(before).getPosition();
				assertEquals("at zoom " + zoom, seen.getCenterX() / zoom, at.getX(), 1);
				assertEquals("at zoom " + zoom, seen.getCenterY() / zoom, at.getY(), 1);
			});
			check(GraphAction.NONE, i + 1);
		}
		EdtTestSupport.runOnEdt(() -> {
			press(GraphAction.CREATE_UTILITY_NODE, 2);
			enter(window.getGraphPane());
			enter(window.getGraphPane());
			java.awt.geom.Point2D one = window.getSingleEntityNetwork().getNodeAt(2).getPosition();
			java.awt.geom.Point2D other = window.getSingleEntityNetwork().getNodeAt(3).getPosition();
			assertFalse("not on top of each other", one.equals(other));
			window.getGraphPane().getUndoManager().undo();
			assertEquals("one step each", 3, window.getSingleEntityNetwork().getNodeCount());
		});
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
				assertEquals("ready to type", network.getNodeAt(which).getName(), window.getTxtName().getSelectedText());
				window.getTxtName().setText(names[which][0]);
				enter(window.getTxtName());
				assertEquals(names[which][1], network.getNodeAt(which).getName());
				assertEquals(names[which][0], network.getNodeAt(which).getDescription());
				assertFalse("now it has a name of its own", window.getController().nameNewNode(network.getNodeAt(which), "Other?"));
			});
		}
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
		open("new", new FlatLightLaf(),
				(ProbabilisticNetwork) new NetIO().load(new File(getClass().getResource("/testCases/asia.net").toURI())));
		EdtTestSupport.runOnEdt(() -> {
			press(GraphAction.CREATE_PROBABILISTIC_NODE, 2);
			assertTrue(window.getController().compileNetwork());
			window.changeToPNCompilationPane();
		});
		check(GraphAction.NONE, 8);
		EdtTestSupport.runOnEdt(() -> {
			assertFalse(window.getNetWindowEdition().hasCanvas(window.getJspGraph()));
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
