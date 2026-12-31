package unbbayes.gui;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;

import javax.imageio.ImageIO;
import javax.swing.Action;
import javax.swing.JComponent;
import javax.swing.JInternalFrame;
import javax.swing.JLabel;
import javax.swing.JList;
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

import unbbayes.draw.CanvasPalette;
import unbbayes.io.NetIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.id.DecisionNode;
import unbbayes.prs.id.UtilityNode;

/** The list of nodes of the new windows (#2981). Nothing here needs a display. */
public class NodeListPanelTest {

	private LookAndFeel before;
	private int told;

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

	private static Node node(Node node, String shortName, String name) {
		node.setName(shortName);
		node.setDescription(name);
		return node;
	}

	private static List<Node> asia() throws Exception {
		return new NetIO().load(new File("examples/bn/net/asia.net")).getNodes();
	}

	private NodeListPanel panel(List<Node> nodes) {
		NodeListPanel panel = new NodeListPanel(words(true));
		panel.setNodes(nodes);
		panel.addChangeListener(e -> told++);
		layOut(panel, 252, 420);
		return panel;
	}

	private static List<String> names(NodeListPanel panel) {
		List<String> names = new ArrayList<String>();
		for (int i = 0; i < panel.getList().getModel().getSize(); i++) {
			names.add(panel.getList().getModel().getElementAt(i).getName());
		}
		return names;
	}

	@Test
	public void itShowsTheNodesInTheOrderItGetsThem() throws Exception {
		List<Node> nodes = asia();
		NodeListPanel panel = panel(nodes);
		List<String> expected = new ArrayList<String>();
		for (Node node : nodes) {
			expected.add(node.getName());
		}
		assertEquals(8, expected.size());
		assertEquals(expected, names(panel));
	}

	@Test
	public void aRowSaysTheNameAndTheShortName() {
		NodeListPanel panel = panel(Arrays.asList(node(new ProbabilisticNode(), "A", "Visit to Asia?"),
				node(new ProbabilisticNode(), "Rain", ""), node(new ProbabilisticNode(), "Wet", "Wet")));
		assertEquals("Visit to Asia?, A", spoken(panel, 0));
		assertEquals("a node without a name has its short name", "Rain", spoken(panel, 1));
		assertEquals("once is enough", "Wet", spoken(panel, 2));
	}

	/** Something is painted where the name and the short name of each row belong. */
	@Test
	public void theRowsArePainted() throws Exception {
		NodeListPanel panel = panel(asia());
		int[] pixels = pixels(panel);
		for (int row = 0; row < 8; row++) {
			Rectangle cell = SwingUtilities.convertRectangle(panel.getList(), panel.getList().getCellBounds(row, row), panel);
			assertTrue("name of row " + row, has(pixels, cell.y, cell.height, 46, 120));
			assertTrue("short name of row " + row, has(pixels, cell.y, cell.height, 215, 232));
		}
	}

	private static boolean has(int[] pixels, int y, int height, int fromX, int toX) {
		for (int i = y; i < y + height; i++) {
			for (int x = fromX; x < toX; x++) {
				if (pixels[i * 252 + x] != CanvasPalette.LIGHT.nodeFill().getRGB()) {
					return true;
				}
			}
		}
		return false;
	}

	@Test
	public void theFilterLooksInBothNames() {
		NodeListPanel panel = panel(Arrays.asList(node(new ProbabilisticNode(), "A", "Visit to Asia?"),
				node(new ProbabilisticNode(), "X", "Positive X-ray?"), node(new ProbabilisticNode(), "N1", "N\u00f3 de decis\u00e3o")));
		panel.getFilterField().setText("ASIA");
		assertEquals(Arrays.asList("A"), names(panel));
		panel.getFilterField().setText(" n1 ");
		assertEquals("the short name", Arrays.asList("N1"), names(panel));
		panel.getFilterField().setText("no de decisao");
		assertEquals("without the accents", Arrays.asList("N1"), names(panel));
		panel.getFilterField().setText("");
		assertEquals(3, names(panel).size());
	}

