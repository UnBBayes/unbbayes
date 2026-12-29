package unbbayes.gui;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;

import javax.accessibility.AccessibleRole;
import javax.accessibility.AccessibleState;
import javax.imageio.ImageIO;
import javax.swing.ButtonGroup;
import javax.swing.Icon;
import javax.swing.JComponent;
import javax.swing.JInternalFrame;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.LookAndFeel;
import javax.swing.SwingUtilities;
import javax.swing.ToolTipManager;
import javax.swing.UIManager;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLightLaf;

import unbbayes.draw.CanvasPalette;

/** The parts that Core 5.0 and the MEBN editor 2.0 share (#2981). Nothing here needs a display. */
public class EditorPartsTest {

	private LookAndFeel before;

	@Before
	public void useTheLightTheme() throws Exception {
		before = UIManager.getLookAndFeel();
		UIManager.setLookAndFeel(new FlatLightLaf());
	}

	@After
	public void restoreTheTheme() throws Exception {
		UIManager.setLookAndFeel(before);
	}

	// ---- view switch ----

	@Test
	public void theSwitchAlwaysHasOneViewChosen() {
		ViewSwitch views = new ViewSwitch("View", "Model", "Map", "Beliefs");
		List<Integer> told = new ArrayList<Integer>();
		views.addChangeListener(e -> told.add(views.getSelectedIndex()));
		assertEquals(0, views.getSelectedIndex());

		views.getButton(2).doClick(0);
		assertEquals(2, views.getSelectedIndex());
		views.getButton(2).doClick(0);
		assertEquals("a click on the chosen view leaves it chosen", 2, views.getSelectedIndex());
		assertTrue(views.getButton(2).isSelected());
		views.setSelectedIndex(1);
		assertTrue("the program can change it too", views.getButton(1).isSelected());
		assertFalse(views.getButton(2).isSelected());
		assertEquals("one call for each change", java.util.Arrays.asList(2, 1), told);
	}

	@Test
	public void aListenerCanRefuseTheChange() {
		ViewSwitch views = new ViewSwitch("View", "Model", "Beliefs");
		views.addChangeListener(e -> views.setSelectedIndex(0)); // the network could not be compiled
		views.getButton(1).doClick(0);
		assertEquals(0, views.getSelectedIndex());
		assertTrue(views.getButton(0).isSelected());
		assertFalse(views.getButton(1).isSelected());
	}

	@Test
	public void aViewCanBeOffAndSayWhy() {
		ViewSwitch views = new ViewSwitch("View", "Model", "Map", "Beliefs");
		views.setEnabledAt(2, false, "Available when the answer is ready");
		views.getButton(2).doClick(0);
		assertEquals(0, views.getSelectedIndex());
		assertFalse(views.isEnabledAt(2));
		assertEquals("Available when the answer is ready", views.getButton(2).getToolTipText());
		assertEquals("a screen reader learns why", "Available when the answer is ready",
				views.getButton(2).getAccessibleContext().getAccessibleDescription());
		views.setEnabledAt(2, true, null);
		views.getButton(2).doClick(0);
		assertEquals(2, views.getSelectedIndex());
	}

	@Test
	public void choosingAViewMovesNothing() {
		ViewSwitch views = new ViewSwitch("View", "Model", "Map", "Beliefs");
		int width = views.getPreferredSize().width;
		int model = views.getButton(0).getPreferredSize().width;
		views.setSelectedIndex(2);
		assertEquals(width, views.getPreferredSize().width);
		assertEquals(model, views.getButton(0).getPreferredSize().width);
	}

	// ---- tools ----

	private static WordToolBar mebnTools(boolean english) {
		String[] words = english
				? new String[] {"Select", "MFrag", "Resident", "Input", "Context", "Variable", "Arc", "More nodes", "Delete"}
				: new String[] {"Seleção", "MFrag", "Residente", "Entrada", "Contexto", "Variável", "Arco", "Mais nós", "Excluir"};
		WordToolBar bar = new WordToolBar("Tools");
		ButtonGroup modes = new ButtonGroup();
		for (int i = 0; i < 7; i++) {
			WordTool tool = bar.addTool(WordTool.mode(new Box(i), words[i]));
			modes.add(tool);
			if (i == 0) {
				tool.setSelected(true);
				bar.addDivider();
			}
		}
		JPopupMenu more = new JPopupMenu();
		more.add(new JMenuItem("Decision"));
		bar.addTool(WordTool.menu(null, words[7], more));
		bar.addSpace();
		bar.addTool(WordTool.action(new Box(8), words[8])).setLosesWordFirst(true);
		return bar;
	}

