package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeFalse;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicReference;

import javax.imageio.ImageIO;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JInternalFrame;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.controller.ConfigurationsController;
import unbbayes.controller.FileHistoryController;
import unbbayes.controller.MainController;
import unbbayes.gui.ExampleLibrary.Example;
import unbbayes.gui.ExampleLibrary.Group;
import unbbayes.io.BaseIO;
import unbbayes.prs.Graph;
import unbbayes.util.extension.UnBBayesModule;

/**
 * File &gt; Open Example and the start area (#2905), driven in-process. Needs a display. Run it with the window-placement
 * agent and {@code -Dapple.awt.UIElement=true}, so that the windows stay off the main screen. The pictures in
 * {@code target/open-example} are painted with {@code printAll}, never captured from the screen.
 */
public class OpenExampleTest {

	/** Ends a test that waits for a window (#5119). */
	@org.junit.Rule
	public final WindowTimeLimit windowLimit = new WindowTimeLimit();

	private static final List<String> OPENABLE = Arrays.asList("net", "dne", "xml");

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private UnBBayesFrame frame;
	private OpenExampleDialog dialog;
	private Locale locale;
	private javax.swing.LookAndFeel lookAndFeel;

	@Before
	public void setUp() {
		assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		locale = Locale.getDefault();
		lookAndFeel = javax.swing.UIManager.getLookAndFeel();
	}