	@Test
	public void itSaysWhenNoNodeMatches() {
		NodeListPanel panel = panel(Arrays.asList(node(new ProbabilisticNode(), "A", "Visit to Asia?")));
		JLabel nothing = (JLabel) ((Container) panel.getComponent(0)).getComponent(2);
		assertFalse(nothing.isVisible());
		panel.getFilterField().setText("zzz");
		assertTrue(nothing.isVisible());
		assertEquals("No nodes match \"zzz\"", nothing.getText());
		assertEquals("for a screen reader", nothing.getText(),
				panel.getFilterField().getAccessibleContext().getAccessibleDescription());
		assertFalse("no row could show the focus", panel.getList().isFocusable());
		panel.getFilterField().setText("it's {0}");
		assertEquals("No nodes match \"it's {0}\"", nothing.getText());

		panel.setNodes(new ArrayList<Node>());
		assertEquals("No nodes yet.", nothing.getText());
		assertFalse("nothing to filter", panel.getFilterField().isVisible());
		panel.setNodes(Arrays.asList(node(new ProbabilisticNode(), "B", "The first new node")));
		assertEquals("the old filter doesn't hide it", Arrays.asList("B"), names(panel));
		assertTrue(panel.getFilterField().isVisible());
		assertFalse(nothing.isVisible());
	}

	@Test
	public void theFocusShowsAlsoWithoutASelection() throws Exception {
		NodeListPanel panel = panel(asia());
		int[] without = pixels(panel);
		focus(panel);
		Rectangle first = SwingUtilities.convertRectangle(panel.getList(), panel.getList().getCellBounds(0, 0), panel);
		int above = (first.y + 1) * 252 + 126;
		assertEquals("the outline is on the first row", CanvasPalette.LIGHT.text().getRGB(), pixels(panel)[above]);
		assertFalse(without[above] == CanvasPalette.LIGHT.text().getRGB());
		assertNull("which isn't selected", panel.getSelectedNode());
		panel.setSelectedNode(panel.getList().getModel().getElementAt(3));
		assertFalse("then it is on the selected row", pixels(panel)[above] == CanvasPalette.LIGHT.text().getRGB());
		assertEquals(CanvasPalette.LIGHT.text().getRGB(), pixels(panel)[above + 3 * first.height * 252]);
	}

	/** Tells the list that it has the focus, as the system does, and takes the focus from nobody. */
	private static void focus(NodeListPanel panel) {
		for (FocusListener listener : panel.getList().getFocusListeners()) {
			listener.focusGained(new FocusEvent(panel.getList(), FocusEvent.FOCUS_GAINED));
		}
	}

	/** The page asks for 3:1 for every outline, also on a selected row. */
	@Test
	public void theShapesCanBeSeen() {
		for (CanvasPalette palette : new CanvasPalette[] {CanvasPalette.LIGHT, CanvasPalette.DARK}) {
			for (CanvasPalette.MFragNode kind : new CanvasPalette.MFragNode[] {CanvasPalette.MFragNode.RESIDENT,
					CanvasPalette.MFragNode.DECISION, CanvasPalette.MFragNode.UTILITY}) {
				assertTrue(kind + " on the list", CanvasPalette.contrast(palette.line(kind), palette.nodeFill()) >= 3);
				assertTrue(kind + " on a selected row",
						CanvasPalette.contrast(palette.line(kind), over(palette.selectionFill(), palette.nodeFill())) >= 3);
			}
		}
	}

	/** @return what a translucent colour looks like on another one */
	private static Color over(Color top, Color below) {
		BufferedImage pixel = new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = pixel.createGraphics();
		g.setColor(below);
		g.fillRect(0, 0, 1, 1);
		g.setColor(top);
		g.fillRect(0, 0, 1, 1);
		g.dispose();
		return new Color(pixel.getRGB(0, 0));
	}

