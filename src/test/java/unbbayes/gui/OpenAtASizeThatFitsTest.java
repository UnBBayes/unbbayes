package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeFalse;

import java.awt.Component;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Locale;
import java.util.function.Consumer;

import javax.imageio.ImageIO;
import javax.swing.JFrame;
import javax.swing.JViewport;
import javax.swing.SwingUtilities;

import unbbayes.draw.CanvasZoom;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import unbbayes.controller.MainController;
import unbbayes.io.NetIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;

/** In the new window of Core 5.0 a network opens at a size that fits the window, never above 100% (#2985). */
public class OpenAtASizeThatFitsTest {

	private UnBBayesFrame frame;
	private NetworkWindow window;
	private String styleBefore;

	@Before
	public void setUp() {
		assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		styleBefore = System.getProperty(WindowStyle.PROPERTY);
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
		EdtTestSupport.runOnEdt(() -> {
			if (frame != null) {
				frame.dispose();
			}
		});
		EdtTestSupport.settle();
	}

	/** What a test changes in the network before it opens. */
	private Consumer<ProbabilisticNetwork> file = network -> {
	};

	/** @param spread how many times further apart than in the file the nodes are */
	private void open(String style, int spread) throws Throwable {
		open(style, spread, 1100, 800);
	}

	private void open(String style, int spread, int width, int height) throws Throwable {
		System.setProperty(WindowStyle.PROPERTY, style);
		EdtTestSupport.runOnEdt(() -> {
			frame = new MainController().getScreen();
			frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
			frame.setSize(width, height);
			ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO()
					.load(new File(getClass().getResource("/testCases/asia.net").toURI()));
			for (Node node : net.getNodes()) {
				node.setPosition(node.getPosition().getX() * spread, node.getPosition().getY() * spread);
			}
			file.accept(net);
			window = new NetworkWindow(net);
			frame.addWindow(window);
			window.setVisible(true);
			frame.setVisible(true);
			frame.validate();
		});
		for (int i = 0; i < 5; i++) { // the window gets its size in several steps
			EdtTestSupport.settle();
		}
	}

