package unbbayes.gui;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.List;
import java.util.ArrayList;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Locale;
import java.util.ResourceBundle;

import javax.imageio.ImageIO;
import javax.swing.Action;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JInternalFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.JViewport;
import javax.swing.KeyStroke;
import javax.swing.LookAndFeel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLightLaf;

import unbbayes.controller.NetworkController;
import unbbayes.draw.CanvasPalette;
import unbbayes.prs.Graph;
import unbbayes.prs.bn.ProbabilisticNetwork;

/** The columns, the panel, the title line and F6 of the new editors (#2981). Nothing here needs a display. */
public class EditorColumnsTest {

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

	private static ResourceBundle words(boolean english) {
		return ResourceBundle.getBundle(unbbayes.gui.resources.GuiResources.class.getName(),
				english ? Locale.ENGLISH : new Locale("pt", "BR"));
	}

	/** An editor as the MEBN page draws it, without anything of the main window. */
	private static class Editor extends JPanel {

		private static final long serialVersionUID = 1L;

		final TextTabs list;
		final SidePanel panel;
		final JTextField name = new JTextField("DangerToSelf");
		final JPanel canvas = new JPanel(new BorderLayout()) {
			private static final long serialVersionUID = 1L;

			@Override
			protected void paintComponent(Graphics g) {
				g.setColor(CanvasPalette.current().canvas());
				g.fillRect(0, 0, getWidth(), getHeight());
			}
		};
		final TitleLine title = new TitleLine();
		final EditorColumns columns;

		Editor(boolean english, String... tabs) {
			super(new BorderLayout());
			list = new TextTabs("Lists", words(english));
			for (String tab : tabs) {
				list.addTab(tab, new JButton(tab));
			}
			panel = new SidePanel(words(english));
			panel.setTitle(null, english ? "Resident node" : "Nó residente");
			JPanel fields = new JPanel(new GridLayout(0, 1, 0, 6));
			fields.setOpaque(false);
			fields.add(new JLabel(english ? "Name" : "Nome"));
			fields.add(name);
			panel.setContent(fields);
			title.setTitle("Starship_MTheory", "DangerToSelf_MFrag", english
					? "1 resident \u00b7 2 inputs \u00b7 2 context nodes \u00b7 3 variables"
					: "1 residente \u00b7 2 entradas \u00b7 2 n\u00f3s de contexto \u00b7 3 vari\u00e1veis");
			canvas.add(title, BorderLayout.NORTH);
			columns = new EditorColumns(list, canvas, panel, words(english));
			add(columns);
		}

		Editor() {
			this(true, "Model", "Variables", "Entities", "Evidence");
		}

		Editor at(int width) {
			layOut(this, width, 420);
			return this;
		}
	}

	@Test
	public void theListAndThePanelStandBesideTheCanvas() {
		Editor editor = new Editor(true, "Model").at(1280);
		assertEquals("the page's width", 252, editor.canvas.getX());
		assertEquals("the page's width", 284, 1280 - editor.canvas.getX() - editor.canvas.getWidth());
		assertFalse(editor.columns.isPanelFolded());
		assertFalse(editor.columns.isListFolded());
	}

	@Test
	public void theListGrowsToShowTheNamesOfItsTabs() {
		Editor editor = new Editor(false, "Modelo", "Vari\u00e1veis", "Entidades", "Evid\u00eancias").at(1280);
		assertTrue(editor.columns.getListWidth() >= editor.list.getWidthOfAllTabs() || editor.columns.getListWidth() == 340);
		assertFalse("all four fit", editor.list.getMoreButton().isVisible());
		for (int i = 0; i < 10; i++) {
			editor.list.addTab("A plug-in's tab " + i, new JLabel());
		}
		assertEquals("but it leaves room for the canvas", 340, editor.columns.getListWidth());
		assertFalse("the tabs decide it", editor.columns.isListWidthChosen());
		editor.columns.setListWidth(200);
		assertTrue(editor.columns.isListWidthChosen());
		assertEquals("the user's width wins", 200, editor.columns.getListWidth());
	}

