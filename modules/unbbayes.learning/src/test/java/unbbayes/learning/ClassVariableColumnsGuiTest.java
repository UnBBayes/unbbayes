package unbbayes.learning;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicReference;

import javax.swing.AbstractButton;
import javax.swing.JCheckBox;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JRadioButton;
import javax.swing.JToolBar;
import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.AfterClass;
import org.junit.Assume;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import unbbayes.controller.MainController;
import unbbayes.gui.LearningPNEditionDialog;
import unbbayes.gui.UnBBayesFrame;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * TAN and BAN use the class variable the user chose, whichever columns are left out (#3432). The class variable's place among the
 * file's columns was used as its place among the variables learned from: with a column left out before it, the learning failed or
 * took another variable as the class, with no message. Drives the real dialogs; needs a display, skipped when headless.
 */
public class ClassVariableColumnsGuiTest {

	/** Ends a test that waits for a window (#5119). */
	@org.junit.Rule
	public final unbbayes.gui.WindowTimeLimit windowLimit = new unbbayes.gui.WindowTimeLimit();

	private static String userHome;

	private OffTheEventThread offTheEventThread;
	private UnBBayesFrame frame;
	private final AtomicReference<ProbabilisticNetwork> shown = new AtomicReference<ProbabilisticNetwork>();
	private final AtomicReference<Throwable> failure = new AtomicReference<Throwable>();
	private MainController controller;

	/** A user folder of its own, so the main window reads no real configuration. */
	@BeforeClass
	public static void emptyHome() throws Exception {
		userHome = System.getProperty("user.home");
		System.setProperty("user.home", Files.createTempDirectory("class-variable-home").toString());
	}

	@AfterClass
	public static void restoreHome() {
		System.setProperty("user.home", userHome);
	}

	@Before
	public void openTheMainWindow() throws Exception {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		controller = OrdenationWindowBootstrapGuiTest.onEdt(new Callable<MainController>() {
			public MainController call() {
				MainController c = new MainController() {
					@Override
					public void showProbabilisticNetwork(ProbabilisticNetwork net) {
						shown.set(net);
						super.showProbabilisticNetwork(net);
					}
				};
				c.getScreen().setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
				return c;
			}
		});
		frame = controller.getScreen();
		offTheEventThread = OffTheEventThread.install();
	}

	@After
	public void close() throws Exception {
		if (offTheEventThread != null) {
			offTheEventThread.uninstall();
		}
		// closing the dialogs also ends a path a failed test left open
		OrdenationWindowBootstrapGuiTest.onEdt(new Callable<Void>() {
			public Void call() {
				for (Window window : Window.getWindows()) {
					if (window instanceof JDialog && window.isShowing()) {
						window.dispose();
					}
				}
				if (frame != null) {
					frame.dispose();
				}
				return null;
			}
		});
	}

	/** The place of the class variable among all columns is past the end of those left. */
	@Test(timeout = 120000)
	public void tanUsesTheLastColumnAsTheClassWhenOneBeforeItIsLeftOut() throws Exception {
		learn(false, "age,smoking,secret,cancer", "cancer", "secret", false);
	}

	@Test(timeout = 120000)
	public void banUsesTheLastColumnAsTheClassWhenOneBeforeItIsLeftOut() throws Exception {
		learn(true, "age,smoking,secret,cancer", "cancer", "secret", false);
	}

	/** The old place holds another variable, so nothing failed and the class was wrong. */
	@Test(timeout = 120000)
	public void tanKeepsTheClassWhenAnotherColumnWouldTakeItsPlace() throws Exception {
		learn(false, "secret,age,cancer,smoking", "age", "secret", false);
	}

	@Test(timeout = 120000)
	public void banKeepsTheClassWhenAnotherColumnWouldTakeItsPlace() throws Exception {
		learn(true, "secret,age,cancer,smoking", "age", "secret", false);
	}

	/** BAN's ordering window reorders the variables, the class variable among them. */
	@Test(timeout = 120000)
	public void banKeepsTheClassWhenItIsMovedInTheOrder() throws Exception {
		learn(true, "age,smoking,secret,cancer", "cancer", "secret", true);
	}

	@Test(timeout = 120000)
	public void banKeepsTheFirstColumnAsTheClassWhenItIsMovedInTheOrder() throws Exception {
		learn(true, "secret,age,cancer,smoking", "age", "secret", true);
	}

	private void learn(final boolean ban, String header, final String classVariable, final String leftOut, boolean move)
			throws Exception {
		StringBuilder rows = new StringBuilder(header).append('\n');
		for (int i = 0; i < 40; i++) {
			rows.append("y").append(i % 2).append(",y").append(i / 2 % 2).append(",y").append(i / 4 % 2).append(",y")
					.append(i % 3 % 2).append('\n');
		}
		final File data = File.createTempFile("class-variable", ".csv");
		data.deleteOnExit();
		Files.write(data.toPath(), rows.toString().getBytes(StandardCharsets.UTF_8));
		SwingUtilities.invokeLater(new Runnable() {
			public void run() {
				try {
					if (ban) {
						new ConstructionController(data, controller, 0, true);
					} else {
						new ConstructionController(data, controller, 0);
					}
				} catch (Throwable t) {
					failure.set(t);
				}
			}
		});

		clickLater(button(waitFor("CompactFileWindow"), LearningWindows.text("no")));

		// the class variable, then the variables: the class variable's box can't be cleared
		final JDialog classes = waitFor("ChooseVariablesWindow");
		onEdt(new Callable<Void>() {
			public Void call() {
				for (JRadioButton choice : all(classes, JRadioButton.class)) {
					choice.setSelected(choice.getText().equals(classVariable));
				}
				return null;
			}
		});
		clickLater(button(classes, LearningWindows.text("ok")));
		final JDialog variables = waitForAnother("ChooseVariablesWindow", classes);
		onEdt(new Callable<Void>() {
			public Void call() {
				for (JCheckBox box : all(variables, JCheckBox.class)) {
					boolean isClass = box.getText().equals(classVariable);
					assertEquals(box.getText(), !isClass, box.isEnabled());
					if (isClass) {
						assertEquals(LearningWindows.text("classVariableAlwaysUsed"), box.getToolTipText());
						box.doClick(0); // does nothing
						assertTrue(box.isSelected());
					} else if (box.getText().equals(leftOut)) {
						box.setSelected(false);
					}
				}
				return null;
			}
		});
		clickLater(button(variables, LearningWindows.text("ok")));

		if (ban) { // TAN has no window for the algorithm
			final JDialog order = waitFor("OrdenationWindow");
			if (move) {
				onEdt(new Callable<Void>() {
					public Void call() {
						JList<?> list = find(order, JList.class, null);
						list.setSelectedValue(classVariable, false);
						int at = list.getSelectedIndex();
						find(order, AbstractButton.class, LearningWindows.text(at > 0 ? "up" : "down")).doClick(0);
						assertEquals(at > 0 ? at - 1 : 1, list.getSelectedIndex());
						return null;
					}
				});
			}
			clickLater(button(order, LearningWindows.text("continue")));
		}
		final JDialog structure = waitFor(LearningPNEditionDialog.class.getSimpleName());
		clickLater(onEdt(new Callable<AbstractButton>() {
			public AbstractButton call() {
				return (AbstractButton) find(structure, JToolBar.class, null).getComponent(1);
			}
		}));
		for (int i = 0; i < 1200 && shown.get() == null && failure.get() == null; i++) {
			failOnAMessage();
			Thread.sleep(50);
		}
		if (failure.get() != null) {
			throw new AssertionError("the learning path failed", failure.get());
		}
		ProbabilisticNetwork net = shown.get();
		assertNotNull("the network was shown", net);
		assertEquals(3, net.getNodes().size());
		assertTrue(net.getNode(classVariable).getParents().isEmpty());
		for (Node node : net.getNodes()) {
			assertFalse(node.getName(), node.getName().equals(leftOut));
			if (!node.getName().equals(classVariable)) {
				assertTrue(node.getName() + " has the class as a parent", node.getParents().contains(net.getNode(classVariable)));
			}
		}
	}

	/** Waits for a showing dialog of this class other than the one given, which closes. */
	private JDialog waitForAnother(final String simpleName, final JDialog before) throws Exception {
		for (int i = 0; i < 1200; i++) {
			JDialog found = waitFor(simpleName);
			if (found != before) {
				return found;
			}
			Thread.sleep(50);
		}
		throw new AssertionError("a second " + simpleName + " did not open");
	}

	/** Waits for a showing dialog of the class with this simple name; fails on a message box or the path's error. */
	private JDialog waitFor(final String simpleName) throws Exception {
		for (int i = 0; i < 1200; i++) {
			if (failure.get() != null) {
				throw new AssertionError("the learning path failed before " + simpleName, failure.get());
			}
			failOnAMessage();
			JDialog found = onEdt(new Callable<JDialog>() {
				public JDialog call() {
					return showing(simpleName);
				}
			});
			if (found != null) {
				return found;
			}
			Thread.sleep(50);
		}
		throw new AssertionError(simpleName + " did not open");
	}

	/** @return the showing dialog of the class with this simple name; null if none. On the event thread. */
	private static JDialog showing(String simpleName) {
		for (Window window : Window.getWindows()) {
			if (window instanceof JDialog && window.isShowing()
					&& window.getClass().getSimpleName().equals(simpleName)) {
				return (JDialog) window;
			}
		}
		return null;
	}

	/** Fails, closing it, if a message box shows: none is expected on this path. */
	private static void failOnAMessage() throws Exception {
		String message = onEdt(new Callable<String>() {
			public String call() {
				for (Window window : Window.getWindows()) {
					if (window instanceof JDialog && window.isShowing()) {
						JOptionPane pane = find((JDialog) window, JOptionPane.class, null);
						if (pane != null) {
							window.dispose();
							return String.valueOf(pane.getMessage());
						}
					}
				}
				return null;
			}
		});
		if (message != null) {
			fail("unexpected message: " + message);
		}
	}

	private static <T> T onEdt(Callable<T> task) throws Exception {
		return OrdenationWindowBootstrapGuiTest.onEdt(task);
	}

	private static AbstractButton button(final JDialog dialog, final String text) throws Exception {
		AbstractButton button = onEdt(new Callable<AbstractButton>() {
			public AbstractButton call() {
				return find(dialog, AbstractButton.class, text);
			}
		});
		assertNotNull(dialog.getClass().getSimpleName() + " has no button " + text, button);
		return button;
	}

	/** Clicks later on the event thread: the click opens the next modal window, which blocks until it closes. */
	private static void clickLater(final AbstractButton button) {
		SwingUtilities.invokeLater(new Runnable() {
			public void run() {
				button.doClick();
			}
		});
	}

	/**
	 * @return the first component of {@code type} under {@code root}, depth first; with {@code text}, the first
	 *         button with that text
	 */
	private static <T> T find(Container root, Class<T> type, String text) {
		for (T found : all(root, type)) {
			if (text == null || (found instanceof AbstractButton && text.equals(((AbstractButton) found).getText()))) {
				return found;
			}
		}
		return null;
	}

	/** @return every component of {@code type} under {@code root}, depth first, in order */
	private static <T> List<T> all(Container root, Class<T> type) {
		List<T> found = new ArrayList<T>();
		for (Component child : root.getComponents()) {
			if (type.isInstance(child)) {
				found.add(type.cast(child));
			}
			if (child instanceof Container) {
				found.addAll(all((Container) child, type));
			}
		}
		return found;
	}
}
