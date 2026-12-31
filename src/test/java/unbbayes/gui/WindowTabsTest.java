package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.Rectangle;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.beans.PropertyVetoException;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.ListResourceBundle;
import java.util.Map;
import java.util.ResourceBundle;
import java.util.Set;

import javax.accessibility.AccessibleRole;
import javax.swing.JInternalFrame;
import javax.swing.JLabel;
import javax.swing.JLayeredPane;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.JTextArea;
import javax.swing.LookAndFeel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.plaf.basic.BasicInternalFrameUI;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLightLaf;
import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;

/** The windows of the main window as tabs (#2982, decision D1 of {@code docs/design/core-5.md}). Needs no display. */
public class WindowTabsTest {

	private static final ResourceBundle WORDS = new unbbayes.gui.resources.GuiResources();

	private LookAndFeel before;
	private MDIDesktopPane desktop;
	private WindowTabs tabs;
	private boolean showing = true;
	private final Map<JInternalFrame, File> files = new HashMap<JInternalFrame, File>();
	private final Set<JInternalFrame> unsaved = new HashSet<JInternalFrame>();

	private interface Step {
		void run() throws Exception;
	}

	/** Runs a step on the interface thread, and then what it left for later. */
	private void step(Step step) throws Exception {
		Exception[] problem = new Exception[1];
		SwingUtilities.invokeAndWait(() -> {
			try {
				step.run();
			} catch (Exception e) {
				problem[0] = e;
			}
		});
		for (int i = 0; i < 4; i++) { // a component's events come after it, and bring an update of their own
			SwingUtilities.invokeAndWait(() -> { });
		}
		if (problem[0] != null) {
			throw problem[0];
		}
	}

	@Before
	public void setUp() throws Exception {
		before = UIManager.getLookAndFeel();
		step(() -> {
			UIManager.setLookAndFeel(new FlatLightLaf());
			desktop = new MDIDesktopPane();
			tabs = new WindowTabs(desktop, JInternalFrame::getTitle, files::get, unsaved::contains, WORDS);
			resize(800, 600);
		});
	}

	@After
	public void tearDown() throws Exception {
		step(() -> UIManager.setLookAndFeel(before));
	}

	private void resize(int width, int height) {
		tabs.setSize(width, height);
		layOut(tabs);
	}

	private static void layOut(Container c) {
		c.doLayout();
		for (Component child : c.getComponents()) {
			if (child instanceof Container && !(child instanceof JInternalFrame)) {
				layOut((Container) child);
			}
		}
	}

	private JInternalFrame open(String title) throws Exception {
		JInternalFrame frame = frame(title);
		step(() -> desktop.add(frame));
		step(() -> resize(tabs.getWidth(), tabs.getHeight()));
		return frame;
	}

	/** A frame as a module opens it, not yet on the desktop. */
	private JInternalFrame frame(String title) {
		JInternalFrame frame = new JInternalFrame(title, true, true, true, true) {
			private static final long serialVersionUID = 1L;

			@Override
			public boolean isShowing() { // Swing selects only a frame that shows, and here there is no display
				return showing && isVisible() && getParent() != null;
			}
		};
		frame.setDefaultCloseOperation(JInternalFrame.DISPOSE_ON_CLOSE);
		frame.add(new JTextArea());
		return frame;
	}

	private final JLabel page = new JLabel("page");

	private void openWithStart() throws Exception {
		step(() -> tabs.setStart(page, "Start"));
		step(() -> resize(800, 600));
	}

	private void assertStart() {
		assertTrue(tabs.isStartShown());
		assertTrue(page.isVisible());
		assertNull(desktop.getSelectedFrame());
	}

	private void assertShown(JInternalFrame frame) {
		assertFalse(tabs.isStartShown());
		assertFalse(page.isVisible());
		assertSame(frame, desktop.getSelectedFrame());
	}

	/** A page that finishes behind another tab says so on its tab and in the status line in front. */
	@Test
	public void aReadyPageHasADotUntilItsTabIsInFront() throws Exception {
		List<String> told = new ArrayList<String>();
		JInternalFrame page = open("page"), other = open("other");
		tabs.tell = (frame, sentence) -> told.add(frame.getTitle() + ": " + sentence);

		step(() -> page.putClientProperty(PageWindow.READY, "It is ready."));
		assertEquals("[other: It is ready.]", told.toString());
		assertTrue(tabNamed("page. It is ready."));
		assertEquals("It is ready.", tooltip("page. It is ready."));

		step(() -> page.setSelected(true));
		assertNull(page.getClientProperty(PageWindow.READY));
		assertTrue(tabNamed("page"));
		assertNull(tooltip("page"));

		// in front already: nothing to tell
		step(() -> page.putClientProperty(PageWindow.READY, "It is ready."));
		assertNull(page.getClientProperty(PageWindow.READY));
		assertEquals(1, told.size());
	}

