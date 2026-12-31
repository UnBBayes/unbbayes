package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeFalse;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.beans.PropertyVetoException;
import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import javax.imageio.ImageIO;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JInternalFrame;
import javax.swing.JOptionPane;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import javax.swing.LookAndFeel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;

import unbbayes.controller.LongPropagation;
import unbbayes.controller.MainController;
import unbbayes.gui.resources.GuiResources;
import unbbayes.io.NetIO;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.util.ResourceController;
import unbbayes.util.extension.UnBBayesModule;

/**
 * Closing and quitting in the new window of Core 5.0 (#2984): what still calculates is in the question for quitting, and a
 * window that refuses to close keeps UnBBayes open. {@link UnsavedChangesTest} has the questions that both windows share.
 */
public class QuitWhileCalculatingTest {

	/** Ends a test that waits for a window (#5119). */
	@org.junit.Rule
	public final WindowTimeLimit windowLimit = new WindowTimeLimit();

	private static final ResourceBundle TEXT = ResourceController.newInstance().getBundle(GuiResources.class.getName());

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private UnBBayesFrame frame;
	private String styleBefore;
	private LookAndFeel lookBefore;

	@Before
	public void setUp() throws Exception {
		assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		styleBefore = System.getProperty(WindowStyle.PROPERTY);
		lookBefore = UIManager.getLookAndFeel();
	}

	@After
	public void tearDown() throws Exception {
		if (GraphicsEnvironment.isHeadless()) {
			return;
		}
		if (styleBefore == null) {
			System.clearProperty(WindowStyle.PROPERTY);
		} else {
			System.setProperty(WindowStyle.PROPERTY, styleBefore);
		}
		closeFrame();
		SwingUtilities.invokeAndWait(() -> {
			try {
				FlatLaf.setGlobalExtraDefaults(null);
				UIManager.setLookAndFeel(lookBefore);
			} catch (Exception e) {
				throw new IllegalStateException(e);
			}
		});
	}

