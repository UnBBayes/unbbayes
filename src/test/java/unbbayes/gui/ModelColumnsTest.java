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
import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.ProbabilisticNetwork;

/** The list of the nodes beside the canvas in the new window of Core 5.0 (#2985). */
public class ModelColumnsTest {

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

	private void click(Component to, int x, int y) {
		for (int id : new int[] {MouseEvent.MOUSE_PRESSED, MouseEvent.MOUSE_RELEASED, MouseEvent.MOUSE_CLICKED}) {
			to.dispatchEvent(new MouseEvent(to, id, System.currentTimeMillis(),
					id == MouseEvent.MOUSE_PRESSED ? java.awt.event.InputEvent.BUTTON1_DOWN_MASK : 0, x, y, 1, false, MouseEvent.BUTTON1));
		}
	}

	private boolean isPortuguese() {
		return Locale.getDefault().getLanguage().equals("pt");
	}

	private static ProbabilisticNetwork asia() throws Exception {
		return (ProbabilisticNetwork) new NetIO().load(new File(ModelColumnsTest.class.getResource("/testCases/asia.net").toURI()));
	}

	private NodeListPanel list() {
		return window.getNetWindowEdition().getModelColumns().getNodeList();
	}

	private Node node(String name) {
		return window.getSingleEntityNetwork().getNode(name);
	}

	/** The short names of the rows, in their order. */
	private String rows() {
		StringBuilder names = new StringBuilder();
		for (int i = 0; i < list().getList().getModel().getSize(); i++) {
			names.append(list().getList().getModel().getElementAt(i).getName()).append(' ');
		}
		return names.toString().trim();
	}

	/** As the user does with a click on a row. */
	private void choose(Node node) {
		for (int i = 0; i < list().getList().getModel().getSize(); i++) {
			if (list().getList().getModel().getElementAt(i) == node) {
				list().getList().setSelectedIndex(i);
				return;
			}
		}
		throw new AssertionError(node);
	}

	private boolean inView(Node node) {
		java.awt.Rectangle place = window.getGraphPane().getNodeUShape(node).getBounds();
		java.awt.geom.Point2D corner = window.getGraphPane().toView(new java.awt.geom.Point2D.Double(place.x, place.y));
		java.awt.geom.Point2D end = window.getGraphPane().toView(new java.awt.geom.Point2D.Double(place.getMaxX(), place.getMaxY()));
		java.awt.Rectangle view = window.getJspGraph().getViewport().getViewRect();
		return view.contains(corner) && view.contains(end);
	}

	private void settle() throws Throwable {
		for (int i = 0; i < 4; i++) {
			EdtTestSupport.settle();
		}
	}

	private void size(int width) throws Throwable {
		EdtTestSupport.runOnEdt(() -> frame.setSize(width, 800));
		settle();
		EdtTestSupport.runOnEdt(() -> {
			window.setSize(frame.getContentPane().getSize());
			frame.validate();
		});
		settle();
	}

	@Test
	public void theListAndTheCanvasFollowEachOther() throws Throwable {
		open("new", new FlatLightLaf(), asia());
		settle();
		EdtTestSupport.runOnEdt(() -> {
			assertEquals("as on the canvas", "X D E T L B A S", rows());
			assertNull(list().getSelectedNode());
			choose(node("L"));
		});
		settle();
		EdtTestSupport.runOnEdt(() -> {
			assertEquals(java.util.Collections.singletonList(node("L")), window.getGraphPane().getSelectedGroup());
			assertEquals(node("L"), window.getController().getSelectedNode());
			assertEquals("its table and name show, as after a click", "L", window.getTxtName().getText());
			window.getGraphPane().setShapeStateAll(unbbayes.draw.UShape.STATE_NONE, null);
			window.getGraphPane().selectNode(node("B"));
		});
		settle();
		EdtTestSupport.runOnEdt(() -> {
			assertEquals(node("B"), list().getSelectedNode());
			window.getGraphPane().selectAllNodes();
		});
		settle();
		EdtTestSupport.runOnEdt(() -> assertNull("not one of several", list().getSelectedNode()));
	}

