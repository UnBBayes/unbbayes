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
import org.junit.Test;

import unbbayes.controller.ConfigurationsController;
import unbbayes.controller.MainController;
import unbbayes.gui.ExampleLibrary.Example;
import unbbayes.gui.ExampleLibrary.Group;

/**
 * File &gt; Open Example and the start area (#2905), driven in-process. Needs a display. Run it with the window-placement
 * agent and {@code -Dapple.awt.UIElement=true}, so that the windows stay off the main screen. The pictures in
 * {@code target/open-example} are painted with {@code printAll}, never captured from the screen.
 */
public class OpenExampleTest {

	private static final List<String> OPENABLE = Arrays.asList("net", "dne", "xml");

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
