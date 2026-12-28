package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.File;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.ResourceBundle;

import javax.imageio.ImageIO;
import javax.swing.AbstractButton;
import javax.swing.JFrame;
import javax.swing.JScrollPane;
import javax.swing.JViewport;
import javax.swing.LookAndFeel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;

import unbbayes.controller.MainController;
import unbbayes.io.NetIO;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/** The status line and the zoom buttons of a network in the new main window (#2983). */
public class NetworkStatusLineTest {

	private final ResourceBundle words = ResourceBundle.getBundle(unbbayes.gui.resources.GuiResources.class.getName());
	private final Map<String, String> defaults = FlatLaf.getGlobalExtraDefaults();
	private final String style = System.getProperty(WindowStyle.PROPERTY);
	private UnBBayesFrame frame;
	private NetworkWindow window;
	private LookAndFeel look;

	@Before
	public void needsADisplay() throws Throwable {
		Assume.assumeFalse("Needs a display", GraphicsEnvironment.isHeadless());
		EdtTestSupport.runOnEdt(() -> look = UIManager.getLookAndFeel());
	}

	@After
	public void close() throws Throwable {
		if (window != null) {
			EdtTestSupport.disposeAndSettle(window);
		}
		EdtTestSupport.runOnEdt(() -> {
			if (frame != null) {
				frame.dispose();
			}
			FlatLaf.setGlobalExtraDefaults(defaults);
			if (look != null) {
				UIManager.setLookAndFeel(look);
			}
		});
		EdtTestSupport.settle();
		if (style == null) {
			System.clearProperty(WindowStyle.PROPERTY);
		} else {
			System.setProperty(WindowStyle.PROPERTY, style);
		}
	}

	private void open(String windowStyle, FlatLaf laf) throws Throwable {
		System.setProperty(WindowStyle.PROPERTY, windowStyle);
		EdtTestSupport.runOnEdt(() -> {
			FlatLaf.setGlobalExtraDefaults(Theme.uiOverrides(laf.isDark(), WindowStyle.current()));
			UIManager.setLookAndFeel(laf);
			frame = new MainController().getScreen();
			frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
			frame.setSize(1280, 800);
			window = new NetworkWindow((ProbabilisticNetwork) new NetIO()
					.load(new File(getClass().getResource("/testCases/asia.net").toURI())));
			window.setFile(new File("asia.net"));
			frame.addWindow(window);
			frame.validate();
		});
		EdtTestSupport.settle();
	}

	private static <T> List<T> all(Container in, Class<T> type) {
		List<T> found = new ArrayList<T>();
		for (Component child : in.getComponents()) {
			if (type.isInstance(child)) {
				found.add(type.cast(child));
			}
			if (child instanceof Container) {
				found.addAll(all((Container) child, type));
			}
		}
		return found;
	}

	private NetworkStatusLine line() {
		return all(window.getNetWindowEdition(), NetworkStatusLine.class).get(0);
	}

	private String size(int nodes, int arcs) {
		return MessageFormat.format(words.getString("networkSize"), nodes, arcs);
	}

	/** Gives the line time to look at the network: it does so by itself, five times a second. */
	private void waitFor(String text) throws Throwable {
		String[] shown = new String[1];
		for (long end = System.currentTimeMillis() + 10000; System.currentTimeMillis() < end; Thread.sleep(20)) {
			EdtTestSupport.runOnEdt(() -> shown[0] = line().getText());
			if (text.equals(shown[0])) {
				return;
			}
		}
		assertEquals(text, shown[0]);
	}

	@Test
	public void theSizeInBothLanguages() {
		for (Object[] each : new Object[][] {
				{Locale.ENGLISH, 0, 0, "0 nodes \u00b7 0 arcs"}, {Locale.ENGLISH, 1, 1, "1 node \u00b7 1 arc"},
				{Locale.ENGLISH, 8, 8, "8 nodes \u00b7 8 arcs"}, {new Locale("pt"), 0, 0, "0 n\u00f3s \u00b7 0 arcos"},
				{new Locale("pt"), 1, 1, "1 n\u00f3 \u00b7 1 arco"}, {new Locale("pt"), 8, 9, "8 n\u00f3s \u00b7 9 arcos"}}) {
			String pattern = ResourceBundle.getBundle(unbbayes.gui.resources.GuiResources.class.getName(), (Locale) each[0],
					ResourceBundle.Control.getNoFallbackControl(ResourceBundle.Control.FORMAT_DEFAULT)) // not this computer's language
					.getString("networkSize");
			assertEquals(each[3], MessageFormat.format(pattern, each[1], each[2]));
		}
	}