	private static List<WordTool> tools(WordToolBar bar) {
		List<WordTool> tools = new ArrayList<WordTool>();
		for (Component c : bar.getComponents()) {
			if (c instanceof WordTool) {
				tools.add((WordTool) c);
			}
		}
		return tools;
	}

	@Test
	public void theWordsGoByMeasuredWidth() {
		for (boolean english : new boolean[] {true, false}) {
			WordToolBar bar = mebnTools(english);
			List<WordTool> tools = tools(bar);
			WordTool delete = tools.get(8);
			int all = bar.getPreferredSize().width;

			layOut(bar, all, 40);
			for (WordTool tool : tools) {
				assertTrue(tool.getText(), tool.isWordShown());
				assertNull("no tooltip that repeats the word", tool.getToolTipText(null));
			}
			int side = delete.getInsets().left;
			layOut(bar, all - 1, 40);
			assertTrue("first there is less space around the tools", delete.isWordShown());
			assertTrue(delete.getInsets().left < side);
			int tight = all - 2 * tools.size() * (side - delete.getInsets().left);
			layOut(bar, tight, 40);
			assertTrue("all the words still fit", delete.isWordShown());
			layOut(bar, tight - 1, 40);
			assertFalse("the first to go", delete.isWordShown());
			assertTrue("the others stay", tools.get(2).isWordShown());
			assertEquals("the word is its tooltip now", delete.getText(), delete.getToolTipText(null));
			assertEquals(delete.getText(), delete.getAccessibleContext().getAccessibleName());

			layOut(bar, bar.getMinimumSize().width, 40);
			for (WordTool tool : tools) {
				assertEquals("only a tool without a shape keeps its word", tool.getIcon() == null, tool.isWordShown());
				assertTrue(tool.getText() + " is inside the bar", tool.getX() + tool.getWidth() <= bar.getWidth());
			}
			layOut(bar, all, 40);
			assertTrue("the words come back", delete.isWordShown());
		}
	}

	@Test
	public void theToolThatIsOnKeepsItsWordAsLongAsItFits() {
		WordToolBar bar = mebnTools(true);
		List<WordTool> tools = tools(bar);
		WordTool on = tools.get(2);
		on.setSelected(true);
		int shapes = bar.getMinimumSize().width;
		int withOne = shapes + on.size(true, WordTool.SIDE_TIGHT).width - on.size(false, WordTool.SIDE_TIGHT).width;
		layOut(bar, withOne, 40);
		for (WordTool tool : tools) {
			assertEquals(tool.getText(), tool == on || tool.getIcon() == null, tool.isWordShown());
		}
		layOut(bar, withOne - 1, 40);
		assertFalse(on.isWordShown());
		layOut(bar, 1200, 40);
		assertEquals("the space comes back", WordTool.SIDE, on.getInsets().left);
	}

	@Test
	public void whatComesAfterTheSpaceIsAtTheRight() {
		WordToolBar bar = mebnTools(true);
		layOut(bar, 1200, 40);
		WordTool delete = tools(bar).get(8);
		assertEquals(1200 - bar.getInsets().right, delete.getX() + delete.getWidth());
	}

	@Test
	public void aModeStaysOnAndAnActionDoesNot() {
		WordTool mode = WordTool.mode(new Box(0), "Chance");
		mode.doClick(0);
		assertTrue(mode.isSelected());
		assertEquals(AccessibleRole.TOGGLE_BUTTON, mode.getAccessibleContext().getAccessibleRole());

		int[] times = {0};
		WordTool action = WordTool.action(new Box(0), "Delete");
		action.addActionListener(e -> times[0]++);
		action.doClick(0);
		action.doClick(0);
		assertFalse(action.isSelected());
		assertEquals(2, times[0]);
		assertEquals(AccessibleRole.PUSH_BUTTON, action.getAccessibleContext().getAccessibleRole());
	}

	@Test
	public void aToolsOwnToolTipComesWithItsWord() {
		WordTool tool = WordTool.action(new Box(0), "Delete");
		tool.setToolTipText("Delete the selected node");
		tool.setWordShown(false);
		assertEquals("the word isn't said twice", "Delete the selected node", tool.getToolTipText(null));
		tool.setToolTipText("Available when the answer is ready");
		assertEquals("Delete: Available when the answer is ready", tool.getToolTipText(null));
		tool.setWordShown(true);
		assertEquals("Available when the answer is ready", tool.getToolTipText(null));
		assertEquals("Delete", tool.getAccessibleContext().getAccessibleName());
	}