	@Test
	public void theUserChangesTheWidths() {
		Editor editor = new Editor(true, "Model").at(1280);
		press(editor.columns.getListDivider(), KeyEvent.VK_RIGHT);
		assertEquals(252 + 16, editor.columns.getListWidth());
		press(editor.columns.getPanelDivider(), KeyEvent.VK_LEFT);
		assertEquals("its line moves to the left, so it grows", 284 + 16, editor.columns.getPanelWidth());

		editor.columns.setPanelWidth(5000);
		editor.at(1280);
		assertEquals("the canvas keeps some room", 320, editor.canvas.getWidth());
		editor.columns.setPanelWidth(10);
		assertEquals("its buttons still fit", 240, editor.columns.getPanelWidth());
		editor.columns.setListWidth(10);
		assertEquals(180, editor.columns.getListWidth());
	}

	@Test
	public void theCanvasKeepsItsRoomWhenTheWindowGetsSmaller() {
		Editor editor = new Editor(true, "Model").at(1600);
		editor.columns.setPanelWidth(700);
		editor.at(1000);
		assertEquals("the list's width wasn't chosen, so only the panel gives way", 252, editor.canvas.getX());
		assertEquals(320, editor.canvas.getWidth());
		editor.at(1600);
		assertEquals("the chosen width comes back", 1600 - 252 - 700, editor.canvas.getWidth());

		editor.at(1900);
		editor.columns.setPanelWidth(600);
		editor.columns.setListWidth(600);
		for (int width : new int[] {1280, 1000}) {
			editor.at(width);
			assertEquals("at " + width, 320, editor.canvas.getWidth());
			assertTrue("the list keeps its least", editor.canvas.getX() >= 180);
			assertTrue("so does the panel", width - editor.canvas.getX() - 320 >= 240);
		}
		editor.at(1900);
		assertEquals(600, editor.canvas.getX());
		assertEquals(700, editor.canvas.getWidth());
	}

	@Test
	public void savedWidthsLeaveRoomForTheCanvas() {
		Editor editor = new Editor(true, "Model");
		editor.columns.setListWidth(500);
		editor.columns.setPanelWidth(500);
		editor.at(1000);
		assertEquals(320, editor.canvas.getWidth());
		assertEquals("they are still the ones to save", 500, editor.columns.getListWidth());
		assertEquals(500, editor.columns.getPanelWidth());

		int list = editor.canvas.getX();
		press(editor.columns.getListDivider(), KeyEvent.VK_RIGHT);
		editor.at(1000);
		assertEquals("there is no room to grow", list, editor.canvas.getX());
		assertEquals("so nothing was chosen", 500, editor.columns.getListWidth());
		press(editor.columns.getListDivider(), KeyEvent.VK_LEFT);
		editor.at(1000);
		assertEquals("a line moves from where it is seen", list - 16, editor.canvas.getX());
		assertEquals("and the panel stays as it is", 320 + 16, editor.canvas.getWidth());
	}

	@Test
	public void aPanelMadeWideOverTheCanvasLeavesRoomBesideIt() {
		Editor editor = new Editor(true, "Model").at(700);
		editor.columns.setPanelOpen(true);
		editor.at(700);
		drag(editor.columns.getPanelDivider(), 400, -2000);
		editor.at(700);
		assertEquals("some of the canvas shows", 40, editor.panel.getParent().getX());
		editor.at(1200);
		assertEquals(320, editor.canvas.getWidth());

		editor.columns.setListWidth(180);
		editor.at(1900);
		editor.columns.setListWidth(600);
		editor.at(850);
		editor.columns.setPanelOpen(true);
		press(editor.columns.getPanelDivider(), KeyEvent.VK_RIGHT);
		assertEquals("over the canvas it takes no room from the list", 600, editor.columns.getListWidth());
	}

	@Test
	public void theLineFollowsTheMouse() {
		Editor editor = new Editor(true, "Model").at(1280);
		Component line = editor.columns.getPanelDivider();
		assertSame("it can be taken hold of", line,
				SwingUtilities.getDeepestComponentAt(editor.columns, line.getX() + 1, 200));
		drag(line, 600, 560);
		assertEquals(284 + 40, editor.columns.getPanelWidth());
	}

