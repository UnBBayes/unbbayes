package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.ResourceBundle;
import java.util.Set;
import java.util.TreeSet;

import javax.imageio.ImageIO;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.LookAndFeel;
import javax.swing.MenuElement;
import javax.swing.MenuSelectionManager;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;

import unbbayes.controller.ConfigurationsController;
import unbbayes.controller.MainController;
import unbbayes.gui.util.Shortcuts;
import unbbayes.io.NetIO;
import unbbayes.prs.bn.ProbabilisticNetwork;

/** The menus of the new main window (#2983), and every shortcut of today's window in it. */
public class MainMenusTest {

	/** Ends a test that waits for a window (#5119). */
	@org.junit.Rule
	public final WindowTimeLimit windowLimit = new WindowTimeLimit();

	private final ResourceBundle words = ResourceBundle.getBundle(unbbayes.gui.resources.GuiResources.class.getName());
	private final Map<String, String> defaults = FlatLaf.getGlobalExtraDefaults();
	private final List<UnBBayesFrame> frames = new ArrayList<UnBBayesFrame>();
	private final List<NetworkWindow> windows = new ArrayList<NetworkWindow>();
	private String style;
	private String theme;
	private Theme chosen;
	private List<String> recent;
	private LookAndFeel look;

	@Before
	public void keepTheSettings() throws Throwable {
		style = System.getProperty(WindowStyle.PROPERTY);
		theme = System.getProperty(Theme.PROPERTY);
		chosen = Theme.chosen;
		recent = new ArrayList<String>(ConfigurationsController.getInstance().getConfigurations().getPreviewOpenFiles());
		Assume.assumeFalse("Needs a display", GraphicsEnvironment.isHeadless());
		EdtTestSupport.runOnEdt(() -> look = UIManager.getLookAndFeel());
	}

	@After
	public void close() throws Throwable {
		ConfigurationsController.getInstance().getConfigurations().setPreviewOpenFiles(recent);
		Theme.chosen = chosen;
		set(Theme.PROPERTY, theme);
		for (NetworkWindow window : windows) {
			EdtTestSupport.disposeAndSettle(window);
		}
		EdtTestSupport.runOnEdt(() -> {
			MenuSelectionManager.defaultManager().clearSelectedPath();
			for (UnBBayesFrame frame : frames) {
				frame.dispose();
			}
			FlatLaf.setGlobalExtraDefaults(defaults);
			if (look != null) {
				UIManager.setLookAndFeel(look);
			}
		});
		EdtTestSupport.settle();
		set(WindowStyle.PROPERTY, style);
	}

	private static void set(String property, String value) {
		if (value == null) {
			System.clearProperty(property);
		} else {
			System.setProperty(property, value);
		}
	}

	private UnBBayesFrame open(String windowStyle) throws Throwable {
		System.setProperty(WindowStyle.PROPERTY, windowStyle);
		EdtTestSupport.runOnEdt(() -> {
			UIManager.setLookAndFeel(new FlatLightLaf());
			UnBBayesFrame frame = new MainController().getScreen();
			frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
			frames.add(frame);
		});
		EdtTestSupport.settle();
		return frames.get(frames.size() - 1);
	}

	private NetworkWindow addAsia(UnBBayesFrame frame) throws Exception {
		NetworkWindow window = new NetworkWindow((ProbabilisticNetwork) new NetIO()
				.load(new File(getClass().getResource("/testCases/asia.net").toURI())));
		window.setFile(new File("asia.net"));
		frame.addWindow(window);
		windows.add(window);
		return window;
	}

	private JMenu menu(UnBBayesFrame frame, String key) {
		JMenuBar bar = frame.getJMenuBar();
		for (int i = 0; i < bar.getMenuCount(); i++) {
			if (bar.getMenu(i).getText().equals(words.getString(key))) {
				return bar.getMenu(i);
			}
		}
		throw new AssertionError("no menu " + key);
	}