	@Test
	public void onlyTheUsersChoiceIsTold() throws Exception {
		List<Node> nodes = asia();
		NodeListPanel panel = panel(nodes);
		panel.setSelectedNode(nodes.get(3));
		assertEquals(3, panel.getList().getSelectedIndex());
		panel.setNodes(nodes);
		assertSame("it stays", nodes.get(3), panel.getSelectedNode());
		panel.setSelectedNode(null);
		assertTrue(panel.getList().isSelectionEmpty());
		assertEquals("the canvas knows already", 0, told);

		panel.getList().setSelectedIndex(5); // what an arrow does
		assertSame(nodes.get(5), panel.getSelectedNode());
		assertEquals(1, told);
	}

	@Test
	public void aClickChoosesAlsoTheSameNodeAgain() throws Exception {
		Assume.assumeFalse("Swing's list asks the display for the menu key at each click",
				GraphicsEnvironment.isHeadless());
		List<Node> nodes = asia();
		NodeListPanel panel = panel(nodes);
		click(panel, 2);
		assertSame(nodes.get(2), panel.getSelectedNode());
		assertEquals("once", 1, told);
		click(panel, 2);
		assertEquals("to bring it into view again", 2, told);
	}

	@Test
	public void enterChoosesTheSameNodeAgain() throws Exception {
		List<Node> nodes = asia();
		NodeListPanel panel = panel(nodes);
		panel.setSelectedNode(nodes.get(2));
		press(panel.getList(), KeyEvent.VK_ENTER);
		assertSame(nodes.get(2), panel.getSelectedNode());
		assertEquals("to bring it into view again", 1, told);
	}

	@Test
	public void theFilterHidesTheSelectedNodeAndKeepsIt() throws Exception {
		List<Node> nodes = asia();
		NodeListPanel panel = panel(nodes);
		panel.setSelectedNode(nodes.get(0));
		panel.getFilterField().setText("zzz");
		assertTrue(panel.getList().isSelectionEmpty());
		assertSame("the canvas still has it", nodes.get(0), panel.getSelectedNode());
		panel.getFilterField().setText("");
		assertEquals(0, panel.getList().getSelectedIndex());
		assertEquals(0, told);
	}

	@Test
	public void aNodeThatIsGoneIsNoLongerSelected() throws Exception {
		List<Node> nodes = asia();
		NodeListPanel panel = panel(nodes);
		panel.setSelectedNode(nodes.get(0));
		panel.setNodes(nodes.subList(1, 8));
		assertNull(panel.getSelectedNode());
		panel.setSelectedNode(new ProbabilisticNode());
		assertNull("not one of its nodes", panel.getSelectedNode());
	}

	/** Two nodes may have the same name, as after a paste, and only one is meant. */
	@Test
	public void nodesWithTheSameNameAreToldApart() {
		Node first = node(new ProbabilisticNode(), "A", "One");
		Node second = node(new ProbabilisticNode(), "A", "Two");
		assertNotEquals(first, second);
		NodeListPanel panel = panel(Arrays.asList(first, second));
		panel.setSelectedNode(second);
		assertEquals(1, panel.getList().getSelectedIndex());
		assertSame(second, panel.getSelectedNode());
	}

	@Test
	public void theFieldsKeys() throws Exception {
		List<Node> nodes = asia();
		NodeListPanel panel = panel(nodes);
		Action esc = action(panel.getFilterField(), KeyEvent.VK_ESCAPE);
		assertFalse("Esc is free for the window", esc.isEnabled());
		panel.getFilterField().setText("x-ray");
		assertTrue(esc.isEnabled());
		panel.getFilterField().postActionEvent();
		assertEquals("Enter takes the first", "X", panel.getSelectedNode().getName());
		esc.actionPerformed(null);
		assertEquals(8, names(panel).size());
		assertEquals("X", panel.getList().getSelectedValue().getName());

		panel.setSelectedNode(null);
		press(panel.getList(), KeyEvent.VK_ENTER);
		assertSame("Enter takes the row with the focus", nodes.get(0), panel.getSelectedNode());
		panel.setSelectedNode(null);
		press(panel.getFilterField(), KeyEvent.VK_DOWN);
		assertSame("the down arrow goes to the first", nodes.get(0), panel.getSelectedNode());
	}