	private boolean tabNamed(String name) {
		return tab(name) != null;
	}

	private String tooltip(String name) {
		return tab(name).getToolTipText();
	}

	private PartButton tab(String name) {
		for (Component part : ((Container) tabs.getComponent(0)).getComponents()) {
			if (part instanceof PartButton && name.equals(part.getAccessibleContext().getAccessibleName())) {
				return (PartButton) part;
			}
		}
		return null;
	}

	@Test
	public void theStartPageHasTheFirstTabAndNoFrameIsSelectedWhileItShows() throws Exception {
		openWithStart();
		assertStart();
		assertEquals(tabs.getHeight(), page.getHeight() + page.getParent().getY());
		JInternalFrame a = open("a"), b = open("b");
		assertShown(b);
		assertFills(b);
		step(() -> clickStart());
		assertStart();
		step(() -> a.setSelected(true)); // a plug-in shows its window
		assertShown(a);
		step(() -> clickStart());
		JInternalFrame c = open("c");
		assertShown(c);
	}

	private void clickStart() {
		for (Component part : ((Container) tabs.getComponent(0)).getComponents()) {
			if (part instanceof PartButton && "Start".equals(((PartButton) part).getText())) {
				((PartButton) part).doClick(0);
			}
		}
	}

	@Test
	public void theStartPageComesBackWithTheLastFrameAndTheKeysReachItButDoNotCloseIt() throws Exception {
		openWithStart();
		JInternalFrame a = open("a"), b = open("b");
		KeyEvent next = new KeyEvent(tabs, KeyEvent.KEY_PRESSED, 0, KeyEvent.CTRL_MASK, KeyEvent.VK_TAB, '\t');
		KeyEvent close = new KeyEvent(tabs, KeyEvent.KEY_PRESSED, 0, KeyEvent.CTRL_MASK, KeyEvent.VK_W, 'w');
		step(() -> assertTrue(tabs.isKey(next, KeyEvent.CTRL_MASK)));
		assertStart(); // after the last one
		step(() -> assertTrue(tabs.isKey(close, KeyEvent.CTRL_MASK)));
		assertStart();
		assertEquals(Arrays.asList("a", "b"), tabs.names());
		step(() -> tabs.isKey(next, KeyEvent.CTRL_MASK));
		assertShown(a);
		step(() -> a.setClosed(true));
		step(() -> b.setClosed(true));
		assertStart();
	}

	@Test
	public void aFrameThatDoesNotStayAndADialogGiveTheStartPageBack() throws Exception {
		openWithStart();
		JInternalFrame a = open("a");
		step(() -> clickStart());
		JInternalFrame short1 = new JInternalFrame("short") {
			private static final long serialVersionUID = 1L;

			@Override
			public boolean isShowing() {
				return getParent() != null;
			}
		};
		step(() -> {
			desktop.add(short1);
			desktop.remove(short1);
		});
		assertStart();
		step(() -> { // MEBN Learning has one window: a second one goes, and the open one comes to the front
			desktop.add(short1);
			desktop.remove(short1);
			a.moveToFront();
			a.setSelected(true);
		});
		assertShown(a);
		step(() -> clickStart());
		JInternalFrame dialog = new JInternalFrame("question", false, true);
		dialog.setSize(100, 100);
		dialog.setVisible(true);
		step(() -> {
			JLayeredPane.putLayer(dialog, JLayeredPane.MODAL_LAYER);
			dialog.setLayer(JLayeredPane.MODAL_LAYER);
			desktop.add((Component) dialog);
		});
		assertFalse("a question has to be seen", page.isVisible());
		step(() -> dialog.setClosed(true));
		assertStart();
	}

	@Test
	public void theThemeAndTheSizeLeaveTheStartPageAndTilingShowsTheFrames() throws Exception {
		openWithStart();
		JInternalFrame a = open("a"), b = open("b");
		step(() -> clickStart());
		step(() -> {
			UIManager.setLookAndFeel(new FlatDarkLaf());
			SwingUtilities.updateComponentTreeUI(tabs);
			resize(900, 500);
		});
		assertStart();
		assertFills(a);
		step(() -> tabs.arrange(WindowTabs.Arrangement.TILE));
		assertFalse(tabs.isStartShown());
		assertNotNull(desktop.getSelectedFrame());
		step(() -> clickStart());
		assertStart();
		assertEquals(WindowTabs.Arrangement.TILE, tabs.getArrangement());
		assertFalse(b.isMaximum());
	}