	@Test
	public void itGivesTheSizeOfTheNetworkAsItIsNow() throws Throwable {
		open("new", new FlatLightLaf());
		waitFor(size(8, 8));
		EdtTestSupport.runOnEdt(() -> {
			Edge arc = window.getSingleEntityNetwork().getEdges().get(0);
			window.getSingleEntityNetwork().removeEdge(arc);
		});
		waitFor(size(8, 7));
		EdtTestSupport.runOnEdt(() -> {
			Node node = window.getSingleEntityNetwork().getNodes().get(0);
			window.getSingleEntityNetwork().removeNode(node);
		});
		EdtTestSupport.settle();
		int[] arcs = new int[1];
		EdtTestSupport.runOnEdt(() -> arcs[0] = window.getSingleEntityNetwork().getEdges().size());
		waitFor(size(7, arcs[0]));
	}

	/** For uncertain evidence, the junction tree algorithm adds a node and an arc to the network. */
	@Test
	public void itLeavesOutWhatUncertainEvidenceAdds() throws Throwable {
		open("new", new FlatLightLaf());
		EdtTestSupport.runOnEdt(() -> {
			assertTrue(window.getController().compileNetwork());
			window.changeToPNCompilationPane();
			ProbabilisticNode node = (ProbabilisticNode) window.getSingleEntityNetwork().getNode("S");
			node.addLikeliHood(new float[] {0.8f, 0.3f});
			window.getController().getInferenceAlgorithm().propagate();
			assertEquals("the algorithm still adds a node", 9, window.getSingleEntityNetwork().getNodeCount());
			assertEquals("and an arc", 9, window.getSingleEntityNetwork().getEdges().size());
			window.setStatus(words.getString("statusReadyLabel"));
			assertEquals(size(8, 8), all(window.getNetWindowCompilation(), NetworkStatusLine.class).get(0).getText());
		});
	}

	@Test
	public void aMessageStaysUntilNothingIsGoingOn() throws Throwable {
		open("new", new FlatLightLaf());
		EdtTestSupport.runOnEdt(() -> {
			window.setStatus("Opened with 2 warnings");
			line().refresh();
			assertEquals("Opened with 2 warnings", line().getText());
			assertEquals("the compiled network's line too", "Opened with 2 warnings",
					all(window.getNetWindowCompilation(), NetworkStatusLine.class).get(0).getText());
			window.setStatus(words.getString("statusReadyLabel"));
			assertEquals(size(8, 8), line().getText());
		});
	}

	@Test
	public void showStaysWhileThereIsSomethingToShow() throws Throwable {
		open("new", new FlatLightLaf());
		EdtTestSupport.runOnEdt(() -> {
			int[] shown = new int[1];
			PNEditionPane pane = window.getNetWindowEdition();
			assertFalse(pane.isOffering());
			pane.setStatus("A needs correcting now.", () -> shown[0]++);
			assertTrue(pane.isOffering());
			for (int i = 1; i <= 2; i++) {
				show().doClick(0);
				assertEquals(i, shown[0]);
				assertTrue(pane.isOffering());
			}
			pane.setStatus("A needs correcting now.", () -> pane.setStatus("Done"));
			show().doClick(0);
			assertEquals("the message of the action stays", "Done", line().getText());
			assertFalse(pane.isOffering());
		});
	}

	private AbstractButton show() {
		for (AbstractButton button : all(line(), AbstractButton.class)) {
			if (words.getString("statusShow").equals(button.getText())) {
				return button;
			}
		}
		throw new AssertionError("nothing to click");
	}

	@Test
	public void theZoomFollowsTheCanvas() throws Throwable {
		open("new", new FlatLightLaf());
		EdtTestSupport.runOnEdt(() -> {
			GraphPane canvas = window.getGraphPane();
			assertEquals("100%", line().getValue());
			canvas.zoomIn();
			assertEquals(unbbayes.draw.CanvasZoom.format(canvas.getZoom()), line().getValue());
			assertFalse("100%".equals(line().getValue()));
			canvas.resetZoom();
			assertEquals("100%", line().getValue());
			assertEquals("100%", all(window.getNetWindowCompilation(), NetworkStatusLine.class).get(0).getValue());
		});
	}

