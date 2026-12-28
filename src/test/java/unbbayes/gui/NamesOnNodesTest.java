package unbbayes.gui;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeFalse;

import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.util.Locale;
import java.util.ResourceBundle;

import javax.imageio.ImageIO;
import javax.swing.JFrame;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.controller.MainController;
import unbbayes.draw.NamesPreferenceTestSupport;
import unbbayes.draw.UShape;
import unbbayes.io.NetIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;

/** <i>View &rsaquo; Names on nodes</i> in the new window of Core 5.0 (#2985). */
public class NamesOnNodesTest {

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private final ResourceBundle words = unbbayes.util.ResourceController.newInstance()
			.getBundle(unbbayes.gui.resources.GuiResources.class.getName());

	private UnBBayesFrame frame;
	private NetworkWindow window;
	private String styleBefore;

	@Before
	public void setUp() {
		assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		styleBefore = System.getProperty(WindowStyle.PROPERTY);
		NamesPreferenceTestSupport.useScratchNode();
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
		NamesPreferenceTestSupport.restore();
	}

	private void close() throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			if (frame != null) {
				frame.dispose();
			}
		});
		EdtTestSupport.settle();
	}

	private void open(String style) throws Throwable {
		System.setProperty(WindowStyle.PROPERTY, style);
		EdtTestSupport.runOnEdt(() -> {
			frame = new MainController().getScreen();
			frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
			window = new NetworkWindow((ProbabilisticNetwork) new NetIO()
					.load(new File(getClass().getResource("/testCases/asia.net").toURI())));
			frame.addWindow(window);
			window.setVisible(true);
			frame.validate();
		});
		EdtTestSupport.settle();
	}

	private Node node(String name) {
		return window.getSingleEntityNetwork().getNode(name);
	}

	private String shown(String name) {
		return NamesPreferenceTestSupport.shownName(window.getGraphPane().getNodeUShape(node(name)));
	}

	private JMenu namesMenu() {
		JMenuBar bar = frame.getJMenuBar();
		for (int i = 0; i < bar.getMenuCount(); i++) {
			for (int j = 0; bar.getMenu(i) != null && j < bar.getMenu(i).getItemCount(); j++) {
				JMenuItem item = bar.getMenu(i).getItem(j);
				if (item instanceof JMenu && words.getString("namesOnNodes").equals(item.getText())) {
					return (JMenu) item;
				}
			}
		}
		return null;
	}

	@Test
	public void theMenuChoosesFullOrShortNamesAndIsRemembered() throws Throwable {
		open("new");
		EdtTestSupport.runOnEdt(() -> {
			String full = node("X").getDescription();
			assertFalse(full.equals("X"));
			assertEquals("full names at first", full, shown("X"));
			JMenu menu = namesMenu();
			assertNotNull(menu);
			assertEquals(words.getString("fullNames"), menu.getItem(0).getText());
			assertEquals(words.getString("shortNames"), menu.getItem(1).getText());
			assertTrue(menu.getItem(0).isSelected());
			menu.getItem(1).doClick(0);
			assertEquals("X", shown("X"));
		});
		close();
		NamesPreferenceTestSupport.restart();
		open("new");
		EdtTestSupport.runOnEdt(() -> {
			assertEquals("the next time too", "X", shown("X"));
			assertTrue(namesMenu().getItem(1).isSelected());
			namesMenu().getItem(0).doClick(0);
			assertEquals(node("X").getDescription(), shown("X"));
		});
	}

	@Test
	public void aNodeWithoutAFullNameShowsItsShortOne() throws Throwable {
		open("new");
		EdtTestSupport.runOnEdt(() -> {
			node("X").setDescription(" ");
			assertEquals("X", shown("X"));
			node("X").setDescription(null);
			assertEquals("X", shown("X"));
		});
	}

	/** Unlike the items of the canvas menu, which write the labels. */
	@Test
	public void nothingInTheNetworkChanges() throws Throwable {
		open("new");
		EdtTestSupport.runOnEdt(() -> {
			byte[] before = written();
			String label = node("X").getLabel();
			java.awt.Point size = new java.awt.Point(node("X").getWidth(), node("X").getHeight());
			namesMenu().getItem(1).doClick(0);
			namesMenu().getItem(0).doClick(0);
			paint(1);
			assertEquals(label, node("X").getLabel());
			assertEquals(size, new java.awt.Point(node("X").getWidth(), node("X").getHeight()));
			assertFalse(window.hasUnsavedChanges());
			assertArrayEquals(before, written());
		});
	}

	private UShape shape(String name) {
		return window.getGraphPane().getNodeUShape(node(name));
	}

	private String lines(String name) {
		return NamesPreferenceTestSupport.linesOn(shape(name));
	}

	/** The place and size of every node, as the files get them. */
	private String nodes() {
		StringBuilder all = new StringBuilder();
		for (Node node : window.getSingleEntityNetwork().getNodes()) {
			all.append(node.getName() + " " + node.getPosition() + " " + node.getWidth() + "x" + node.getHeight() + "\n");
		}
		return all.toString();
	}

	/** Swing tells the shapes later that their bounds changed, and that is when they write into the nodes. */
	private void later() throws Throwable {
		EdtTestSupport.settle();
		EdtTestSupport.settle();
	}

	@Test
	public void theBoxesGrowForTheNamesAndTheNodesDoNot() throws Throwable {
		open("new");
		String[] asRead = new String[1];
		EdtTestSupport.runOnEdt(() -> {
			NetIO io = new NetIO();
			StringBuilder all = new StringBuilder();
			for (Node node : ((ProbabilisticNetwork) io.load(new File(getClass().getResource("/testCases/asia.net").toURI()))).getNodes()) {
				all.append(node.getName() + " " + node.getPosition() + " " + node.getWidth() + "x" + node.getHeight() + "\n");
			}
			asRead[0] = all.toString();
		});
		later();
		EdtTestSupport.runOnEdt(() -> {
			assertEquals("opening leaves the nodes as they are in the file", asRead[0], nodes());
			for (Node node : window.getSingleEntityNetwork().getNodes()) {
				assertEquals(node.getDescription(), lines(node.getName()).replace("|", " "));
				UShape box = shape(node.getName());
				assertTrue(node.getName(), box.getWidth() > node.getWidth());
				assertNull("the box has the whole name", box.getToolTipText());
			}
			UShape box = shape("E");
			assertEquals("around the middle of the node", node("E").getPosition().getX() + node("E").getWidth() / 2.0,
					box.getX() + box.getWidth() / 2.0, 1);
			window.getGraphPane().selectNode(node("E"));
			window.getGraphPane().update();
			namesMenu().getItem(1).doClick(0);
			assertEquals("short names need no larger box", node("E").getWidth(), shape("E").getWidth());
			assertEquals((int) node("E").getPosition().getX(), shape("E").getX());
			namesMenu().getItem(0).doClick(0);
		});
		later();
		EdtTestSupport.runOnEdt(() -> {
			assertEquals(asRead[0], nodes());
			assertFalse(window.hasUnsavedChanges());
		});
	}

	/** Compiling and going back resizes the nodes to their short names in today's window. */
	@Test
	public void theBeliefsAndBackChangeNoNode() throws Throwable {
		open("new");
		later();
		String[] before = new String[1];
		EdtTestSupport.runOnEdt(() -> {
			before[0] = nodes();
			assertTrue(window.getController().compileNetwork());
			window.changeToPNCompilationPane();
		});
		later();
		EdtTestSupport.runOnEdt(() -> window.changeToPNEditionPane());
		later();
		EdtTestSupport.runOnEdt(() -> {
			assertEquals(before[0], nodes());
			assertEquals("Tuberculosis or cancer", lines("E").replace("|", " "));
		});
	}

	@Test
	public void aBoxThatWouldTouchAnotherKeepsItsSize() throws Throwable {
		open("new");
		later();
		EdtTestSupport.runOnEdt(() -> {
			Node e = node("E");
			node("T").setPosition(e.getPosition().getX() + e.getWidth() + 2, e.getPosition().getY());
			window.getGraphPane().update();
			assertEquals(e.getWidth(), shape("E").getWidth());
			assertEquals(node("T").getWidth(), shape("T").getWidth());
			assertTrue(lines("E"), lines("E").endsWith("\u2026"));
			assertEquals("the tooltip has the whole name", e.getDescription(), shape("E").getToolTipText());
		});
	}

	@Test
	public void aLongNameTakesASecondLineAndThenEndsInDots() throws Throwable {
		open("new");
		EdtTestSupport.runOnEdt(() -> {
			node("D").setDescription("Short of breath after a walk of ten minutes");
			window.getGraphPane().update();
			assertTrue(lines("D"), lines("D").indexOf('|') > 0);
			assertEquals(node("D").getDescription(), lines("D").replace("|", " "));
			node("D").setDescription("Short of breath after a walk of ten minutes, on a cold day in winter, going up a hill");
			window.getGraphPane().update();
			assertTrue(lines("D"), lines("D").indexOf('|') > 0 && lines("D").endsWith("\u2026"));
			assertEquals(node("D").getDescription(), shape("D").getToolTipText());
		});
	}

	/** Moving a node moves it by as much as its box, and a size the user chose is the node's. */
	@Test
	public void movingAndResizingChangeTheNodeAsBefore() throws Throwable {
		open("new");
		later();
		double[] before = new double[2];
		EdtTestSupport.runOnEdt(() -> {
			before[0] = node("E").getPosition().getX();
			before[1] = node("E").getWidth();
			UShape box = shape("E");
			box.setNewSize(box.getX() + 30, box.getY(), box.getWidth(), box.getHeight());
		});
		later();
		EdtTestSupport.runOnEdt(() -> {
			assertEquals(before[0] + 30, node("E").getPosition().getX(), 0);
			assertEquals(before[1], node("E").getWidth(), 0);
			UShape box = shape("E");
			box.setNewSize(box.getX(), box.getY(), 90, 44);
		});
		later();
		EdtTestSupport.runOnEdt(() -> {
			assertEquals(90, node("E").getWidth());
			assertEquals(44, node("E").getHeight());
			window.getGraphPane().update();
			assertEquals("the box keeps the size the user chose", 90, shape("E").getWidth());
		});
	}

	private byte[] written() throws Exception {
		File file = folder.newFile();
		new NetIO().save(file, window.getSingleEntityNetwork());
		return Files.readAllBytes(file.toPath());
	}

	@Test
	public void theClassicWindowDoesNotChange() throws Throwable {
		open("classic");
		EdtTestSupport.runOnEdt(() -> {
			assertNull(namesMenu());
			assertFalse(window.getGraphPane().isNamesPreferred());
			assertEquals(window.getGraphPane().getNodeUShape(node("X")).getLabel(), shown("X"));
			assertEquals("X", shown("X"));
		});
	}

	private BufferedImage paint(int scale) {
		java.awt.Rectangle network = window.getGraphPane().getContentBounds();
		int width = network.x + network.width + 10;
		int height = network.y + network.height + 10;
		BufferedImage image = new BufferedImage(width * scale, height * scale, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = image.createGraphics();
		g.scale(scale, scale);
		g.setClip(0, 0, width, height);
		window.getGraphPane().paint(g);
		g.dispose();
		return image;
	}

	/** Not a check: pictures for the pull request: both choices, light and dark, and a network with decisions. */
	@Test
	public void pictures() throws Throwable {
		javax.swing.LookAndFeel before = javax.swing.UIManager.getLookAndFeel();
		try {
			for (com.formdev.flatlaf.FlatLaf look : new com.formdev.flatlaf.FlatLaf[] {new com.formdev.flatlaf.FlatLightLaf(),
					new com.formdev.flatlaf.FlatDarkLaf()}) {
				EdtTestSupport.runOnEdt(() -> javax.swing.UIManager.setLookAndFeel(look));
				String light = look.isDark() ? "-dark" : "-light";
				open("new");
				EdtTestSupport.runOnEdt(() -> {
					picture("names-full" + light);
					namesMenu().getItem(1).doClick(0);
					picture("names-short" + light);
					namesMenu().getItem(0).doClick(0);
					NetworkWindow decisions = new NetworkWindow((ProbabilisticNetwork) new NetIO().load(new File(getClass().getResource("/testCases/id/oil-wildcatter.net").toURI())));
					frame.addWindow(decisions);
					decisions.setVisible(true);
					frame.validate();
					window = decisions;
					picture("names-decisions" + light);
				});
				close();
			}
		} finally {
			EdtTestSupport.runOnEdt(() -> javax.swing.UIManager.setLookAndFeel(before));
		}
	}

	private void picture(String name) throws Exception {
		File pictures = new File("target/screenshots");
		pictures.mkdirs();
		ImageIO.write(paint(2), "png", new File(pictures, name + "-" + Locale.getDefault().getLanguage() + ".png"));
	}
}