	private void closeFrame() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			for (Window window : Window.getWindows()) {
				if (window instanceof JDialog) {
					window.dispose();
				}
			}
			if (frame != null) {
				frame.dispose();
			}
		});
	}

	private static <T> T onEdt(Callable<T> work) throws Exception {
		FutureTask<T> task = new FutureTask<T>(work);
		SwingUtilities.invokeLater(task);
		return task.get(60, TimeUnit.SECONDS);
	}

	private void start(String style, FlatLaf look) throws Exception {
		System.setProperty(WindowStyle.PROPERTY, style);
		onEdt(() -> {
			FlatLaf.setGlobalExtraDefaults(Theme.uiOverrides(look.isDark(), WindowStyle.current()));
			UIManager.setLookAndFeel(look);
			frame = new MainController().getScreen();
			frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE); // closing must not end the test's JVM
			return null;
		});
	}

	private NetworkWindow open(String name) throws Exception {
		File file = new File(folder.getRoot(), name);
		if (!file.exists()) {
			Files.copy(getClass().getResourceAsStream("/testCases/asia.net"), file.toPath());
		}
		return onEdt(() -> {
			NetworkWindow window = new NetworkWindow((ProbabilisticNetwork) new NetIO().load(file));
			window.setFile(file);
			frame.addWindow(window);
			window.setVisible(true);
			return window;
		});
	}

	private static void change(NetworkWindow window) throws Exception {
		onEdt(() -> {
			window.getNet().getNodeAt(0).setDescription("changed here");
			return null;
		});
	}

	private static void compiling(NetworkWindow window, boolean compiling) throws Exception {
		onEdt(() -> {
			window.setCompiling(compiling);
			return null;
		});
	}

	private static <T extends Component> List<T> all(Container in, Class<T> type) {
		List<T> found = new ArrayList<T>();
		for (Component c : in.getComponents()) {
			if (type.isInstance(c)) {
				found.add(type.cast(c));
			}
			if (c instanceof Container) {
				found.addAll(all((Container) c, type));
			}
		}
		return found;
	}

	private interface Check {
		boolean isTrue() throws Exception;
	}

	private static void await(String what, Check check) throws Exception {
		for (int i = 0; i < 400; i++) {
			if (onEdt(check::isTrue)) {
				return;
			}
			Thread.sleep(25);
		}
		throw new AssertionError("never: " + what);
	}

	private static <T> T shown(Class<T> type) {
		for (Window window : Window.getWindows()) {
			if (window.isShowing() && type.isInstance(window)) {
				return type.cast(window);
			}
		}
		return null;
	}

	private FutureTask<Boolean> quit() {
		FutureTask<Boolean> quitting = new FutureTask<Boolean>(() -> frame.confirmQuit());
		SwingUtilities.invokeLater(quitting);
		return quitting;
	}

	private static QuitDialog question() throws Exception {
		await("the question for quitting", () -> shown(QuitDialog.class) != null);
		return onEdt(() -> shown(QuitDialog.class));
	}

	private static boolean result(FutureTask<Boolean> task) throws Exception {
		return task.get(30, TimeUnit.SECONDS);
	}

	/** @return the name and the sentence of each line */
	private static List<String> lines(QuitDialog dialog) throws Exception {
		return onEdt(() -> {
			List<String> ret = new ArrayList<String>();
			for (QuitDialog.Line line : dialog.getLines()) {
				ret.add(line.name + ": " + line.message);
			}
			List<JTextArea> shown = all(dialog, JTextArea.class);
			assertEquals("each line, or that it is done, is on the screen", Math.max(1, ret.size()), shown.size());
			assertEquals(ret.isEmpty(), TEXT.getString("quitCalculated").equals(shown.get(0).getText()));
			return ret;
		});
	}

	private static JButton button(Container dialog, String key) {
		for (JButton button : all(dialog, JButton.class)) {
			if (TEXT.getString(key).equals(button.getText())) {
				return button;
			}
		}
		throw new AssertionError("no button " + TEXT.getString(key));
	}

	private static void press(Container dialog, String key) throws Exception {
		onEdt(() -> {
			assertTrue(key, button(dialog, key).isEnabled());
			button(dialog, key).doClick(0);
			return null;
		});
	}

	private static String line(String name, String key) {
		return name + ": " + TEXT.getString(key);
	}

	/** It waits for the network, and then lists what that one would lose. What the user unchecked stays unchecked. */
	@Test(timeout = 120000)
	public void theListFollowsACompilation() throws Exception {
		start("new", new FlatLightLaf());
		NetworkWindow changed = open("a.net");
		NetworkWindow busy = open("b.net");
		change(changed);
		change(busy);
		compiling(busy, true);
		FutureTask<Boolean> quitting = quit();
		QuitDialog question = question();
		assertEquals("in the order of the tabs", "[" + line("a.net", "quitUnsaved") + ", " + line("b.net", "quitCalculating") + "]",
				lines(question).toString());
		onEdt(() -> {
			assertFalse("nobody can quit yet", button(question, "quitSaveAndQuit").isEnabled());
			assertEquals("a screen reader hears why", TEXT.getString("quitCalculating"),
					button(question, "quitSaveAndQuit").getAccessibleContext().getAccessibleDescription());
			assertEquals("nothing to check for what calculates", 1, all(question, JCheckBox.class).size());
			all(question, JCheckBox.class).get(0).doClick(0);
			assertFalse("still not", button(question, "quitWithoutSaving").isEnabled());
			return null;
		});

		compiling(busy, false);
		await("both can be checked", () -> all(question, JCheckBox.class).size() == 2);
		assertTrue(onEdt(() -> button(question, "quitSaveAndQuit").isEnabled()));
		assertEquals("[" + line("a.net", "quitUnsaved") + ", " + line("b.net", "quitUnsaved") + "]", lines(question).toString());
		onEdt(() -> {
			for (JCheckBox check : all(question, JCheckBox.class)) {
				boolean isBusy = check.getAccessibleContext().getAccessibleName().contains("b.net");
				assertEquals(check.getAccessibleContext().getAccessibleName(), isBusy, check.isSelected());
			}
			return null;
		});
		press(question, "quitSaveAndQuit");
		assertTrue(result(quitting));
		assertEquals("changed here", saved("b.net"));
		assertFalse("changed here".equals(saved("a.net")));
	}

	private String saved(String name) throws Exception {
		return ((ProbabilisticNetwork) new NetIO().load(new File(folder.getRoot(), name))).getNodeAt(0).getDescription();
	}

	/** With nothing to lose the line goes away, and the button then says only Quit. A calculation that begins comes in. */
	@Test(timeout = 120000)
	public void theLineGoesAwayWhenTheUpdateIsDone() throws Exception {
		start("new", new FlatLightLaf());
		NetworkWindow window = open("a.net");
		onEdt(() -> {
			window.setUpdating(true);
			return null;
		});
		FutureTask<Boolean> quitting = quit();
		QuitDialog question = question();
		assertEquals("[" + line("a.net", "quitCalculating") + "]", lines(question).toString());
		assertFalse(onEdt(() -> button(question, "quitNow").isEnabled()));
		onEdt(() -> {
			window.setUpdating(false);
			return null;
		});
		await("the button is on", () -> button(question, "quitNow").isEnabled());
		assertEquals("[]", lines(question).toString());

		compiling(window, true);
		await("the button is off again", () -> !button(question, "quitNow").isEnabled());
		assertEquals("[" + line("a.net", "quitCalculating") + "]", lines(question).toString());
		compiling(window, false);
		await("the button is on again", () -> button(question, "quitNow").isEnabled());
		press(question, "quitNow");
		assertTrue(result(quitting));
	}

	@Test(timeout = 120000)
	public void escKeepsWorkingWhileItCalculates() throws Exception {
		start("new", new FlatLightLaf());
		NetworkWindow window = open("a.net");
		compiling(window, true);
		FutureTask<Boolean> quitting = quit();
		QuitDialog question = question();
		onEdt(() -> {
			question.getRootPane().getActionForKeyStroke(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0)).actionPerformed(null);
			return null;
		});
		assertFalse(result(quitting));
		assertFalse(onEdt(window::isClosed));
		compiling(window, false);
	}

	/** The system's Quit works also while a long update shows its own dialog. */
	@Test(timeout = 120000)
	public void aLongUpdateIsInTheList() throws Exception {
		start("new", new FlatLightLaf());
		NetworkWindow window = open("a.net");
		CountDownLatch release = new CountDownLatch(1);
		JunctionTreeAlgorithm held = new JunctionTreeAlgorithm() {
			@Override
			public void propagate() {
				try {
					release.await();
				} catch (InterruptedException e) {
					throw new IllegalStateException(e);
				}
			}
		};
		FutureTask<Boolean> updating = new FutureTask<Boolean>(() -> {
			LongPropagation.propagate(held, window);
			return LongPropagation.isRunningFor(window);
		});
		try {
			SwingUtilities.invokeLater(updating);
			await("its own dialog", () -> shown(JDialog.class) != null);
			FutureTask<Boolean> quitting = quit();
			QuitDialog question = question();
			assertEquals("[" + line("a.net", "quitCalculating") + "]", lines(question).toString());
			assertFalse(onEdt(() -> button(question, "quitNow").isEnabled()));
			release.countDown();
			await("the button is on", () -> button(question, "quitNow").isEnabled());
			press(question, "quitKeepWorking");
			assertFalse(result(quitting));
			assertFalse("it is over", result(updating));
		} finally {
			release.countDown();
		}
	}

	/** An update isn't a compilation, so the message says what it is. */
	@Test(timeout = 120000)
	public void aTabCannotCloseWhileItUpdates() throws Exception {
		start("new", new FlatLightLaf());
		NetworkWindow window = open("a.net");
		onEdt(() -> {
			window.setUpdating(true);
			window.doDefaultCloseAction();
			return null;
		});
		await("the message", () -> shown(JDialog.class) != null);
		onEdt(() -> {
			JDialog message = shown(JDialog.class);
			assertEquals(TEXT.getString("closeWhileUpdatingTitle"), message.getTitle());
			assertEquals(TEXT.getString("closeWhileUpdatingMessage"), all(message, JOptionPane.class).get(0).getMessage());
			message.dispose();
			assertFalse(window.isClosed());
			window.setUpdating(false);
			window.doDefaultCloseAction();
			assertTrue("closes when it is done", window.isClosed());
			return null;
		});
	}

	private static class PluginWindow extends UnBBayesModule {
		private static final long serialVersionUID = 1L;
		private boolean refuses = true;
		private boolean fails;

		PluginWindow() {
			setTitle("plug-in");
			setClosable(true);
			setDefaultCloseOperation(JInternalFrame.DISPOSE_ON_CLOSE);
			addVetoableChangeListener(evt -> {
				if (fails && IS_CLOSED_PROPERTY.equals(evt.getPropertyName())) {
					throw new IllegalStateException("a mistake in the plug-in");
				}
				if (refuses && IS_CLOSED_PROPERTY.equals(evt.getPropertyName())) {
					throw new PropertyVetoException("busy", evt);
				}
			});
		}

		@Override
		public String getModuleName() {
			return "plug-in";
		}

		@Override
		public unbbayes.io.BaseIO getIO() {
			return null;
		}

		@Override
		public String getName() {
			return "plug-in";
		}

		@Override
		public unbbayes.prs.Graph getPersistingGraph() {
			return null;
		}

		@Override
		public String getSavingMessage() {
			return "";
		}

		@Override
		public UnBBayesModule openFile(File file) {
			return null;
		}
	}

	/** What a plug-in's window refuses stays refused, and Core's networks stay open then. One question is enough. */
	@Test(timeout = 120000)
	public void aWindowThatRefusesKeepsUnBBayesOpen() throws Exception {
		start("new", new FlatLightLaf());
		NetworkWindow network = open("a.net");
		change(network);
		PluginWindow plugIn = onEdt(() -> {
			PluginWindow window = new PluginWindow();
			frame.addWindow(window);
			window.setVisible(true);
			network.setSelected(true);
			return window;
		});
		for (boolean refuses : new boolean[] {true, false}) {
			plugIn.refuses = refuses;
			FutureTask<Boolean> quitting = quit();
			QuitDialog question = question();
			assertEquals("the plug-in isn't listed", "[" + line("a.net", "quitUnsaved") + "]", lines(question).toString());
			onEdt(() -> {
				all(question, JCheckBox.class).get(0).doClick(0);
				return null;
			});
			press(question, "quitWithoutSaving");
			assertEquals(!refuses, result(quitting));
			assertEquals(!refuses, onEdt(network::isClosed));
			assertEquals(!refuses, onEdt(plugIn::isClosed));
			if (refuses) {
				assertTrue("the user sees which", onEdt(plugIn::isSelected));
			}
		}
	}

	/** A plug-in that fails while its window closes doesn't refuse: UnBBayes still quits, and closes the others. */
	@Test(timeout = 120000)
	public void aWindowThatFailsToCloseDoesNotKeepUnBBayesOpen() throws Exception {
		start("new", new FlatLightLaf());
		NetworkWindow network = open("a.net");
		onEdt(() -> {
			PluginWindow window = new PluginWindow();
			window.fails = true;
			frame.addWindow(window);
			window.setVisible(true);
			return null;
		});
		assertTrue(result(quit()));
		assertTrue("the other windows close", onEdt(network::isClosed));
	}

	/** What the user chose for a file, and why it wasn't saved, is still there after it has calculated. */
	@Test(timeout = 120000)
	public void theChoiceAndTheReasonStayWhileItCalculates() throws Exception {
		start("new", new FlatLightLaf());
		NetworkWindow window = open("a.net");
		change(window);
		File gone = new File(new File(folder.getRoot(), "gone"), "a.net");
		onEdt(() -> {
			window.setFile(gone); // saving fails: its folder isn't there
			return null;
		});
		FutureTask<Boolean> quitting = quit();
		QuitDialog first = question();
		press(first, "quitSaveAndQuit");
		await("the question comes back", () -> shown(QuitDialog.class) != null && shown(QuitDialog.class) != first);
		QuitDialog question = question();
		String reason = lines(question).toString();
		assertTrue(reason, reason.contains(TEXT.getString("quitNotSaved")));
		onEdt(() -> {
			all(question, JCheckBox.class).get(0).doClick(0);
			return null;
		});
		for (int i = 0; i < 2; i++) { // also when it calculates again
			compiling(window, true);
			await("it calculates", () -> all(question, JCheckBox.class).isEmpty());
			assertEquals("[" + line("a.net", "quitCalculating") + "]", lines(question).toString());
			compiling(window, false);
			await("it is done", () -> all(question, JCheckBox.class).size() == 1);
			assertEquals(reason, lines(question).toString());
			assertFalse("still unchecked", onEdt(() -> all(question, JCheckBox.class).get(0).isSelected()));
		}
		press(question, "quitWithoutSaving");
		assertTrue(result(quitting));
	}

	/** Today's window refuses with its message, and quitting doesn't close its windows one by one. */
	@Test(timeout = 120000)
	public void theClassicWindowDoesNotChange() throws Exception {
		start("classic", new FlatLightLaf());
		NetworkWindow window = open("a.net");
		compiling(window, true);
		assertFalse(onEdt(frame::confirmQuit));
		await("the message", () -> shown(JDialog.class) != null);
		onEdt(() -> {
			JDialog message = shown(JDialog.class);
			assertFalse(message instanceof QuitDialog);
			assertEquals(TEXT.getString("closeMainWhileCompilingMessage"),
					all(message, JOptionPane.class).get(0).getMessage());
			message.dispose();
			return null;
		});
		compiling(window, false);
		assertTrue(onEdt(frame::confirmQuit));
		assertFalse(onEdt(window::isClosed));
	}

	@Test(timeout = 120000)
	public void pictures() throws Exception {
		for (FlatLaf look : new FlatLaf[] {new FlatLightLaf(), new FlatDarkLaf()}) {
			start("new", look);
			change(open("asia.net"));
			NetworkWindow second = open("oil-wildcatter.net");
			change(second);
			for (boolean calculates : new boolean[] {true, false}) {
				compiling(second, calculates);
				FutureTask<Boolean> quitting = quit();
				QuitDialog question = question();
				onEdt(() -> {
					Container root = question.getRootPane();
					BufferedImage image = new BufferedImage(root.getWidth() * 2, root.getHeight() * 2,
							BufferedImage.TYPE_INT_RGB);
					java.awt.Graphics2D g = image.createGraphics();
					g.scale(2, 2);
					root.printAll(g);
					g.dispose();
					File pictures = new File("target/screenshots");
					pictures.mkdirs();
					return ImageIO.write(image, "png", new File(pictures, "quit-" + Locale.getDefault().getLanguage()
							+ (look.isDark() ? "-dark" : "-light") + (calculates ? "-calculating" : "-changes") + ".png"));
				});
				press(question, "quitKeepWorking");
				assertFalse(result(quitting));
			}
			closeFrame();
			frame = null;
		}
	}
}