	@Test
	public void theButtonsZoomAndStandStill() throws Throwable {
		open("new", new FlatLightLaf());
		EdtTestSupport.runOnEdt(() -> {
			GraphPane canvas = window.getGraphPane();
			ZoomBox box = box();
			button(box, "zoomIn").doClick(0);
			assertTrue(canvas.getZoom() > 1);
			button(box, "zoomOut").doClick(0);
			button(box, "zoomOut").doClick(0);
			assertTrue(canvas.getZoom() < 1);
			button(box, "zoomFit").doClick(0);
			for (AbstractButton each : all(box, AbstractButton.class)) {
				assertFalse(each.isRequestFocusEnabled());
				assertNotNull(each.getAccessibleContext().getAccessibleName());
			}
			standsAtTheBottomRight(box);
			for (int i = 0; i < 8; i++) {
				canvas.zoomIn();
			}
			frame.validate();
			standsAtTheBottomRight(box); // beside the scroll bars, which show now that there is more to see (#2985)
			Rectangle before = box.getBounds();
			JViewport view = window.getJspGraph().getViewport();
			view.setViewPosition(new Point(120, 90));
			frame.validate();
			assertEquals("scrolling doesn't move it", before, box.getBounds());
			assertFalse("the viewport must not copy the buttons along", window.getJspGraph().isOptimizedDrawingEnabled());
			frame.setSize(1000, 700);
			frame.validate();
			standsAtTheBottomRight(box);
		});
	}

	/** The compiled network shows the same canvas, so the buttons come along. */
	@Test
	public void theButtonsGoAlongToTheCompiledNetwork() throws Throwable {
		open("new", new FlatLightLaf());
		EdtTestSupport.runOnEdt(() -> {
			window.changeToPNCompilationPane();
			frame.validate();
			assertTrue(SwingUtilities.isDescendingFrom(box(), window.getNetWindowCompilation()));
			standsAtTheBottomRight(box());
		});
	}

	@Test
	public void aCanvasTooSmallForTheButtonsHasNone() throws Throwable {
		open("new", new FlatLightLaf());
		EdtTestSupport.runOnEdt(() -> {
			JScrollPane pane = window.getJspGraph();
			ZoomBox box = box();
			pane.setSize(90, 60);
			pane.doLayout();
			assertFalse(box.isVisible());
			pane.setSize(600, 400);
			pane.doLayout();
			assertTrue(box.isVisible());
		});
	}

	private ZoomBox box() {
		return all(window.getJspGraph(), ZoomBox.class).get(0);
	}

	private static AbstractButton button(ZoomBox box, String name) {
		for (AbstractButton each : all(box, AbstractButton.class)) {
			if (name.equals(each.getName())) {
				return each;
			}
		}
		throw new AssertionError("no " + name);
	}

	private void standsAtTheBottomRight(ZoomBox box) {
		assertTrue(box.isVisible());
		Rectangle canvas = window.getJspGraph().getViewport().getBounds();
		assertTrue(canvas + " has " + box.getBounds(), canvas.contains(box.getBounds()));
		int right = canvas.x + canvas.width - box.getX() - box.getWidth();
		int below = canvas.y + canvas.height - box.getY() - box.getHeight();
		assertEquals(right, below);
		assertTrue("gap of " + right, right >= 14 && right <= 40);
	}

	@Test
	public void todaysWindowKeepsItsStatusBar() throws Throwable {
		open("classic", new FlatLightLaf());
		EdtTestSupport.runOnEdt(() -> {
			assertEquals(JScrollPane.class, window.getJspGraph().getClass());
			assertTrue(all(window, NetworkStatusLine.class).isEmpty());
			assertTrue(all(window, ZoomBox.class).isEmpty());
			assertEquals("one in each of the two views", 2, all(window, ZoomIndicator.class).size());
		});
	}

	@Test
	public void pictures() throws Throwable {
		for (FlatLaf laf : new FlatLaf[] {new FlatLightLaf(), new FlatDarkLaf()}) {
			open("new", laf);
			EdtTestSupport.runOnEdt(() -> window.getGraphPane().zoomToFit());
			waitFor(size(8, 8));
			Thread.sleep(500); // Save in the tool bar looks at the window five times a second
			EdtTestSupport.settle();
			EdtTestSupport.runOnEdt(() -> {
				Container root = frame.getRootPane();
				BufferedImage image = new BufferedImage(root.getWidth() * 2, root.getHeight() * 2, BufferedImage.TYPE_INT_RGB);
				java.awt.Graphics2D g = image.createGraphics();
				g.scale(2, 2);
				root.printAll(g);
				g.dispose();
				File folder = new File("target/screenshots");
				folder.mkdirs();
				ImageIO.write(image, "png", new File(folder, "network-status-" + Locale.getDefault().getLanguage()
						+ (laf.isDark() ? "-dark" : "-light") + ".png"));
			});
			close();
			window = null;
			frame = null;
		}
	}
}
