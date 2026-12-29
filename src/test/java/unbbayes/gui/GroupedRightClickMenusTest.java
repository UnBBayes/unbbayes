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

	@Test
	public void aRightClickOnAnArcSaysInvertArc() throws Throwable {
		org.junit.Assume.assumeFalse("needs a display", java.awt.GraphicsEnvironment.isHeadless());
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
			EdtTestSupport.runOnEdt(() -> {
				UShapeLine arc = null;
				for (Component each : window[0].getGraphPane().getComponents()) {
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
		} finally {
			EdtTestSupport.runOnEdt(() -> {
				MenuSelectionManager.defaultManager().clearSelectedPath();
				frame[0].dispose();
			});
		}
	}
}
