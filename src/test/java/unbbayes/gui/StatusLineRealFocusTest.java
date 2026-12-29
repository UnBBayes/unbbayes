package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.GraphicsEnvironment;
import java.awt.KeyboardFocusManager;
import java.awt.Point;
import java.awt.Robot;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;

import javax.swing.JFrame;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.LookAndFeel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

import com.formdev.flatlaf.FlatLightLaf;

/**
 * The status line's list of warnings with the real keyboard focus, real keys and a real mouse (issue #2877). It runs only on
 * the virtual display of CI, so that it never takes the keyboard or the mouse of somebody who works; {@link StatusLineTest}
 * has the tests for every computer.
 */
public class StatusLineRealFocusTest {

	private LookAndFeel theme;
	private JFrame window;
	private JTextField before;
	private StatusLine line;
	private Robot robot;

	@Before
	public void openAWindowWithTheFocus() throws Exception {
		Assume.assumeTrue("takes the keyboard and the mouse, so only on CI's own display",
				"true".equals(System.getenv("CI")) && System.getProperty("os.name").startsWith("Linux"));
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		robot = new Robot();
		on(() -> {
			theme = UIManager.getLookAndFeel();
			UIManager.setLookAndFeel(new FlatLightLaf()); // the program's own
			List<String> warnings = new ArrayList<>();
			for (int i = 1; i <= 100; i++) { // more than the list shows at once
				warnings.add("Warning " + i);
			}
			line = new StatusLine();
			line.setWarnings(warnings);
			before = new JTextField();
			window = new JFrame();
			window.add(before, BorderLayout.NORTH);
			window.add(line, BorderLayout.SOUTH);
			window.setBounds(50, 50, 600, 400);
			window.setVisible(true);
			window.toFront();
			before.requestFocus();
			return null;
		});
		waitFor("the window has the keyboard", () -> before.isFocusOwner());
	}

	@After
	public void closeTheWindow() throws Exception {
		if (window != null) {
			on(() -> {
				window.dispose();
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

	private void type(int key) {
		robot.keyPress(key);
		robot.keyRelease(key);
	}

	private void clickTheCount() throws Exception {
		Point at = on(() -> {
			Point corner = line.getWarningCount().getLocationOnScreen();
			corner.translate(line.getWarningCount().getWidth() / 2, line.getWarningCount().getHeight() / 2);
			return corner;
		});
		robot.mouseMove(at.x, at.y);
		robot.mousePress(InputEvent.BUTTON1_DOWN_MASK);
		robot.mouseRelease(InputEvent.BUTTON1_DOWN_MASK);
	}

	private boolean isOpen() {
		JPopupMenu list = line.getOpenList();
		return list != null && list.isVisible();
	}

	private JScrollPane list() {
		return (JScrollPane) line.getOpenList().getComponent(0);
	}

	private boolean listHasTheFocus() {
		Component focused = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
		return isOpen() && focused != null && SwingUtilities.isDescendingFrom(focused, list());
	}

	@Test
	public void theKeyboardOpensScrollsAndClosesTheList() throws Exception {
		type(KeyEvent.VK_TAB);
		waitFor("Tab reaches the number of warnings", () -> line.getWarningCount().isFocusOwner());
		type(KeyEvent.VK_SPACE);
		waitFor("the open list has the focus", this::listHasTheFocus);
		assertEquals(0, (int) on(() -> list().getVerticalScrollBar().getValue()));
		type(KeyEvent.VK_DOWN);
		waitFor("the arrow scrolls it", () -> list().getVerticalScrollBar().getValue() > 0);
		type(KeyEvent.VK_UP);
		waitFor("and back", () -> list().getVerticalScrollBar().getValue() == 0);
		type(KeyEvent.VK_ESCAPE);
		waitFor("Esc gives the focus back to the number", () -> !isOpen() && line.getWarningCount().isFocusOwner());
	}

	@Test
	public void aSecondClickClosesTheList() throws Exception {
		clickTheCount();
		waitFor("the first click opens it", this::listHasTheFocus);
		clickTheCount();
		waitFor("the second closes it", () -> !isOpen());
		EdtTestSupport.settle(); // the click's last event could open it again
		assertFalse("and doesn't open it again", on(this::isOpen));
		assertTrue("the number has the focus", on(() -> line.getWarningCount().isFocusOwner()));
	}

	@Test
	public void theKeyboardReachesTheActionAndTheFocusComesBack() throws Exception {
		for (int key : new int[] {KeyEvent.VK_ENTER, KeyEvent.VK_SPACE}) {
			boolean[] undone = new boolean[1];
			on(() -> {
				line.setText("Nodes arranged.", "Undo", () -> undone[0] = true);
				return null;
			});
			type(KeyEvent.VK_TAB);
			waitFor("Tab reaches the action", () -> line.getAction().isFocusOwner());
			type(key);
			waitFor("the key runs it", () -> undone[0]);
			waitFor("the focus is back", () -> before.isFocusOwner());
		}
	}

	@Test
	public void aNewTextGivesTheFocusOfTheActionBack() throws Exception {
		on(() -> {
			line.setText("Nodes arranged.", "Undo", () -> { });
			return null;
		});
		type(KeyEvent.VK_TAB);
		waitFor("Tab reaches the action", () -> line.getAction().isFocusOwner());
		on(() -> {
			line.setText("Saved.");
			return null;
		});
		waitFor("the focus is back", () -> before.isFocusOwner());
	}
}