	@Test
	public void aFrameThatRefusesToLeaveKeepsTheFront() throws Exception {
		openWithStart();
		JInternalFrame a = open("a");
		a.addVetoableChangeListener(e -> {
			if (JInternalFrame.IS_SELECTED_PROPERTY.equals(e.getPropertyName())) {
				throw new PropertyVetoException("no", e);
			}
		});
		step(() -> clickStart());
		assertShown(a);
	}

	/** Neither a screen reader nor the Tab key goes to what lies below the page. */
	@Test
	public void onlyThePageIsThereForScreenReaders() throws Exception {
		openWithStart();
		open("a");
		Container sides = page.getParent();
		assertSame(desktop, sides.getAccessibleContext().getAccessibleChild(0));
		assertFalse(sides.isFocusTraversalPolicyProvider());
		step(() -> clickStart());
		assertEquals(1, sides.getAccessibleContext().getAccessibleChildrenCount());
		assertSame(page, sides.getAccessibleContext().getAccessibleChild(0));
		assertTrue(sides.isFocusTraversalPolicyProvider());
	}

	private void assertFills(JInternalFrame frame) {
		assertTrue(frame.isMaximum());
		assertEquals(new Rectangle(desktop.getSize()), frame.getBounds());
		assertNull("no title bar", ((BasicInternalFrameUI) frame.getUI()).getNorthPane());
	}

	private List<PartButton> buttons(AccessibleRole role) {
		List<PartButton> found = new ArrayList<PartButton>();
		for (Component c : ((Container) tabs.getComponent(0)).getComponents()) {
			if (c.getAccessibleContext().getAccessibleRole() == role) {
				found.add((PartButton) c);
			}
		}
		return found;
	}

	private PartButton tab(int index) {
		return buttons(AccessibleRole.PAGE_TAB).get(index);
	}

	private static KeyEvent key(int code, int modifiers) {
		return new KeyEvent(new JTextArea(), KeyEvent.KEY_PRESSED, 0, modifiers, code, KeyEvent.CHAR_UNDEFINED);
	}

	@Test
	public void eachFrameFillsTheDesktopAndHasATabInTheOrderOfOpening() throws Exception {
		JInternalFrame a = open("a.net"), b = open("b.net"), c = open("c.net");
		assertEquals(Arrays.asList("a.net", "b.net", "c.net"), tabs.names());
		step(() -> a.setSelected(true)); // getAllFrames() now starts with it
		assertSame(a, desktop.getAllFrames()[0]);
		assertEquals(Arrays.asList("a.net", "b.net", "c.net"), tabs.names());
		assertTrue(tab(0).isSelected());
		assertFalse(tab(2).isSelected());
		for (JInternalFrame frame : Arrays.asList(a, b, c)) {
			assertFills(frame);
		}
	}

	@Test
	public void framesAddedInOneEventGetTabsInTheOrderOfAddingWhicheverIsInFront() throws Exception {
		JInternalFrame original = frame("original"), learned = frame("learned");
		step(() -> {
			desktop.add(original);
			desktop.add(learned);
			original.moveToFront();
			original.setSelected(true);
		});
		assertEquals(Arrays.asList("original", "learned"), tabs.names());
	}

	@Test
	public void aFrameThatDoesNotStayGetsNoTab() throws Exception {
		open("a.net");
		JInternalFrame quick = new JInternalFrame("quick");
		step(() -> {
			desktop.add(quick);
			desktop.remove(quick);
		});
		assertEquals(Arrays.asList("a.net"), tabs.names());
	}

	@Test
	public void aFrameRemovedWithoutBeingClosedLosesItsTabAndAnotherOneShows() throws Exception {
		JInternalFrame a = open("a.net"), b = open("b.net");
		step(() -> desktop.remove(b));
		assertEquals(Arrays.asList("a.net"), tabs.names());
		assertSame(a, desktop.getSelectedFrame());
		assertTrue(tab(0).isSelected());
	}

	@Test
	public void aHiddenFrameLosesItsTabUntilItShowsAgain() throws Exception {
		open("a.net");
		JInternalFrame b = open("b.net");
		step(() -> b.setVisible(false));
		assertEquals(Arrays.asList("a.net"), tabs.names());
		step(() -> b.setVisible(true));
		assertEquals(Arrays.asList("a.net", "b.net"), tabs.names());
	}