	@Test
	public void thePanelClosesAndComesBack() {
		Editor editor = new Editor().at(1280);
		int[] told = {0};
		editor.columns.addChangeListener(e -> told[0]++);
		editor.panel.getCloseButton().doClick(0);
		editor.at(1280);
		assertFalse(editor.columns.isPanelOpen());
		assertEquals("the canvas takes its place", 1280, editor.canvas.getX() + editor.canvas.getWidth());
		editor.columns.setPanelOpen(true); // the next selection
		editor.columns.setPanelOpen(true);
		editor.at(1280);
		assertTrue(editor.panel.getParent().isVisible());
		assertEquals("one call for each change", 2, told[0]);
	}

	/** The canvas is wide enough to be under the panel, and must not get what happens on the panel. */
	@Test
	public void thePanelTakesTheClicksOverIt() {
		Editor editor = new Editor().at(900);
		editor.columns.setPanelOpen(true);
		editor.at(900);
		java.awt.Point empty = new java.awt.Point(800, 380);
		assertTrue("the canvas is under it", editor.canvas.getBounds().contains(empty));
		Component there = editor.columns.getComponentAt(empty);
		assertTrue(SwingUtilities.isDescendingFrom(editor.panel, there));
		assertTrue("it takes clicks", there.getMouseListeners().length > 0);
		assertTrue("and the wheel", there.getMouseWheelListeners().length > 0);
	}