	/** Swing asks a component for its tooltip only while it is registered, and a null text ends that. */
	@Test
	public void aToolWhoseReasonIsGoneStillShowsItsWord() {
		WordTool tool = WordTool.action(new Box(0), "Delete");
		tool.setWordShown(false);
		tool.setToolTipText("Available when the answer is ready");
		tool.setToolTipText(null);
		assertEquals("Delete", tool.getToolTipText(null));
		assertTrue(java.util.Arrays.asList(tool.getMouseListeners()).contains(ToolTipManager.sharedInstance()));
	}

	@Test
	public void aRemovedTabsComponentCanBeUsedElsewhere() {
		TextTabs tabs = tabs(Locale.ENGLISH, "Model", "Variables");
		Component chosen = tabs.getComponentAt(0);
		Component other = tabs.getComponentAt(1);
		tabs.removeTab(1);
		assertTrue(other.isVisible());
		tabs.removeTab(0);
		assertTrue(chosen.isVisible());
	}

	@Test
	public void aMenuCanBeTheActiveTool() {
		WordTool select = WordTool.mode(new Box(0), "Select");
		WordTool more = WordTool.menu(null, "More nodes", new JPopupMenu());
		ButtonGroup modes = new ButtonGroup();
		modes.add(select);
		modes.add(more);
		select.setSelected(true);
		more.getModel().setArmed(true);
		more.getModel().setPressed(true);
		assertTrue("opening the menu changes nothing", select.isSelected());
		assertFalse(more.isSelected());
		more.setSelected(true);
		assertTrue(more.isSelected());
		assertFalse("one active tool", select.isSelected());
		select.doClick(0);
		assertFalse(more.isSelected());
	}

	@Test
	public void aToolsMenuFollowsTheTheme() throws Exception {
		JPopupMenu menu = new JPopupMenu();
		JMenuItem item = menu.add(new JMenuItem("Decision"));
		WordTool more = WordTool.menu(null, "More nodes", menu);
		UIManager.setLookAndFeel(new FlatDarkLaf());
		SwingUtilities.updateComponentTreeUI(more);
		assertEquals(UIManager.getColor("PopupMenu.background"), menu.getBackground());
		assertEquals(UIManager.getColor("MenuItem.foreground"), item.getForeground());
	}

	@Test
	public void viewsAndTabsCanHaveStableNames() {
		ViewSwitch views = new ViewSwitch("Exibi\u00e7\u00e3o", "Modelo", "Cren\u00e7as");
		views.setNameAt(1, "beliefs");
		assertEquals("beliefs", views.getButton(1).getName());
		TextTabs tabs = tabs(new Locale("pt", "BR"), "Modelo", "Vari\u00e1veis");
		tabs.setNameAt(1, "variables");
		assertEquals("variables", tabs.getButton(1).getName());
	}

	// ---- tabs ----

	private static TextTabs tabs(Locale locale, String... names) {
		TextTabs tabs = new TextTabs("Lists",
				ResourceBundle.getBundle(unbbayes.gui.resources.GuiResources.class.getName(), locale));
		for (String name : names) {
			tabs.addTab(name, new JLabel(name));
		}
		return tabs;
	}

	private static List<String> shown(TextTabs tabs) {
		List<String> shown = new ArrayList<String>();
		for (int i = 0; i < tabs.getTabCount(); i++) {
			if (tabs.getButton(i).isVisible()) {
				shown.add(tabs.getButton(i).getText());
			}
		}
		return shown;
	}

	@Test
	public void aTabShowsItsComponent() {
		TextTabs tabs = tabs(Locale.ENGLISH, "Model", "Variables", "Entities", "Evidence");
		int[] told = {0};
		tabs.addChangeListener(e -> told[0]++);
		assertEquals(0, tabs.getSelectedIndex());
		tabs.getButton(2).doClick(0);
		tabs.getButton(2).doClick(0);
		assertEquals(2, tabs.getSelectedIndex());
		assertTrue("a click on the chosen tab leaves it chosen", tabs.getButton(2).isSelected());
		assertEquals(1, told[0]);
		for (int i = 0; i < 4; i++) {
			assertEquals(i == 2, tabs.getComponentAt(i).isVisible());
		}
	}