	@Test
	public void aDialogInsideTheDesktopStaysADialog() throws Exception {
		JInternalFrame a = open("a.net"), b = open("b.net");
		JInternalFrame dialog = new JInternalFrame("Question") {
			private static final long serialVersionUID = 1L;

			@Override
			public boolean isShowing() {
				return isVisible() && getParent() != null;
			}
		};
		step(() -> {
			desktop.add(dialog);
			desktop.setLayer(dialog, JLayeredPane.MODAL_LAYER);
			dialog.setBounds(10, 20, 100, 50);
			dialog.setSelected(true);
		});
		assertSame("the question keeps the selection", dialog, desktop.getSelectedFrame());
		assertTrue("the tab below it still looks shown", tab(1).isSelected());
		step(() -> assertTrue(tabs.isKey(key(KeyEvent.VK_W, KeyEvent.META_MASK), KeyEvent.META_MASK)));
		step(() -> assertTrue(tabs.isKey(key(KeyEvent.VK_TAB, KeyEvent.CTRL_MASK), KeyEvent.META_MASK)));
		step(() -> tab(0).doClick());
		step(() -> buttons(AccessibleRole.PUSH_BUTTON).get(1).doClick());
		assertSame(dialog, desktop.getSelectedFrame());
		assertTrue(tab(1).isSelected());
		assertFalse(a.isClosed() || b.isClosed());
		assertEquals(Arrays.asList("a.net", "b.net"), tabs.names());
		assertEquals(new Rectangle(10, 20, 100, 50), dialog.getBounds());
		assertNotNull(((BasicInternalFrameUI) dialog.getUI()).getNorthPane());
		step(() -> dialog.dispose());
		assertSame("after the answer, the window below it is selected again", b, desktop.getSelectedFrame());
		step(() -> assertTrue(tabs.isKey(key(KeyEvent.VK_W, KeyEvent.META_MASK), KeyEvent.META_MASK)));
		assertTrue(b.isClosed());
	}

	@Test
	public void theFrameFillsTheDesktopAgainAfterAPluginMovesRestoresOrMinimizesIt() throws Exception {
		JInternalFrame a = open("a.net");
		step(() -> a.setBounds(30, 40, 200, 100));
		assertFills(a);
		step(() -> a.setMaximum(false));
		assertFills(a);
		step(() -> a.setIcon(true));
		assertFalse(a.isIcon());
		assertFills(a);
		assertEquals(Arrays.asList("a.net"), tabs.names());
	}

	@Test
	public void theFramesFollowTheWindowsSizeAndAChangeOfTheme() throws Exception {
		JInternalFrame a = open("a.net"), b = open("b.net");
		step(() -> resize(500, 300));
		assertFills(a);
		assertFills(b);
		step(() -> {
			UIManager.setLookAndFeel(new FlatDarkLaf());
			SwingUtilities.updateComponentTreeUI(tabs);
			layOut(tabs);
		});
		assertFills(a);
		assertFills(b);
	}

	@Test
	public void aClickShowsTheFrame() throws Exception {
		JInternalFrame a = open("a.net"), b = open("b.net");
		step(() -> tab(0).doClick());
		assertSame(a, desktop.getSelectedFrame());
		step(() -> tab(0).doClick()); // again: it stays on
		assertTrue(tab(0).isSelected());
		assertSame(a, desktop.getSelectedFrame());
		assertFalse(b.isSelected());
	}

	@Test
	public void aTabClosesByTheFramesOwnActionWhichCanRefuse() throws Exception {
		open("a.net");
		JInternalFrame b = open("b.net");
		boolean[] refuse = { true };
		b.addVetoableChangeListener(e -> {
			if (refuse[0] && JInternalFrame.IS_CLOSED_PROPERTY.equals(e.getPropertyName())) {
				throw new PropertyVetoException("no", e);
			}
		});
		step(() -> buttons(AccessibleRole.PUSH_BUTTON).get(1).doClick());
		assertEquals(Arrays.asList("a.net", "b.net"), tabs.names());
		refuse[0] = false;
		step(() -> buttons(AccessibleRole.PUSH_BUTTON).get(1).doClick());
		assertEquals(Arrays.asList("a.net"), tabs.names());
		assertTrue(b.isClosed());
	}

	@Test
	public void aFrameThatCannotCloseHasNoCross() throws Exception {
		JInternalFrame a = open("a.net");
		assertTrue(buttons(AccessibleRole.PUSH_BUTTON).get(0).isVisible());
		step(() -> a.setClosable(false));
		step(() -> resize(800, 600));
		assertFalse(buttons(AccessibleRole.PUSH_BUTTON).get(0).isVisible());
		step(() -> assertTrue(tabs.isKey(key(KeyEvent.VK_W, KeyEvent.META_MASK), KeyEvent.META_MASK)));
		assertFalse(a.isClosed());
	}