	/** @return the texts of a menu's visible entries, with "-" for a line */
	private static List<String> texts(Container menu) {
		List<String> texts = new ArrayList<String>();
		for (Component entry : menu instanceof JMenu ? ((JMenu) menu).getMenuComponents() : menu.getComponents()) {
			if (entry.isVisible()) {
				texts.add(entry instanceof JMenuItem ? ((JMenuItem) entry).getText() : "-");
			}
		}
		return texts;
	}

	private static JMenuItem entry(Container menu, String text) {
		for (Component entry : menu instanceof JMenu ? ((JMenu) menu).getMenuComponents() : menu.getComponents()) {
			if (entry instanceof JMenuItem && ((JMenuItem) entry).getText().equals(text)) {
				return (JMenuItem) entry;
			}
		}
		throw new AssertionError("no entry " + text);
	}

	private List<String> words(String... keys) {
		List<String> texts = new ArrayList<String>();
		for (String key : keys) {
			texts.add(key.equals("-") ? key : words.getString(key));
		}
		return texts;
	}

	private static void openAndClose(JMenu menu) {
		menu.setSelected(true); // what opening it with the mouse or the keyboard does first
		menu.setSelected(false);
	}

	@Test
	public void fileIsAsOnThePage() throws Throwable {
		UnBBayesFrame frame = open("new");
		EdtTestSupport.runOnEdt(() -> {
			JMenu file = menu(frame, "fileMenu");
			frame.getNewMenu().removeAll(); // this build may have plug-ins
			frame.updatePluginMenuVisibility();
			assertEquals(words("fileNewNetwork", "barOpen", "openAsTitle", "fileOpenExample", "fileOpenFromGallery", "fileGetAllGallery",
					"fileOpenRecent", "-", "saveItem", "fileSaveAs", "-", "filePrint", "filePicture", "-", "exitItem"), texts(file));
			Set<Integer> letters = new LinkedHashSet<Integer>();
			for (Component entry : file.getMenuComponents()) {
				if (entry instanceof JMenuItem) {
					assertNull(((JMenuItem) entry).getIcon());
					assertTrue(((JMenuItem) entry).getText() + " has a letter", ((JMenuItem) entry).getMnemonic() != 0);
					assertTrue(((JMenuItem) entry).getText() + " has a letter of its own",
							letters.add(((JMenuItem) entry).getMnemonic()));
				}
			}

			// a plug-in adds its entry as in today's window
			frame.getNewMenu().add(new JMenuItem("MEBN"));
			frame.updatePluginMenuVisibility();
			assertEquals(words.getString("fileNewFromPlugIn"), texts(file).get(1));
			assertEquals(Arrays.asList("MEBN"), texts(frame.getNewMenu()));
		});
	}

	@Test
	public void saveIsOffOnlyWhileTheMenuIsOpenWithoutAWindow() throws Throwable {
		UnBBayesFrame frame = open("new");
		EdtTestSupport.runOnEdt(() -> {
			JMenu file = menu(frame, "fileMenu");
			JMenuItem save = entry(file, words.getString("saveItem"));
			JMenuItem saveAs = entry(file, words.getString("fileSaveAs"));
			file.setSelected(true);
			assertFalse(save.isEnabled() || saveAs.isEnabled());
			file.setSelected(false);
			assertTrue("the shortcuts work again", save.isEnabled() && saveAs.isEnabled());
			addAsia(frame);
			file.setSelected(true);
			assertTrue(save.isEnabled() && saveAs.isEnabled());
			file.setSelected(false);
		});
	}

	@Test
	public void openRecentHasTheFilesOfNow() throws Throwable {
		UnBBayesFrame frame = open("new"); // reads the user's list
		EdtTestSupport.runOnEdt(() -> {
			Configurations settings = ConfigurationsController.getInstance().getConfigurations();
			JMenu file = menu(frame, "fileMenu");
			JMenu openRecent = (JMenu) entry(file, words.getString("fileOpenRecent"));
			settings.setPreviewOpenFiles(new ArrayList<String>());
			openAndClose(file);
			assertFalse("nothing in it", openRecent.isEnabled());
			settings.setPreviewOpenFiles(new ArrayList<String>(Arrays.asList("/nets/asia.net")));
			openAndClose(file);
			openAndClose(file);
			assertTrue(openRecent.isEnabled());
			assertEquals(Arrays.asList("/nets/asia.net"), texts(openRecent));
		});
	}

