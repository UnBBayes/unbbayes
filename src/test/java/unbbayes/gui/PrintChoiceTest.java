package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.ResourceBundle;

import javax.imageio.ImageIO;
import javax.swing.AbstractButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.KeyStroke;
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
import unbbayes.controller.NetworkController;
import unbbayes.gui.util.Shortcuts;
import unbbayes.io.NetIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.hybridbn.ContinuousNode;

/** <i>Print…</i> and <i>Save as picture…</i> of the new main window (#2998). Nothing is printed or saved. */
public class PrintChoiceTest {

	/** Ends a test that waits for a window (#5119). */
	@org.junit.Rule
	public final WindowTimeLimit windowLimit = new WindowTimeLimit();

	private final ResourceBundle words = ResourceBundle.getBundle(unbbayes.gui.resources.GuiResources.class.getName());
	private final Map<String, String> defaults = FlatLaf.getGlobalExtraDefaults();
	private final String style = System.getProperty(WindowStyle.PROPERTY);
	private final List<String> done = new ArrayList<String>();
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
		});
		EdtTestSupport.settle();
	}

	private void addAsia() throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			window = new NetworkWindow((ProbabilisticNetwork) new NetIO()
					.load(new File(getClass().getResource("/testCases/asia.net").toURI())));
			window.setFile(new File("asia.net"));
			frame.addWindow(window);
			frame.validate();
		});
		EdtTestSupport.settle();
	}

	/** Selects nodes on the canvas, and shows the table of the first one, as a click does. */
	private void select(String... names) throws Throwable {
		selectOnly(names);
		EdtTestSupport.runOnEdt(() -> {
			if (names.length > 0) {
				Node first = window.getSingleEntityNetwork().getNode(names[0]);
				window.setTable(window.getController().makeTable(first), first);
			}
			frame.validate();
		});
		EdtTestSupport.settle();
	}

	private void selectOnly(String... names) throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			for (Component each : window.getGraphPane().getComponents()) {
				if (each instanceof unbbayes.draw.UShape && ((unbbayes.draw.UShape) each).getNode() != null) {
					((unbbayes.draw.UShape) each).setState(Arrays.asList(names).contains(
							((unbbayes.draw.UShape) each).getNode().getName()) ? unbbayes.draw.UShape.STATE_SELECTED
									: unbbayes.draw.UShape.STATE_NONE, null);
				}
			}
		});
		EdtTestSupport.settle();
	}

	/** Says what it is asked to do, and does nothing. */
	private NetworkController recorder() {
		return new NetworkController(window.getSingleEntityNetwork(), window) {
			@Override
			public void printNet(JComponent network, Rectangle rectangle) {
				record("print network", network, rectangle);
			}

			@Override
			public void previewPrintNet(JComponent network, Rectangle rectangle) {
				record("preview network", network, rectangle);
			}

			private void record(String what, JComponent network, Rectangle rectangle) {
				assertEquals(window.getGraphPane(), network);
				assertFalse(rectangle.isEmpty());
				done.add(what);
			}

			@Override
			public void printTable() {
				done.add("print table");
			}

			@Override
			public void previewPrintTable() {
				done.add("preview table");
			}

			@Override
			public void saveNetImage() {
				done.add("save network");
			}

			@Override
			public void saveTableImage() {
				done.add("save table");
			}

			@Override
			public void saveTableImage(Node node) {
				done.add("save table of " + node.getName());
			}
		};
	}

	private PrintChoice choice(boolean picture) {
		return new PrintChoice(frame, window, recorder(), picture, words);
	}

	private static AbstractButton button(Container in, String name) {
		AbstractButton found = find(in, name);
		assertTrue("no button " + name, found != null);
		return found;
	}

	private static AbstractButton find(Container in, String name) {
		for (Component child : in.getComponents()) {
			if (child instanceof AbstractButton && name.equals(child.getName())) {
				return (AbstractButton) child;
			}
			AbstractButton inside = child instanceof Container ? find((Container) child, name) : null;
			if (inside != null) {
				return inside;
			}
		}
		return null;
	}

	/** Opens the window, clicks the buttons while it waits for an answer, and lets it do what they say. */
	private void answer(PrintChoice choice, String... buttons) {
		SwingUtilities.invokeLater(() -> {
			for (String button : buttons) {
				button(choice.getContentPane(), button).doClick(0);
			}
		});
		choice.ask();
	}

	/** Today's six buttons: the network and a table, each with print, preview and save. */
	@Test
	public void everyWayOfTodayCanBeReached() throws Throwable {
		open("new", new FlatLightLaf());
		addAsia();
		select("D");
		EdtTestSupport.runOnEdt(() -> {
			assertTrue(window.openTable(window.getSingleEntityNetwork().getNode("D")));
			frame.validate();
		});
		EdtTestSupport.settle();
		EdtTestSupport.runOnEdt(() -> {
			answer(choice(false), "network", "print");
			answer(choice(false), "network", "preview");
			answer(choice(false), "table", "print");
			answer(choice(false), "table", "preview");
			answer(choice(true), "network", "save");
			answer(choice(true), "table", "save");
			assertEquals(Arrays.asList("print network", "preview network", "print table", "preview table", "save network",
					"save table"), done);
			answer(choice(false), "table", "cancel");
			answer(choice(true), "cancel");
			assertEquals("Cancel does nothing", 6, done.size());
		});
		// with the table closed, a picture of it is made from the node (#2987)
		EdtTestSupport.runOnEdt(() -> {
			window.getNetWindowEdition().getTableDock().close();
			answer(choice(true), "table", "save");
			assertEquals("save table of D", done.get(6));
		});
	}

	@Test
	public void itNamesTheTables() throws Throwable {
		open("new", new FlatLightLaf());
		addAsia();
		select();
		EdtTestSupport.runOnEdt(() -> {
			assertTrue(button(choice(false), "network").isSelected());
			assertFalse(button(choice(false), "table").isEnabled());
			assertEquals(words.getString("printNoTable"), button(choice(false), "table").getText());
			assertFalse(button(choice(true), "table").isEnabled());
		});
		select("D");
		EdtTestSupport.runOnEdt(() -> {
			assertTrue(button(choice(false), "table").isEnabled());
			assertEquals(MessageFormat.format(words.getString("printTable"), "D"), button(choice(false), "table").getText());
		});
		select("D", "S", "B");
		EdtTestSupport.runOnEdt(() -> {
			assertEquals("all are printed", MessageFormat.format(words.getString("printTables"), 3),
					button(choice(false), "table").getText());
			assertEquals("a picture has the one on screen", MessageFormat.format(words.getString("printTable"), "D"),
					button(choice(true), "table").getText());
		});
	}

	private String tableText(boolean picture) {
		return button(choice(picture), "table").getText();
	}

	private String text(String key, Object name) {
		return MessageFormat.format(words.getString(key), name);
	}

	/** The canvas shows short names, or full ones after <i>View Description</i>. */
	@Test
	public void itNamesANodeAsTheCanvasDoes() throws Throwable {
		open("new", new FlatLightLaf());
		addAsia();
		EdtTestSupport.runOnEdt(() -> window.getSingleEntityNetwork().getNode("D").setLabel("Dyspnoea?"));
		for (String shown : new String[] {"D", "Dyspnoea?"}) {
			EdtTestSupport.runOnEdt(() -> window.getGraphPane().setTextOutputMode("D".equals(shown)
					? unbbayes.draw.UCanvas.TEXTOUTPUTMODEMODE_USE_NAME : unbbayes.draw.UCanvas.TEXTOUTPUTMODEMODE_USE_DESC));
			EdtTestSupport.runOnEdt(() -> window.getGraphPane().update());
			select("D");
			EdtTestSupport.runOnEdt(() -> {
				assertEquals(text("printTable", shown), tableText(false));
				assertEquals(text("printTable", shown), tableText(true));
			});
		}
	}

	/** After D's table comes the panel of a continuous node; the window still holds D's table, and must not offer it. */
	@Test
	public void aNodeWithoutATableIsNamed() throws Throwable {
		open("new", new FlatLightLaf());
		addAsia();
		EdtTestSupport.runOnEdt(() -> {
			ContinuousNode length = new ContinuousNode();
			length.setName("Length");
			window.getSingleEntityNetwork().addNode(length);
			window.getGraphPane().update();
		});
		select("D");
		EdtTestSupport.runOnEdt(() -> {
			assertTrue(button(choice(true), "table").isEnabled());
			Object old = window.getTable().getTable();
			window.getController().getSENController().createContinuousDistribution(
					(ContinuousNode) window.getSingleEntityNetwork().getNode("Length"));
			frame.validate();
			assertEquals("the window keeps the old table", old, window.getTable().getTable());
		});
		for (String[] selected : new String[][] {{"Length"}, {}}) {
			selectOnly(selected);
			for (boolean picture : new boolean[] {false, true}) {
				EdtTestSupport.runOnEdt(() -> {
					assertEquals(text("printNodeWithoutTable", "Length"), tableText(picture));
					assertFalse(button(choice(picture), "table").isEnabled());
				});
			}
		}
		selectOnly("D", "Length");
		EdtTestSupport.runOnEdt(() -> {
			assertEquals("one of two has none", text("printNodeWithoutTable", "Length"), tableText(false));
			assertFalse(button(choice(false), "table").isEnabled());
		});
	}

	private JMenu file() {
		for (int i = 0; i < frame.getJMenuBar().getMenuCount(); i++) {
			if (frame.getJMenuBar().getMenu(i).getText().equals(words.getString("fileMenu"))) {
				return frame.getJMenuBar().getMenu(i);
			}
		}
		throw new AssertionError("no File");
	}

	private JMenuItem entry(String key) {
		for (Component each : file().getMenuComponents()) {
			if (each instanceof JMenuItem && ((JMenuItem) each).getText().equals(words.getString(key))) {
				return (JMenuItem) each;
			}
		}
		return null;
	}

	/** Runs what opens a window that waits for an answer; closes it, and gives its title. */
	private static String titleOf(Runnable opens) {
		String[] title = new String[1];
		SwingUtilities.invokeLater(() -> {
			for (Window each : Window.getWindows()) {
				if (each instanceof PrintChoice && each.isShowing()) {
					title[0] = ((JDialog) each).getTitle();
					each.dispose();
				}
			}
		});
		opens.run();
		return title[0];
	}

	/** In both views: a compiled network propagated with this key until UnBBayes 4. */
	@Test
	public void theMenuAndItsKeyAsk() throws Throwable {
		open("new", new FlatLightLaf());
		addAsia();
		EdtTestSupport.runOnEdt(() -> {
			KeyStroke key = Shortcuts.menuKey(KeyEvent.VK_P);
			assertEquals(key, entry("filePrint").getAccelerator());
			assertEquals(words.getString("printTitle"), titleOf(() -> entry("filePrint").doClick(0)));
			assertEquals(words.getString("pictureTitle"), titleOf(() -> entry("filePicture").doClick(0)));
			assertEquals(words.getString("printTitle"), titleOf(() -> press(window.getNetWindowEdition(), key)));
			assertTrue(window.getController().compileNetwork());
			window.changeToPNCompilationPane();
			assertEquals(words.getString("printTitle"), titleOf(() -> press(window.getNetWindowCompilation(), key)));
		});
	}

	private static void press(Component in, KeyStroke key) {
		assertTrue(SwingUtilities.processKeyBindings(new KeyEvent(in, KeyEvent.KEY_PRESSED, System.currentTimeMillis(),
				key.getModifiers(), key.getKeyCode(), KeyEvent.CHAR_UNDEFINED)));
	}

	@Test
	public void withoutANetworkTheEntriesAreOff() throws Throwable {
		open("new", new FlatLightLaf());
		EdtTestSupport.runOnEdt(() -> {
			file().setSelected(true);
			assertFalse(entry("filePrint").isEnabled());
			assertFalse(entry("filePicture").isEnabled());
			file().setSelected(false);
			assertEquals("the key does nothing", null, titleOf(() -> entry("filePrint").doClick(0)));
		});
		addAsia();
		EdtTestSupport.runOnEdt(() -> {
			file().setSelected(true);
			assertTrue(entry("filePrint").isEnabled());
			assertTrue(entry("filePicture").isEnabled());
			file().setSelected(false);
		});
	}

	@Test
	public void todaysWindowHasItsButtonsAndKeys() throws Throwable {
		open("classic", new FlatLightLaf());
		addAsia();
		EdtTestSupport.runOnEdt(() -> {
			assertEquals(null, entry("filePrint"));
			assertEquals(null, entry("filePicture"));
			assertTrue(window.getNetWindowEdition().getBtnPrintNet().isVisible());
			javax.swing.InputMap keys = window.getNetWindowCompilation()
					.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT);
			assertTrue("propagates", keys.get(Shortcuts.menuKey(KeyEvent.VK_P)) != null);
			assertEquals(null, keys.get(Shortcuts.menuKey(KeyEvent.VK_ENTER)));
		});
	}

	@Test
	public void pictures() throws Throwable {
		for (FlatLaf laf : new FlatLaf[] {new FlatLightLaf(), new FlatDarkLaf()}) {
			open("new", laf);
			addAsia();
			select("D");
			EdtTestSupport.runOnEdt(() -> {
				for (boolean picture : new boolean[] {false, true}) {
					PrintChoice choice = choice(picture);
					choice.addNotify();
					choice.validate();
					Container root = choice.getRootPane();
					BufferedImage image = new BufferedImage(root.getWidth() * 2, root.getHeight() * 2,
							BufferedImage.TYPE_INT_RGB);
					java.awt.Graphics2D g = image.createGraphics();
					g.scale(2, 2);
					root.printAll(g);
					g.dispose();
					choice.dispose();
					File folder = new File("target/screenshots");
					folder.mkdirs();
					ImageIO.write(image, "png", new File(folder, "print-choice-" + Locale.getDefault().getLanguage()
							+ (laf.isDark() ? "-dark" : "-light") + (picture ? "-picture" : "-print") + ".png"));
				}
			});
			close();
			window = null;
			frame = null;
		}
	}
}
