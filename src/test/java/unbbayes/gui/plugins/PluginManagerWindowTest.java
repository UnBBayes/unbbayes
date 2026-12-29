package unbbayes.gui.plugins;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.GraphicsEnvironment;
import java.awt.KeyboardFocusManager;
import java.awt.Robot;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;

import javax.swing.AbstractButton;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.Assume;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.gui.plugins.PluginListPanel.View;

import unbbayes.util.extension.install.Shelf;

/** The window of the plug-in manager on a display (#4069), and how UnBBayes starts again. */
public class PluginManagerWindowTest {

	/** From the field where the focus is first, with the Tab key: the list is one stop, and so are the two views. */
	private static final List<String> STOPS = Arrays.asList("search", "noticeButton", "card.unbbayes.metaphor", "button.unbbayes.metaphor", "card.River.flow",
			"button.River.flow", "row.unbbayes.learning", "button.unbbayes.learning", "openFolder", "last", "cross", "view.INSTALLED", "search");

	@Rule
	public TemporaryFolder root = new TemporaryFolder();

	private JFrame frame;
	private Component glass;
	private PluginManagerWindow window;
	private Shelf shelf;

	private void open() throws Exception {
		open(View.INSTALLED);
	}

	private void open(View view) throws Exception {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		shelf = Shelf.drawn(root.getRoot(), Drawn.read(), false, null);
		on(() -> {
			frame = new JFrame("UnBBayes");
			frame.setBounds(40, 40, 1100, 760);
			frame.setVisible(true);
			glass = frame.getGlassPane();
			window = new PluginManagerWindow(frame, shelf.shelf, Locale.ENGLISH, view, again -> { });
			return null;
		});
		shelf.check();
		SwingUtilities.invokeLater(() -> window.setVisible(true)); // returns when it is closed
		waitFor("the window is there", () -> window.isShowing());
	}

	@After
	public void close() throws Exception {
		if (frame != null) {
			on(() -> {
				window.dispose();
				frame.dispose();
				return null;
			});
		}
	}

	private static <T> T on(Callable<T> step) throws Exception {
		FutureTask<T> task = new FutureTask<>(step);
		SwingUtilities.invokeAndWait(task);
		return task.get();
	}

	private static String focused() {
		Component focused = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
		return focused == null ? null : focused.getName();
	}

	private static void waitFor(String what, Callable<Boolean> condition) throws Exception {
		long end = System.nanoTime() + 5_000_000_000L;
		while (!on(condition)) {
			assertTrue(what + "; the focus is on " + focused(), System.nanoTime() < end);
			Thread.sleep(10);
		}
	}

	@Test
	public void itStandsOverTheDarkerMainWindow() throws Exception {
		open();
		on(() -> {
			assertTrue(frame.getBounds().contains(window.getBounds()));
			assertTrue("the main window is darker", frame.getGlassPane() != glass && frame.getGlassPane().isVisible());
			window.dispose();
			return null;
		});
		waitFor("the main window is as before", () -> frame.getGlassPane() == glass);
		assertSame(glass, frame.getGlassPane());
	}

	/** From <i>More plug-ins</i> on the start page (#2992). */
	@Test
	public void itOpensAtTheViewThatWasAskedFor() throws Exception {
		open(View.MORE);
		on(() -> {
			assertTrue(((AbstractButton) PluginManagerPicturesTest.find(window, "view.MORE")).isSelected());
			assertFalse(((AbstractButton) PluginManagerPicturesTest.find(window, "view.INSTALLED")).isSelected());
			return null;
		});
	}

	@Test
	public void theTabKeyGoesThroughEverythingOnce() throws Exception {
		open();
		List<String> stops = on(() -> {
			List<String> all = new ArrayList<String>();
			Component each = PluginManagerPicturesTest.find(window, "search");
			all.add(each.getName());
			for (int i = 1; i < STOPS.size(); i++) {
				each = window.getContentPane().getFocusTraversalPolicy().getComponentAfter(window.getContentPane(), each);
				all.add(each == null ? "nothing" : each.getName());
			}
			return all;
		});
		assertEquals(STOPS, stops);
		List<String> back = on(() -> {
			List<String> all = new ArrayList<String>();
			Component each = PluginManagerPicturesTest.find(window, "search");
			all.add(each.getName());
			for (int i = 1; i < STOPS.size(); i++) {
				each = window.getContentPane().getFocusTraversalPolicy().getComponentBefore(window.getContentPane(), each);
				all.add(each == null ? "nothing" : each.getName());
			}
			Collections.reverse(all);
			return all;
		});
		assertEquals(STOPS, back);
	}

