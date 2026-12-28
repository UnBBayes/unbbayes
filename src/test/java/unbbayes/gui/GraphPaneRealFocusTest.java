package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.GraphicsEnvironment;
import java.awt.KeyboardFocusManager;
import java.awt.Point;
import java.awt.Robot;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;

import javax.swing.JDesktopPane;
import javax.swing.JFrame;
import javax.swing.JScrollBar;
import javax.swing.JTextField;
import javax.swing.LookAndFeel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

import com.formdev.flatlaf.FlatLightLaf;

import unbbayes.draw.UShape;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * Who has the keyboard when the canvas draws itself again (issue #4130), with the real focus, real keys and a real mouse. It runs
 * only on the virtual display of CI, so that it never takes the keyboard or the mouse of somebody who works.
 */
public class GraphPaneRealFocusTest {

	private LookAndFeel theme;
	private JFrame frame;
	private JTextField field;
	private NetworkWindow window;
	private ProbabilisticNode node;
	private Robot robot;

	@Before
	public void openAWindowWithASelectedNode() throws Exception {
		Assume.assumeTrue("takes the keyboard and the mouse, so only on CI's own display",
				"true".equals(System.getenv("CI")) && System.getProperty("os.name").startsWith("Linux"));
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		robot = new Robot();
		on(() -> {
			theme = UIManager.getLookAndFeel();
			UIManager.setLookAndFeel(new FlatLightLaf()); // the program's own
			ProbabilisticNetwork network = new ProbabilisticNetwork("Keyboard");
			node = new ProbabilisticNode();
			node.setName("Hot");
			node.appendState("yes");
			node.appendState("no");
			node.getProbabilityFunction().addVariable(node);
			node.setPosition(200, 100);
			network.addNode(node);
			window = new NetworkWindow(network);
			field = new JTextField("pres");
			JDesktopPane desktop = new JDesktopPane();
			frame = new JFrame();
			frame.add(field, BorderLayout.NORTH); // stands for the fields above the canvas
			frame.add(desktop, BorderLayout.CENTER);
			frame.setBounds(20, 20, 900, 650);
			desktop.add(window);
			window.setBounds(0, 0, 850, 560);
			window.setVisible(true);
			frame.setVisible(true);
			frame.toFront();
			window.getGraphPane().update();
			field.requestFocus();
			return null;
		});
		waitFor("the window has the keyboard", () -> KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner() != null);
		settle();
		click(shape());
		waitFor("a click on a node gives the canvas the keyboard", () -> window.getGraphPane().isFocusOwner());
	}

	@After
	public void closeTheWindow() throws Exception {
		if (frame != null) {
			on(() -> {
				window.dispose();
				frame.dispose();
				UIManager.setLookAndFeel(theme);
				return null;
			});
		}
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

	private UShape shape() throws Exception {
		return on(() -> window.getGraphPane().getNodeUShape(node));
	}

	private void click(Component part) throws Exception {
		Point at = on(() -> {
			Point corner = part.getLocationOnScreen();
			corner.translate(part.getWidth() / 2, part.getHeight() / 2);
			return corner;
		});
		robot.mouseMove(at.x, at.y);
		robot.mousePress(InputEvent.BUTTON1_DOWN_MASK);
		robot.mouseRelease(InputEvent.BUTTON1_DOWN_MASK);
	}

	/** Moves the scroll bar of the canvas, as another height of the panel above it does. The canvas then draws all shapes again. */
	private void scroll() {
		UShape before = window.getGraphPane().getNodeUShape(node);
		JScrollBar bar = window.getJspGraph().getVerticalScrollBar();
		bar.setValue(bar.getValue() == 0 ? 10 : 0);
		assertTrue("the shapes are new ones", before != window.getGraphPane().getNodeUShape(node));
		assertEquals("the node stays selected", UShape.STATE_SELECTED, window.getGraphPane().getNodeUShape(node).getState());
	}

	/** Lets every request for the keyboard arrive, also a wrong one. */
	private static void settle() throws Exception {
		Thread.sleep(300);
		on(() -> null);
	}

	@Test
	public void aFieldThatAskedForTheKeyboardGetsItAndKeepsIt() throws Exception {
		on(() -> {
			field.requestFocusInWindow(); // it comes only after this step
			scroll();
			return null;
		});
		settle();
		waitFor("the field has the keyboard", () -> field.isFocusOwner());
		robot.keyPress(KeyEvent.VK_END);
		robot.keyRelease(KeyEvent.VK_END);
		robot.keyPress(KeyEvent.VK_BACK_SPACE);
		robot.keyRelease(KeyEvent.VK_BACK_SPACE);
		waitFor("Backspace deletes a letter", () -> "pre".equals(field.getText()));
		assertEquals("and no node", 1, (int) on(() -> window.getNet().getNodeCount()));
	}

	@Test
	public void scrollingLeavesTheKeyboardInTheField() throws Exception {
		click(field);
		waitFor("a click gives the field the keyboard", () -> field.isFocusOwner());
		on(() -> {
			scroll();
			return null;
		});
		settle();
		assertTrue("the field still has it", on(() -> field.isFocusOwner()));
	}

	@Test
	public void theCanvasKeepsTheKeyboardAfterAClickOnIt() throws Exception {
		on(() -> {
			scroll();
			return null;
		});
		settle();
		assertTrue("the canvas still has it", on(() -> window.getGraphPane().isFocusOwner()));
	}

	@Test
	public void deleteStillDeletesTheNodeThatWasClicked() throws Exception {
		on(() -> {
			scroll();
			return null;
		});
		settle();
		robot.keyPress(KeyEvent.VK_DELETE);
		robot.keyRelease(KeyEvent.VK_DELETE);
		waitFor("the node is deleted", () -> window.getNet().getNodeCount() == 0);
	}

	/** The field for a name on a node goes away with its shape. The keyboard goes to the canvas, and not nowhere. */
	@Test
	public void theCanvasTakesTheKeyboardFromANameThatGoesAway() throws Exception {
		on(() -> {
			window.getGraphPane().getNodeUShape(node).setState(UShape.STATE_WAIT_EDIT, null);
			return null;
		});
		waitFor("the name has the keyboard", () -> {
			Component owner = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
			return owner != null && owner != window.getGraphPane() && SwingUtilities.isDescendingFrom(owner, window.getGraphPane());
		});
		on(() -> {
			window.getGraphPane().updateKeepingSelection();
			return null;
		});
		settle();
		assertTrue("the canvas has it", on(() -> window.getGraphPane().isFocusOwner()));
	}
}
