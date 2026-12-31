package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import javax.swing.JButton;
import javax.swing.JTable;
import javax.swing.JTextField;
import java.util.List;
import java.util.ArrayList;
import java.awt.KeyboardFocusManager;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.awt.event.ContainerListener;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import com.formdev.flatlaf.util.UIScale;
import java.util.prefs.Preferences;
import unbbayes.draw.NodeStyle;
import java.awt.geom.Point2D;
import java.awt.Rectangle;
import java.awt.Point;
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

	/** Ends a test that waits for a window (#5119). */
	@org.junit.Rule
	public final WindowTimeLimit windowLimit = new WindowTimeLimit();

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
		KeysLine.preferences = Preferences.userRoot().node("unbbayes-test-main-window");
	}

	@After
	public void close() throws Throwable {
		if (KeysLine.preferences != null) {
			KeysLine.preferences.removeNode();
			KeysLine.preferences = null;
		}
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

	private static void click(Component on, int id, Point at) {
		on.dispatchEvent(new MouseEvent(on, id, System.currentTimeMillis(),
				id == MouseEvent.MOUSE_PRESSED ? InputEvent.BUTTON1_DOWN_MASK : 0, at.x, at.y, 1, false, MouseEvent.BUTTON1));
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
		focus(second.getGraphPane());
		roundBothWays(second.getGraphPane(), "the table is closed");
		EdtTestSupport.runOnEdt(() -> {
			second.getGraphPane().showNode(second.getSingleEntityNetwork().getNode("A"));
		});
		EdtTestSupport.settle();
		EdtTestSupport.runOnEdt(() -> assertTrue(second.openTable(second.getSingleEntityNetwork().getNode("A"))));
		EdtTestSupport.settle();
		JTable[] table = new JTable[1];
		EdtTestSupport.runOnEdt(() -> {
			JComponent[] parts = frame.keyParts();
			assertEquals("tool bar, tabs, list, canvas, table, panel", 6, parts.length);
			table[0] = (JTable) focusOwner();
			assertTrue(SwingUtilities.isDescendingFrom(table[0], parts[4]));
		});
		roundBothWays(table[0], "from a cell");
		EdtTestSupport.runOnEdt(() -> {
			assertTrue(table[0].editCellAt(0, 1));
			((JTextField) table[0].getEditorComponent()).setText("0.2");
			table[0].getEditorComponent().requestFocusInWindow();
		});
		EdtTestSupport.settle();
		press(0);
		EdtTestSupport.runOnEdt(() -> {
			assertFalse("the number that was typed counts", table[0].isEditing());
			assertEquals("0.2", String.valueOf(table[0].getValueAt(0, 1)));
			assertFalse("and the focus went on", SwingUtilities.isDescendingFrom(focusOwner(), table[0]));
		});
		focus(table[0]);
		EdtTestSupport.runOnEdt(() -> {
			assertTrue(table[0].editCellAt(0, 1));
			((JTextField) table[0].getEditorComponent()).setText("abc");
			table[0].getEditorComponent().requestFocusInWindow();
		});
		EdtTestSupport.settle();
		press(0);
		EdtTestSupport.runOnEdt(() -> {
			assertEquals("0.2", String.valueOf(table[0].getValueAt(0, 1)));
			assertTrue("a refused value keeps the focus", SwingUtilities.isDescendingFrom(focusOwner(), table[0]));
		});
		EdtTestSupport.runOnEdt(() -> ((AbstractButton) named(second, "seeBeliefs")).doClick(0));
		boolean[] shown = new boolean[1];
		for (long end = System.currentTimeMillis() + 60000; !shown[0] && System.currentTimeMillis() < end; Thread.sleep(20)) {
			EdtTestSupport.runOnEdt(() -> shown[0] = !second.isCompiling() && second.getBeliefs().isOpen()
					&& !second.getBeliefs().getUpdates().isRunning());
		}
		assertTrue("Beliefs opened", shown[0]);
		EdtTestSupport.settle();
		EdtTestSupport.runOnEdt(() -> assertEquals("tool bar, tabs, list, cards, panel", 5, frame.keyParts().length));
		focus(second.getBeliefs().getCanvas());
		roundBothWays(second.getBeliefs().getCanvas(), "the cards");
		// F6 brought the focus to the cards last, so the keys are listed under them. A click on a state counts, the canvas keeps
		// its height, and a second click at the same place takes the observation back
		BeliefCanvas cards = second.getBeliefs().getCanvas();
		KeysLine line = (KeysLine) named(second.getBeliefs(), "keysLine");
		Point at = new Point();
		int[] height = new int[1];
		EdtTestSupport.runOnEdt(() -> {
			assertTrue(line.isShowing() && line.isListing());
			Rectangle box = cards.boxOf(second.getSingleEntityNetwork().getNode("D"));
			Point2D place = cards.toView(new Point2D.Double(box.x + 30, box.y + NodeStyle.HEADER_HEIGHT + 1.5 * NodeStyle.STATE_ROW_HEIGHT));
			at.setLocation(place);
			height[0] = cards.getHeight();
		});
		for (int expected : new int[] {1, 0}) {
			EdtTestSupport.runOnEdt(() -> {
				click(cards, MouseEvent.MOUSE_PRESSED, at);
				click(cards, MouseEvent.MOUSE_RELEASED, at);
			});
			for (int waited = 0; waited < 100 && second.getBeliefs().getUpdates().isRunning(); waited++) {
				Thread.sleep(50);
			}
			EdtTestSupport.settle();
			EdtTestSupport.runOnEdt(() -> {
				assertFalse("the mouse is in use", line.isListing());
				assertEquals(height[0], cards.getHeight());
				assertEquals(expected, second.getBeliefs().getUpdates().getObservations().size());
			});
		}
	}

	private static Component focusOwner() {
		return KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
	}

	private static void focus(Component c) throws Throwable {
		EdtTestSupport.runOnEdt(() -> c.requestFocusInWindow());
		EdtTestSupport.settle();
		EdtTestSupport.runOnEdt(() -> assertSame(c, focusOwner()));
	}

	/** Presses F6, with Shift or without, as the keyboard does: to what has the focus. */
	private static void press(int modifiers) throws Throwable {
		EdtTestSupport.runOnEdt(() -> focusOwner().dispatchEvent(new KeyEvent(focusOwner(), KeyEvent.KEY_PRESSED,
				System.currentTimeMillis(), modifiers, KeyEvent.VK_F6, KeyEvent.CHAR_UNDEFINED)));
		EdtTestSupport.settle();
	}

	/** From this component, F6 goes through every part that can have the focus and comes back; Shift+F6 goes the other way. */
	private void roundBothWays(Component start, String when) throws Throwable {
		for (int modifiers : new int[] {0, InputEvent.SHIFT_DOWN_MASK}) {
			focus(start);
			List<Integer> seen = new ArrayList<Integer>();
			int parts = partOf(start);
			for (int presses = 0; presses < 10; presses++) {
				press(modifiers);
				int[] at = new int[1];
				EdtTestSupport.runOnEdt(() -> at[0] = partOf(focusOwner()));
				seen.add(at[0]);
				if (at[0] == parts) {
					break;
				}
			}
			int[] count = new int[1];
			EdtTestSupport.runOnEdt(() -> {
				for (JComponent part : frame.keyParts()) {
					count[0] += part.isShowing() && PartKeys.firstControl(part) != null ? 1 : 0;
				}
			});
			List<Integer> expected = new ArrayList<Integer>();
			JComponent[] all = frame.keyParts();
			for (int i = 1; expected.size() < count[0]; i++) {
				int at = Math.floorMod(parts + (modifiers == 0 ? i : -i), all.length);
				if (all[at].isShowing()) {
					expected.add(at);
				}
			}
			assertEquals(when + (modifiers == 0 ? ", F6" : ", Shift+F6"), expected, seen);
		}
	}

	private int partOf(Component c) {
		JComponent[] parts = frame.keyParts();
		for (int i = 0; i < parts.length; i++) {
			if (SwingUtilities.isDescendingFrom(c, parts[i])) {
				return i;
			}
		}
		return -1;
	}

	/** As the MEBN editor: keys of its own, with parts that the main window doesn't know, one of them taken out. */
	@Test
	public void anEditorsOwnPartsStandBetweenTheToolBarAndTheTabs() throws Throwable {
		open("new");
		JButton[] buttons = {new JButton("header"), new JButton("canvas"), new JButton("table"), new JButton("panel")};
		EdtTestSupport.runOnEdt(() -> {
			JPanel editor = new JPanel();
			JComponent[] parts = new JComponent[buttons.length];
			for (int i = 0; i < parts.length; i++) {
				parts[i] = new JPanel();
				parts[i].add(buttons[i]);
				if (i != 2) { // the closed table
					editor.add(parts[i]);
				}
			}
			PartKeys.install(editor, parts);
			JInternalFrame window = new JInternalFrame("editor", true, true);
			window.add(editor);
			frame.addWindow(window);
			window.setVisible(true);
			frame.setSize(1200, 800);
			frame.setVisible(true);
		});
		EdtTestSupport.settle();
		EdtTestSupport.runOnEdt(() -> assertEquals("tool bar, tabs, and the editor's four", 6, frame.keyParts().length));
		focus(buttons[0]);
		roundBothWays(buttons[0], "an editor's own parts");
	}

	@Test
	public void belowEightHundredTheToolBarHasPicturesOnlyAndTheWindowStopsAtTheSmallestOne() throws Throwable {
		open("new");
		int[] wide = new int[1];
		EdtTestSupport.runOnEdt(() -> {
			frame.setSize(1200, 700);
			frame.setVisible(true);
		});
		EdtTestSupport.settle();
		EdtTestSupport.runOnEdt(() -> {
			assertEquals(UIScale.scale(new Dimension(640, 400)), frame.getMinimumSize());
			assertEquals("never more than the screen has free", new Dimension(600, 400),
					UnBBayesFrame.smallestSize(new Dimension(960, 600), new Dimension(600, 400)));
			wide[0] = wordsShown(frame.keyParts()[0]);
			assertTrue(wide[0] > 0);
			frame.setSize(780, 700);
		});
		EdtTestSupport.settle();
		EdtTestSupport.runOnEdt(() -> assertEquals(0, wordsShown(frame.keyParts()[0])));
	}

	private static int wordsShown(Container bar) {
		int shown = 0;
		for (Component tool : bar.getComponents()) {
			if (tool instanceof WordTool && ((WordTool) tool).isWordShown()) {
				shown++;
			}
		}
		return shown;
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