	private static Component named(java.awt.Container in, String name) {
		for (Component child : in.getComponents()) {
			Component found = name.equals(child.getName()) ? child
					: child instanceof java.awt.Container ? named((java.awt.Container) child, name) : null;
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	private Rectangle networkInView() {
		GraphPane canvas = window.getGraphPane();
		Rectangle content = canvas.getContentBounds();
		double zoom = canvas.getZoom();
		Rectangle scaled = new Rectangle((int) (content.x * zoom), (int) (content.y * zoom), (int) (content.width * zoom),
				(int) (content.height * zoom));
		return SwingUtilities.convertRectangle(canvas, scaled, window.getJspGraph().getViewport());
	}

	private void assertAllInView() {
		JViewport view = window.getJspGraph().getViewport();
		assertTrue(networkInView() + " in " + view.getSize(),
				new Rectangle(view.getSize()).contains(networkInView()));
	}

	@Test
	public void aLargeNetworkIsMadeSmaller() throws Throwable {
		open("new", 8);
		EdtTestSupport.runOnEdt(() -> {
			assertTrue("" + window.getGraphPane().getZoom(), window.getGraphPane().getZoom() < 1);
			assertAllInView();
			assertFalse("nothing changes in the network", window.hasUnsavedChanges());
		});
	}

	/** Too small to read as a whole only because the window is small: it opens at 100%, from the top left (#2994). */
	@Test
	public void aSmallWindowOpensANetworkThatCanBeReadAt100Percent() throws Throwable {
		open("new", 2, 640, 400); // as in the file it fits at 40% without the row above the canvas (#4851)
		EdtTestSupport.runOnEdt(() -> {
			assertEquals(1, window.getGraphPane().getZoom(), 0);
			assertTrue("its left and top are in view: " + networkInView(), networkInView().x >= 0 && networkInView().y >= 0
					&& networkInView().x < 60 && networkInView().y < 60);
			window.getGraphPane().zoomToFit();
		});
		EdtTestSupport.settle();
		EdtTestSupport.runOnEdt(this::assertAllInView);
	}

	/** A node that is selected in Model is in view when Beliefs shows for the first time. */
	@Test
	public void theNodeSelectedInModelIsInViewInASmallWindowsBeliefs() throws Throwable {
		open("new", 1, 640, 400);
		EdtTestSupport.runOnEdt(() -> {
			window.getGraphPane().selectNode(window.getSingleEntityNetwork().getNode("E"));
			((javax.swing.AbstractButton) named(window, "seeBeliefs")).doClick(0);
		});
		for (int i = 0; i < 50 && (window.isCompiling() || i < 8); i++) { // it compiles first
			Thread.sleep(100);
			EdtTestSupport.settle();
		}
		EdtTestSupport.runOnEdt(() -> {
			BeliefCanvas canvas = window.getBeliefs().getCanvas();
			Rectangle card = canvas.boxOf(window.getSingleEntityNetwork().getNode("E"));
			assertEquals(1, canvas.getZoom(), 0);
			assertTrue("its card " + card + " is in " + canvas.getVisibleRect(), canvas.getVisibleRect().contains(card));
			assertTrue("with room around it", canvas.getVisibleRect().y + canvas.getVisibleRect().height - (card.y + card.height) >= 20);
		});
	}

	/** The top left of a network can be empty: then the topmost node is brought into view. */
	@Test
	public void aSmallWindowNeverOpensOnAnEmptyPlace() throws Throwable {
		file = network -> {
			// one node at the top, far to the right, and one at the left, far down: the top left has neither
			int i = 0;
			for (Node node : network.getNodes()) {
				node.setPosition(i == 0 ? 1100 : 100 + 30 * i, i == 0 ? 100 : 900);
				i++;
			}
		};
		open("new", 1, 640, 400);
		EdtTestSupport.runOnEdt(() -> {
			GraphPane canvas = window.getGraphPane();
			assertEquals(1, canvas.getZoom(), 0);
			Node top = window.getSingleEntityNetwork().getNodes().get(0);
			Rectangle box = SwingUtilities.convertRectangle(canvas, canvas.getNodeUShape(top).getBounds(), window.getJspGraph().getViewport());
			assertTrue("the topmost node is in view: " + box, new Rectangle(window.getJspGraph().getViewport().getSize()).contains(box));
		});
	}

	@Test
	public void aLargeNetworkOpensWholeAlsoInASmallWindow() throws Throwable {
		open("new", 8, 640, 400);
		EdtTestSupport.runOnEdt(() -> {
			// as small as it gets: a network this wide can't be read on a larger canvas either
			assertTrue("" + window.getGraphPane().getZoom(), window.getGraphPane().getZoom() < CanvasZoom.READABLE);
		});
	}

	@Test
	public void aSmallNetworkStaysAt100Percent() throws Throwable {
		open("new", 1);
		EdtTestSupport.runOnEdt(() -> assertEquals(1, window.getGraphPane().getZoom(), 0));
	}

	private String scrollBars() {
		javax.swing.JScrollPane pane = window.getJspGraph();
		return (pane.getHorizontalScrollBar().isVisible() ? "across " : "") + (pane.getVerticalScrollBar().isVisible() ? "down " : "")
				+ "(canvas " + pane.getViewport().getViewSize().width + "x" + pane.getViewport().getViewSize().height + ")";
	}

	/** A scroll bar says that there is more to see. Several sizes, because a pixel of rounding would bring them back. */
	@Test
	public void theScrollBarsShowOnlyWhenThereIsMoreToSee() throws Throwable {
		open("new", 8);
		EdtTestSupport.runOnEdt(() -> assertTrue(scrollBars(), scrollBars().startsWith("(")));
		for (int width = 900; width < 1100; width += 23) {
			int w = width;
			EdtTestSupport.runOnEdt(() -> {
				frame.setSize(w, w - 200);
				frame.validate();
				window.getGraphPane().zoomToFit();
			});
			EdtTestSupport.settle();
			EdtTestSupport.runOnEdt(() -> {
				assertTrue(w + ": " + scrollBars(), scrollBars().startsWith("("));
				assertAllInView();
			});
		}
		EdtTestSupport.runOnEdt(() -> window.getGraphPane().setZoom(1));
		EdtTestSupport.settle();
		EdtTestSupport.runOnEdt(() -> assertTrue(scrollBars(), scrollBars().startsWith("across down ")));
	}

	@Test
	public void theClassicWindowAlwaysShowsItsScrollBars() throws Throwable {
		open("classic", 1);
		EdtTestSupport.runOnEdt(() -> assertTrue(scrollBars(), scrollBars().startsWith("across down ")));
	}

	/** Once it is open, the zoom is the user's. */
	@Test
	public void aLaterChangeOfSizeKeepsTheUsersZoom() throws Throwable {
		open("new", 8);
		EdtTestSupport.runOnEdt(() -> {
			window.getGraphPane().setZoom(0.9);
			frame.setSize(900, 700);
			frame.validate();
		});
		EdtTestSupport.settle();
		EdtTestSupport.runOnEdt(() -> assertEquals(0.9, window.getGraphPane().getZoom(), 0));
	}

	@Test
	public void theClassicWindowDoesNotChange() throws Throwable {
		open("classic", 8);
		EdtTestSupport.runOnEdt(() -> assertEquals(1, window.getGraphPane().getZoom(), 0));
	}

	/** Not a check: pictures of a large network just opened, in both windows, for the pull request. */
	@Test
	public void pictures() throws Throwable {
		for (String style : new String[] {"classic", "new"}) {
			open(style, 3);
			EdtTestSupport.runOnEdt(() -> {
				Component content = frame.getContentPane();
				BufferedImage image = new BufferedImage(content.getWidth(), content.getHeight(), BufferedImage.TYPE_INT_RGB);
				Graphics2D g = image.createGraphics();
				content.paint(g);
				g.dispose();
				File pictures = new File("target/screenshots");
				pictures.mkdirs();
				ImageIO.write(image, "png",
						new File(pictures, "open-fits-" + style + "-" + Locale.getDefault().getLanguage() + ".png"));
				frame.dispose();
			});
			EdtTestSupport.settle();
		}
	}
}
