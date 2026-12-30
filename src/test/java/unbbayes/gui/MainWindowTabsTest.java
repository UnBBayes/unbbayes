package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.awt.event.ContainerListener;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.io.File;
import java.util.Arrays;
import java.util.ResourceBundle;

import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.AbstractButton;
import javax.swing.Icon;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JInternalFrame;
import javax.swing.JLayeredPane;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JViewport;
import javax.swing.LookAndFeel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.UIManager;
import javax.swing.plaf.basic.BasicInternalFrameUI;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import com.formdev.flatlaf.FlatLightLaf;

import unbbayes.controller.MainController;
import unbbayes.io.NetIO;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.controller.IconController;

/**
 * The main window has tabs with the setting of the new window (#2982), and without it nothing of them: no row of tabs, no
 * listener on the desktop or its windows, and <i>Tile</i> and <i>Cascade</i> as before.
 */
public class MainWindowTabsTest {

	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

	private String before;
	private LookAndFeel look;
	private UnBBayesFrame frame;
	private NetworkWindow first, second;

	@Before
	public void needsADisplay() {
		before = System.getProperty(WindowStyle.PROPERTY);
		Assume.assumeFalse("Needs a display", GraphicsEnvironment.isHeadless());
	}

	@After
	public void close() throws Throwable {
		EdtTestSupport.disposeAndSettle(first);
		EdtTestSupport.disposeAndSettle(second);
		EdtTestSupport.runOnEdt(() -> {
			if (frame != null) {
				frame.dispose();
			}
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

	private void open(String style) throws Throwable {
		System.setProperty(WindowStyle.PROPERTY, style);
		EdtTestSupport.runOnEdt(() -> {
			look = UIManager.getLookAndFeel();
			UIManager.setLookAndFeel(new FlatLightLaf()); // as in the application; macOS's own has no title bar to look for
			frame = new MainController().getScreen();
			frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
			first = add("/testCases/asia.net");
			second = add("/testCases/asia.net");
		});
		EdtTestSupport.settle();
	}

	private NetworkWindow add(String name) throws Exception {
		File file = new File(getClass().getResource(name).toURI());
		NetworkWindow window = new NetworkWindow((ProbabilisticNetwork) new NetIO().load(file));
		window.setFile(file);
		frame.addWindow(window);
		return window;
	}

	private static WindowTabs tabsIn(Container c) {
		for (Component child : c.getComponents()) {
			WindowTabs found = child instanceof WindowTabs ? (WindowTabs) child
					: child instanceof Container ? tabsIn((Container) child) : null;
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	private static Component named(Container c, String name) {
		for (Component child : c.getComponents()) {
			Component found = name.equals(child.getName()) ? child : child instanceof Container ? named((Container) child, name) : null;
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	private static Component titleBar(JInternalFrame window) {
		return ((BasicInternalFrameUI) window.getUI()).getNorthPane();
	}

	private static boolean fromTheTabs(Object[] listeners) {
		for (Object listener : listeners) {
			if (listener.getClass().getName().startsWith(WindowTabs.class.getName())) {
				return true;
			}
		}
		return false;
	}

	@Test
	public void withTheSettingEachWindowIsATab() throws Throwable {
		open("new");
		EdtTestSupport.runOnEdt(() -> {
			WindowTabs tabs = tabsIn(frame.getContentPane());
			assertEquals(Arrays.asList("asia.net", "asia.net"), tabs.names());
			assertSame(second, frame.getSelectedWindow());
			for (NetworkWindow window : Arrays.asList(first, second)) {
				assertEquals(frame.getDesktop().getSize(), window.getSize());
				assertNull(titleBar(window));
			}
			second.doDefaultCloseAction();
		});
		EdtTestSupport.settle();
		EdtTestSupport.runOnEdt(() -> {
			assertEquals(Arrays.asList("asia.net"), tabsIn(frame.getContentPane()).names());
			assertSame(first, frame.getSelectedWindow());
		});
	}

	private static JMenuItem item(JMenuBar bar, String word) {
		for (int i = 0; i < bar.getMenuCount(); i++) {
			for (Component c : bar.getMenu(i).getMenuComponents()) {
				if (c instanceof JMenuItem && word.equals(((JMenuItem) c).getText())) {
					return (JMenuItem) c;
				}
			}
		}
		return null;
	}

	@Test
	public void f6GoesThroughTheToolBarTheTabsAndThePartsOfTheWindowInFront() throws Throwable {
		open("new");
		EdtTestSupport.runOnEdt(() -> {
			frame.setSize(1200, 800);
			frame.setVisible(true);
		});
		EdtTestSupport.settle();
		EdtTestSupport.runOnEdt(() -> {
			PartKeys keys = PartKeys.install(new JPanel(), frame::keyParts);
			JComponent[] parts = frame.keyParts();
			assertEquals("tool bar, tabs, list, canvas, table, panel", 6, parts.length);
			Component at = keys.move(null, 1);
			for (int part = 0; part < 3; part++) {
				assertTrue("part " + part, SwingUtilities.isDescendingFrom(at, parts[part]));
				at = keys.move(at, 1);
			}
			assertSame("the canvas itself, not the tools above it", second.getGraphPane(), at);
			assertNotNull(frame.getRootPane().getActionMap().get("nextPart"));
		});
		EdtTestSupport.runOnEdt(() -> ((AbstractButton) named(second, "seeBeliefs")).doClick(0));
		boolean[] shown = new boolean[1];
		for (long end = System.currentTimeMillis() + 60000; !shown[0] && System.currentTimeMillis() < end; Thread.sleep(20)) {
			EdtTestSupport.runOnEdt(() -> shown[0] = !second.isCompiling() && second.getBeliefs().isOpen()
					&& !second.getBeliefs().getUpdates().isRunning());
		}
		assertTrue("Beliefs opened", shown[0]);
		EdtTestSupport.settle();
		EdtTestSupport.runOnEdt(() -> {
			JComponent[] parts = frame.keyParts();
			assertEquals("tool bar, tabs, list, cards, panel", 5, parts.length);
			PartKeys keys = PartKeys.install(new JPanel(), frame::keyParts);
			Component at = keys.move(null, 1);
			for (int part = 0; part < 3; part++) {
				at = keys.move(at, 1);
			}
			assertSame("the cards themselves", second.getBeliefs().getCanvas(), at);
		});
	}

	@Test
	public void theWindowMenuTilesAndGoesBackToTabs() throws Throwable {
		open("new");
		ResourceBundle words = ResourceBundle.getBundle(unbbayes.gui.resources.GuiResources.class.getName());
		String[] keys = { "windowTileItem", "cascadeItem", "windowTabsItem", "windowTileDownItem" };
		JMenuItem[] items = new JMenuItem[keys.length];
		EdtTestSupport.runOnEdt(() -> {
			for (int i = 0; i < keys.length; i++) {
				items[i] = item(frame.getJMenuBar(), words.getString(keys[i]));
			}
			assertTrue(items[2].isSelected());
			items[0].doClick();
		});
		EdtTestSupport.settle();
		EdtTestSupport.runOnEdt(() -> {
			assertTrue(items[0].isSelected());
			assertEquals("side by side", first.getY(), second.getY());
			assertTrue(first.getX() + first.getWidth() <= second.getX());
			assertSame(second, frame.getSelectedWindow());
			items[3].doClick();
		});
		EdtTestSupport.settle();
		EdtTestSupport.runOnEdt(() -> {
			assertTrue(items[3].isSelected());
			assertEquals("one below the other", first.getX(), second.getX());
			assertTrue(first.getY() + first.getHeight() <= second.getY());
			items[1].doClick();
		});
		EdtTestSupport.settle();
		EdtTestSupport.runOnEdt(() -> {
			assertTrue(items[1].isSelected());
			assertTrue(first.getBounds().intersects(second.getBounds()));
			items[2].doClick();
		});
		EdtTestSupport.settle();
		EdtTestSupport.runOnEdt(() -> {
			assertTrue(items[2].isSelected());
			assertEquals(frame.getDesktop().getSize(), first.getSize());
		});
	}

	/** Save as, from the menu's action on, with this file chosen and each message closed. */
	private void saveAs(File file) throws Throwable {
		Timer answers = new Timer(50, e -> {
			for (Window window : Window.getWindows()) {
				if (window instanceof JDialog && window.isShowing()) {
					answer((JDialog) window, file);
				}
			}
		});
		EdtTestSupport.runOnEdt(() -> {
			answers.start();
			try {
				frame.saveSelectedWindow(true);
			} finally {
				answers.stop();
			}
		});
		EdtTestSupport.settle();
	}

	private static void answer(Container c, File file) {
		for (Component child : c.getComponents()) {
			if (child instanceof JFileChooser) {
				((JFileChooser) child).setSelectedFile(file);
				((JFileChooser) child).approveSelection();
			} else if (child instanceof JOptionPane) {
				((JOptionPane) child).setValue(JOptionPane.OK_OPTION);
			} else if (child instanceof Container) {
				answer((Container) child, file);
			}
		}
	}

	/** The title stays the same text, so Swing tells nobody about the new folder. */
	@Test
	public void theTabNamesTheNewFolderAfterSaveAsWithTheSameFileName() throws Throwable {
		open("new");
		saveAs(new File(folder.newFolder("one"), "asia.net"));
		EdtTestSupport.runOnEdt(() -> assertEquals(Arrays.asList("asia.net \u2014 testCases", "asia.net \u2014 one"),
				tabsIn(frame.getContentPane()).names()));
		File two = new File(folder.newFolder("two"), "asia.net");
		saveAs(two);
		assertTrue(two.isFile());
		EdtTestSupport.runOnEdt(() -> assertEquals(Arrays.asList("asia.net \u2014 testCases", "asia.net \u2014 two"),
				tabsIn(frame.getContentPane()).names()));
		saveAs(new File(new File(folder.getRoot(), "missing"), "asia.net"));
		EdtTestSupport.runOnEdt(() -> {
			assertEquals("saving failed, so it keeps its file", two, second.getFile());
			assertEquals(Arrays.asList("asia.net \u2014 testCases", "asia.net \u2014 two"),
					tabsIn(frame.getContentPane()).names());
		});
	}

	private static AbstractButton button(Container c, Icon icon) {
		for (Component child : c.getComponents()) {
			AbstractButton found = child instanceof AbstractButton && ((AbstractButton) child).getIcon() == icon
					? (AbstractButton) child : child instanceof Container ? button((Container) child, icon) : null;
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	@Test
	public void withOneWindowTheWaysToTileAreOffAndSayWhy() throws Throwable {
		open("new");
		ResourceBundle words = ResourceBundle.getBundle(unbbayes.gui.resources.GuiResources.class.getName());
		AbstractButton[] ways = new AbstractButton[2];
		EdtTestSupport.runOnEdt(() -> {
			assertNull("only in the menu since the window has one tool bar (#2983)",
					button(frame.getContentPane(), IconController.getInstance().getTileHorizontallyIcon()));
			ways[0] = item(frame.getJMenuBar(), words.getString("windowTileItem"));
			ways[1] = item(frame.getJMenuBar(), words.getString("windowTileDownItem"));
			for (AbstractButton way : ways) {
				assertTrue(way.isEnabled());
			}
			second.doDefaultCloseAction();
		});
		EdtTestSupport.settle();
		EdtTestSupport.runOnEdt(() -> {
			for (AbstractButton way : ways) {
				assertFalse(way.isEnabled());
				assertEquals(words.getString("windowTileNeedsTwo"), way.getToolTipText());
			}
			assertTrue(item(frame.getJMenuBar(), words.getString("cascadeItem")).isEnabled());
		});
	}

	/** Plug-ins ask this way, for example Data Mining. The tabs used to take the selection back at once. */
	@Test
	public void aQuestionInsideTheDesktopKeepsTheSelectionUntilItIsAnswered() throws Throwable {
		open("new");
		int[] answer = { Integer.MIN_VALUE };
		SwingUtilities.invokeLater(() -> answer[0] = JOptionPane.showInternalConfirmDialog(second, "Go on?"));
		EdtTestSupport.settle();
		EdtTestSupport.runOnEdt(() -> {
			JInternalFrame question = frame.getDesktop().getSelectedFrame();
			assertTrue(String.valueOf(question), JLayeredPane.getLayer(question) >= JLayeredPane.MODAL_LAYER);
			int menuKey = InputEvent.META_MASK;
			assertTrue(tabsIn(frame.getContentPane()).isKey(new KeyEvent(question, KeyEvent.KEY_PRESSED, 0, menuKey,
					KeyEvent.VK_W, KeyEvent.CHAR_UNDEFINED), menuKey));
			assertFalse(question.isClosed() || second.isClosed());
			((JOptionPane) question.getContentPane().getComponent(0)).setValue(JOptionPane.YES_OPTION);
		});
		EdtTestSupport.settle();
		EdtTestSupport.runOnEdt(() -> {
			assertEquals(JOptionPane.YES_OPTION, answer[0]);
			assertSame(second, frame.getSelectedWindow());
		});
	}

	@Test
	public void withoutTheSettingNothingChanges() throws Throwable {
		open("classic");
		EdtTestSupport.runOnEdt(() -> {
			assertNull(tabsIn(frame.getContentPane()));
			for (String key : Arrays.asList("cascadeItem", "tileItem", "tileHorizontallyItem")) {
				assertNotNull(key, item(frame.getJMenuBar(),
						ResourceBundle.getBundle(unbbayes.gui.resources.GuiResources.class.getName()).getString(key)));
			}
			assertTrue(frame.getDesktop().getParent() instanceof JViewport);
			assertFalse(fromTheTabs(frame.getDesktop().getListeners(ContainerListener.class)));
			for (NetworkWindow window : Arrays.asList(first, second)) {
				assertFalse(fromTheTabs(window.getComponentListeners()));
				assertFalse(fromTheTabs(window.getPropertyChangeListeners()));
				assertNotNull(titleBar(window));
				assertFalse(window.isMaximum());
			}
			Dimension all = frame.getDesktop().getSize();
			((MDIDesktopPane) frame.getDesktop()).tileFrames();
			assertEquals("side by side or one above the other", 2,
					(all.width / first.getWidth()) * (all.height / first.getHeight()));
			assertFalse(first.getBounds().intersects(second.getBounds()));
			((MDIDesktopPane) frame.getDesktop()).cascadeFrames();
			assertTrue(first.getBounds().intersects(second.getBounds()));
			assertFalse(first.getLocation().equals(second.getLocation()));
		});
	}
}