	@Test
	public void theKeysCloseTheTabAndGoToTheNextOne() throws Exception {
		JInternalFrame a = open("a.net"), b = open("b.net"), c = open("c.net");
		step(() -> assertTrue(tabs.isKey(key(KeyEvent.VK_TAB, KeyEvent.CTRL_MASK), KeyEvent.META_MASK)));
		assertSame("after the last comes the first", a, desktop.getSelectedFrame());
		step(() -> assertTrue(
				tabs.isKey(key(KeyEvent.VK_TAB, KeyEvent.CTRL_MASK | KeyEvent.SHIFT_MASK), KeyEvent.META_MASK)));
		assertSame(c, desktop.getSelectedFrame());
		step(() -> assertTrue(tabs.isKey(key(KeyEvent.VK_W, KeyEvent.META_MASK), KeyEvent.META_MASK)));
		assertTrue(c.isClosed());
		assertEquals(Arrays.asList("a.net", "b.net"), tabs.names());
		assertFalse("Tab alone is for the window", tabs.isKey(key(KeyEvent.VK_TAB, 0), KeyEvent.META_MASK));
		assertFalse("Ctrl+W on a Mac", tabs.isKey(key(KeyEvent.VK_W, KeyEvent.CTRL_MASK), KeyEvent.META_MASK));
		assertFalse(b.isClosed());
	}

	@Test
	public void aDotAndItsNameSayThatThereAreUnsavedChanges() throws Exception {
		JInternalFrame a = open("a.net");
		assertNull(tab(0).getIcon());
		unsaved.add(a);
		step(() -> a.setTitle("a2.net")); // any change of the frame checks again, a moment later
		for (int i = 0; i < 100 && tab(0).getIcon() == null; i++) {
			Thread.sleep(50);
		}
		step(() -> {
			assertNotNull(tab(0).getIcon());
			assertEquals("a2.net", tab(0).getText());
			assertEquals("a2.net, unsaved changes", tab(0).getAccessibleContext().getAccessibleName());
		});
	}

	@Test
	public void tabsThatDoNotFitGoIntoTheMenuAndTheShownOneStays() throws Exception {
		for (int i = 1; i <= 8; i++) {
			open("network-" + i + ".net");
		}
		step(() -> resize(400, 300));
		assertTrue("the shown one is the last", tab(7).isVisible());
		assertTrue(tab(0).isVisible());
		assertFalse(tab(6).isVisible());
		JPopupMenu[] menu = new JPopupMenu[1];
		step(() -> menu[0] = tabs.menu());
		int shown = 0;
		for (PartButton tab : buttons(AccessibleRole.PAGE_TAB)) {
			shown += tab.isVisible() ? 1 : 0;
		}
		assertEquals(8 - shown, menu[0].getComponentCount());
		JMenuItem last = (JMenuItem) menu[0].getComponent(menu[0].getComponentCount() - 1);
		assertEquals("network-7.net", last.getText());
		step(last::doClick);
		step(() -> resize(400, 300));
		assertTrue(tab(6).isVisible());
		assertTrue(tab(6).isSelected());
		assertFalse(tab(7).isVisible());
	}

	@Test
	public void aFrameThatCannotBeSelectedDoesNotKeepTheTabsBusy() throws Exception {
		showing = false;
		int[] asked = new int[1];
		tabs = null;
		step(() -> {
			desktop = new MDIDesktopPane();
			tabs = new WindowTabs(desktop, frame -> {
				asked[0]++;
				return frame.getTitle();
			}, files::get, unsaved::contains, WORDS);
			resize(800, 600);
		});
		open("a.net");
		int before = asked[0];
		for (int i = 0; i < 20; i++) {
			step(() -> { });
		}
		assertEquals("no update without a change", before, asked[0]);
	}

	@Test
	public void aLongNameIsCutAndTheTooltipHasAllOfIt() throws Exception {
		String name = "a-very-long-name-for-a-network-that-nobody-can-read-version-2.net";
		open(name);
		assertEquals("cut in the middle, because versions differ at the end", 40, tab(0).getText().length());
		assertTrue(tab(0).getText(), tab(0).getText().matches("a-very-long-name.*\u2026.*version-2\\.net"));
		assertEquals(name, tab(0).getToolTipText());
		assertEquals(name, tab(0).getAccessibleContext().getAccessibleName());
	}

	private JInternalFrame open(String title, String file) throws Exception {
		JInternalFrame frame = open(title);
		files.put(frame, file == null ? null : new File(file));
		step(() -> frame.setTitle(title + " ")); // the files are read with the next change
		step(() -> frame.setTitle(title));
		return frame;
	}

	private void arrange(WindowTabs.Arrangement arrangement) throws Exception {
		step(() -> tabs.arrange(arrangement));
	}