	@Test
	public void tabsComeAndGoWhileTheWindowIsOpen() {
		TextTabs tabs = tabs(Locale.ENGLISH, "Model", "Variables");
		Component variables = tabs.getComponentAt(1);
		tabs.setSelectedIndex(1);
		tabs.insertTab("A plug-in's", new JLabel(), 0);
		assertSame("the chosen tab stays", variables, tabs.getComponentAt(tabs.getSelectedIndex()));
		tabs.removeTab(0);
		assertSame(variables, tabs.getComponentAt(tabs.getSelectedIndex()));
		tabs.removeTab(1);
		assertEquals(0, tabs.getSelectedIndex());
		assertTrue(tabs.getComponentAt(0).isVisible());
		tabs.removeTab(0);
		assertEquals(-1, tabs.getSelectedIndex());
	}

	@Test
	public void tabsThatDoNotFitGoIntoAMenu() {
		TextTabs tabs = tabs(Locale.ENGLISH, "Model", "Variables", "Entities", "Evidence", "Learning");
		int all = tabs.getWidthOfAllTabs();
		layOut(tabs, all, 300);
		assertEquals(5, shown(tabs).size());
		assertFalse(tabs.getMoreButton().isVisible());

		layOut(tabs, all - 5, 300);
		assertEquals("less space at the sides first", 5, shown(tabs).size());

		layOut(tabs, 200, 300);
		int fit = shown(tabs).size();
		assertTrue(fit > 0 && fit < 5);
		assertTrue(tabs.getMoreButton().isVisible());
		assertTrue(tabs.getMoreButton().getX() + tabs.getMoreButton().getWidth() <= 200);
		JPopupMenu menu = tabs.hiddenTabs();
		assertEquals(5 - fit, menu.getComponentCount());

		((JMenuItem) menu.getComponent(menu.getComponentCount() - 1)).doClick(0);
		layOut(tabs, 200, 300);
		assertEquals(4, tabs.getSelectedIndex());
		assertTrue("the chosen tab always shows", tabs.getButton(4).isVisible());
		assertTrue(tabs.getMoreButton().getX() + tabs.getMoreButton().getWidth() <= 200);
		assertEquals("More tabs", tabs.getMoreButton().getAccessibleContext().getAccessibleName());
		assertEquals("Mais abas", tabs(new Locale("pt", "BR"), "Modelo").getMoreButton().getToolTipText());
	}

	/** A row that changes something every time it is laid out would be laid out for ever. */
	@Test
	public void layingTheTabsOutAgainChangesNothing() {
		TextTabs tabs = tabs(Locale.ENGLISH, "Model", "Variables", "Entities", "Evidence", "Learning");
		layOut(tabs, 200, 300);
		Component row = tabs.getButton(0).getParent();
		((Container) row).validate();
		layOut(tabs, 200, 300);
		int[] invalidated = {0};
		for (int i = 0; i < 5; i++) {
			tabs.getButton(i).addPropertyChangeListener("border", e -> invalidated[0]++);
		}
		row.doLayout();
		tabs.getWidthOfAllTabs();
		tabs.getPreferredSize();
		assertEquals(0, invalidated[0]);
	}

	@Test
	public void screenReadersHearTabs() {
		TextTabs tabs = tabs(Locale.ENGLISH, "Model", "Variables");
		PartButton tab = tabs.getButton(0);
		assertEquals(AccessibleRole.PAGE_TAB, tab.getAccessibleContext().getAccessibleRole());
		assertEquals("Model", tab.getAccessibleContext().getAccessibleName());
		assertTrue(tab.getAccessibleContext().getAccessibleStateSet().contains(AccessibleState.CHECKED));
		assertEquals(AccessibleRole.PAGE_TAB_LIST, tab.getParent().getAccessibleContext().getAccessibleRole());
		assertEquals("Lists", tab.getParent().getAccessibleContext().getAccessibleName());
	}

	// ---- all of them ----

	@Test
	public void theArrowsSkipWhatIsOff() {
		ViewSwitch views = new ViewSwitch("View", "Model", "Map", "Beliefs");
		views.setEnabledAt(1, false, null);
		focus(views.getButton(0), true);
		assertSame(views.getButton(2), views.neighbour(1));
		assertNull("it stops at the end", views.neighbour(-1));
		assertFalse("a click leaves the focus where it was", views.getButton(0).isRequestFocusEnabled());
		assertTrue("Tab gets here", views.getButton(0).isFocusable());
	}