	@Test
	public void escClosesThePanelThatHasTheFocus() {
		Editor editor = new Editor().at(1280);
		Object name = editor.panel.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT)
				.get(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0));
		editor.panel.getActionMap().get(name).actionPerformed(null);
		assertFalse(editor.columns.isPanelOpen());
	}

	@Test
	public void inANarrowWindowThePanelOpensOverTheCanvas() {
		Editor editor = new Editor(true, "Model").at(1000);
		assertFalse("1000 px are enough", editor.columns.isPanelFolded());
		editor.at(999);
		assertTrue(editor.columns.isPanelFolded());
		assertFalse("it folds away", editor.columns.isPanelOpen());
		assertFalse("the list still has room", editor.columns.isListFolded());
		int canvas = editor.canvas.getWidth();
		assertEquals(999 - 252, canvas);

		editor.columns.setPanelOpen(true);
		editor.at(999);
		assertEquals("the canvas doesn't move", canvas, editor.canvas.getWidth());
		assertSame("it is over the canvas", editor.name, SwingUtilities.getDeepestComponentAt(editor,
				999 - 100, SwingUtilities.convertPoint(editor.name, 0, 5, editor).y));

		editor.at(1200);
		assertTrue("open, it stays open beside the canvas", editor.columns.isPanelOpen());
		assertEquals(1200 - 252 - 284, editor.canvas.getWidth());
	}

	@Test
	public void aPanelTheUserClosedStaysClosedWhenTheWindowGrows() {
		Editor editor = new Editor().at(1280);
		editor.columns.setPanelOpen(false);
		editor.at(900);
		editor.at(1280);
		assertFalse(editor.columns.isPanelOpen());
	}

	@Test
	public void aPanelClosedOverTheCanvasStaysClosedWhenTheWindowGrows() {
		Editor editor = new Editor().at(700);
		editor.columns.setPanelOpen(true);
		editor.panel.getCloseButton().doClick(0);
		editor.columns.setListOpen(true);
		editor.columns.setListOpen(false);
		editor.at(1280);
		assertFalse("until the next selection", editor.columns.isPanelOpen());
		assertTrue("nothing else would bring the list back", editor.columns.isListOpen());
		editor.columns.setPanelOpen(true);
		assertTrue(editor.columns.isPanelOpen());

		Editor untouched = new Editor().at(700);
		untouched.at(1280);
		assertTrue("one that only folded comes back", untouched.columns.isPanelOpen());
	}

	@Test
	public void belowEightHundredTheListFoldsToo() {
		Editor editor = new Editor().at(800);
		assertFalse(editor.columns.isListFolded());
		editor.at(640);
		assertTrue(editor.columns.isListFolded());
		assertEquals("the canvas has all the room", 640, editor.canvas.getWidth());
		editor.columns.setListOpen(true);
		assertTrue(editor.columns.isListOpen());
		editor.columns.setPanelOpen(true);
		assertFalse("one at a time", editor.columns.isListOpen());

		Action esc = editor.columns.getActionMap().get("closeOver");
		assertTrue(esc.isEnabled());
		esc.actionPerformed(null);
		assertFalse(editor.columns.isPanelOpen());
		assertFalse("then Esc is free for the window", esc.isEnabled());
	}

	@Test
	public void theTitleLineLosesTheLinesItDoesNotNeed() {
		TitleLine title = new TitleLine();
		title.setTitle("Starship_MTheory", "DangerToSelf_MFrag", "1 resident");
		int all = title.getPreferredSize().height;
		assertEquals("DangerToSelf_MFrag", title.getTitle());
		title.setTitle(null, "asia", null);
		assertTrue(title.getPreferredSize().height < all);
		assertEquals("a long name is cut, and doesn't widen the window", 0, title.getMinimumSize().width);
		JLabel name = (JLabel) title.getComponent(1);
		title.setTitle(null, "<html><b>x", null);
		assertEquals("a name from a file is shown as it is", "<html><b>x", name.getText());
		assertNull(name.getClientProperty(javax.swing.plaf.basic.BasicHTML.propertyKey));
	}

	/** Closing gives the focus back to where it was when the panel was last asked for, and else to the canvas's control. */
	@Test
	public void theFocusGoesBackToWhereItWas() throws Exception {
		Assume.assumeFalse("only what is on the screen can have the focus", GraphicsEnvironment.isHeadless());
		SwingUtilities.invokeAndWait(() -> {
			JFrame window = new JFrame();
			try {
				Asked onCanvas = new Asked(), inList = new Asked();
				Component[] owner = {inList};
				JPanel canvas = new JPanel();
				canvas.add(onCanvas);
				SidePanel panel = new SidePanel(words(true));
				EditorColumns columns = new EditorColumns(inList, canvas, panel, words(true)) {
					private static final long serialVersionUID = 1L;

					@Override
					Component focusOwner() {
						return owner[0];
					}
				};
				window.setFocusableWindowState(false); // a test never takes the keyboard
				window.add(columns);
				window.setSize(1280, 400);
				window.setVisible(true);
				columns.setPanelOpen(false);
				columns.setPanelOpen(true);
				owner[0] = onCanvas;
				columns.setPanelOpen(true); // it was open, and is asked for again
				owner[0] = panel.getCloseButton();
				columns.setPanelOpen(true); // from inside: that is no place to go back to
				columns.setPanelOpen(false);
				assertEquals("not the list, where it was the first time", 0, inList.times);
				assertEquals(1, onCanvas.times);

				owner[0] = inList;
				columns.setPanelOpen(true);
				inList.setVisible(false);
				owner[0] = panel.getCloseButton();
				columns.setPanelOpen(false);
				assertEquals("what is gone can't have it: the canvas's own control gets it", 2, onCanvas.times);
			} finally {
				window.dispose();
			}
		});
	}

	/** A button that counts how often it was given the focus. */
	private static class Asked extends JButton {

		private static final long serialVersionUID = 1L;

		private int times;

		@Override
		public boolean requestFocusInWindow() {
			times++;
			return true;
		}
	}

	@Test
	public void f6GoesThroughTheParts() {
		Editor editor = new Editor(true, "Model", "Variables").at(1280);
		JButton onCanvas = new JButton("canvas");
		editor.canvas.add(onCanvas);
		PartKeys keys = PartKeys.install(editor, editor.list, editor.canvas, editor.panel);
		assertSame("a part's first control", editor.list.getButton(0), keys.move(null, 1));
		assertSame(onCanvas, keys.move(editor.list.getComponentAt(0), 1));
		assertSame("the X comes first in the panel", editor.panel.getCloseButton(), keys.move(onCanvas, 1));
		assertSame("then back to where the focus was in the list", editor.list.getComponentAt(0),
				keys.move(editor.name, 1));
		assertSame(editor.name, keys.move(editor.list.getComponentAt(0), -1));
		editor.columns.setPanelOpen(false);
		assertSame("a part that is closed is skipped", editor.list.getComponentAt(0), keys.move(onCanvas, 1));
		assertSame("from outside, back goes to the last part", onCanvas, keys.move(null, -1));
	}

	@Test
	public void f6TakesThePartsOfTheMomentAndAPartsFirstControl() {
		JPanel canvasPlace = new JPanel();
		JButton tool = new JButton("tool");
		JButton canvas = new JButton("canvas");
		canvasPlace.add(tool);
		canvasPlace.add(canvas);
		canvasPlace.putClientProperty(PartKeys.FIRST, canvas);
		JPanel other = new JPanel();
		JButton there = new JButton("there");
		other.add(there);
		List<JComponent> parts = new ArrayList<JComponent>();
		parts.add(canvasPlace);
		PartKeys keys = PartKeys.install(new JPanel(), () -> parts.toArray(new JComponent[0]));
		assertSame("the canvas, not the tool above it", canvas, keys.move(null, 1));
		parts.add(other);
		assertSame(there, keys.move(canvas, 1));
		assertSame("back to the canvas, where the focus was", canvas, keys.move(there, 1));
	}

	@Test
	public void theTableIsAPartOfItsOwnBetweenTheCanvasAndThePanel() {
		ResourceBundle words = ResourceBundle.getBundle("unbbayes.gui.resources.GuiResources", Locale.ENGLISH);
		JPanel canvasPlace = new JPanel();
		ModelTableDock dock = new ModelTableDock(canvasPlace, words);
		JPanel list = new JPanel();
		SidePanel panel = new SidePanel(words);
		List<JComponent> parts = new EditorColumns(list, dock, panel, words).getParts();
		assertEquals(4, parts.size());
		assertSame(canvasPlace, parts.get(1));
		assertSame(dock.getPlace(), parts.get(2));
	}

	/** The canvas of both editors: its keys come only from key listeners. */
	@Test
	public void f6FindsTheRealCanvas() throws Exception {
		Assume.assumeFalse("a GraphPane needs a display", GraphicsEnvironment.isHeadless());
		SwingUtilities.invokeAndWait(() -> {
			GraphPane graph = new GraphPane(new NetworkController() {
				private final ProbabilisticNetwork network = new ProbabilisticNetwork("network");

				@Override
				public Graph getGraph() {
					return network;
				}

				@Override
				public NetworkWindow getScreen() {
					return null;
				}
			}, new JViewport());
			JButton before = new JButton("before");
			assertSame(graph, PartKeys.install(new JPanel(), before, new JScrollPane(graph)).move(before, 1));
		});
	}

	/** What takes the focus without any keys in its own input map. */
	@Test
	public void f6FindsATableAChoiceAndAKeyListener() {
		JPanel graph = new JPanel();
		graph.addKeyListener(new KeyAdapter() {
		});
		JTable table = new JTable(2, 2);
		JComboBox<String> choice = new JComboBox<String>(new String[] {"yes", "no"});
		JComboBox<String> editable = new JComboBox<String>(new String[] {"yes", "no"});
		editable.setEditable(true);
		JComponent[] parts = {new JScrollPane(graph), new JScrollPane(table), new JPanel(), new JPanel(), new JPanel()};
		parts[2].add(choice);
		parts[3].add(editable);
		JLabel words = new JLabel("only words");
		words.setToolTipText("for which Swing listens to its keys");
		parts[4].add(words);
		PartKeys keys = PartKeys.install(new JPanel(), parts);
		assertSame(graph, keys.move(null, 1));
		assertSame(table, keys.move(graph, 1));
		assertSame(choice, keys.move(table, 1));
		Component field = editable.getEditor().getEditorComponent();
		assertSame("one that can be typed in has the focus in its field", field, keys.move(choice, 1));
		assertSame("a part without a control is skipped", graph, keys.move(field, 1));
	}

	@Test
	public void aCutTitleWithAnIconHasATooltip() {
		CutLabel label = new CutLabel();
		label.setText("Resident node");
		label.setIcon(new ImageIcon(new BufferedImage(20, 20, BufferedImage.TYPE_INT_ARGB)));
		label.setIconTextGap(8);
		label.setSize(label.getPreferredSize());
		assertNull("all of it shows", label.getToolTipText(null));
		label.setSize(label.getWidth() - 1, label.getHeight());
		assertEquals("Resident node", label.getToolTipText(null));
	}

	/** An internal frame, as the MEBN editor is, whose theme changes while it is open. */
	@Test
	public void theyFollowAChangeOfTheme() throws Exception {
		JInternalFrame frame = new JInternalFrame();
		Editor editor = new Editor();
		frame.add(editor);
		UIManager.setLookAndFeel(new FlatDarkLaf());
		SwingUtilities.updateComponentTreeUI(frame);
		assertArrayEquals("as if it had been opened in the dark theme", pixels(new Editor().at(1200)),
				pixels(editor.at(1200)));
	}

	/** Writes target/screenshots/editor-columns-*.png, for the pull request. */
	@Test
	public void picturesInBothThemesAndLanguages() throws Exception {
		for (boolean dark : new boolean[] {false, true}) {
			UIManager.setLookAndFeel(dark ? new FlatDarkLaf() : new FlatLightLaf());
			for (boolean english : new boolean[] {true, false}) {
				String[] tabs = english ? new String[] {"Model", "Variables", "Entities", "Evidence"}
						: new String[] {"Modelo", "Vari\u00e1veis", "Entidades", "Evid\u00eancias"};
				BufferedImage image = new BufferedImage(2400, 1300, BufferedImage.TYPE_INT_RGB);
				Graphics2D g = image.createGraphics();
				g.scale(2, 2);
				g.setColor(CanvasPalette.current().nodeBorder());
				g.fillRect(0, 0, 1200, 650);
				paint(g, new Editor(english, tabs), 1200, 310, 0, 0);
				Editor narrow = new Editor(english, tabs).at(700);
				narrow.columns.setPanelOpen(true);
				paint(g, narrow, 700, 330, 0, 320);
				Editor list = new Editor(english, tabs).at(490);
				list.columns.setListOpen(true);
				paint(g, list, 490, 330, 710, 320);
				g.dispose();
				File out = new File("target/screenshots/editor-columns" + (dark ? "-dark" : "-light")
						+ (english ? "" : "-pt") + ".png");
				out.getParentFile().mkdirs();
				ImageIO.write(image, "png", out);
			}
		}
	}

	private static void paint(Graphics2D g, JComponent c, int width, int height, int x, int y) {
		layOut(c, width, height);
		Graphics2D at = (Graphics2D) g.create(x, y, width, height);
		c.printAll(at);
		at.dispose();
	}

	private static void press(Component c, int key) {
		JComponent component = (JComponent) c;
		Object name = component.getInputMap(JComponent.WHEN_FOCUSED).get(KeyStroke.getKeyStroke(key, 0));
		component.getActionMap().get(name).actionPerformed(new ActionEvent(c, 0, null));
	}

	/** Sends the events of a drag from one place on the screen to another. */
	private static void drag(Component c, int from, int to) {
		c.dispatchEvent(new MouseEvent(c, MouseEvent.MOUSE_PRESSED, 0, 0, 1, 1, from, 1, 1, false, MouseEvent.BUTTON1));
		c.dispatchEvent(new MouseEvent(c, MouseEvent.MOUSE_DRAGGED, 0, MouseEvent.BUTTON1_DOWN_MASK, 1, 1, to, 1, 1,
				false, MouseEvent.BUTTON1));
	}

	/** Gives a component a size and lays its whole tree out, which Swing does only for one that is shown. */
	private static void layOut(Component component, int width, int height) {
		component.setSize(new Dimension(width, height));
		for (int i = 0; i < 2; i++) { // a scroll pane lays its view out in two steps
			layOutChildren(component);
		}
	}

	private static void layOutChildren(Component component) {
		component.doLayout();
		if (component instanceof Container) {
			for (Component child : ((Container) component).getComponents()) {
				layOutChildren(child);
			}
		}
	}

	private static int[] pixels(JComponent component) {
		BufferedImage image = new BufferedImage(component.getWidth(), component.getHeight(), BufferedImage.TYPE_INT_RGB);
		Graphics2D g = image.createGraphics();
		component.printAll(g);
		g.dispose();
		return image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
	}
}