	/** @return the title that stands on the desktop above a tile's frame, or null */
	private Container tileTitle(JInternalFrame frame) {
		for (Component c : desktop.getComponents()) {
			if (!(c instanceof JInternalFrame) && c.getX() == frame.getX() && c.getY() + c.getHeight() == frame.getY()) {
				return (Container) c;
			}
		}
		return null;
	}

	/** @return a frame with the title above it */
	private Rectangle tile(JInternalFrame frame) {
		assertEquals(tileTitle(frame).getWidth(), frame.getWidth());
		return frame.getBounds().union(tileTitle(frame).getBounds());
	}

	private void clickTitle(JInternalFrame frame, int times) {
		Component title = tileTitle(frame);
		for (int id : new int[] { MouseEvent.MOUSE_PRESSED, MouseEvent.MOUSE_RELEASED, MouseEvent.MOUSE_CLICKED }) {
			title.dispatchEvent(new MouseEvent(title, id, 0, MouseEvent.BUTTON1_MASK, 5, 5, times, false, MouseEvent.BUTTON1));
		}
	}

	private static Component titleBar(JInternalFrame frame) {
		return ((BasicInternalFrameUI) frame.getUI()).getNorthPane();
	}

	@Test
	public void aTilesTitleHasItsNameAndCrossAndTheFramesContentIsLeftAlone() throws Exception {
		JInternalFrame a = open("a.net"), b = open("b.net");
		arrange(WindowTabs.Arrangement.TILE);
		JLabel name = (JLabel) tileTitle(a).getComponent(0);
		assertEquals("a.net", name.getText());
		assertTrue(name.getWidth() > name.getPreferredSize().width && name.getHeight() > 0);
		assertFalse("bold only for the selected one", name.getFont().isBold());
		assertTrue(((JLabel) tileTitle(b).getComponent(0)).getFont().isBold());
		for (WindowTabs.Arrangement each : new WindowTabs.Arrangement[] { WindowTabs.Arrangement.TILE,
				WindowTabs.Arrangement.CASCADE, WindowTabs.Arrangement.TABS }) {
			arrange(each);
			assertEquals("nothing is added to it", 1, a.getContentPane().getComponentCount());
		}
		assertEquals("the titles go away", 2, desktop.getComponentCount());
		arrange(WindowTabs.Arrangement.TILE);
		PartButton cross = (PartButton) tileTitle(a).getComponent(1);
		assertEquals("Close a.net", cross.getAccessibleContext().getAccessibleName());
		step(cross::doClick);
		assertTrue(a.isClosed());
		assertEquals("its title goes too", 1, desktop.getComponentCount());
	}

	@Test
	public void tilesStandInTheOrderOfTheTabsAndFillTheDesktop() throws Exception {
		List<JInternalFrame> all = new ArrayList<JInternalFrame>(Arrays.asList(open("a.net"), open("b.net")));
		step(() -> resize(3 * UIScale.scale(480), 600));
		step(() -> all.get(0).setSelected(true));
		arrange(WindowTabs.Arrangement.TILE);
		int width = desktop.getWidth(), height = desktop.getHeight();
		assertTrue("wide enough for three", width >= 3 * UIScale.scale(480));
		assertEquals(new Rectangle(0, 0, width / 2, height), tile(all.get(0)));
		assertEquals(new Rectangle(width / 2, 0, width - width / 2, height), tile(all.get(1)));
		assertFalse(all.get(0).isMaximum());
		assertSame("the shown one stays selected", all.get(0), desktop.getSelectedFrame());
		all.add(open("c.net"));
		assertEquals("one that opens gets a tile", new Rectangle(0, 0, width / 3, height), tile(all.get(0)));
		all.add(open("d.net"));
		all.add(open("e.net"));
		int area = 0;
		for (JInternalFrame one : all) {
			area += tile(one).width * tile(one).height;
			for (JInternalFrame other : all) {
				assertTrue(one == other || !tile(one).intersects(tile(other)));
			}
		}
		assertEquals("no gap", width * height, area);
		step(() -> all.get(1).setBounds(3, 3, 50, 50));
		step(() -> all.get(2).setMaximum(true));
		step(() -> all.get(3).setIcon(true));
		assertFalse(all.get(2).isMaximum() || all.get(3).isIcon());
		assertFalse(all.get(1).getBounds().intersects(all.get(0).getBounds()));
		assertEquals(WindowTabs.Arrangement.TILE, tabs.getArrangement());
	}

