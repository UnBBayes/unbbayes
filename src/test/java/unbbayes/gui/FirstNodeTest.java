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
		return new ProbabilisticNetwork("New");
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
			assertEquals("where the card was clicked", at[0] + "," + at[1],
					(int) node.getPosition().getX() + "," + (int) node.getPosition().getY());
			assertEquals(isPortuguese() ? "No_1 N\u00f3 1 sim n\u00e3o" : "Node_1 Node 1 yes no",
					node.getName() + " " + node.getDescription() + " " + node.getStateAt(0) + " " + node.getStateAt(1));
			PotentialTable table = (PotentialTable) node.getProbabilityFunction();
			assertEquals(2, table.tableSize());
			assertEquals(0.5, table.getValue(0), 0);
			assertEquals(0.5, table.getValue(1), 0);
			assertEquals("ready to type", node.getName(), window.getTxtName().getSelectedText());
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
}
