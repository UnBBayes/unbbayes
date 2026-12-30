package unbbayes.gui;

import unbbayes.controller.IconController;
import java.util.prefs.Preferences;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.ResourceBundle;

import javax.imageio.ImageIO;
import javax.swing.AbstractButton;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JInternalFrame;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.JToolBar;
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
import unbbayes.gui.util.SplitToggleButton;
import unbbayes.io.NetIO;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.util.extension.UnBBayesModule;

/** The one tool bar of the new main window (#2983), and the bars of today's window, which stay as they are. */
public class MainToolBarTest {

	private final ResourceBundle words = ResourceBundle.getBundle(unbbayes.gui.resources.GuiResources.class.getName());
	private String before;
	private LookAndFeel look;
	private final Map<String, String> defaults = FlatLaf.getGlobalExtraDefaults();
	private UnBBayesFrame frame;
	private final List<NetworkWindow> windows = new ArrayList<NetworkWindow>();

	@Before
	public void needsADisplay() {
		before = System.getProperty(WindowStyle.PROPERTY);
		Assume.assumeFalse("Needs a display", GraphicsEnvironment.isHeadless());
	}

	@After
	public void close() throws Throwable {
		for (NetworkWindow window : windows) {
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
		if (before == null) {
			System.clearProperty(WindowStyle.PROPERTY);
		} else {
			System.setProperty(WindowStyle.PROPERTY, before);
		}
	}

	private void open(String style, LookAndFeel laf) throws Throwable {
		System.setProperty(WindowStyle.PROPERTY, style);
		EdtTestSupport.runOnEdt(() -> {
			look = UIManager.getLookAndFeel();
			UIManager.setLookAndFeel(laf);
			frame = new MainController().getScreen();
			frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
		});
		EdtTestSupport.settle();
	}

	private NetworkWindow addAsia() throws Exception {
		NetworkWindow window = new NetworkWindow((ProbabilisticNetwork) new NetIO()
				.load(new File(getClass().getResource("/testCases/asia.net").toURI())));
		window.setFile(new File("asia.net"));
		frame.addWindow(window);
		windows.add(window);
		return window;
	}

	private static <T> List<T> all(Class<T> type, Container in, List<T> found) {
		for (Component child : in.getComponents()) {
			if (type.isInstance(child)) {
				found.add(type.cast(child));
			}
			if (child instanceof Container) {
				all(type, (Container) child, found);
			}
		}
		return found;
	}

	private MainToolBar bar() {
		List<MainToolBar> bars = all(MainToolBar.class, frame.getContentPane(), new ArrayList<MainToolBar>());
		return bars.isEmpty() ? null : bars.get(0);
	}

	private WordTool tool(String key) {
		for (WordTool tool : all(WordTool.class, bar(), new ArrayList<WordTool>())) {
			// the theme button's words change with the theme, so it goes by its name
			if (key.equals("barTheme") ? key.equals(tool.getName()) : tool.getName() == null && tool.getText().equals(words.getString(key))) {
				return tool;
			}
		}
		throw new AssertionError("no tool " + key);
	}

	private static List<String> namesIn(JMenu menu) {
		List<String> names = new ArrayList<String>();
		for (Component item : menu.getMenuComponents()) {
			if (item instanceof JMenuItem) {
				names.add(((JMenuItem) item).getText());
			}
		}
		return names;
	}

	/** @return whether the arrow paints something along its edge */
	private static boolean hasBox(JButton arrow) {
		arrow.setSize(16, 30);
		BufferedImage image = new BufferedImage(16, 30, BufferedImage.TYPE_INT_ARGB);
		arrow.paint(image.getGraphics());
		for (int y = 0; y < 30; y++) {
			if (image.getRGB(15, y) >>> 24 != 0) {
				return true;
			}
		}
		return false;
	}

	private JMenu menu(String key) {
		JMenuBar bar = frame.getJMenuBar();
		for (int i = 0; i < bar.getMenuCount(); i++) {
			if (bar.getMenu(i).getText().equals(words.getString(key))) {
				return bar.getMenu(i);
			}
		}
		throw new AssertionError("no menu " + key);
	}

	@Test
	public void theNewWindowHasOneBarWithItsToolsInOrder() throws Throwable {
		open("new", new FlatLightLaf());
		EdtTestSupport.runOnEdt(() -> {
			List<String> names = new ArrayList<String>();
			for (Component c : bar().getComponents()) {
				if (c instanceof WordTool) {
					names.add(((WordTool) c).getText());
				}
			}
			List<String> expected = new ArrayList<String>(Arrays.asList(words.getString("barNew"), words.getString("barOpen"),
					words.getString("saveItem"), words.getString("undoItem"), words.getString("redoItem"),
					tool("barTheme").getText(), words.getString("helpItem")));
			assertEquals(expected, names.subList(0, expected.size()));
			for (String shapeOnly : new String[] { "barTheme", "helpItem" }) {
				assertFalse(shapeOnly, tool(shapeOnly).isWordShown());
				assertEquals(tool(shapeOnly).getText(), tool(shapeOnly).getAccessibleContext().getAccessibleName());
			}
			assertTrue(tool("barNew").isWordShown());
			assertNull("today's bars aren't in the window", SwingUtilities.getWindowAncestor(frame.getJtbFile()));
			assertFalse("one bar, so nothing to show or hide", namesIn(menu("viewMenu")).contains(words.getString("tbMenu")));
		});
	}

	/** A page that says why it isn't saved. */
	private static final class ReasonPage extends JInternalFrame implements PageWindow {
		private static final long serialVersionUID = 1L;
		private final String reason;

		ReasonPage(String reason) {
			super("Page", true, true, true, true);
			this.reason = reason;
		}

		@Override
		public String getSaveOffReason() {
			return reason;
		}
	}

	@Test
	public void saveIsOffWhileAPageWithNothingToSaveShows() throws Throwable {
		open("new", new FlatLightLaf());
		EdtTestSupport.runOnEdt(() -> {
			NetworkWindow network = addAsia();
			JInternalFrame page = new ReasonPage("Open the network first, then save it.");
			page.setSize(200, 100);
			page.setVisible(true);
			frame.addWindow(page);
			page.setSelected(true);
			bar().refresh();
			assertFalse(tool("saveItem").isEnabled());
			assertEquals("Open the network first, then save it.", tool("saveItem").getToolTipText());
			network.setSelected(true);
			bar().refresh();
			assertTrue(tool("saveItem").isEnabled());
			assertNull(tool("saveItem").getToolTipText());
			page.dispose();
		});
	}

	/** A window with no file format, as UnBMiner's and MLN's are. */
	private static final class NoFormatModule extends UnBBayesModule {
		private static final long serialVersionUID = 1L;

		NoFormatModule() {
			super("No format");
			setClosable(true);
		}

		@Override
		public String getModuleName() {
			return "New thing";
		}

		@Override
		public unbbayes.io.BaseIO getIO() {
			return null;
		}

		@Override
		public unbbayes.prs.Graph getPersistingGraph() {
			return null;
		}

		@Override
		public UnBBayesModule openFile(File file) {
			return null;
		}
	}

	@Test
	public void saveFollowsWhetherTheTabHasAFileFormat() throws Throwable {
		open("new", new FlatLightLaf());
		EdtTestSupport.runOnEdt(() -> {
			NetworkWindow network = addAsia();
			NoFormatModule other = new NoFormatModule();
			other.setSize(200, 100);
			frame.addWindow(other);
			other.setVisible(true);
			other.setSelected(true);
			bar().refresh();
			assertSave(false, words.getString("saveOffNoFile"));
			// the shortcut reaches the command itself: it must open no file window, which would block here
			frame.saveSelectedWindow(false);
			frame.saveSelectedWindow(true);

			network.setSelected(true);
			bar().refresh();
			assertSave(true, null);

			other.setSelected(true);
			other.dispose();
			network.setSelected(true);
			bar().refresh();
			assertSave(true, null);
		});
	}

	@Test
	public void theClassicWindowSwitchesSaveWithItsWindowsToo() throws Throwable {
		open("classic", new FlatLightLaf());
		NetworkWindow[] network = new NetworkWindow[1];
		NoFormatModule[] other = new NoFormatModule[1];
		EdtTestSupport.runOnEdt(() -> {
			assertClassicSave(true, null);
			network[0] = addAsia();
			network[0].setSelected(true);
			assertClassicSave(true, null);
			other[0] = new NoFormatModule();
			other[0].setSize(200, 100);
			frame.addWindow(other[0]);
			other[0].setVisible(true);
			other[0].setSelected(true);
			assertClassicSave(false, words.getString("saveOffNoFileClassic"));
			network[0].setSelected(true);
			assertClassicSave(true, null);
			other[0].setSelected(true);
			other[0].dispose();
			network[0].setSelected(true);
			assertClassicSave(true, null);
		});
	}

	/** Checks the classic window's two <i>File</i> entries and its tool bar button. */
	private void assertClassicSave(boolean on, String reason) {
		int found = 0;
		for (Component item : menu("fileMenu").getMenuComponents()) {
			if (item instanceof JMenuItem) {
				String text = ((JMenuItem) item).getText();
				if (words.getString("saveItem").equals(text) || words.getString("fileSaveAs").equals(text)
						|| words.getString("saveAsItem").equals(text)) {
					found++;
					assertEquals(text, on, item.isEnabled());
					assertEquals(text, reason, ((JMenuItem) item).getToolTipText());
				}
			}
		}
		assertEquals(2, found);
		int buttons = 0;
		for (Component c : frame.getJtbFile().getComponents()) {
			if (c instanceof JButton && (words.getString("saveToolTip").equals(((JButton) c).getToolTipText())
					|| reason != null && reason.equals(((JButton) c).getToolTipText())
					|| !c.isEnabled())) {
				buttons++;
				assertEquals("button", on, c.isEnabled());
			}
		}
		assertEquals(1, buttons);
	}

	/** Checks the tool bar's <i>Save</i> and, with the <i>File</i> menu open, both of its entries. */
	private void assertSave(boolean on, String tooltip) {
		assertEquals(on, tool("saveItem").isEnabled());
		assertEquals(tooltip, tool("saveItem").getToolTipText());
		JMenu file = menu("fileMenu");
		file.setSelected(true);
		int found = 0;
		for (Component item : file.getMenuComponents()) {
			if (item instanceof JMenuItem) {
				String text = ((JMenuItem) item).getText();
				if (words.getString("saveItem").equals(text) || words.getString("fileSaveAs").equals(text)) {
					found++;
					assertEquals(text, on, item.isEnabled());
					assertEquals(text, tooltip, ((JMenuItem) item).getToolTipText());
				}
			}
		}
		assertEquals(2, found);
		file.setSelected(false);
	}

	@Test
	public void newOpensANetwork() throws Throwable {
		open("new", new FlatLightLaf());
		EdtTestSupport.runOnEdt(() -> {
			assertNull(frame.getSelectedWindow());
			tool("barNew").doClick(0);
			assertTrue(frame.getSelectedWindow() instanceof NetworkWindow);
			windows.add((NetworkWindow) frame.getSelectedWindow());
		});
	}

	@Test
	public void undoAndRedoFollowTheSelectedWindowAndNameTheStep() throws Throwable {
		open("new", new FlatLightLaf());
		EdtTestSupport.runOnEdt(() -> {
			bar().refresh();
			assertFalse("no window", tool("undoItem").isEnabled());
			assertFalse("nothing to save", tool("saveItem").isEnabled());
			NetworkWindow other = addAsia();
			NetworkWindow window = addAsia();
			bar().refresh();
			assertTrue(tool("saveItem").isEnabled());
			window.getGraphPane().selectAllNodes();
			window.getGraphPane().deleteSelection();
			assertEquals(0, window.getGraphPane().getController().getNetwork().getNodeCount());
			bar().refresh();
			assertTrue(tool("undoItem").isEnabled());
			assertEquals(window.getGraphPane().getUndoManager().getUndoPresentationName(), tool("undoItem").getToolTipText());
			assertFalse(tool("redoItem").isEnabled());

			tool("undoItem").doClick(0);
			assertEquals(8, window.getGraphPane().getController().getNetwork().getNodeCount());
			assertFalse(tool("undoItem").isEnabled());
			assertNull("nothing to name", tool("undoItem").getToolTipText());
			assertTrue(tool("redoItem").isEnabled());

			other.setSelected(true);
			bar().refresh();
			assertFalse("the other window has no steps", tool("redoItem").isEnabled());
			window.setSelected(true);
			bar().refresh();
			tool("redoItem").doClick(0);
			assertEquals(0, window.getGraphPane().getController().getNetwork().getNodeCount());
			// a click with the mouse leaves the keyboard's focus in a text field, which then takes back its own typing
			assertFalse(tool("undoItem").isRequestFocusEnabled());
		});
	}

	/** Without a call from anywhere: an editor of a plug-in doesn't tell the bar about its steps. */
	@Test
	public void theBarSeesAStepByItself() throws Throwable {
		open("new", new FlatLightLaf());
		EdtTestSupport.runOnEdt(() -> {
			NetworkWindow window = addAsia();
			window.getGraphPane().selectAllNodes();
			window.getGraphPane().deleteSelection();
		});
		boolean[] on = new boolean[1];
		long end = System.nanoTime() + 20_000_000_000L;
		while (!on[0] && System.nanoTime() < end) {
			Thread.sleep(50);
			EdtTestSupport.runOnEdt(() -> on[0] = tool("undoItem").isEnabled());
		}
		assertTrue(on[0]);
	}

	/** They add them as they do in today's window; {@code loadPlugins} isn't changed. */
	@Test
	public void theButtonsOfPlugInsShowAtTheRightEnd() throws Throwable {
		open("new", new FlatLightLaf());
		EdtTestSupport.runOnEdt(() -> {
			int had = frame.getJtbNew().getComponentCount();
			JButton own = new JButton("P");
			own.setToolTipText("New from a plug-in");
			frame.getJtbNew().add(own);
			JButton inTheSplit = new JButton("T");
			frame.getToolsSplitButton().add(inTheSplit, new JMenuItem("T"));
			frame.updatePluginMenuVisibility();
			frame.validate();
			assertEquals(had + 1, frame.getJtbNew().getComponentCount());
			SplitToggleButton tools = frame.getToolsSplitButton();
			assertFalse("the small arrow, without a box", hasBox(tools.getDropDownButton()));
			for (Component shown : new Component[] { own, tools }) {
				assertSame(bar(), SwingUtilities.getAncestorOfClass(MainToolBar.class, shown));
				assertTrue(shown.isShowing() && shown.getWidth() > 0);
				int left = SwingUtilities.convertPoint(shown, 0, 0, bar()).x;
				assertTrue("right of Redo", left > tool("redoItem").getX() + tool("redoItem").getWidth());
				assertTrue("left of the theme", left + shown.getWidth() <= tool("barTheme").getX());
			}
			assertNotNull(SwingUtilities.getAncestorOfClass(MainToolBar.class, frame.getPluginToolBar()));
		});
	}

	@Test
	public void theThemeButtonOffersTheThreeThemes() throws Throwable {
		open("new", new FlatLightLaf());
		EdtTestSupport.runOnEdt(() -> {
			tool("barTheme").doClick(0);
			JPopupMenu open = null;
			for (javax.swing.MenuElement one : javax.swing.MenuSelectionManager.defaultManager().getSelectedPath()) {
				open = one instanceof JPopupMenu ? (JPopupMenu) one : open;
			}
			List<String> names = new ArrayList<String>();
			for (Component item : open.getComponents()) {
				names.add(((JMenuItem) item).getText());
			}
			javax.swing.MenuSelectionManager.defaultManager().clearSelectedPath();
			assertEquals(Arrays.asList(words.getString("lightThemeItem"), words.getString("darkThemeItem"),
					words.getString("systemThemeItem")), names);
		});
	}

	/** The button's menu and <i>View › Look and Feel</i> both end in {@code Theme.apply}; this clicks the button's. */
	@Test
	public void theThemeButtonShowsTheThemeThatWasChosen() throws Throwable {
		Preferences saved = Preferences.userNodeForPackage(Theme.class);
		String before = saved.get("theme", null);
		Theme last = Theme.chosen;
		try {
			open("new", new FlatLightLaf());
			chooseTheme("darkThemeItem");
			assertThemeButton("barThemeDark", IconController.getInstance().getMotifIcon());
			chooseTheme("lightThemeItem");
			assertThemeButton("barThemeLight", IconController.getInstance().getMetalIcon());
		} finally {
			Theme.chosen = last;
			if (before == null) {
				saved.remove("theme");
			} else {
				saved.put("theme", before);
			}
		}
	}

	/** With <i>Match System</i> the button goes by the window, as it was at the start, and never asks the system. */
	@Test
	public void withMatchSystemTheThemeButtonShowsWhatTheWindowIs() throws Throwable {
		Theme last = Theme.chosen;
		try {
			open("new", new FlatLightLaf());
			Theme.chosen = Theme.SYSTEM;
			for (boolean dark : new boolean[] { true, false }) {
				EdtTestSupport.runOnEdt(() -> {
					Theme.setup(dark);
					SwingUtilities.updateComponentTreeUI(frame);
				});
				assertThemeButton(dark ? "barThemeSystemDark" : "barThemeSystemLight",
						dark ? IconController.getInstance().getMotifIcon() : IconController.getInstance().getMetalIcon());
			}
		} finally {
			Theme.chosen = last;
		}
	}

	private void chooseTheme(String itemKey) throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			tool("barTheme").doClick(0);
			for (javax.swing.MenuElement one : javax.swing.MenuSelectionManager.defaultManager().getSelectedPath()) {
				if (one instanceof JPopupMenu) {
					for (Component item : ((JPopupMenu) one).getComponents()) {
						if (((JMenuItem) item).getText().equals(words.getString(itemKey))) {
							((JMenuItem) item).doClick(0);
						}
					}
				}
			}
			javax.swing.MenuSelectionManager.defaultManager().clearSelectedPath();
		});
		EdtTestSupport.settle();
	}

	private void assertThemeButton(String key, javax.swing.Icon icon) throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			assertSame(icon, tool("barTheme").getIcon());
			assertEquals(words.getString(key), tool("barTheme").getToolTipText(null));
			assertEquals(words.getString(key), tool("barTheme").getAccessibleContext().getAccessibleName());
		});
	}

	@Test
	public void withoutTheSettingTheBarsOfTodayStay() throws Throwable {
		open("classic", new FlatLightLaf());
		EdtTestSupport.runOnEdt(() -> {
			assertNull(bar());
			assertTrue("the arrow of today", hasBox(frame.getToolsSplitButton().getDropDownButton()));
			List<String> tips = new ArrayList<String>();
			for (JToolBar one : all(JToolBar.class, (Container) frame.getJtbNew().getParent(), new ArrayList<JToolBar>())) {
				for (Component c : one.getComponents()) {
					if (c instanceof JButton && one != frame.getPluginToolBar()) {
						tips.add(((AbstractButton) c).getToolTipText());
					}
				}
			}
			List<String> expected = new ArrayList<String>();
			for (String key : new String[] { "newToolTip", "openToolTip", "saveToolTip", "lightThemeToolTip", "darkThemeToolTip",
					"homeSystemToolTip", "cascadeToolTip", "tileToolTip", "tileHorizontallyToolTip", "helpToolTip" }) {
				expected.add(words.getString(key));
			}
			tips.removeIf(tip -> !expected.contains(tip)); // the Assistant's and the plug-ins' depend on the build
			assertEquals(expected, tips);
			assertTrue(namesIn(menu("viewMenu")).contains(words.getString("tbMenu")));
		});
	}

	/** The bar in the window, for the pull request: {@code target/screenshots/main-tool-bar-*.png}. */
	@Test
	public void itPaintsInBothThemes() throws Throwable {
		Locale language = Locale.getDefault();
		String name = "main-tool-bar-" + language.getLanguage();
		open("new", new FlatLightLaf());
		EdtTestSupport.runOnEdt(() -> {
			NetworkWindow window = addAsia();
			window.getGraphPane().selectAllNodes();
			window.getGraphPane().deleteSelection();
			window.getGraphPane().undo();
			window.getGraphPane().redo();
			frame.setExtendedState(JFrame.NORMAL);
			frame.setSize(1280, 500);
		});
		EdtTestSupport.settle();
		for (boolean dark : new boolean[] { false, true }) {
			EdtTestSupport.runOnEdt(() -> {
				Theme.setup(dark); // the program's own colours
				SwingUtilities.updateComponentTreeUI(frame);
				frame.validate();
				bar().refresh();
				save(name + (dark ? "-dark" : "-light"));
			});
		}
		EdtTestSupport.runOnEdt(() -> {
			frame.setSize(400, 400);
			frame.validate();
			assertFalse("no room for the words", tool("barNew").isWordShown());
			assertEquals(words.getString("barNew"), tool("barNew").getToolTipText(null));
			save(name + "-narrow");
		});
	}

	private void save(String name) throws Exception {
		Container content = frame.getRootPane();
		BufferedImage image = new BufferedImage(content.getWidth() * 2, content.getHeight() * 2, BufferedImage.TYPE_INT_RGB);
		java.awt.Graphics2D g = image.createGraphics();
		g.scale(2, 2);
		content.printAll(g);
		g.dispose();
		File folder = new File("target/screenshots");
		folder.mkdirs();
		ImageIO.write(image, "png", new File(folder, name + ".png"));
	}
}