	/** 1280 px would give each of three 426 px, too few for the buttons above a network. */
	@Test
	public void threeTilesThatWouldBeTooNarrowMakeAGridAndNeverOneColumn() throws Exception {
		JInternalFrame a = open("a.net"), b = open("b.net"), c = open("c.net");
		arrange(WindowTabs.Arrangement.TILE);
		int narrowest = UIScale.scale(480);
		for (int width : new int[] { 3 * narrowest - 1, narrowest }) {
			step(() -> resize(width, 600));
			int height = desktop.getHeight();
			assertEquals(new Rectangle(0, 0, width / 2, height / 2), tile(a));
			assertEquals(new Rectangle(width / 2, 0, width - width / 2, height / 2), tile(b));
			assertEquals(new Rectangle(0, height / 2, width, height - height / 2), tile(c));
		}
		step(() -> resize(3 * narrowest, 600));
		assertEquals(new Rectangle(0, 0, narrowest, desktop.getHeight()), tile(a));
	}

	@Test
	public void tilesFromTopToBottomStandBelowEachOtherAndFourMakeTheSameGrid() throws Exception {
		JInternalFrame a = open("a.net"), b = open("b.net"), c = open("c.net");
		arrange(WindowTabs.Arrangement.TILE_DOWN);
		int width = desktop.getWidth(), height = desktop.getHeight();
		assertEquals(new Rectangle(0, 0, width, height / 3), tile(a));
		assertEquals(new Rectangle(0, height / 3, width, height * 2 / 3 - height / 3), tile(b));
		assertEquals(new Rectangle(0, height * 2 / 3, width, height - height * 2 / 3), tile(c));
		JInternalFrame d = open("d.net");
		Rectangle first = tile(a), last = tile(d);
		assertEquals(new Rectangle(0, 0, width / 2, height / 2), first);
		arrange(WindowTabs.Arrangement.TILE);
		assertEquals(first, tile(a));
		assertEquals(last, tile(d));
		arrange(WindowTabs.Arrangement.TABS);
		assertEquals("the titles go away", 4, desktop.getComponentCount());
	}

	@Test
	public void tilingIsOfferedOnlyWithTwoWindows() throws Exception {
		List<Object> told = new ArrayList<Object>();
		tabs.addPropertyChangeListener(WindowTabs.CAN_TILE_PROPERTY, e -> told.add(e.getNewValue()));
		open("a.net");
		assertFalse(tabs.canTile());
		JInternalFrame b = open("b.net");
		assertTrue(tabs.canTile());
		open("c.net");
		step(b::doDefaultCloseAction);
		assertTrue(tabs.canTile());
		step(() -> desktop.getAllFrames()[0].doDefaultCloseAction());
		assertFalse(tabs.canTile());
		assertEquals(Arrays.<Object>asList(true, false), told);
	}

	@Test
	public void aTilesTitleSelectsItAndADoubleClickGoesBackToTheTabs() throws Exception {
		JInternalFrame a = open("a.net"), b = open("b.net");
		arrange(WindowTabs.Arrangement.TILE);
		step(() -> clickTitle(a, 1));
		assertSame(a, desktop.getSelectedFrame());
		assertEquals(WindowTabs.Arrangement.TILE, tabs.getArrangement());
		step(() -> clickTitle(a, 2));
		assertEquals(WindowTabs.Arrangement.TABS, tabs.getArrangement());
		assertSame(a, desktop.getSelectedFrame());
		assertFills(a);
		assertFills(b);
	}

	@Test
	public void theLastTileFillsTheDesktopAgain() throws Exception {
		JInternalFrame a = open("a.net"), b = open("b.net");
		arrange(WindowTabs.Arrangement.TILE);
		step(() -> assertTrue(tabs.isKey(key(KeyEvent.VK_W, KeyEvent.META_MASK), KeyEvent.META_MASK)));
		assertTrue(b.isClosed());
		assertFills(a);
		assertEquals(WindowTabs.Arrangement.TABS, tabs.getArrangement());
		arrange(WindowTabs.Arrangement.TILE);
		assertEquals("one window has nothing beside it", WindowTabs.Arrangement.TABS, tabs.getArrangement());
	}

	@Test
	public void aCascadeHasTheThemesTitleBarsAndTheUserMovesItsWindows() throws Exception {
		JInternalFrame a = open("a.net"), b = open("b.net");
		arrange(WindowTabs.Arrangement.TILE);
		arrange(WindowTabs.Arrangement.CASCADE);
		for (JInternalFrame frame : Arrays.asList(a, b)) {
			assertNotNull(titleBar(frame));
			assertFalse(frame.isMaximum());
			assertTrue("a border to resize it", frame.getInsets().left > 0);
			assertTrue(new Rectangle(desktop.getSize()).contains(frame.getBounds()));
		}
		assertTrue("the one in front is lower", b.getY() > a.getY());
		step(() -> a.setBounds(40, 50, 300, 200));
		assertEquals(new Rectangle(40, 50, 300, 200), a.getBounds());
		step(() -> a.setLocation(5000, 5000));
		assertTrue("its title bar stays inside", a.getX() < desktop.getWidth() && a.getY() < desktop.getHeight());
		step(() -> b.setMaximum(true));
		assertEquals("maximising one is the way back", WindowTabs.Arrangement.TABS, tabs.getArrangement());
		assertSame(b, desktop.getSelectedFrame());
		assertFills(a);
		assertFills(b);
	}

