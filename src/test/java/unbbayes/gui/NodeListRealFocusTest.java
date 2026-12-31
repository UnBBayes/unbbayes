package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.GraphicsEnvironment;
import java.awt.KeyboardFocusManager;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Robot;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.io.File;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;

import javax.swing.JFrame;
import javax.swing.LookAndFeel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;

import unbbayes.controller.MainController;
import unbbayes.io.NetIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * The keyboard in the list of the nodes (#2985), with the real focus, real keys and a real mouse. It runs only on the virtual
 * display of CI, so that it never takes the keyboard or the mouse of somebody who works.
 */
public class NodeListRealFocusTest {

	private String styleBefore;
	private LookAndFeel lookBefore;
	private UnBBayesFrame frame;
	private NetworkWindow window;
	private Robot robot;

	@Before
	public void openAsia() throws Exception {
		Assume.assumeTrue("takes the keyboard and the mouse, so only on CI's own display",
				"true".equals(System.getenv("CI")) && System.getProperty("os.name").startsWith("Linux"));
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		robot = new Robot();
		styleBefore = System.getProperty(WindowStyle.PROPERTY);
		System.setProperty(WindowStyle.PROPERTY, "new");
		ProbabilisticNetwork asia = (ProbabilisticNetwork) new NetIO()
				.load(new File(getClass().getResource("/testCases/asia.net").toURI()));
		on(() -> {
			lookBefore = UIManager.getLookAndFeel();
			FlatLaf.setGlobalExtraDefaults(Theme.uiOverrides(false, WindowStyle.current()));
			UIManager.setLookAndFeel(new FlatLightLaf());
			frame = new MainController().getScreen();
			frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
			window = new NetworkWindow(asia);
			frame.addWindow(window);
			window.setVisible(true);
			frame.setVisible(true);
			frame.toFront();
			return null;
		});
		width(1200);
		waitFor("the window has the keyboard", () -> KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner() != null);
	}

	@After
	public void closeTheWindow() throws Exception {
		if (robot == null) {
			return;
		}
		if (styleBefore == null) {
			System.clearProperty(WindowStyle.PROPERTY);
		} else {
			System.setProperty(WindowStyle.PROPERTY, styleBefore);
		}
		on(() -> {
			if (frame != null) {
				frame.dispose();
			}
			FlatLaf.setGlobalExtraDefaults(null);
			UIManager.setLookAndFeel(lookBefore);
			return null;
		});
	}

	private static <T> T on(Callable<T> step) throws Exception {
		FutureTask<T> task = new FutureTask<>(step);
		SwingUtilities.invokeAndWait(task);
		return task.get();
	}

	/** The display answers a key or a click a little later. */
	private static void waitFor(String what, Callable<Boolean> condition) throws Exception {
		long end = System.nanoTime() + 5_000_000_000L;
		while (!on(condition)) {
			assertTrue(what + "; the focus is on "
					+ KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner(), System.nanoTime() < end);
			Thread.sleep(10);
		}
	}

	/** Lets every request for the keyboard arrive, also a wrong one. */
	private static void settle() throws Exception {
		Thread.sleep(200);
		on(() -> null);
	}

	private void width(int width) throws Exception {
		on(() -> {
			frame.setBounds(0, 0, width, 800);
			return null;
		});
		settle();
		on(() -> {
			window.setSize(frame.getContentPane().getSize());
			frame.validate();
			return null;
		});
		settle();
	}

	private ModelColumns columns() {
		return window.getNetWindowEdition().getModelColumns();
	}

	private NodeListPanel list() {
		return columns().getNodeList();
	}

	private void press(int key) {
		robot.keyPress(key);
		robot.keyRelease(key);
	}

	/** Lets the keys go only when the filter has the keyboard, as fingers do: the canvas doesn't hear it then. */
	private void pressFind() throws Exception {
		robot.keyPress(KeyEvent.VK_CONTROL);
		robot.keyPress(KeyEvent.VK_F);
		try {
			waitFor("the find key goes to the filter", () -> list().getFilterField().isFocusOwner());
		} finally {
			robot.keyRelease(KeyEvent.VK_F);
			robot.keyRelease(KeyEvent.VK_CONTROL);
		}
		settle();
	}

	private void click(Component part, int x, int y) throws Exception {
		Point at = on(() -> {
			Point corner = part.getLocationOnScreen();
			corner.translate(x, y);
			return corner;
		});
		robot.mouseMove(at.x, at.y);
		robot.mousePress(InputEvent.BUTTON1_DOWN_MASK);
		robot.mouseRelease(InputEvent.BUTTON1_DOWN_MASK);
	}

	/** The row is chosen in the list and on the canvas, and the next key is for the list. */
	private void assertChosen(int row) throws Exception {
		Node node = on(() -> list().getList().getModel().getElementAt(row));
		waitFor("row " + row + " is chosen, and not " + on(() -> list().getSelectedNode()), () -> list().getSelectedNode() == node);
		settle();
		assertEquals(java.util.Collections.singletonList(node), on(() -> window.getGraphPane().getSelectedGroup()));
		assertTrue("the list keeps the keyboard", on(() -> list().getList().isFocusOwner()));
	}

	@Test
	public void theArrowsGoOnAfterAClickOnARow() throws Exception {
		Rectangle row = on(() -> list().getList().getCellBounds(2, 2));
		click(list().getList(), row.x + 20, row.y + row.height / 2);
		assertChosen(2);
		press(KeyEvent.VK_DOWN);
		assertChosen(3);
		press(KeyEvent.VK_DOWN);
		assertChosen(4);
		press(KeyEvent.VK_UP);
		assertChosen(3);
	}

	/** In a narrow window, where the list lies over the canvas and Enter closes it. */
	@Test
	public void fromTheFindKeyToANodeWithoutTheMouse() throws Exception {
		width(700);
		on(() -> window.getGraphPane().requestFocusInWindow());
		waitFor("the canvas has the keyboard", () -> window.getGraphPane().isFocusOwner());
		pressFind();
		for (int row = 0; row < 3; row++) {
			press(KeyEvent.VK_DOWN);
			assertChosen(row);
			assertTrue("somebody still looks for a row", on(() -> columns().isListOpen()));
		}
		press(KeyEvent.VK_ENTER);
		waitFor("Enter closes the list", () -> !columns().isListOpen());
		waitFor("and the canvas has the keyboard", () -> window.getGraphPane().isFocusOwner());
	}

	private Node node(String name) {
		return window.getSingleEntityNetwork().getNode(name);
	}

	/** Where the middle of the node is on the canvas. */
	private Point middle(String name) throws Exception {
		return on(() -> {
			Rectangle place = window.getGraphPane().getNodeUShape(node(name)).getBounds();
			java.awt.geom.Point2D at = window.getGraphPane()
					.toView(new java.awt.geom.Point2D.Double(place.getCenterX(), place.getCenterY()));
			return new Point((int) at.getX(), (int) at.getY());
		});
	}

	private void clickNode(String name) throws Exception {
		Point at = middle(name);
		click(window.getGraphPane(), at.x, at.y);
		settle();
	}

	private java.util.Set<Node> selected() throws Exception {
		return on(() -> new java.util.HashSet<Node>(window.getGraphPane().getSelectedGroup()));
	}

	/** The canvas doesn't hear that Ctrl is let go, because the filter has the keyboard by then. */
	@Test
	public void theFindKeyDoesNotLeaveCtrlDownOnTheCanvas() throws Exception {
		clickNode("L");
		pressFind();
		press(KeyEvent.VK_ENTER);
		waitFor("the first node is chosen", () -> list().getSelectedNode() == list().getList().getModel().getElementAt(0));
		String place = on(() -> String.valueOf(node("L").getPosition()));
		Point from = middle("L");
		Point corner = on(() -> window.getGraphPane().getLocationOnScreen());
		robot.mouseMove(corner.x + from.x, corner.y + from.y);
		robot.mousePress(InputEvent.BUTTON1_DOWN_MASK);
		for (int step = 1; step <= 8; step++) {
			robot.mouseMove(corner.x + from.x + 5 * step, corner.y + from.y + 5 * step);
			robot.delay(20);
		}
		robot.mouseRelease(InputEvent.BUTTON1_DOWN_MASK);
		waitFor("the node can be dragged", () -> !place.equals(String.valueOf(node("L").getPosition())));
		assertEquals("alone", java.util.Collections.singleton(node("L")), selected());
	}

	@Test
	public void ctrlStillAddsToTheSelection() throws Exception {
		clickNode("L");
		robot.keyPress(KeyEvent.VK_CONTROL);
		try {
			clickNode("B");
			clickNode("E");
		} finally {
			robot.keyRelease(KeyEvent.VK_CONTROL);
		}
		assertEquals(new java.util.HashSet<Node>(java.util.Arrays.asList(node("L"), node("B"), node("E"))), selected());
	}

	/** The first click opens the table above the canvas, which used to make the canvas forget that Ctrl is down (#4501). */
	@Test
	public void ctrlAddsAlsoWhenNothingWasChosenBefore() throws Exception {
		robot.keyPress(KeyEvent.VK_CONTROL);
		try {
			clickNode("L");
			clickNode("B");
			clickNode("E");
		} finally {
			robot.keyRelease(KeyEvent.VK_CONTROL);
		}
		assertEquals(new java.util.HashSet<Node>(java.util.Arrays.asList(node("L"), node("B"), node("E"))), selected());
	}

	@Test
	public void theArcToolStaysOnAfterTheFindKey() throws Exception {
		clickNode("L");
		on(() -> {
			window.getGraphPane().setAction(GraphAction.CREATE_EDGE);
			return window.getGraphPane().requestFocusInWindow();
		});
		waitFor("the canvas has the keyboard", () -> window.getGraphPane().isFocusOwner());
		pressFind();
		assertEquals(unbbayes.draw.UCanvas.STATE_CONNECT_COMP, on(() -> window.getGraphPane().getState()));
	}
}