	/** The whole way with real keys. It takes the keyboard, so it runs only on the virtual display of CI. */
	@Test
	public void itWorksByKeyboard() throws Exception {
		Assume.assumeTrue("takes the keyboard, so only on CI's own display", "true".equals(System.getenv("CI")) && System.getProperty("os.name").startsWith("Linux"));
		open();
		waitFor("the focus is in the search field", () -> "search".equals(focused()));
		Robot robot = new Robot();
		for (String stop : STOPS.subList(1, STOPS.indexOf("row.unbbayes.learning") + 1)) {
			press(robot, KeyEvent.VK_TAB);
			waitFor(stop, () -> stop.equals(focused()));
		}
		press(robot, KeyEvent.VK_DOWN);
		waitFor("the next row", () -> "row.unbbayes.learning.incrementalLearning".equals(focused()));
		press(robot, KeyEvent.VK_DOWN);
		waitFor("the next theme", () -> "row.unbbayes.prs.mebn".equals(focused()));
		press(robot, KeyEvent.VK_END);
		waitFor("the last row", () -> "row.Soil.moisture".equals(focused()));
		press(robot, KeyEvent.VK_HOME);
		waitFor("the first row", () -> "row.unbbayes.learning".equals(focused()));
		press(robot, KeyEvent.VK_ENTER);
		waitFor("the title of its page", () -> "pageTitle".equals(focused()));
		press(robot, KeyEvent.VK_TAB);
		waitFor("the main button of the page", () -> "pageMain".equals(focused()));
		press(robot, KeyEvent.VK_ESCAPE);
		waitFor("back to the same row", () -> "row.unbbayes.learning".equals(focused()));
		press(robot, KeyEvent.VK_TAB);
		waitFor("the button of the row", () -> "button.unbbayes.learning".equals(focused()));
		press(robot, KeyEvent.VK_SPACE);
		shelf.await(() -> !shelf.shelf.in(unbbayes.util.extension.install.PluginEntry.State.UPDATED).isEmpty() && shelf.shelf.getBatch().isEmpty());
		waitFor("the button that replaced the old one", () -> "button.unbbayes.learning".equals(focused()));
		press(robot, KeyEvent.VK_ESCAPE);
		waitFor("Esc closes it", () -> !window.isShowing());
	}

	private static void press(Robot robot, int key) {
		robot.keyPress(key);
		robot.keyRelease(key);
		robot.waitForIdle();
	}

	@Test
	public void itStartsAgainTheWayItWasStarted() {
		Properties system = new Properties();
		system.setProperty("java.home", System.getProperty("java.home"));
		system.setProperty("java.class.path", "unbbayes.jar");
		List<String> command = Restarter.getCommand(system, Arrays.asList("-Xmx2g", "-agentlib:jdwp=transport=dt_socket", "-Dunbbayes.window=new"));
		assertTrue(command.get(0), command.get(0).startsWith(System.getProperty("java.home")));
		assertEquals("without the debugger, whose port is in use", Arrays.asList("-Xmx2g", "-Dunbbayes.window=new", "-cp", "unbbayes.jar", "unbbayes.Main"),
				command.subList(1, command.size()));
		system.setProperty("jpackage.app-path", command.get(0));
		assertEquals("the installed program has its own launcher", Collections.singletonList(command.get(0)), Restarter.getCommand(system, Collections.emptyList()));
		system.setProperty("jpackage.app-path", "not there");
		assertEquals(null, Restarter.getCommand(system, Collections.emptyList()));
		assertFalse("a program that isn't there", Restarter.start(Collections.singletonList("/not/there")));
	}
}