	@Test
	public void theThemeThatIsOnHasAMark() throws Throwable {
		Theme.chosen = null;
		System.setProperty(Theme.PROPERTY, "dark");
		UnBBayesFrame frame = open("new");
		EdtTestSupport.runOnEdt(() -> {
			JMenu themes = (JMenu) entry(menu(frame, "viewMenu"), words.getString("lafMenu"));
			assertEquals(words("lightThemeItem", "darkThemeItem", "systemThemeItem"), texts(themes));
			assertEquals(words.getString("darkThemeItem"), marked(themes));
			Theme.chosen = Theme.LIGHT; // chosen in the tool bar since
			openAndClose(themes);
			assertEquals(words.getString("lightThemeItem"), marked(themes));

			JPopupMenu ofTheBar = openThemesOfTheBar(frame);
			assertEquals(words.getString("lightThemeItem"), marked(ofTheBar));
			MenuSelectionManager.defaultManager().clearSelectedPath();
			Theme.chosen = Theme.SYSTEM;
			assertEquals(words.getString("systemThemeItem"), marked(openThemesOfTheBar(frame)));
		});
	}

	private JPopupMenu openThemesOfTheBar(UnBBayesFrame frame) {
		for (Component bar : frame.getContentPane().getComponents()) {
			if (bar instanceof MainToolBar) {
				for (Component tool : ((MainToolBar) bar).getComponents()) {
					if (tool instanceof WordTool && "barTheme".equals(tool.getName())) {
						((WordTool) tool).doClick(0);
					}
				}
			}
		}
		JPopupMenu open = null;
		for (MenuElement one : MenuSelectionManager.defaultManager().getSelectedPath()) {
			open = one instanceof JPopupMenu ? (JPopupMenu) one : open;
		}
		return open;
	}

	private static String marked(Container menu) {
		String marked = null;
		for (Component entry : menu instanceof JMenu ? ((JMenu) menu).getMenuComponents() : menu.getComponents()) {
			if (((JMenuItem) entry).isSelected()) {
				assertNull("only one", marked);
				marked = ((JMenuItem) entry).getText();
			}
		}
		return marked;
	}

	/** Every shortcut of the menus, by name: this list only grows. */
	private static List<KeyStroke> shortcutsOfToday() {
		int shift = InputEvent.SHIFT_DOWN_MASK;
		return Arrays.asList(Shortcuts.menuKey(KeyEvent.VK_N), Shortcuts.menuKey(KeyEvent.VK_O),
				Shortcuts.menuKey(KeyEvent.VK_S), Shortcuts.menuKey(KeyEvent.VK_S, shift), Shortcuts.menuKey(KeyEvent.VK_Z),
				Shortcuts.menuKey(KeyEvent.VK_Z, shift), Shortcuts.menuKey(KeyEvent.VK_X), Shortcuts.menuKey(KeyEvent.VK_C),
				Shortcuts.menuKey(KeyEvent.VK_V), Shortcuts.menuKey(KeyEvent.VK_A), Shortcuts.menuKey(KeyEvent.VK_QUOTE),
				Shortcuts.menuKey(KeyEvent.VK_EQUALS), Shortcuts.menuKey(KeyEvent.VK_MINUS),
				Shortcuts.menuKey(KeyEvent.VK_0), Shortcuts.menuKey(KeyEvent.VK_1, shift), Shortcuts.helpKey());
	}