	@Test
	public void aNodeOutOfViewComesIntoView() throws Throwable {
		for (double zoom : new double[] {1, 0.8, 1.5}) {
			aNodeOutOfViewComesIntoView(zoom);
			close();
		}
	}

	private void aNodeOutOfViewComesIntoView(double zoom) throws Throwable {
		ProbabilisticNetwork net = asia();
		net.getNode("S").setPosition(2500, 2200);
		open("new", new FlatLightLaf(), net);
		size(1100);
		EdtTestSupport.runOnEdt(() -> {
			window.getGraphPane().setZoom(zoom);
			window.getJspGraph().getViewport().setViewPosition(new java.awt.Point(0, 0));
		});
		settle();
		for (String name : new String[] {"S", "X"}) {
			EdtTestSupport.runOnEdt(() -> {
				assertFalse(name, inView(node(name)));
				choose(node(name));
			});
			settle();
			EdtTestSupport.runOnEdt(() -> {
				assertTrue(name, inView(node(name)));
				assertEquals("still selected", java.util.Collections.singletonList(node(name)), window.getGraphPane().getSelectedGroup());
				assertEquals(node(name), list().getSelectedNode());
			});
		}
	}

	@Test
	public void theListFollowsTheNetwork() throws Throwable {
		open("new", new FlatLightLaf(), asia());
		settle();
		EdtTestSupport.runOnEdt(() -> {
			window.getGraphPane().selectNode(node("X"));
			window.getGraphPane().deleteSelection();
		});
		settle();
		EdtTestSupport.runOnEdt(() -> {
			assertEquals("D E T L B A S", rows());
			node("S").setPosition(10, 10);
			node("D").setName("Dys");
			window.getGraphPane().update();
		});
		settle();
		EdtTestSupport.runOnEdt(() -> assertEquals("S Dys E T L B A", rows()));
	}

	/** Football has the label C0 on the node Safety, which the canvas doesn't show either. */
	@Test
	public void aDefaultNameLeftBehindCountsAsNone() throws Throwable {
		open("new", new FlatLightLaf(), (ProbabilisticNetwork) new NetIO().load(new File("examples/bn/net/Football.net")));
		EdtTestSupport.runOnEdt(() -> {
			int leftBehind = 0;
			for (Node node : window.getSingleEntityNetwork().getNodes()) {
				leftBehind += node.getDescription().matches("[CDU][0-9]+") ? 1 : 0;
				Component row = list().getList().getCellRenderer().getListCellRendererComponent(list().getList(), node, 0, false, false);
				assertEquals("no second name either", node.getName(), row.getAccessibleContext().getAccessibleName());
			}
			assertTrue("the file has such labels", leftBehind > 0);
		});
	}

