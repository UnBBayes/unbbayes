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
import java.beans.PropertyVetoException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.ListResourceBundle;
import java.util.ResourceBundle;
import java.util.Set;

import javax.accessibility.AccessibleRole;
import javax.swing.JInternalFrame;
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

/** The windows of the main window as tabs (#2982, decision D1 of {@code docs/design/core-5.md}). Needs no display. */
public class WindowTabsTest {

	private static final ResourceBundle WORDS = new unbbayes.gui.resources.GuiResources();

	private LookAndFeel before;
	private MDIDesktopPane desktop;
	private WindowTabs tabs;
	private boolean showing = true;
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
			tabs = new WindowTabs(desktop, JInternalFrame::getTitle, unsaved::contains, WORDS);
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
		JInternalFrame frame = new JInternalFrame(title, true, true, true, true) {
			private static final long serialVersionUID = 1L;

			@Override
			public boolean isShowing() { // Swing selects only a frame that shows, and here there is no display
				return showing && isVisible() && getParent() != null;
			}
		};
		frame.setDefaultCloseOperation(JInternalFrame.DISPOSE_ON_CLOSE);
		frame.add(new JTextArea());
		step(() -> desktop.add(frame));
		step(() -> resize(tabs.getWidth(), tabs.getHeight()));
		return frame;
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
			}, unsaved::contains, WORDS);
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

	@Test
	public void theWordsAreInBothLanguages() {
		ListResourceBundle portuguese = new unbbayes.gui.resources.GuiResources_pt();
		for (String key : Arrays.asList("windowTabs", "windowTabNoName", "windowTabUnsaved", "windowTabClose")) {
			assertFalse(key, WORDS.getString(key).equals(portuguese.getString(key)));
		}
	}
}