	@Test
	public void everyShortcutOfTodayIsInTheNewWindow() throws Throwable {
		UnBBayesFrame today = open("classic");
		Set<String> before = new TreeSet<String>();
		EdtTestSupport.runOnEdt(() -> {
			NetworkWindow window = addAsia(today);
			addKeys(today.getRootPane(), before);
			addKeysOf(window.getNetWindowCompilation(), before);
			addKeysOf(window.getGraphPane(), before);
		});
		UnBBayesFrame frame = open("new");
		EdtTestSupport.runOnEdt(() -> {
			NetworkWindow window = addAsia(frame);
			Set<String> now = new TreeSet<String>();
			addKeys(frame.getRootPane(), now);
			addKeysOf(window.getNetWindowCompilation(), now);
			addKeysOf(window.getGraphPane(), now);
			for (KeyStroke key : shortcutsOfToday()) {
				assertTrue(key + " in today's menus", before.contains("menu " + key));
			}
			// propagate, reset, and take the evidence of a node back
			for (KeyStroke key : new KeyStroke[] { Shortcuts.menuKey(KeyEvent.VK_P), Shortcuts.menuKey(KeyEvent.VK_R),
					Shortcuts.menuKey(KeyEvent.VK_R, InputEvent.SHIFT_DOWN_MASK) }) {
				assertTrue(key + " in today's compiled network", before.contains("beliefs " + key));
			}
			for (int key : new int[] { KeyEvent.VK_F, KeyEvent.VK_L }) { // search and filter the nodes
				assertTrue(Shortcuts.menuKey(key) + " on today's canvas", before.contains("canvas " + Shortcuts.menuKey(key)));
			}
			// the page's one exception: this key prints now, and another one propagates (#2998)
			KeyStroke print = Shortcuts.menuKey(KeyEvent.VK_P);
			assertTrue(now.contains("menu " + print));
			assertFalse("it would propagate instead of printing", now.contains("beliefs " + print));
			assertTrue(now.contains("beliefs " + Shortcuts.menuKey(KeyEvent.VK_ENTER)));
			Set<String> missing = new TreeSet<String>(before);
			missing.removeAll(now);
			assertEquals(new TreeSet<String>(Arrays.asList("beliefs " + print)), missing);
		});
	}