	@Test
	public void theFindKeyGoesToTheFilter() throws Throwable {
		open("new", new FlatLightLaf(), asia());
		EdtTestSupport.runOnEdt(() -> {
			list().getFilterField().setText("lung");
			javax.swing.KeyStroke key = unbbayes.gui.util.Shortcuts.menuKey(java.awt.event.KeyEvent.VK_F);
			java.awt.event.KeyEvent press = new java.awt.event.KeyEvent(window.getGraphPane(), java.awt.event.KeyEvent.KEY_PRESSED,
					System.currentTimeMillis(), key.getModifiers(), key.getKeyCode(), 'f');
			for (java.awt.event.KeyListener each : window.getGraphPane().getKeyListeners()) {
				each.keyPressed(press);
			}
			assertNull("no search window", window.getGraphPane().getSearchPopup());
			assertEquals("ready to type over", "lung", list().getFilterField().getSelectedText());
			assertEquals("findNode", window.getNetWindowEdition()
					.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).get(key));
			assertEquals("L", rows());
		});
	}

	@Test
	public void aNarrowWindowHasAButtonForTheList() throws Throwable {
		open("new", new FlatLightLaf(), asia());
		size(1200);
		javax.swing.JToggleButton[] button = new javax.swing.JToggleButton[1];
		EdtTestSupport.runOnEdt(() -> {
			for (Component each : window.getNetWindowEdition().getModelHeader().getComponents()) {
				if ("modelList".equals(each.getName())) {
					button[0] = (javax.swing.JToggleButton) each;
				}
			}
			assertFalse(button[0].isVisible());
			assertTrue(window.getNetWindowEdition().getModelColumns().isListOpen());
			assertTrue("the panel stands beside the canvas (#2986)", window.getNetWindowEdition().getModelColumns().isPanelOpen());
		});
		size(700);
		EdtTestSupport.runOnEdt(() -> {
			assertTrue(button[0].isVisible());
			assertFalse(window.getNetWindowEdition().getModelColumns().isListOpen());
			button[0].doClick(0);
			assertTrue(window.getNetWindowEdition().getModelColumns().isListOpen());
		});
	}

	/** There the list lies over the canvas, and could cover the node that was chosen. */
	@Test
	public void inANarrowWindowTheListClosesWhenANodeIsChosen() throws Throwable {
		open("new", new FlatLightLaf(), asia());
		size(700);
		ModelColumns columns = window.getNetWindowEdition().getModelColumns();
		javax.swing.JList<Node> rows = list().getList();
		Runnable clickThirdRow = () -> {
			java.awt.Rectangle row = rows.getCellBounds(2, 2);
			click(rows, row.x + 20, row.y + row.height / 2);
		};
		EdtTestSupport.runOnEdt(() -> {
			columns.setListOpen(true);
			frame.validate();
			rows.setSelectedIndex(1); // as the arrow keys do
		});
		settle();
		EdtTestSupport.runOnEdt(() -> {
			assertTrue("somebody still looks for a row", columns.isListOpen());
			clickThirdRow.run();
		});
		settle();
		EdtTestSupport.runOnEdt(() -> {
			assertFalse("a click closes it", columns.isListOpen());
			assertEquals("E", list().getSelectedNode().getName());
			assertTrue("the node is there to see", inView(node("E")));
			columns.setListOpen(true);
			rows.getActionMap().get(rows.getInputMap().get(javax.swing.KeyStroke.getKeyStroke("ENTER"))).actionPerformed(null);
			assertFalse("Enter on a row too", columns.isListOpen());
			columns.setListOpen(true);
			list().getFilterField().setText("lung");
			list().getFilterField().postActionEvent();
			assertFalse("and in the filter", columns.isListOpen());
			assertEquals("L", list().getSelectedNode().getName());
			list().getFilterField().setText("");
		});
		size(1200);
		EdtTestSupport.runOnEdt(() -> {
			assertTrue(columns.isListOpen());
			clickThirdRow.run();
		});
		settle();
		EdtTestSupport.runOnEdt(() -> assertTrue("beside the canvas it stays", columns.isListOpen()));
	}

	@Test
	public void theClassicWindowDoesNotChange() throws Throwable {
		open("classic", new FlatLightLaf(), asia());
		EdtTestSupport.runOnEdt(() -> {
			assertNull(window.getNetWindowEdition().getModelColumns());
			assertEquals(window.getJspGraph(), window.getNetWindowEdition().getCenterPanel().getBottomComponent());
			assertNull(window.getNetWindowEdition().getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT)
					.get(unbbayes.gui.util.Shortcuts.menuKey(java.awt.event.KeyEvent.VK_F)));
		});
	}

	/** Not a check: pictures for the pull request. */
	@Test
	public void pictures() throws Throwable {
		for (FlatLaf look : new FlatLaf[] {new FlatLightLaf(), new FlatDarkLaf()}) {
			open("new", look, asia());
			String end = (look.isDark() ? "-dark-" : "-light-") + Locale.getDefault().getLanguage();
			size(1280);
			EdtTestSupport.runOnEdt(() -> choose(node("L")));
			settle();
			EdtTestSupport.runOnEdt(() -> picture("node-list" + end));
			size(700);
			EdtTestSupport.runOnEdt(() -> {
				window.getNetWindowEdition().getModelColumns().setListOpen(true);
				frame.validate();
				picture("node-list-narrow" + end);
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
