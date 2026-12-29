package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;

import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.MenuElement;
import javax.swing.MenuSelectionManager;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import unbbayes.draw.UShape;
import unbbayes.draw.UShapeLine;
import unbbayes.gui.resources.GuiResources;

/** The right-click menus of a node and of an arc in the window of Core 5.0 (#2986). */
public class GroupedRightClickMenusTest {

	private static final ResourceBundle WORDS = UShape.resource;

	private String style;

	@Before
	public void useTheNewWindow() {
		style = System.getProperty(WindowStyle.PROPERTY);
		System.setProperty(WindowStyle.PROPERTY, "new");
	}

	@After
	public void restore() {
		MenuSelectionManager.defaultManager().clearSelectedPath();
		if (style == null) {
			System.clearProperty(WindowStyle.PROPERTY);
		} else {
			System.setProperty(WindowStyle.PROPERTY, style);
		}
	}

	private static List<String> labels(Component[] items) {
		List<String> labels = new ArrayList<String>();
		for (Component item : items) {
			if (item instanceof JMenu) {
				labels.add(((JMenu) item).getText() + " " + labels(((JMenu) item).getMenuComponents()));
			} else if (item instanceof JMenuItem) {
				labels.add(((JMenuItem) item).getText());
			}
		}
		return labels;
	}

	private static String words(String key) {
		return WORDS.getString(key);
	}