	@After
	public void tearDown() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			if (dialog != null) {
				dialog.dispose();
			}
			if (frame != null) {
				frame.dispose();
			}
		});
		if (locale != null) {
			Locale.setDefault(locale);
			javax.swing.UIManager.setLookAndFeel(lookAndFeel);
		}
	}

	private static List<Example> core() {
		return ExampleLibrary.read(new File("release-examples"), OPENABLE, Locale.ENGLISH);
	}

	private void openFrame() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			frame = new MainController().getScreen();
			frame.getDesktop().setStartArea(new StartArea(core(), () -> { }, () -> { }, frame::openExample, () -> { }));
			frame.validate();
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

	private StartArea startArea() {
		return all(frame.getDesktop(), StartArea.class).get(0);
	}

	/** The window of an example knows which one it is and what evidence comes with it, from anything inside it (#4741). */
	@Test
	public void theWindowKnowsItsExample() throws Exception {
		File examples = folder.newFolder("examples");
		java.nio.file.Files.copy(new File("release-examples", "bn/net/asia.net").toPath(), new File(examples, "asia.net").toPath());
		assertTrue(new File(examples, "seen.txt").createNewFile());
		java.nio.file.Files.write(new File(examples, ExampleLibrary.LIST_FILE).toPath(), ("{\"examples\": [{\"file\": \"asia.net\","
				+ " \"evidence\": [{\"file\": \"seen.txt\", \"name\": {\"en\": \"Seen\"}}]}]}").getBytes("UTF-8"));
		Example example = ExampleLibrary.read(examples, OPENABLE, Locale.ENGLISH).get(0);
		openFrame();
		SwingUtilities.invokeAndWait(() -> {
			frame.openExample(example);
			UnBBayesModule window = (UnBBayesModule) frame.getDesktop().getSelectedFrame();
			OpenedExample opened = OpenedExample.of(window.getContentPane());
			assertEquals(example.getFile(), opened.getFile());
			assertEquals("Seen", opened.getEvidence().get(0).getName());
			assertNull("not on the desktop itself", OpenedExample.of(frame.getDesktop()));
		});
	}

	/** In the new window every core example opens in Beliefs, so the first thing a new user sees is an answer (#2992). */
	@Test
	public void anExampleOpensInBeliefs() throws Exception {
		System.setProperty(WindowStyle.PROPERTY, "new");
		try {
			openFrame();
			for (Example example : core()) {
				SwingUtilities.invokeAndWait(() -> frame.openExample(example));
				NetworkWindow window = selectedWindow();
				waitForCompilation(window);
				SwingUtilities.invokeAndWait(() -> {
					assertTrue(example.getName(), window.getBeliefs() != null && window.getBeliefs().isOpen());
					assertFalse(example.getName() + " has no change to save", window.hasUnsavedChanges());
					String line = window.getStatus().getText();
					assertTrue(example.getName() + ": " + line, line.matches("(junction tree|\u00e1rvore de jun\u00e7\u00e3o), <?[0-9.,]+ s.*"));
				});
			}
		} finally {
			System.setProperty(WindowStyle.PROPERTY, "classic"); // as the build runs the tests
		}
	}

	private NetworkWindow selectedWindow() throws Exception {
		NetworkWindow[] window = new NetworkWindow[1];
		SwingUtilities.invokeAndWait(() -> window[0] = (NetworkWindow) frame.getDesktop().getSelectedFrame());
		return window[0];
	}

	private static void waitForCompilation(NetworkWindow window) throws Exception {
		boolean[] compiling = { true };
		for (long end = System.currentTimeMillis() + 60000; compiling[0]; Thread.sleep(20)) {
			SwingUtilities.invokeAndWait(() -> compiling[0] = window.isCompiling());
			assertTrue("still compiling", System.currentTimeMillis() < end);
		}
		SwingUtilities.invokeAndWait(() -> { });
	}

	/** One click on the start area opens Chest clinic as a copy; the area is back once the window closes. */
	@Test
	public void oneClickOpensACopy() throws Exception {
		openFrame();
		SwingUtilities.invokeAndWait(() -> {
			List<String> recent = new ArrayList<String>(
					ConfigurationsController.getInstance().getConfigurations().getPreviewOpenFiles());
			assertTrue("the start area shows while nothing is open", startArea().isVisible());
			for (JButton button : all(startArea(), JButton.class)) {
				if (button.getAccessibleContext().getAccessibleName().startsWith("Chest clinic")) {
					button.doClick();
					break;
				}
			}
			JInternalFrame[] windows = frame.getDesktop().getAllFrames();
			assertEquals(1, windows.length);
			NetworkWindow window = (NetworkWindow) windows[0];
			assertNull("a copy has no file, so Save asks for one", window.getFile());
			assertTrue(window.getTitle(), window.getTitle().startsWith("Chest clinic ("));
			window.updateTitle(); // as after a change of the network's name
			assertTrue(window.getTitle(), window.getTitle().startsWith("Chest clinic ("));
			assertFalse(startArea().isVisible());
			assertEquals("an example is not a recent file", recent,
					ConfigurationsController.getInstance().getConfigurations().getPreviewOpenFiles());

			File suggested = frame.suggestedFileForExample(window);
			assertEquals("asia.net", suggested.getName());
			assertFalse("never inside UnBBayes: " + suggested,
					suggested.getAbsoluteFile().toPath().startsWith(new File("").getAbsoluteFile().toPath()));

			window.setFile(new File("mine.net")); // saved
			assertTrue(window.getTitle(), window.getTitle().endsWith("[mine.net]"));
			assertNull("a saved copy is a file like any other", frame.suggestedFileForExample(window));

			window.dispose();
			assertTrue("the start area is back", startArea().isVisible());
		});
	}

	/** Save on a copy, an example's or a lesson's (#3354), shows the file window; cancelled, nothing is written. */
	@Test
	public void saveAsksWhereToPutACopy() throws Exception {
		openFrame();
		FileHistoryController history = FileHistoryController.getInstance();
		File before = history.getCurrentDirectory();
		File[] offered = new File[1];
		try {
			history.setCurrentDirectory(folder.getRoot());
			SwingUtilities.invokeAndWait(() -> {
				try {
					NetworkWindow copy = (NetworkWindow) frame.loadCopy(core().get(0).getFile(),
							new NetworkWindow(new unbbayes.prs.bn.ProbabilisticNetwork("copy")), "asia");
					frame.addWindow(copy);
					copy.setVisible(true);
					copy.setSelected(true);
				} catch (IOException | java.beans.PropertyVetoException e) {
					throw new AssertionError(e);
				}
				javax.swing.Timer cancel = new javax.swing.Timer(200, e -> {
					for (java.awt.Window window : java.awt.Window.getWindows()) {
						for (javax.swing.JFileChooser chooser : all(window, javax.swing.JFileChooser.class)) {
							if (chooser.isShowing()) {
								offered[0] = chooser.getSelectedFile();
								((javax.swing.Timer) e.getSource()).stop();
								chooser.cancelSelection();
								return;
							}
						}
					}
				});
				cancel.start();
				frame.saveSelectedWindow(false); // waits for the file window to close
				cancel.stop();
			});
			assertEquals(new File(folder.getRoot(), "asia.net"), offered[0]);
			assertEquals("nothing was written", 0, folder.getRoot().list().length);
		} finally {
			history.setCurrentDirectory(before);
		}
	}

	/** Save never offers the name of an earlier copy. */
	@Test
	public void saveOffersAFreeName() throws Exception {
		openFrame();
		FileHistoryController history = FileHistoryController.getInstance();
		File before = history.getCurrentDirectory();
		try {
			history.setCurrentDirectory(folder.getRoot());
			SwingUtilities.invokeAndWait(() -> {
				frame.openExample(core().get(0));
				JInternalFrame window = frame.getDesktop().getAllFrames()[0];
				try {
					assertEquals(new File(folder.getRoot(), "asia.net"), frame.suggestedFileForExample(window));
					folder.newFile("asia.net");
					assertEquals(new File(folder.getRoot(), "asia-2.net"), frame.suggestedFileForExample(window));
					folder.newFile("asia-2.net");
					assertEquals(new File(folder.getRoot(), "asia-3.net"), frame.suggestedFileForExample(window));
				} catch (IOException e) {
					throw new AssertionError(e);
				}
			});
		} finally {
			history.setCurrentDirectory(before);
		}
	}

	/** Threat assessment is a .dne file, which UnBBayes reads but cannot write, so Save offers a .net file. */
	@Test
	public void saveOffersAFormatItCanWrite() throws Exception {
		openFrame();
		SwingUtilities.invokeAndWait(() -> {
			for (Example example : core()) {
				frame.openExample(example);
				JInternalFrame window = frame.getDesktop().getAllFrames()[0];
				String offered = frame.suggestedFileForExample(window).getName();
				String extension = offered.substring(offered.lastIndexOf('.') + 1);
				assertTrue(example.getName() + ": " + offered,
						Arrays.asList(((UnBBayesModule) window).getSupportedFileExtensions(false)).contains(extension));
				if (example.getFile().getName().equals("Threat_Assessment.dne")) {
					assertTrue(offered, offered.endsWith(".net"));
				}
				window.dispose();
			}
		});
	}

	/** A plug-in's window for an example shows the file's name once it is saved; other plug-in windows keep their title. */
	@Test
	public void aSavedPluginExampleIsNoLongerAnExample() throws Exception {
		openFrame();
		SwingUtilities.invokeAndWait(() -> {
			UnBBayesModule window = new UnBBayesModule() {
				@Override
				public String getModuleName() {
					return "test";
				}

				@Override
				public UnBBayesModule openFile(File file) {
					return this;
				}

				@Override
				public Graph getPersistingGraph() {
					return null;
				}

				@Override
				public BaseIO getIO() {
					return null;
				}
			};
			window.setTitle("My plug-in");
			frame.showSavedFileName(window, new File("mine.oobn"));
			assertEquals("My plug-in", window.getTitle());

			window.putClientProperty(UnBBayesFrame.EXAMPLE_TITLE, "Zone (example)");
			window.setTitle("Zone (example)");
			frame.showSavedFileName(window, new File("mine.oobn"));
			assertEquals("mine.oobn", window.getTitle());
			window.dispose();
		});
	}

	private List<Group> groups() {
		return Arrays.asList(new Group("Bayesian networks and decisions", core()), new Group("Empty", Collections.<Example>emptyList()),
				new Group("OOBN", Arrays.asList(new Example(new File("Zone.oobn"), "Zone.oobn", ""))));
	}

	private void press(JComponent c, int key) {
		Object action = c.getInputMap().get(KeyStroke.getKeyStroke(key, 0));
		assertNotNull(action);
		c.getActionMap().get(action).actionPerformed(null);
	}

	/** Search, arrows over the headings, and Open. */
	@Test
	public void searchArrowsAndOpen() throws Exception {
		AtomicReference<Example> opened = new AtomicReference<Example>();
		SwingUtilities.invokeAndWait(() -> {
			dialog = new OpenExampleDialog(null, groups(), opened::set, () -> { });
			assertEquals("a plug-in without examples has no heading", core().size() + 3, dialog.exampleList().getModel().getSize());
			assertEquals("Chest clinic", dialog.selected().getName());
			dialog.exampleList().setSelectedIndex(0); // a heading
			assertEquals("Chest clinic", dialog.selected().getName());
			press(dialog.search(), KeyEvent.VK_UP);
			assertEquals("stays at the top", "Chest clinic", dialog.selected().getName());
			for (int i = 0; i < core().size(); i++) {
				press(dialog.search(), KeyEvent.VK_DOWN);
			}
			assertEquals("the arrow steps over the next heading", "Zone.oobn", dialog.selected().getName());

			dialog.search().setText("BRONCHITIS"); // only in the description
			assertEquals("Chest clinic", dialog.selected().getName());
			assertEquals(2, dialog.exampleList().getModel().getSize());
			dialog.search().setText("oil-wild"); // only in the file name
			assertEquals("Oil wildcatter", dialog.selected().getName());
			dialog.search().setText("zzz");
			assertNull(dialog.selected());
			assertFalse(dialog.openButton().isEnabled());
			assertTrue(String.valueOf(dialog.exampleList().getModel().getElementAt(0)).contains("\"zzz\""));

			dialog.search().setText("oil");
			dialog.openButton().doClick();
			assertEquals("Oil wildcatter", opened.get().getName());
		});
	}

	/** Without examples the window says so, and its button leads to the gallery. */
	@Test
	public void withoutExamplesItOffersTheGallery() throws Exception {
		boolean[] gallery = new boolean[1];
		SwingUtilities.invokeAndWait(() -> {
			dialog = new OpenExampleDialog(null, Collections.singletonList(new Group("x", Collections.<Example>emptyList())),
					e -> { }, () -> gallery[0] = true);
			dialog.openButton().doClick();
			assertTrue(gallery[0]);
			assertEquals("only the left half", 2, all(new StartArea(Collections.<Example>emptyList(), () -> { }, () -> { }, e -> { },
					() -> { }), JButton.class).size());
		});
	}

	/** Paints the three states of the design, light and dark, in English and Portuguese, for the pull request. */
	@Test
	public void pictures() throws Exception {
		File out = new File("target/open-example");
		out.mkdirs();
		openFrame();
		for (String language : new String[] { "en", "pt" }) {
			for (boolean dark : new boolean[] { false, true }) {
				SwingUtilities.invokeAndWait(() -> {
					Locale.setDefault(new Locale(language));
					Theme.setup(dark);
					String end = "-" + language + (dark ? "-dark" : "-light") + ".png";
					List<Example> core = ExampleLibrary.read(new File("release-examples"), OPENABLE, Locale.getDefault());
					frame.getDesktop().setStartArea(new StartArea(core, () -> { }, () -> { }, e -> { }, () -> { }));
					SwingUtilities.updateComponentTreeUI(frame);
					frame.setExtendedState(java.awt.Frame.NORMAL);
					frame.setSize(1100, 680);
					frame.validate();
					paint((JComponent) frame.getDesktop().getParent(), new File(out, "1-start" + end));
					for (boolean some : new boolean[] { true, false }) {
						OpenExampleDialog d = new OpenExampleDialog(null, some ? Arrays.asList(new Group(
								language.equals("en") ? "Bayesian networks and decisions" : "Redes bayesianas e decis\u00f5es", core),
								groups().get(2)) : Collections.<Group>emptyList(), e -> { }, () -> { });
						paint((JComponent) d.getContentPane(), new File(out, (some ? "2-open" : "3-none") + end));
						d.dispose();
					}
				});
			}
		}
		assertEquals(12, out.listFiles((d, n) -> n.endsWith(".png")).length);
	}

	private static void paint(JComponent c, File file) {
		BufferedImage image = new BufferedImage(c.getWidth(), c.getHeight(), BufferedImage.TYPE_INT_RGB);
		java.awt.Graphics2D g = image.createGraphics();
		c.printAll(g);
		g.dispose();
		try {
			ImageIO.write(image, "png", file);
		} catch (java.io.IOException e) {
			throw new IllegalStateException(e);
		}
	}
}