	@Test
	public void aLongNameIsCutAndTheTooltipHasAllOfIt() {
		String longName = "A name that is much longer than the list is wide, as some files have";
		NodeListPanel panel = panel(Arrays.asList(node(new ProbabilisticNode(), "A", longName),
				node(new ProbabilisticNode(), "B", "Short"), node(new ProbabilisticNode(), "C", "<html><b>x"),
				node(new ProbabilisticNode(), "Seismic_structure_of_the_site", "Oil")));
		JList<Node> list = panel.getList();
		assertEquals("no scrolling to the side", list.getParent().getWidth(), list.getWidth());
		assertEquals(longName + ", A", list.getToolTipText(at(list, 0, MouseEvent.MOUSE_MOVED)));
		assertNull(list.getToolTipText(at(list, 1, MouseEvent.MOUSE_MOVED)));
		assertEquals("also when only the short name is cut", "Oil, Seismic_structure_of_the_site",
				list.getToolTipText(at(list, 3, MouseEvent.MOUSE_MOVED)));
		assertEquals("a name from a file is shown as it is", "<html><b>x, C", spoken(panel, 2));
	}

	@Test
	public void choosingANodeNeverCutsItsName() {
		NodeListPanel panel = panel(Arrays.asList(node(new ProbabilisticNode(), "L", "Has lung cancer")));
		JList<Node> list = panel.getList();
		java.awt.Container row = (java.awt.Container) list.getCellRenderer()
				.getListCellRendererComponent(list, list.getModel().getElementAt(0), 0, true, false);
		javax.swing.JLabel name = (javax.swing.JLabel) row.getComponent(0);
		int plainOnly = 0;
		for (int width = 100; width <= 400; width++) {
			row.setSize(width, row.getPreferredSize().height);
			row.doLayout();
			int room = name.getWidth() - name.getIcon().getIconWidth() - name.getIconTextGap();
			boolean boldFits = name.getFontMetrics(name.getFont().deriveFont(java.awt.Font.BOLD)).stringWidth(name.getText()) <= room;
			assertEquals("bold at " + width, boldFits, name.getFont().isBold());
			if (!boldFits && name.getFontMetrics(name.getFont()).stringWidth(name.getText()) <= room) {
				plainOnly++;
			}
		}
		assertTrue("widths where only the plain name fits", plainOnly > 0);
	}

	@Test
	public void theFieldAndTheListHaveNames() {
		NodeListPanel panel = new NodeListPanel(words(false));
		assertEquals("N\u00f3s", panel.getList().getAccessibleContext().getAccessibleName());
		assertEquals("Filtrar n\u00f3s", panel.getFilterField().getAccessibleContext().getAccessibleName());
		assertNotNull(new NodeListPanel().getFilterField());
	}

	@Test
	public void itFollowsAChangeOfTheme() throws Exception {
		JInternalFrame frame = new JInternalFrame();
		List<Node> nodes = asia();
		NodeListPanel panel = panel(nodes);
		panel.setSelectedNode(nodes.get(2));
		frame.add(panel);
		UIManager.setLookAndFeel(new FlatDarkLaf());
		SwingUtilities.updateComponentTreeUI(frame);
		layOut(panel, 252, 420);
		NodeListPanel dark = panel(nodes);
		dark.setSelectedNode(nodes.get(2));
		assertArrayEquals("as if it had been opened in the dark theme", pixels(dark), pixels(panel));
	}

