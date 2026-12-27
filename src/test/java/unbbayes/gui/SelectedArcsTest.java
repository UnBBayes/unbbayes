package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeFalse;

import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.awt.print.PageFormat;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.util.Locale;

import javax.imageio.ImageIO;
import javax.swing.JFrame;
import javax.swing.LookAndFeel;
import javax.swing.UIManager;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;

import unbbayes.controller.MainController;
import unbbayes.controller.PrintNet;
import unbbayes.draw.CanvasPalette;
import unbbayes.draw.UShape;
import unbbayes.draw.UShapeLine;
import unbbayes.io.NetIO;
import unbbayes.prs.Edge;
import unbbayes.prs.bn.ProbabilisticNetwork;

/** The arcs of the selected node are blue in the new window of Core 5.0 (#2985): on the screen only. */
public class SelectedArcsTest {

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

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

	private void open(String style, FlatLaf look) throws Throwable {
		System.setProperty(WindowStyle.PROPERTY, style);
		EdtTestSupport.runOnEdt(() -> {
			FlatLaf.setGlobalExtraDefaults(Theme.uiOverrides(look.isDark(), WindowStyle.current()));
			UIManager.setLookAndFeel(look);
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

	private void select(String name) {
		for (Component each : window.getGraphPane().getComponents()) {
			UShape shape = (UShape) each;
			if (shape.getNode() != null) {
				shape.setState(shape.getNode().getName().equals(name) ? UShape.STATE_SELECTED : UShape.STATE_NONE, null);
			}
		}
	}

	private interface Painter {
		void paint(Graphics2D g) throws Exception;
	}

	/** Twice the size, so that a thin upright line has its own colour and isn't blurred over two pixels. */
	private BufferedImage image(Painter painter) throws Exception {
		BufferedImage image = new BufferedImage(1800, 1800, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = image.createGraphics();
		g.scale(2, 2);
		g.setClip(0, 0, 900, 900);
		painter.paint(g);
		g.dispose();
		return image;
	}

	/** @return the colour in the middle of each arc, as "source-target:blue" or ":own" */
	private String arcs(BufferedImage image) {
		java.util.Set<String> ret = new java.util.TreeSet<String>();
		for (Component each : window.getGraphPane().getComponents()) {
			if (each instanceof UShapeLine) {
				UShape from = ((UShapeLine) each).getSource();
				UShape to = ((UShapeLine) each).getTarget();
				int x = (from.getX() + from.getWidth() / 2 + to.getX() + to.getWidth() / 2);
				int y = (from.getY() + from.getHeight() / 2 + to.getY() + to.getHeight() / 2);
				ret.add(from.getNode().getName() + "-" + to.getNode().getName() + ":" + near(image, x, y));
			}
		}
		return ret.toString();
	}

	private static String near(BufferedImage image, int x, int y) {
		boolean own = false;
		for (int i = -3; i <= 3; i++) {
			for (int j = -3; j <= 3; j++) {
				Color c = new Color(image.getRGB(x + i, y + j));
				if (isNear(c, CanvasPalette.current().accent())) {
					return "blue";
				}
				own |= isNear(c, CanvasPalette.current().arc());
			}
		}
		return own ? "own" : "none";
	}

	private static boolean isNear(Color a, Color b) {
		return Math.abs(a.getRed() - b.getRed()) + Math.abs(a.getGreen() - b.getGreen()) + Math.abs(a.getBlue() - b.getBlue()) < 60;
	}

	private String onScreen() throws Exception {
		return arcs(image(window.getGraphPane()::paint));
	}

	private static final String ALL_OWN = "[A-T:own, B-D:own, E-D:own, E-X:own, L-E:own, S-B:own, S-L:own, T-E:own]";
	private static final String BLUE_AT_E = "[A-T:own, B-D:own, E-D:blue, E-X:blue, L-E:blue, S-B:own, S-L:own, T-E:blue]";

	@Test
	public void theArcsOfTheSelectedNodeAreBlue() throws Throwable {
		for (FlatLaf look : new FlatLaf[] {new FlatLightLaf(), new FlatDarkLaf()}) {
			open("new", look);
			EdtTestSupport.runOnEdt(() -> {
				assertEquals(ALL_OWN, onScreen());
				select("E");
				assertEquals("into it and out of it", BLUE_AT_E, onScreen());
				select(null);
				assertEquals(ALL_OWN, onScreen());
			});
			close();
		}
	}

	@Test
	public void aPrintedPageAndASavedPictureKeepTheirColours() throws Throwable {
		open("new", new FlatLightLaf());
		EdtTestSupport.runOnEdt(() -> {
			select("E");
			GraphPane canvas = window.getGraphPane();
			PageFormat page = new PageFormat();
			java.awt.print.Paper paper = new java.awt.print.Paper();
			paper.setSize(900, 930);
			paper.setImageableArea(0, 0, 900, 930);
			page.setPaper(paper);
			BufferedImage printed = image(g -> {
				g.setColor(Color.white);
				g.fillRect(0, 0, 900, 900);
				g.translate(0, -30); // the title's line
				new PrintNet("", canvas, new Rectangle(0, 0, 900, 900), page).print(g, page, 0);
			});
			assertEquals("printed", ALL_OWN, arcs(printed));
			assertEquals("Swing's own printing", ALL_OWN, arcs(image(canvas::printAll)));
			// as NetworkController.saveNetImage() does
			canvas.setGridSuppressed(true);
			BufferedImage[] saved = new BufferedImage[1];
			canvas.runAtActualSize(() -> {
				try {
					saved[0] = image(canvas::paint);
				} catch (Exception e) {
					throw new IllegalStateException(e);
				}
			});
			canvas.setGridSuppressed(false);
			assertEquals("saved", ALL_OWN, arcs(saved[0]));
			assertEquals("and the screen has them again", BLUE_AT_E, onScreen());
		});
	}

	@Test
	public void nothingInTheNetworkChanges() throws Throwable {
		open("new", new FlatLightLaf());
		EdtTestSupport.runOnEdt(() -> {
			byte[] before = written();
			Color colour = Edge.getColor();
			select("E");
			onScreen();
			assertEquals(colour, Edge.getColor());
			assertFalse(window.hasUnsavedChanges());
			assertTrue(java.util.Arrays.equals(before, written()));
		});
	}

	private byte[] written() throws Exception {
		File file = folder.newFile();
		new NetIO().save(file, window.getSingleEntityNetwork());
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		java.nio.file.Files.copy(file.toPath(), bytes);
		return bytes.toByteArray();
	}

	@Test
	public void theClassicWindowDoesNotChange() throws Throwable {
		open("classic", new FlatLightLaf());
		EdtTestSupport.runOnEdt(() -> {
			select("E");
			assertEquals(ALL_OWN, onScreen());
		});
	}

	@Test
	public void pictures() throws Throwable {
		for (FlatLaf look : new FlatLaf[] {new FlatLightLaf(), new FlatDarkLaf()}) {
			open("new", look);
			EdtTestSupport.runOnEdt(() -> {
				select("E");
				BufferedImage image = new BufferedImage(1000, 800, BufferedImage.TYPE_INT_RGB);
				Graphics2D g = image.createGraphics();
				g.scale(2, 2);
				g.setClip(0, 0, 500, 400);
				window.getGraphPane().paint(g);
				g.dispose();
				File pictures = new File("target/screenshots");
				pictures.mkdirs();
				ImageIO.write(image, "png", new File(pictures, "selected-arcs-" + Locale.getDefault().getLanguage()
						+ (look.isDark() ? "-dark" : "-light") + ".png"));
			});
			close();
		}
	}
}
