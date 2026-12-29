package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeFalse;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.io.File;
import java.util.Arrays;
import java.util.TreeSet;

import javax.swing.JDialog;
import javax.swing.AbstractButton;
import javax.swing.JFrame;
import javax.swing.JTable;
import javax.swing.LookAndFeel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;

import unbbayes.controller.MainController;
import unbbayes.draw.UShape;
import unbbayes.io.NetIO;
import unbbayes.gui.util.Shortcuts;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;

/** The windows that filter and search nodes, with more than one network open (#4580). */
public class FilterWindowTest {

	private static final String ASIA = "examples/bn/net/asia.net";

	private String styleBefore;
	private LookAndFeel lookBefore;
	private UnBBayesFrame frame;

	@Before
	public void setUp() {
		assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		styleBefore = System.getProperty(WindowStyle.PROPERTY);
		lookBefore = UIManager.getLookAndFeel();
	}

	@After
	public void tearDown() throws Throwable {
		if (GraphicsEnvironment.isHeadless()) {
			return;
		}
		if (styleBefore == null) {
			System.clearProperty(WindowStyle.PROPERTY);
		} else {
			System.setProperty(WindowStyle.PROPERTY, styleBefore);
		}
		EdtTestSupport.runOnEdt(() -> {
			if (frame != null) {
				for (javax.swing.JInternalFrame each : frame.getDesktop().getAllFrames()) {
					each.dispose();
				}
				frame.dispose();
			}
		});
		EdtTestSupport.settle();
		EdtTestSupport.runOnEdt(() -> {
			FlatLaf.setGlobalExtraDefaults(null);
			UIManager.setLookAndFeel(lookBefore);
		});
	}

	private void start(String style) throws Throwable {
		System.setProperty(WindowStyle.PROPERTY, style);
		EdtTestSupport.runOnEdt(() -> {
			FlatLightLaf look = new FlatLightLaf();
			FlatLaf.setGlobalExtraDefaults(Theme.uiOverrides(look.isDark(), WindowStyle.current()));
			UIManager.setLookAndFeel(look);
			frame = new MainController().getScreen();
			frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
		});
	}

	private NetworkWindow open(String file) throws Throwable {
		NetworkWindow[] opened = new NetworkWindow[1];
		ProbabilisticNetwork network = (ProbabilisticNetwork) new NetIO().load(new File(file));
		EdtTestSupport.runOnEdt(() -> {
			opened[0] = new NetworkWindow(network);
			frame.addWindow(opened[0]);
			opened[0].setVisible(true);
			frame.validate();
		});
		EdtTestSupport.settle();
		EdtTestSupport.settle();
		return opened[0];
	}

	/** Presses the key of the filter or of the search, as the canvas hears it. */
	private static void press(NetworkWindow window, int key) {
		GraphPane canvas = window.getGraphPane();
		int menu = Shortcuts.menuKey(key).getModifiers()
				& (KeyEvent.CTRL_DOWN_MASK | KeyEvent.META_DOWN_MASK);
		for (KeyListener each : canvas.getKeyListeners()) {
			each.keyPressed(new KeyEvent(canvas, KeyEvent.KEY_PRESSED, 0, menu, key, KeyEvent.CHAR_UNDEFINED));
		}
	}