	@Test
	public void aMinimizedWindowOfACascadeComesBackWithItsTab() throws Exception {
		JInternalFrame a = open("a.net");
		open("b.net");
		arrange(WindowTabs.Arrangement.CASCADE);
		step(() -> a.setIcon(true));
		assertTrue(a.isIcon());
		assertEquals(Arrays.asList("a.net", "b.net"), tabs.names());
		step(() -> tab(0).doClick());
		assertFalse(a.isIcon());
		assertSame(a, desktop.getSelectedFrame());
	}

	@Test
	public void theArrangementStaysWhenTheThemeOrTheSizeChanges() throws Exception {
		JInternalFrame a = open("a.net"), b = open("b.net");
		arrange(WindowTabs.Arrangement.TILE);
		step(() -> {
			UIManager.setLookAndFeel(new FlatDarkLaf());
			SwingUtilities.updateComponentTreeUI(tabs);
			resize(600, 400);
		});
		assertEquals(desktop.getWidth(), a.getWidth() + b.getWidth());
		assertNull(titleBar(b));
		assertNotNull(tileTitle(b));
		assertEquals("the title has the new theme's colour", CanvasPalette.current().text(),
				tileTitle(b).getComponent(0).getForeground());
		arrange(WindowTabs.Arrangement.CASCADE);
		step(() -> {
			UIManager.setLookAndFeel(new FlatLightLaf());
			SwingUtilities.updateComponentTreeUI(tabs);
			resize(500, 300);
		});
		assertNotNull(titleBar(b));
		assertEquals(WindowTabs.Arrangement.CASCADE, tabs.getArrangement());
		arrange(WindowTabs.Arrangement.TABS);
		assertFills(a);
		assertFills(b);
	}

	@Test
	public void aDialogInsideTheDesktopIsNoTile() throws Exception {
		open("a.net");
		open("b.net");
		JInternalFrame dialog = new JInternalFrame("Question");
		step(() -> {
			desktop.add(dialog);
			desktop.setLayer(dialog, JLayeredPane.MODAL_LAYER);
			dialog.setBounds(10, 20, 100, 50);
		});
		arrange(WindowTabs.Arrangement.TILE);
		arrange(WindowTabs.Arrangement.CASCADE);
		assertEquals(new Rectangle(10, 20, 100, 50), dialog.getBounds());
	}

	@Test
	public void theFolderTellsFilesWithTheSameNameApart() throws Exception {
		open("asia.net", "/home/me/examples/asia.net");
		open("fire.net", "/home/me/examples/fire.net");
		assertEquals(Arrays.asList("asia.net", "fire.net"), tabs.names());
		JInternalFrame second = open("asia.net", "/home/me/Downloads/asia.net");
		assertEquals(Arrays.asList("asia.net \u2014 examples", "fire.net", "asia.net \u2014 Downloads"), tabs.names());
		assertEquals("asia.net \u2014 examples", tab(0).getText());
		step(() -> second.dispose());
		assertEquals(Arrays.asList("asia.net", "fire.net"), tabs.names());
	}

	@Test
	public void foldersWithTheSameNameShowTheOneAboveAndTheSameFileTwiceShowsNone() throws Exception {
		String dash = "asia.net \u2014 ", slash = File.separator;
		open("asia.net", "/one/net/asia.net");
		open("asia.net", "/two/net/asia.net");
		open("asia.net", null);
		assertEquals(Arrays.asList(dash + "one" + slash + "net", dash + "two" + slash + "net", "asia.net"), tabs.names());
		JInternalFrame a = open("b.net", "/one/b.net");
		open("b.net", "/one/b.net");
		assertEquals(Arrays.asList("b.net", "b.net"), tabs.names().subList(3, 5));
		assertFalse(a.isClosed());
	}

	@Test
	public void theWordsAreInBothLanguages() {
		ListResourceBundle portuguese = new unbbayes.gui.resources.GuiResources_pt();
		for (String key : Arrays.asList("windowTabs", "windowTabNoName", "windowTabUnsaved", "windowTabClose",
				"windowTileItem", "windowTileDownItem", "windowTileNeedsTwo", "windowTabsItem")) {
			assertFalse(key, WORDS.getString(key).equals(portuguese.getString(key)));
		}
	}
}