	/** Writes target/screenshots/node-list-*.png, for the pull request. */
	@Test
	public void picturesInBothThemesAndLanguages() throws Exception {
		for (boolean dark : new boolean[] {false, true}) {
			UIManager.setLookAndFeel(dark ? new FlatDarkLaf() : new FlatLightLaf());
			for (boolean english : new boolean[] {true, false}) {
				List<Node> asia = asia();
				NodeListPanel all = new NodeListPanel(words(english));
				all.setNodes(asia);
				all.setSelectedNode(asia.get(7));
				NodeListPanel kinds = new NodeListPanel(words(english));
				Node note = node(new ProbabilisticNode(), "Note", "An explanation node");
				note.setInformationType(Node.EXPLANATION_TYPE);
				kinds.setNodes(Arrays.asList(node(new ProbabilisticNode(), "Oil", "Oil"),
						node(new DecisionNode(), "Drill", "Drill?"), node(new UtilityNode(), "Pay", "Payoff"), note,
						node(new ProbabilisticNode(), "Seismic_structure",
								"What the seismic test says about the structure")));
				NodeListPanel nothing = new NodeListPanel(words(english));
				nothing.setNodes(asia);
				nothing.getFilterField().setText("zzz");
				NodeListPanel empty = new NodeListPanel(words(english));
				empty.setNodes(new ArrayList<Node>());
				NodeListPanel focused = new NodeListPanel(words(english));
				focused.setNodes(asia);
				focus(focused);
				NodeListPanel both = new NodeListPanel(words(english));
				both.setNodes(asia);
				both.setSelectedNode(asia.get(2));
				focus(both);
				NodeListPanel[] panels = {all, kinds, nothing, empty, focused, both};
				BufferedImage image = new BufferedImage((panels.length * 262 - 10) * 2, 2 * 300, BufferedImage.TYPE_INT_RGB);
				Graphics2D g = image.createGraphics();
				g.setColor(CanvasPalette.current().canvas());
				g.fillRect(0, 0, image.getWidth(), image.getHeight());
				g.scale(2, 2);
				for (NodeListPanel panel : panels) {
					layOut(panel, 252, 300);
					Graphics2D at = (Graphics2D) g.create(0, 0, 252, 300);
					panel.printAll(at);
					at.dispose();
					g.translate(262, 0);
				}
				g.dispose();
				File out = new File("target/screenshots/node-list" + (dark ? "-dark" : "-light") + (english ? "" : "-pt")
						+ ".png");
				out.getParentFile().mkdirs();
				ImageIO.write(image, "png", out);
			}
		}
	}

	/** @return what a screen reader says for a row */
	private static String spoken(NodeListPanel panel, int row) {
		JList<Node> list = panel.getList();
		return list.getCellRenderer().getListCellRendererComponent(list, list.getModel().getElementAt(row), row, false,
				false).getAccessibleContext().getAccessibleName();
	}

	private static void click(NodeListPanel panel, int row) {
		panel.getList().dispatchEvent(at(panel.getList(), row, MouseEvent.MOUSE_PRESSED));
		panel.getList().dispatchEvent(at(panel.getList(), row, MouseEvent.MOUSE_RELEASED));
	}

	private static MouseEvent at(JList<Node> list, int row, int id) {
		Rectangle cell = list.getCellBounds(row, row);
		boolean button = id != MouseEvent.MOUSE_MOVED;
		return new MouseEvent(list, id, 0, id == MouseEvent.MOUSE_PRESSED ? MouseEvent.BUTTON1_DOWN_MASK : 0, 60,
				cell.y + cell.height / 2, button ? 1 : 0, false, button ? MouseEvent.BUTTON1 : MouseEvent.NOBUTTON);
	}

	private static Action action(JComponent c, int key) {
		return c.getActionMap().get(c.getInputMap(JComponent.WHEN_FOCUSED).get(KeyStroke.getKeyStroke(key, 0)));
	}

	private static void press(JComponent c, int key) {
		action(c, key).actionPerformed(null);
	}

	private static void layOut(Component component, int width, int height) {
		component.setSize(width, height);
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