	private static void addKeysOf(JComponent beliefs, Set<String> keys) {
		for (KeyStroke key : beliefs.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).allKeys()) {
			keys.add("beliefs " + key);
		}
	}

	/**
	 * Adds the shortcuts that the canvas reads by itself, in no input map: they are pressed, and must open a window, or, for the
	 * find key of the new window, go to the filter of the list of nodes and select what is in it (#2985).
	 */
	private static void addKeysOf(GraphPane canvas, Set<String> keys) {
		ModelColumns columns = canvas.getController().getScreen().getNetWindowEdition().getModelColumns();
		JTextField filter = columns == null ? null : columns.getNodeList().getFilterField();
		for (int key : new int[] { KeyEvent.VK_F, KeyEvent.VK_L }) {
			if (filter != null) {
				filter.setText("lung");
				filter.select(0, 0);
			}
			Set<Window> before = new HashSet<Window>();
			for (Window window : Window.getWindows()) {
				if (window.isShowing()) {
					before.add(window);
				}
			}
			boolean[] opened = new boolean[1];
			Runnable close = () -> {
				for (Window window : Window.getWindows()) {
					if (!before.contains(window) && window instanceof JDialog && window.isShowing()) {
						opened[0] = true;
						window.dispose();
					}
				}
			};
			SwingUtilities.invokeLater(close); // the search waits for an answer
			for (KeyListener listener : canvas.getKeyListeners()) {
				listener.keyPressed(new KeyEvent(canvas, KeyEvent.KEY_PRESSED, 0, Shortcuts.menuMask(), key,
						KeyEvent.CHAR_UNDEFINED));
			}
			close.run();
			boolean found = key == KeyEvent.VK_F && filter != null && "lung".equals(filter.getSelectedText());
			if (opened[0] || found) {
				keys.add("canvas " + Shortcuts.menuKey(key));
			}
		}
	}

	/** Adds the shortcuts of the menus and of everything else in the window, visible or not. */
	private static void addKeys(Container in, Set<String> keys) {
		if (in instanceof JMenuItem && ((JMenuItem) in).getAccelerator() != null) {
			assertTrue(((JMenuItem) in).getAccelerator() + " twice in the menus",
					keys.add("menu " + ((JMenuItem) in).getAccelerator()));
		}
		if (in instanceof JComponent && ((JComponent) in).getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).allKeys() != null
				&& !(in instanceof JMenuItem) && !(in instanceof JMenuBar)) {
			for (KeyStroke key : ((JComponent) in).getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).allKeys()) {
				keys.add("window " + key);
			}
		}
		for (Component child : in instanceof JMenu ? ((JMenu) in).getMenuComponents() : in.getComponents()) {
			if (child instanceof Container) {
				addKeys((Container) child, keys);
			}
		}
	}

	/** Presses the keys in the window; no other program sees them. */
	@Test
	public void theShortcutsDoWhatTheirEntriesSay() throws Throwable {
		File folder = Files.createTempDirectory("menus").toFile();
		File saved = new File(folder, "asia.net");
		UnBBayesFrame frame = open("new");
		EdtTestSupport.runOnEdt(() -> {
			press(frame, Shortcuts.menuKey(KeyEvent.VK_N));
			assertTrue("New network", frame.getSelectedWindow() instanceof NetworkWindow);
			windows.add((NetworkWindow) frame.getSelectedWindow());

			NetworkWindow window = addAsia(frame);
			window.setFile(saved);
			GraphPane canvas = window.getGraphPane();
			press(frame, Shortcuts.menuKey(KeyEvent.VK_A));
			canvas.deleteSelection();
			assertEquals("Select All", 0, canvas.getController().getNetwork().getNodeCount());
			press(frame, Shortcuts.menuKey(KeyEvent.VK_Z));
			assertEquals("Undo", 8, canvas.getController().getNetwork().getNodeCount());
			press(frame, Shortcuts.menuKey(KeyEvent.VK_Z, InputEvent.SHIFT_DOWN_MASK));
			assertEquals("Redo", 0, canvas.getController().getNetwork().getNodeCount());
			press(frame, Shortcuts.menuKey(KeyEvent.VK_Z));

			press(frame, Shortcuts.menuKey(KeyEvent.VK_0));
			double zoom = canvas.getZoom();
			assertEquals("Actual Size", 1, zoom, 0);
			press(frame, Shortcuts.menuKey(KeyEvent.VK_EQUALS));
			assertTrue("Zoom In", canvas.getZoom() > zoom);
			press(frame, Shortcuts.menuKey(KeyEvent.VK_MINUS));
			press(frame, Shortcuts.menuKey(KeyEvent.VK_MINUS));
			assertTrue("Zoom Out", canvas.getZoom() < zoom);

			// Saving ends with a message, which waits for an answer: this runs while it does
			boolean[] answered = new boolean[1];
			SwingUtilities.invokeLater(() -> {
				for (Window message : frame.getOwnedWindows()) {
					if (message instanceof JDialog && message.isShowing()) {
						answered[0] = true;
						message.dispose();
					}
				}
			});
			press(frame, Shortcuts.menuKey(KeyEvent.VK_S));
			assertTrue("the message about saving", answered[0]);
		});
		EdtTestSupport.settle();
		assertTrue("Save", saved.length() > 0);
		saved.delete();
		folder.delete();
	}

	private static void press(UnBBayesFrame frame, KeyStroke key) {
		KeyEvent event = new KeyEvent(frame.getRootPane(), KeyEvent.KEY_PRESSED, System.currentTimeMillis(),
				key.getModifiers(), key.getKeyCode(), KeyEvent.CHAR_UNDEFINED);
		assertTrue(key + " does something", SwingUtilities.processKeyBindings(event));
	}

	@Test
	public void withoutTheSettingTheMenusStay() throws Throwable {
		UnBBayesFrame frame = open("classic");
		EdtTestSupport.runOnEdt(() -> {
			JMenu file = menu(frame, "fileMenu");
			assertEquals(words("newMenu", "openItem", "openAsTitle", "exampleOpenItem", "galleryOpenItem", "galleryAllItem", "saveItem",
					"saveAsItem", "-", "recentFilesMenu", "-", "exitItem"), texts(file));
			assertEquals(words.getString("newBN"), texts(frame.getNewMenu()).get(0));
			assertNotNull(entry(file, words.getString("openItem")).getIcon());
			JMenu themes = (JMenu) entry(menu(frame, "viewMenu"), words.getString("lafMenu"));
			assertEquals(words("lightThemeItem", "darkThemeItem", "systemThemeItem"), texts(themes));
			assertNotNull(entry(themes, words.getString("darkThemeItem")).getIcon());
			assertNull(marked(themes));
			openAndClose(file);
			assertTrue(entry(file, words.getString("saveItem")).isEnabled());
		});
	}

	/** The open menus, for the pull request: {@code target/screenshots/main-menus-*.png}. */
	@Test
	public void theyPaintInBothThemes() throws Throwable {
		String language = Locale.getDefault().getLanguage();
		UnBBayesFrame frame = open("new");
		EdtTestSupport.runOnEdt(() -> {
			addAsia(frame);
			frame.getNewMenu().add(new JMenuItem("MEBN"));
			frame.updatePluginMenuVisibility();
			frame.setExtendedState(JFrame.NORMAL);
			frame.setSize(1100, 620);
		});
		EdtTestSupport.settle();
		for (boolean dark : new boolean[] { false, true }) {
			EdtTestSupport.runOnEdt(() -> {
				Theme.setup(dark);
				Theme.chosen = dark ? Theme.DARK : Theme.LIGHT;
				SwingUtilities.updateComponentTreeUI(frame);
				frame.validate();
				((MainToolBar) ((java.awt.BorderLayout) frame.getContentPane().getLayout())
						.getLayoutComponent(java.awt.BorderLayout.NORTH)).refresh();
				String name = "main-menus-" + language + (dark ? "-dark-" : "-light-");
				JMenu file = menu(frame, "fileMenu");
				open(frame, file);
				save(frame, name + "file");
				JMenu view = menu(frame, "viewMenu");
				open(frame, view, (JMenu) entry(view, words.getString("lafMenu")));
				save(frame, name + "view");
				openThemesOfTheBar(frame);
				save(frame, name + "theme");
				MenuSelectionManager.defaultManager().clearSelectedPath();
			});
		}
	}

	private static void open(UnBBayesFrame frame, JMenu... menus) {
		List<MenuElement> path = new ArrayList<MenuElement>();
		path.add(frame.getJMenuBar());
		for (JMenu menu : menus) {
			path.add(menu);
			path.add(menu.getPopupMenu());
		}
		MenuSelectionManager.defaultManager().setSelectedPath(path.toArray(new MenuElement[0]));
	}

	private static void save(UnBBayesFrame frame, String name) throws Exception {
		Container content = frame.getRootPane();
		BufferedImage image = new BufferedImage(content.getWidth() * 2, content.getHeight() * 2, BufferedImage.TYPE_INT_RGB);
		java.awt.Graphics2D g = image.createGraphics();
		g.scale(2, 2);
		content.printAll(g);
		for (MenuElement one : MenuSelectionManager.defaultManager().getSelectedPath()) {
			if (one instanceof JPopupMenu) { // a window of its own, so it isn't in the frame's picture
				JPopupMenu menu = (JPopupMenu) one;
				java.awt.Point at = SwingUtilities.convertPoint(menu, 0, 0, content);
				g.translate(at.x, at.y);
				menu.printAll(g);
				if (com.formdev.flatlaf.util.SystemInfo.isMacOS) { // there, the system draws the outline of the menu's window
					g.setColor(UIManager.getColor("PopupMenu.borderColor"));
					g.drawRect(0, 0, menu.getWidth() - 1, menu.getHeight() - 1);
				}
				g.translate(-at.x, -at.y);
			}
		}
		g.dispose();
		File folder = new File("target/screenshots");
		folder.mkdirs();
		ImageIO.write(image, "png", new File(folder, name + ".png"));
	}
}