	@Test
	public void aNodeHasFourChoicesAndKeepsEveryFunction() throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			UShape shape = new UShape(null, null, 0, 0, 10, 10) {
				private static final long serialVersionUID = 1L;
			};
			shape.createPopupMenu();
			assertEquals("[" + words("popupSizeToName") + ", " + words("popupColour") + ", " + words("popupAlign") + " ["
					+ words("popupLeft") + ", " + words("popupRight") + ", " + words("popupTop") + ", " + words("popupBottom")
					+ "], " + words("popupDistribute") + " [" + words("popupAcross") + ", " + words("popupDown") + ", "
					+ words("popupDistributeHorizontally") + ", " + words("popupDistributeVertically") + "]]",
					labels(shape.popup.getComponents()).toString());
		});
	}

	/** A plug-in's node fills its menu in {@code createBasicPopupMenu}, as MEBN's does: its entries stay. */
	@Test
	public void aNodeWithEntriesOfItsOwnKeepsThem() throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			UShape shape = new UShape(null, null, 0, 0, 10, 10) {
				private static final long serialVersionUID = 1L;

				@Override
				public void createBasicPopupMenu() {
					popup.removeAll();
					popup.add(new JMenuItem("Its own"));
				}
			};
			shape.createPopupMenu();
			assertEquals("[Its own, " + words("popupAlign") + " [" + words("popupLeft") + ", " + words("popupRight") + ", "
					+ words("popupTop") + ", " + words("popupBottom") + "], " + words("popupDistribute") + " ["
					+ words("popupAcross") + ", " + words("popupDown") + "]]", labels(shape.popup.getComponents()).toString());
		});
	}

	/** A node whose entries are only the basic ones keeps every function too. */
	@Test
	public void theBasicMenuAloneStillDistributes() throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			UShape shape = new UShape(null, null, 0, 0, 10, 10) {
				private static final long serialVersionUID = 1L;
			};
			shape.createBasicPopupMenu();
			assertEquals("[" + words("popupSizeToName") + ", " + words("popupColour") + ", " + words("popupDistribute") + " ["
					+ words("popupDistributeHorizontally") + ", " + words("popupDistributeVertically") + "]]",
					labels(shape.popup.getComponents()).toString());
		});
	}

	@Test
	public void noWordOfTheNewWindowSaysEdge() {
		ResourceBundle english = ResourceBundle.getBundle(GuiResources.class.getName(), Locale.ENGLISH);
		for (String key : new String[] { "popupInvertArc", "invertArcStep", "drawArcOtherWayNew" }) {
			assertFalse(key, english.getString(key).toLowerCase(Locale.ENGLISH).contains("edge"));
		}
	}

	/** A right-click on a real chance node: no choice of shape, and what can't do anything is grey. */
	@Test
	public void aRightClickOnANodeGreysWhatNeedsMoreNodes() throws Throwable {
		org.junit.Assume.assumeFalse("needs a display", java.awt.GraphicsEnvironment.isHeadless());
		openAsia((window) -> {
			List<unbbayes.draw.UShapeProbabilisticNode> nodes = new ArrayList<unbbayes.draw.UShapeProbabilisticNode>();
			for (Component each : window.getGraphPane().getComponents()) {
				if (each instanceof unbbayes.draw.UShapeProbabilisticNode) {
					nodes.add((unbbayes.draw.UShapeProbabilisticNode) each);
				}
			}
			unbbayes.draw.UShapeProbabilisticNode node = nodes.get(0);
			for (int selected = 1; selected <= 3; selected++) {
				window.getGraphPane().setShapeStateAll(UShape.STATE_NONE, null);
				for (int i = 0; i < selected; i++) {
					nodes.get(i).setState(UShape.STATE_SELECTED, null);
				}
				node.mouseClicked(new MouseEvent(node, MouseEvent.MOUSE_CLICKED, 0L, 0, 1, 1, 1, false, MouseEvent.BUTTON3));
				List<String> labels = labels(node.popup.getComponents());
				assertFalse(labels.toString(), labels.contains(words("popupBeliefBar")));
				JMenu align = menu(node.popup, "popupAlign"), distribute = menu(node.popup, "popupDistribute");
				assertEquals(selected > 1, align.isEnabled());
				assertEquals(selected > 1, distribute.isEnabled());
				assertEquals(selected != 2, distribute.getMenuComponent(0).isEnabled());
				assertEquals(selected != 2, distribute.getMenuComponent(1).isEnabled());
				assertTrue(distribute.getMenuComponent(3).isEnabled());
				node.popup.setVisible(false);
			}
		});
	}

	private static JMenu menu(JPopupMenu popup, String key) {
		for (Component each : popup.getComponents()) {
			if (each instanceof JMenu && words(key).equals(((JMenu) each).getText())) {
				return (JMenu) each;
			}
		}
		throw new AssertionError("no menu " + words(key));
	}

	private interface InWindow {
		void run(NetworkWindow window) throws Exception;
	}

	/** Shows asia.net in the window, does this on the interface thread, and closes. */
	private static void openAsia(InWindow what) throws Throwable {
		UnBBayesFrame[] frame = new UnBBayesFrame[1];
		NetworkWindow[] window = new NetworkWindow[1];
		EdtTestSupport.runOnEdt(() -> {
			frame[0] = new unbbayes.controller.MainController().getScreen();
			frame[0].setDefaultCloseOperation(javax.swing.JFrame.DISPOSE_ON_CLOSE);
			window[0] = new NetworkWindow((unbbayes.prs.bn.ProbabilisticNetwork) new unbbayes.io.NetIO()
					.load(new java.io.File("examples/bn/net/asia.net")));
			frame[0].addWindow(window[0]);
			frame[0].setVisible(true);
			window[0].setVisible(true);
			frame[0].validate();
		});
		try {
			EdtTestSupport.settle();
			EdtTestSupport.settle();
			EdtTestSupport.runOnEdt(() -> what.run(window[0]));
		} finally {
			EdtTestSupport.runOnEdt(() -> {
				MenuSelectionManager.defaultManager().clearSelectedPath();
				frame[0].dispose();
			});
		}
	}

	@Test
	public void aRightClickOnAnArcSaysInvertArc() throws Throwable {
		org.junit.Assume.assumeFalse("needs a display", java.awt.GraphicsEnvironment.isHeadless());
		openAsia(window -> {
			UShapeLine arc = null;
			for (Component each : window.getGraphPane().getComponents()) {
				arc = each instanceof UShapeLine ? (UShapeLine) each : arc;
			}
			arc.mouseClicked(new MouseEvent(arc, MouseEvent.MOUSE_CLICKED, 0L, 0, 1, 1, 1, false, MouseEvent.BUTTON3));
			List<String> labels = new ArrayList<String>();
			for (MenuElement open : MenuSelectionManager.defaultManager().getSelectedPath()) {
				if (open instanceof JPopupMenu) {
					labels = labels(((JPopupMenu) open).getComponents());
				}
			}
			assertTrue(labels.toString(), labels.contains(words("popupInvertArc")));
			assertFalse(labels.toString(), labels.toString().toLowerCase(Locale.ENGLISH).contains(" edge"));
		});
	}

}
