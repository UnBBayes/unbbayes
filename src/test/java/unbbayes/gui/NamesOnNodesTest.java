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
		BufferedImage image = new BufferedImage(500 * scale, 400 * scale, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = image.createGraphics();
		g.scale(scale, scale);
		g.setClip(0, 0, 500, 400);
		window.getGraphPane().paint(g);
		g.dispose();
		return image;
	}

	/** Not a check: pictures of both choices, for the pull request. */
	@Test
	public void pictures() throws Throwable {
		open("new");
		EdtTestSupport.runOnEdt(() -> {
			File pictures = new File("target/screenshots");
			pictures.mkdirs();
			for (int i = 0; i < 2; i++) {
				namesMenu().getItem(i).doClick(0);
				ImageIO.write(paint(2), "png", new File(pictures,
						"names-" + (i == 0 ? "full-" : "short-") + Locale.getDefault().getLanguage() + ".png"));
			}
		});
	}
}
