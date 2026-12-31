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
import java.awt.event.KeyEvent;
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
import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.ProbabilisticNetwork;

/** A network without nodes says how to start in the new window of Core 5.0, and the first node is ready to be named (#2985). */
public class FirstNodeTest {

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

	private JComponent card() {
		return ((CanvasScrollPane) window.getJspGraph()).getMiddle();
	}

	private static JButton button(java.awt.Container in, String name) {
		for (Component each : in.getComponents()) {
			if (each instanceof JButton && name.equals(each.getName())) {
				return (JButton) each;
			}
			JButton inside = each instanceof java.awt.Container ? button((java.awt.Container) each, name) : null;
			if (inside != null) {
				return inside;
			}
		}
		return null;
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

	private void addTheFirstNode() throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			button(card(), "firstNodeAdd").doClick();
			click(card(), 8, 8); // "click here"
		});
		EdtTestSupport.settle();
		EdtTestSupport.settle();
	}

	@Test
	public void theCardMakesTheToolReadyAndGoesAwayWithTheFirstNode() throws Throwable {
		ProbabilisticNetwork network = empty();
		open("new", new FlatLightLaf(), network);
		int[] at = new int[2];
		EdtTestSupport.runOnEdt(() -> {
			assertTrue(card().isVisible());
			assertFalse("nothing to scroll to", window.getJspGraph().getVerticalScrollBar().isVisible()
					|| window.getJspGraph().getHorizontalScrollBar().isVisible());
			assertFalse("no beliefs to see", window.getNetWindowEdition().getBtnCompile().isEnabled());
			java.awt.Point corner = javax.swing.SwingUtilities.convertPoint(card(), 8, 8, window.getGraphPane());
			at[0] = corner.x;
			at[1] = corner.y;
			click(card(), 8, 8);
			assertEquals("no tool is chosen yet", 0, network.getNodeCount());
		});
		addTheFirstNode();
		EdtTestSupport.runOnEdt(() -> {
			assertNull(card());
			assertTrue(window.getNetWindowEdition().getBtnCompile().isEnabled());
			assertEquals(1, network.getNodeCount());
			ProbabilisticNode node = (ProbabilisticNode) network.getNodeAt(0);
			assertEquals("its middle is where the card was clicked", at[0] + "," + at[1],
					(int) node.getPosition().getX() + node.getWidth() / 2 + "," + ((int) node.getPosition().getY() + node.getHeight() / 2));
			assertEquals(isPortuguese() ? "No_1 N\u00f3 1 sim n\u00e3o" : "Node_1 Node 1 yes no",
					node.getName() + " " + node.getDescription() + " " + node.getStateAt(0) + " " + node.getStateAt(1));
			PotentialTable table = (PotentialTable) node.getProbabilityFunction();
			assertEquals(2, table.tableSize());
			assertEquals(0.5, table.getValue(0), 0);
			assertEquals(0.5, table.getValue(1), 0);
			assertEquals("ready to type", node.getDescription(), field("nodeName").getSelectedText());
			window.getGraphPane().getUndoManager().undo();
		});
		EdtTestSupport.settle();
		EdtTestSupport.settle();
		EdtTestSupport.runOnEdt(() -> {
			assertEquals(0, network.getNodeCount());
			assertNotNull("empty again", card());
			assertFalse(window.getNetWindowEdition().getBtnCompile().isEnabled());
		});
	}

	@Test
	public void theNameThatIsTypedReplacesBothNames() throws Throwable {
		ProbabilisticNetwork network = empty();
		open("new", new FlatLightLaf(), network);
		addTheFirstNode();
		EdtTestSupport.runOnEdt(() -> {
			window.getController().setNodeName(network.getNodeAt(0), "Rain");
			assertEquals("Rain", network.getNodeAt(0).getDescription());
			window.getNetWindowEdition().getTbEdition().getBtnAddProbabilisticNode().doClick();
			click(window.getGraphPane(), 300, 200);
			assertEquals("the first number that is free", isPortuguese() ? "No_1" : "Node_1", network.getNodeAt(1).getName());
			network.getNodeAt(1).setDescription("Will it rain?");
			window.getController().setNodeName(network.getNodeAt(1), "Forecast");
			assertEquals("a name of the user's own stays", "Will it rain?", network.getNodeAt(1).getDescription());
		});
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

	/** Types into the panel's name field, then Enter. */
	private void type(String name) {
		javax.swing.JTextField field = field("nodeName");
		field.setText(name);
		field.postActionEvent();
	}

	private static String names(Node node) {
		return node.getName() + " | " + node.getDescription();
	}

	/** Review of #4395: the name field takes only short names, and the card says <i>Rain?</i>. */
	@Test
	public void theCardsOwnExampleCanBeTyped() throws Throwable {
		ProbabilisticNetwork network = empty();
		open("new", new FlatLightLaf(), network);
		String card = java.util.ResourceBundle.getBundle("unbbayes.gui.resources.GuiResources").getString("firstNodeText");
		String example = card.substring(card.indexOf("<b>") + 3, card.indexOf("</b>"));
		assertEquals(isPortuguese() ? "Chuva?" : "Rain?", example);
		String made = example.replace("?", "");
		addTheFirstNode();
		EdtTestSupport.runOnEdt(() -> {
			Node node = network.getNodeAt(0);
			String first = names(node);
			type(example);
			assertEquals(made + " | " + example, names(node));
			assertEquals(node, network.getNode(made));
			assertEquals("the fields show both names", made + " | " + example,
					field("nodeShortName").getText() + " | " + field("nodeName").getText());
			window.getGraphPane().getUndoManager().undo();
			assertEquals("one step", first, names(network.getNodeAt(0)));
			window.getGraphPane().getUndoManager().redo();
			assertEquals(made + " | " + example, names(network.getNodeAt(0)));
		});
	}

	@Test
	public void theExampleCanBeTypedOnTheCanvasToo() throws Throwable {
		ProbabilisticNetwork network = empty();
		open("new", new FlatLightLaf(), network);
		addTheFirstNode();
		EdtTestSupport.runOnEdt(() -> {
			unbbayes.draw.UShape shape = window.getGraphPane().getNodeUShape(network.getNodeAt(0));
			shape.createTextBox();
			for (Component each : shape.getComponents()) {
				if (each instanceof javax.swing.JTextField) {
					((javax.swing.JTextField) each).setText("Rain?");
				}
			}
			shape.removeTextBox();
			assertEquals("Rain | Rain?", names(network.getNodeAt(0)));
		});
	}

	@Test
	public void aShortNameIsMadeFromTheTypedOne() throws Throwable {
		ProbabilisticNetwork network = empty();
		open("new", new FlatLightLaf(), network);
		EdtTestSupport.runOnEdt(() -> {
			unbbayes.controller.NetworkController controller = window.getController();
			String[][] cases = {{"Rain?", "Rain"}, {"Rain!", "Rain_2"}, {" Will it rain today? ", "Will_it_rain_today"},
					{"Est\u00e1 chovendo?", "Esta_chovendo"},
					{"Stra\u00dfe?", "Strasse"}, {"\u0141\u00f3d\u017a, \u00d8l", "Lodz_Ol"}};
			for (String[] each : cases) {
				Node node = controller.insertChanceNode(50, 50);
				assertTrue(controller.nameNewNode(node, each[0]));
				assertEquals(each[1] + " | " + each[0].trim(), names(node));
				assertFalse("it has a name of its own now", controller.nameNewNode(node, "Snow?"));
			}
			Node node = controller.insertChanceNode(50, 50);
			String first = names(node);
			for (String typed : new String[] {"  ", "", "Snow"}) { // the last one is a short name already
				assertFalse(typed, controller.nameNewNode(node, typed));
				assertEquals(first, names(node));
			}
		});
	}

	/** Design review of #4395: nothing to make a short name from, so that stays, and the file keeps both. */
	@Test
	public void aNameWithoutLatinLettersIsAFullNameToo() throws Throwable {
		ProbabilisticNetwork network = empty();
		open("new", new FlatLightLaf(), network);
		String[] typed = {"\u0414\u043e\u0436\u0434\u044c?", "\u96e8", "???", "\u96e8 2"};
		addTheFirstNode();
		EdtTestSupport.runOnEdt(() -> {
			type(typed[0]);
			assertEquals(typed[0], field("nodeName").getText());
			for (int i = 1; i < typed.length; i++) {
				assertTrue(window.getController().nameNewNode(window.getController().insertChanceNode(50, 50 * i), typed[i]));
			}
		});
		File file = File.createTempFile("names", ".net");
		try {
			new NetIO().save(file, network);
			ProbabilisticNetwork opened = (ProbabilisticNetwork) new NetIO().load(file);
			for (int i = 0; i < typed.length; i++) {
				String both = (isPortuguese() ? "No_" : "Node_") + (i + 1) + " | " + typed[i];
				assertEquals(both, names(network.getNodeAt(i)));
				assertEquals("in the file", both, names(opened.getNode(network.getNodeAt(i).getName())));
			}
		} finally {
			file.delete();
		}
	}

	/** Review of #4395: the canvas kept the room of a node that was deleted. */
	@Test
	public void anEmptyCanvasHasNoScrollBarsAfterItsNodesAreDeleted() throws Throwable {
		open("new", new FlatLightLaf(), empty());
		EdtTestSupport.runOnEdt(() -> {
			frame.setSize(1200, 800);
			frame.validate();
		});
		Thread.sleep(700); // a window that opens fits its canvas until its size has stayed the same for a moment
		EdtTestSupport.settle();
		EdtTestSupport.runOnEdt(() -> {
			button(card(), "firstNodeAdd").doClick();
			click(window.getGraphPane(), 200, window.getGraphPane().getHeight() - 10); // lower than the smaller window reaches
		});
		EdtTestSupport.settle();
		EdtTestSupport.settle();
		EdtTestSupport.runOnEdt(() -> {
			window.getGraphPane().selectAllNodes();
			window.getGraphPane().deleteSelection();
		});
		EdtTestSupport.settle();
		EdtTestSupport.settle();
		EdtTestSupport.runOnEdt(() -> {
			assertNotNull(card());
			frame.setSize(900, 600);
			frame.validate();
		});
		EdtTestSupport.settle();
		EdtTestSupport.settle();
		EdtTestSupport.runOnEdt(() -> {
			assertFalse(window.getJspGraph().getVerticalScrollBar().isVisible());
			assertFalse(window.getJspGraph().getHorizontalScrollBar().isVisible());
			window.getGraphPane().getUndoManager().undo();
		});
		EdtTestSupport.settle();
		EdtTestSupport.settle();
		EdtTestSupport.runOnEdt(() -> {
			assertNull(card());
			java.awt.Rectangle nodes = window.getGraphPane().getContentBounds();
			assertTrue("the node that came back can be reached",
					new java.awt.Rectangle(window.getGraphPane().getSize()).contains(nodes));
		});
	}

	@Test
	public void aNetworkWithNodesHasNoCard() throws Throwable {
		open("new", new FlatLightLaf(),
				(ProbabilisticNetwork) new NetIO().load(new File(getClass().getResource("/testCases/asia.net").toURI())));
		EdtTestSupport.runOnEdt(() -> {
			assertNull(card());
			assertTrue(window.getNetWindowEdition().getBtnCompile().isEnabled());
			window.getGraphPane().update();
		});
		EdtTestSupport.settle();
		EdtTestSupport.runOnEdt(() -> assertNull(card()));
	}

	@Test
	public void theClassicWindowDoesNotChange() throws Throwable {
		ProbabilisticNetwork network = empty();
		open("classic", new FlatLightLaf(), network);
		EdtTestSupport.runOnEdt(() -> {
			assertFalse(window.getJspGraph() instanceof CanvasScrollPane);
			assertTrue(window.getNetWindowEdition().getBtnCompile().isEnabled());
			window.getNetWindowEdition().getTbEdition().getBtnAddProbabilisticNode().doClick();
			click(window.getGraphPane(), 100, 100);
			ProbabilisticNode node = (ProbabilisticNode) network.getNodeAt(0);
			assertTrue(node.getName(), node.getName().matches("C[0-9]+"));
			assertEquals("false true", node.getStateAt(0) + " " + node.getStateAt(1));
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
				picture("empty-network" + end);
			});
			addTheFirstNode();
			EdtTestSupport.runOnEdt(() -> picture("first-node" + end));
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

	/** The row with <i>Name</i>, +, − and <i>Description</i> is today's window's alone; the panel does it all (#4851). */
	@Test
	public void onlyTodaysWindowHasTheRowAboveTheCanvas() throws Throwable {
		for (String style : new String[] {"new", "classic"}) {
			ProbabilisticNetwork network = empty();
			ProbabilisticNode node = new ProbabilisticNode();
			node.setName("Rain");
			node.appendState("yes");
			node.appendState("no");
			unbbayes.prs.bn.PotentialTable numbers = node.getProbabilityFunction();
			numbers.addVariable(node);
			numbers.setValue(0, 0.5f);
			numbers.setValue(1, 0.5f);
			network.addNode(node);
			open(style, new FlatLightLaf(), network);
			EdtTestSupport.runOnEdt(() -> {
				assertEquals(style, "classic".equals(style), window.getNetWindowEdition().getJtbState().isShowing());
				if ("new".equals(style)) { // the unseen row takes no room, also not beside the header
					java.awt.Container top = window.getNetWindowEdition().getJtbState().getParent();
					Component header = top.getComponent(0) == window.getNetWindowEdition().getJtbState() ? top.getComponent(1)
							: top.getComponent(0);
					assertEquals("the header is as wide as the window's pane", window.getNetWindowEdition().getWidth(), header.getWidth());
					assertEquals("and as high as the place above the canvas", top.getHeight(), header.getHeight());
				}
				window.getGraphPane().showNode(node);
			});
			EdtTestSupport.settle();
			EdtTestSupport.runOnEdt(() -> {
				assertEquals(style, "classic".equals(style), window.getNetWindowEdition().getJtbState().isShowing());
				if ("new".equals(style)) { // Values went to the panel with the rest
					Component values = window.getNetWindowEdition().getNumbers().getValues();
					assertTrue("Values shows", values.isShowing());
					assertTrue("in the panel", javax.swing.SwingUtilities.isDescendingFrom(values, field("nodeName").getParent().getParent().getParent()));
				}
			});
			close();
		}
	}

	/** It was renamed in the row, which the new window no longer has (#4851). */
	@Test
	public void aContinuousNodeHasItsNamesInThePanel() throws Throwable {
		ProbabilisticNetwork network = empty();
		unbbayes.prs.hybridbn.ContinuousNode node = new unbbayes.prs.hybridbn.ContinuousNode();
		node.setName("T");
		node.setDescription("Temperature");
		network.addNode(node);
		open("new", new FlatLightLaf(), network);
		EdtTestSupport.runOnEdt(() -> window.getGraphPane().showNode(node));
		EdtTestSupport.settle();
		EdtTestSupport.runOnEdt(() -> {
			assertEquals("T Temperature", field("nodeShortName").getText() + " " + field("nodeName").getText());
			assertEquals(isPortuguese() ? "Nó contínuo" : "Continuous node",
					window.getNetWindowEdition().getModelColumns().getNodePanel().getTitle());
			field("nodeShortName").setText("Temp");
			field("nodeShortName").postActionEvent();
			assertEquals("Temp", node.getName());
		});
	}

	/** Below 1000 px the panel is closed, so it opens over the canvas for the name of a node that was just placed (#4851). */
	@Test
	public void inANarrowWindowTheNewNodeIsStillReadyToName() throws Throwable {
		ProbabilisticNetwork network = empty();
		open("new", new FlatLightLaf(), network);
		narrow();
		addTheFirstNode();
		EdtTestSupport.runOnEdt(() -> {
			javax.swing.JTextField name = field("nodeName");
			assertTrue("it shows", name.isShowing());
			assertEquals("and its label above it", 0, ((JComponent) name.getParent()).getVisibleRect().y);
			assertEquals("ready to type", network.getNodeAt(0).getDescription(), name.getSelectedText());
		});
	}

	/** Below 1000 px, <i>Details</i> is the way to the panel of a node that is there already (#4851). */
	@Test
	public void detailsOpensThePanelInANarrowWindow() throws Throwable {
		ProbabilisticNetwork network = empty();
		open("new", new FlatLightLaf(), network);
		addTheFirstNode();
		narrow();
		EdtTestSupport.runOnEdt(() -> {
			window.getNetWindowEdition().getModelColumns().setPanelOpen(false);
			javax.swing.JToggleButton details = (javax.swing.JToggleButton) named(window, "modelDetails");
			assertTrue("shown", details.isShowing());
			assertFalse("not pressed", details.isSelected());
			details.doClick(0);
			assertTrue(isPanelOpen() && details.isSelected());
		});
		EdtTestSupport.settle();
		EdtTestSupport.settle();
		EdtTestSupport.runOnEdt(() -> {
			javax.swing.JToggleButton details = (javax.swing.JToggleButton) named(window, "modelDetails");
			// a text that is only filled in, below, pulls nothing
			((JComponent) named(window, "notes")).scrollRectToVisible(new java.awt.Rectangle(0, 0, 1, 1));
			assertEquals("the name and its label show", 0, ((JComponent) field("nodeName").getParent()).getVisibleRect().y);
			type("Rain?");
			assertTrue("it stays after Enter", isPanelOpen());
			assertEquals("Rain?", network.getNodeAt(0).getDescription());
			details.doClick(0);
			assertFalse(isPanelOpen() || details.isSelected());
		});
	}

	private static java.awt.Component named(java.awt.Container in, String name) {
		for (java.awt.Component child : in.getComponents()) {
			java.awt.Component found = name.equals(child.getName()) ? child
					: child instanceof java.awt.Container ? named((java.awt.Container) child, name) : null;
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	/** A kind of node the panel doesn't edit, such as a learned one, keeps the row while it is selected (#4851). */
	@Test
	public void aNodeThePanelDoesNotEditKeepsTheRow() throws Throwable {
		ProbabilisticNetwork network = empty();
		ProbabilisticNode other = new ProbabilisticNode() { // as LearningNode, a subclass
		};
		other.setName("L");
		other.appendState("yes");
		other.getProbabilityFunction().addVariable(other);
		other.getProbabilityFunction().setValue(0, 1f);
		network.addNode(other);
		ProbabilisticNode plain = new ProbabilisticNode();
		plain.setName("P");
		plain.appendState("yes");
		plain.getProbabilityFunction().addVariable(plain);
		plain.getProbabilityFunction().setValue(0, 1f);
		network.addNode(plain);
		open("new", new FlatLightLaf(), network);
		assertTrue("with nothing selected", window.getNetWindowEdition().getJtbState().isVisible());
		int[] canvas = {canvasTop()};
		select(plain);
		assertEquals("a press on another node leaves the canvas where it was", canvas[0], canvasTop());
		select(other);
		assertEquals("and on the learned one", canvas[0], canvasTop());
		EdtTestSupport.runOnEdt(() -> {
			window.getGraphPane().showNode(plain); // Values follows a click, not a frame
			window.getGraphPane().showNode(other);
		});
		EdtTestSupport.settle();
		EdtTestSupport.settle();
		EdtTestSupport.runOnEdt(() -> {
			java.awt.Component values = named(window, "values");
			assertTrue("its Values are in the row", values.getParent() == window.getNetWindowEdition().getJtbState() && values.isShowing());
		});
		assertEquals("also with its Values in the row", canvas[0], canvasTop());
		select(plain);
		EdtTestSupport.runOnEdt(() -> assertTrue("the row stays", window.getNetWindowEdition().getJtbState().isVisible()));
		assertEquals(canvas[0], canvasTop());
		EdtTestSupport.runOnEdt(() -> window.getGraphPane().showNode(other));
		EdtTestSupport.settle();
		assertEquals("and with a click on it", canvas[0], canvasTop());
	}

	/** @return how far below the window's top the canvas shows */
	private int canvasTop() throws Throwable {
		int[] top = new int[1];
		EdtTestSupport.runOnEdt(() -> {
			Component view = window.getGraphPane().getParent();
			top[0] = javax.swing.SwingUtilities.convertPoint(view, 0, 0, window).y;
		});
		return top[0];
	}

	/** The panel that came by itself still goes with Enter when a second node is placed before it was closed (#4851). */
	@Test
	public void aSecondNewNodeLeavesThePanelOneThatOpenedByItself() throws Throwable {
		ProbabilisticNetwork network = empty();
		open("new", new FlatLightLaf(), network);
		narrow();
		addTheFirstNode();
		EdtTestSupport.runOnEdt(() -> {
			window.getGraphPane().setAction(GraphAction.CREATE_PROBABILISTIC_NODE);
			click(window.getGraphPane(), 100, 100);
		});
		EdtTestSupport.settle();
		EdtTestSupport.settle();
		EdtTestSupport.runOnEdt(() -> {
			assertEquals(2, network.getNodeCount());
			type("Second");
			assertFalse("Enter closes it", isPanelOpen());
		});
	}

	/** A frame around another node doesn't leave <i>Values</i> with the node that was clicked before (#4851). */
	@Test
	public void valuesBelongToTheNodeThePanelShows() throws Throwable {
		ProbabilisticNetwork network = empty();
		for (String name : new String[] {"A", "B"}) {
			ProbabilisticNode node = new ProbabilisticNode();
			node.setName(name);
			node.appendState("yes");
			node.getProbabilityFunction().addVariable(node);
			node.getProbabilityFunction().setValue(0, 1f);
			network.addNode(node);
		}
		open("new", new FlatLightLaf(), network);
		EdtTestSupport.runOnEdt(() -> window.getGraphPane().showNode(network.getNodeAt(0)));
		EdtTestSupport.settle();
		EdtTestSupport.runOnEdt(() -> assertTrue("for the clicked one", named(window, "values").isVisible()));
		select(network.getNodeAt(1));
		EdtTestSupport.runOnEdt(() -> {
			java.awt.Component values = named(window, "values");
			assertTrue("gone, or it is B's", values == null || !values.isVisible());
		});
	}

	/** Selects as a frame drawn around the node does: without a click on it. */
	private void select(unbbayes.prs.Node node) throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			for (unbbayes.prs.Node each : window.getSingleEntityNetwork().getNodes()) {
				window.getGraphPane().getNodeUShape(each).setState(unbbayes.draw.UShape.STATE_NONE, null);
			}
			window.getGraphPane().selectAgain(java.util.Collections.singletonList(node));
		});
		EdtTestSupport.settle();
		EdtTestSupport.settle();
	}

	/** The panel that came by itself over the canvas goes again with Enter, and with Esc when nothing was typed (#4851). */
	@Test
	public void enterAndEscCloseThePanelThatOpenedForANewNode() throws Throwable {
		ProbabilisticNetwork network = empty();
		open("new", new FlatLightLaf(), network);
		narrow();
		addTheFirstNode();
		EdtTestSupport.runOnEdt(() -> {
			field("nodeShortName").setText("not a name");
			field("nodeShortName").postActionEvent();
			assertTrue("a refused name stays", isPanelOpen());
			type("Rain?");
			assertFalse("Enter takes the name and closes", isPanelOpen());
			assertEquals("Rain?", network.getNodeAt(0).getDescription());
			window.getNetWindowEdition().startNaming();
			field("nodeName").setText("Snow");
			escape(field("nodeName"));
			assertTrue("first the text goes back", isPanelOpen());
			assertEquals("Rain?", field("nodeName").getText());
			escape(field("nodeName"));
			assertFalse("then the panel goes", isPanelOpen());
			window.getNetWindowEdition().getModelColumns().setPanelOpen(true); // as Details does
			window.getNetWindowEdition().startNaming();
			type("Sleet");
			assertTrue("a panel the person opened stays", isPanelOpen());
		});
	}

	/** The list of <i>Beliefs</i> is built of the panel's bodies, and still scrolls to what it is asked to show (#4851). */
	@Test
	public void aBodyOutsideThePanelStillScrolls() throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			javax.swing.JPanel body = new SidePanel.Body();
			body.setPreferredSize(new java.awt.Dimension(100, 1000));
			javax.swing.JViewport view = new javax.swing.JViewport();
			view.setView(body);
			view.setSize(100, 100);
			view.doLayout();
			body.scrollRectToVisible(new java.awt.Rectangle(0, 500, 10, 10));
			assertTrue("scrolled", view.getViewPosition().y > 0);
		});
	}

	/** A window widened since has the panel beside the canvas, where Enter leaves it (#4851). */
	@Test
	public void enterLeavesThePanelInAWindowThatWasWidened() throws Throwable {
		ProbabilisticNetwork network = empty();
		open("new", new FlatLightLaf(), network);
		narrow();
		addTheFirstNode();
		EdtTestSupport.runOnEdt(() -> {
			frame.setBounds(0, 0, 1280, 800);
			window.setSize(frame.getContentPane().getSize());
			frame.validate();
		});
		EdtTestSupport.settle();
		EdtTestSupport.settle();
		EdtTestSupport.runOnEdt(() -> {
			assertFalse("wide", window.getNetWindowEdition().getModelColumns().isPanelFolded());
			type("Rain");
			assertTrue("stays", isPanelOpen());
		});
	}

	/** Below 1000 px, so that the panel is closed. */
	private void narrow() throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			frame.setBounds(0, 0, 640, 400);
			window.setSize(frame.getContentPane().getSize());
			frame.validate();
		});
		EdtTestSupport.settle();
		EdtTestSupport.settle();
		EdtTestSupport.runOnEdt(() -> assertTrue("narrow", window.getNetWindowEdition().getModelColumns().isPanelFolded()));
	}

	private boolean isPanelOpen() {
		return window.getNetWindowEdition().getModelColumns().isPanelOpen();
	}

	private static void escape(javax.swing.JTextField field) {
		Object key = field.getInputMap().get(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ESCAPE, 0));
		field.getActionMap().get(key).actionPerformed(new java.awt.event.ActionEvent(field, 0, "esc"));
	}
}