	@Test
	public void theFocusOutlineIsInTheTextColour() {
		ViewSwitch views = new ViewSwitch("View", "Model", "Beliefs");
		layOut(views, views.getPreferredSize().width, views.getPreferredSize().height);
		Component model = views.getButton(0);
		int x = model.getX() - 4; // the middle of a line of 2 px, 3 px outside
		int y = model.getY() + model.getHeight() / 2;
		assertFalse(CanvasPalette.LIGHT.text().equals(new Color(image(views).getRGB(x, y))));
		focus(views.getButton(0), true);
		assertEquals(CanvasPalette.LIGHT.text(), new Color(image(views).getRGB(x, y)));
		focus(views.getButton(0), false);
		assertFalse(CanvasPalette.LIGHT.text().equals(new Color(image(views).getRGB(x, y))));
	}

	/** The row of tabs has no room above and below them, so the outline has to be inside. */
	@Test
	public void theFocusOutlineOfATabIsWhole() {
		TextTabs tabs = tabs(Locale.ENGLISH, "Model", "Variables");
		layOut(tabs, 300, 200);
		PartButton tab = tabs.getButton(1);
		focus(tab, true);
		BufferedImage image = image(tabs);
		int middle = tab.getX() + tab.getWidth() / 2;
		int text = CanvasPalette.LIGHT.text().getRGB();
		assertEquals("above", text, image.getRGB(middle, tab.getY() + 1));
		assertEquals("above, 2 px", text, image.getRGB(middle, tab.getY() + 2));
		int below = tab.getY() + tab.getHeight() - 4;
		assertEquals("below", text, image.getRGB(middle, below - 3));
		assertEquals("below, 2 px", text, image.getRGB(middle, below - 2));
		assertEquals("at the left", text, image.getRGB(tab.getX() + 1, tab.getY() + tab.getHeight() / 2));
	}

	/** An internal frame, as the MEBN editor is, whose theme changes while it is open. */
	@Test
	public void theyFollowAChangeOfTheme() throws Exception {
		JInternalFrame frame = new JInternalFrame();
		JPanel all = sheet(true);
		frame.add(all);
		UIManager.setLookAndFeel(new FlatDarkLaf());
		SwingUtilities.updateComponentTreeUI(frame);
		layOut(all, 1000, all.getPreferredSize().height);
		JPanel fresh = sheet(true);
		layOut(fresh, 1000, fresh.getPreferredSize().height);
		assertArrayEquals("as if it had been opened in the dark theme", pixels(fresh), pixels(all));
	}

	/** They look the same with the new window's colours and with today's, because they use only the palette. */
	@Test
	public void theyWorkWhetherTheNewWindowIsOnOrOff() throws Exception {
		try {
			for (boolean dark : new boolean[] {false, true}) {
				int[][] looks = new int[2][];
				for (WindowStyle style : WindowStyle.values()) {
					com.formdev.flatlaf.FlatLaf.setGlobalExtraDefaults(Theme.uiOverrides(dark, style));
					UIManager.setLookAndFeel(dark ? new FlatDarkLaf() : new FlatLightLaf());
					JPanel all = sheet(true);
					layOut(all, 1000, all.getPreferredSize().height);
					looks[style.ordinal()] = pixels(all);
				}
				assertArrayEquals(dark ? "dark" : "light", looks[0], looks[1]);
			}
		} finally {
			com.formdev.flatlaf.FlatLaf.setGlobalExtraDefaults(null);
		}
	}

	/** Writes target/screenshots/editor-parts-*.png, for the pull request. */
	@Test
	public void picturesInBothThemesAndLanguages() throws Exception {
		for (boolean dark : new boolean[] {false, true}) {
			UIManager.setLookAndFeel(dark ? new FlatDarkLaf() : new FlatLightLaf());
			for (boolean english : new boolean[] {true, false}) {
				JPanel all = sheet(english);
				layOut(all, 1000, all.getPreferredSize().height);
				BufferedImage image = new BufferedImage(2000, 2 * all.getHeight(), BufferedImage.TYPE_INT_RGB);
				Graphics2D g = image.createGraphics();
				g.scale(2, 2);
				all.printAll(g);
				g.dispose();
				File out = new File("target/screenshots/editor-parts" + (dark ? "-dark" : "-light")
						+ (english ? "" : "-pt") + ".png");
				out.getParentFile().mkdirs();
				ImageIO.write(image, "png", out);
			}
		}
	}