	private static <T extends Component> T find(Container in, Class<T> type, String name) {
		for (Component each : in.getComponents()) {
			if (type.isInstance(each) && (name == null || name.equals(each.getName()))) {
				return type.cast(each);
			}
			T found = each instanceof Container ? find((Container) each, type, name) : null;
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	private static JTable table(NetworkWindow window) {
		return find((Container) window.getGraphPane().getSearchPopup(), JTable.class, null);
	}

	private static int rows(NetworkWindow window) {
		return table(window).getRowCount();
	}

	/** Leaves only these nodes. */
	private static void choose(NetworkWindow window, String... names) {
		JTable table = table(window);
		table.clearSelection();
		for (int row = 0; row < table.getRowCount(); row++) {
			if (Arrays.asList(names).contains(table.getValueAt(row, 0))) {
				table.addRowSelectionInterval(row, row);
			}
		}
		for (KeyListener each : table.getKeyListeners()) {
			each.keyReleased(new KeyEvent(table, KeyEvent.KEY_RELEASED, 0, 0, KeyEvent.VK_DOWN, KeyEvent.CHAR_UNDEFINED));
		}
	}

	private static String shown(NetworkWindow window) {
		TreeSet<String> names = new TreeSet<String>();
		for (Component each : window.getGraphPane().getComponents()) {
			if (each instanceof UShape && ((UShape) each).getNode() != null && each.isVisible() && each.isEnabled()) {
				names.add(((UShape) each).getNode().getName());
			}
		}
		return String.join("", names);
	}

	private static void assertTitleNames(NetworkWindow window) {
		String name = window.getSingleEntityNetwork().getName();
		String title = ((JDialog) window.getGraphPane().getSearchPopup()).getTitle();
		assertFalse(name.trim().isEmpty());
		assertTrue(title, title.endsWith(" \u2013 " + name));
	}

	private void eachNetworkHasItsOwnFilter(String style) throws Throwable {
		start(style);
		NetworkWindow first = open(ASIA), second = open("examples/bn/net/alarm.net");
		String[] all = new String[1];
		EdtTestSupport.runOnEdt(() -> {
			all[0] = shown(second);
			assertEquals("ABDELSTX", shown(first));
			press(first, KeyEvent.VK_L);
			assertEquals(8, rows(first));
			choose(first, "A", "X");
			assertEquals("AX", shown(first));
			assertNull("only the first has a window", second.getGraphPane().getSearchPopup());
			assertEquals(Boolean.FALSE, second.getGraphPane().isFilterNodeFunctionality());
			press(second, KeyEvent.VK_L);
			assertNotSame(first.getGraphPane().getSearchPopup(), second.getGraphPane().getSearchPopup());
			assertEquals(37, rows(second));
			assertEquals(8, rows(first));
			assertTitleNames(first);
			assertTitleNames(second);
			first.getGraphPane().getSearchPopup().dispose();
		});
		EdtTestSupport.settle();
		EdtTestSupport.runOnEdt(() -> {
			assertEquals("ABDELSTX", shown(first));
			assertTrue("the second one stays", second.getGraphPane().getSearchPopup().isVisible());
			assertEquals(Boolean.TRUE, second.getGraphPane().isFilterNodeFunctionality());
			second.getGraphPane().getSearchPopup().dispose();
		});
		EdtTestSupport.settle();
		EdtTestSupport.runOnEdt(() -> assertEquals(all[0], shown(second)));
	}

	@Test
	public void eachNetworkHasItsOwnFilterInTodaysWindow() throws Throwable {
		eachNetworkHasItsOwnFilter("classic");
	}

	@Test
	public void eachNetworkHasItsOwnFilterInTheNewWindow() throws Throwable {
		eachNetworkHasItsOwnFilter("new");
	}

	@Test
	public void theFilterClosesWithItsNetwork() throws Throwable {
		start("classic");
		NetworkWindow first = open(ASIA);
		Window[] filter = new Window[1];
		EdtTestSupport.runOnEdt(() -> {
			press(first, KeyEvent.VK_L);
			filter[0] = first.getGraphPane().getSearchPopup();
			assertTrue(filter[0].isVisible());
			first.dispose();
		});
		EdtTestSupport.settle();
		assertFalse("the filter of a closed network", filter[0].isDisplayable());
		NetworkWindow next = open(ASIA);
		EdtTestSupport.runOnEdt(() -> {
			press(next, KeyEvent.VK_L);
			assertEquals(8, rows(next));
		});
	}

	/** The window of the search waits for the user, so it is closed from its own event. */
	private static int search(NetworkWindow window) {
		int[] rows = {-1};
		SwingUtilities.invokeLater(() -> {
			rows[0] = rows(window);
			window.getGraphPane().getSearchPopup().setVisible(false); // what its close button does
		});
		window.getGraphPane().new SearchNodeKeyManager().showSearchPopup();
		return rows[0];
	}

	@Test
	public void theSearchWorksInOneNetworkAfterAnother() throws Throwable {
		start("classic");
		NetworkWindow first = open(ASIA), second = open("examples/bn/net/alarm.net");
		EdtTestSupport.runOnEdt(() -> {
			assertEquals(8, search(first));
			assertEquals(37, search(second));
			assertEquals("again", 8, search(first));
		});
	}

	/** The filter of <i>Model</i> closes when <i>Beliefs</i> opens, as that of <i>Beliefs</i> does when it closes. */
	@Test
	public void theFilterOfModelClosesWithIt() throws Throwable {
		start("new");
		NetworkWindow window = open(ASIA);
		Window[] filter = new Window[1];
		EdtTestSupport.runOnEdt(() -> {
			press(window, KeyEvent.VK_L);
			choose(window, "A", "X");
			filter[0] = window.getGraphPane().getSearchPopup();
			find(window, AbstractButton.class, "seeBeliefs").doClick(0);
		});
		long deadline = System.currentTimeMillis() + 60000;
		boolean[] there = new boolean[1];
		while (!there[0]) {
			assertTrue("in time", System.currentTimeMillis() < deadline);
			EdtTestSupport.runOnEdt(() -> there[0] = window.isCompiled() && !window.isCompiling());
			Thread.sleep(5);
		}
		EdtTestSupport.settle();
		EdtTestSupport.runOnEdt(() -> {
			NetworkBeliefs beliefs = find(window, NetworkBeliefs.class, null);
			assertNotNull(beliefs);
			assertTrue(beliefs.isOpen());
			assertFalse("the window of the filter", filter[0].isDisplayable());
			assertNull(window.getGraphPane().getSearchPopup());
			assertEquals("all cards", 8, visibleCards(window, beliefs));
			window.changeToPNEditionPane();
		});
		EdtTestSupport.settle();
		EdtTestSupport.runOnEdt(() -> assertEquals("ABDELSTX", shown(window)));
	}

	private static int visibleCards(NetworkWindow window, NetworkBeliefs beliefs) {
		int cards = 0;
		for (Node each : window.getSingleEntityNetwork().getNodes()) {
			cards += beliefs.getCanvas().boxOf(each) == null ? 0 : 1;
		}
		return cards;
	}
}