	/** Every part, in the states that matter, one under the other. */
	private static JPanel sheet(boolean english) {
		JPanel sheet = new JPanel(null) {
			private static final long serialVersionUID = 1L;

			@Override
			public void updateUI() {
				super.updateUI();
				setBackground(CanvasPalette.current().nodeFill());
			}

			@Override
			public java.awt.Dimension getPreferredSize() {
				return new java.awt.Dimension(1000, 400);
			}

			@Override
			public void doLayout() {
				int[][] at = {{12, 8}, {300, 8}, {12, 60, 976}, {12, 110, 700}, {12, 160, 420}, {12, 215, 290}, {320, 215, 200}};
				for (int i = 0; i < at.length; i++) {
					JComponent c = (JComponent) getComponent(i);
					c.setBounds(at[i][0], at[i][1], at[i].length > 2 ? at[i][2] : c.getPreferredSize().width,
							c instanceof TextTabs ? 120 : c.getPreferredSize().height);
				}
			}
		};
		Locale locale = english ? Locale.ENGLISH : new Locale("pt", "BR");
		String[] views = english ? new String[] {"Model", "Map", "Beliefs"} : new String[] {"Modelo", "Mapa", "Crenças"};
		String[] names = english ? new String[] {"Model", "Variables", "Entities", "Evidence"}
				: new String[] {"Modelo", "Variáveis", "Entidades", "Evidências"};
		ViewSwitch off = new ViewSwitch("View", views);
		off.setEnabledAt(2, false, null);
		sheet.add(off);
		ViewSwitch focused = new ViewSwitch("View", views);
		focus(focused.getButton(1), true);
		sheet.add(focused);
		sheet.add(mebnTools(english));
		WordToolBar narrow = mebnTools(english);
		focus(tools(narrow).get(2), true);
		sheet.add(narrow);
		WordToolBar shapes = mebnTools(english);
		tools(shapes).get(8).setEnabled(false);
		sheet.add(shapes);
		TextTabs all = tabs(locale, names);
		focus(all.getButton(1), true);
		sheet.add(all);
		TextTabs few = tabs(locale, names);
		few.setSelectedIndex(3);
		sheet.add(few);
		return sheet;
	}

	/** A plug-in's own shape, which takes its colours from the palette when it is drawn. */
	private static class Box implements Icon {
		private final int kind;

		Box(int kind) {
			this.kind = kind;
		}

		@Override
		public void paintIcon(Component c, Graphics g, int x, int y) {
			CanvasPalette palette = CanvasPalette.current();
			CanvasPalette.MFragNode[] kinds = CanvasPalette.MFragNode.values();
			g.setColor(palette.fill(kinds[kind % kinds.length]));
			g.fillRoundRect(x, y, 17, 13, 7, 7);
			g.setColor(palette.line(kinds[kind % kinds.length]));
			g.drawRoundRect(x, y, 17, 13, 7, 7);
		}

		@Override
		public int getIconWidth() {
			return 18;
		}

		@Override
		public int getIconHeight() {
			return 14;
		}
	}

	private static void focus(PartButton button, boolean gained) {
		FocusEvent event = new FocusEvent(button, gained ? FocusEvent.FOCUS_GAINED : FocusEvent.FOCUS_LOST);
		for (FocusListener listener : button.getFocusListeners()) {
			if (listener.getClass().getName().startsWith(PartButton.class.getName())) {
				if (gained) {
					listener.focusGained(event);
				} else {
					listener.focusLost(event);
				}
			}
		}
	}

	/** Gives a component a size and lays its whole tree out, which Swing does only for one that is shown. */
	private static void layOut(Component component, int width, int height) {
		component.setSize(width, height);
		layOutChildren(component);
	}

	private static void layOutChildren(Component component) {
		component.doLayout();
		if (component instanceof Container) {
			for (Component child : ((Container) component).getComponents()) {
				layOutChildren(child);
			}
		}
	}

	private static BufferedImage image(JComponent component) {
		BufferedImage image = new BufferedImage(component.getWidth(), component.getHeight(), BufferedImage.TYPE_INT_RGB);
		Graphics2D g = image.createGraphics();
		component.printAll(g);
		g.dispose();
		return image;
	}

	private static int[] pixels(JComponent component) {
		BufferedImage image = image(component);
		return image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
	}
}
