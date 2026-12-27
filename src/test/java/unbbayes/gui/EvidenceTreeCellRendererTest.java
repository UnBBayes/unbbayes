package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.Color;
import java.awt.Component;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.HashSet;
import java.util.Set;

import javax.swing.ImageIcon;
import javax.swing.tree.DefaultMutableTreeNode;

import org.junit.AfterClass;
import org.junit.Test;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLightLaf;
import com.formdev.flatlaf.extras.FlatSVGIcon;

import unbbayes.controller.IconController;
import unbbayes.draw.CanvasPalette;
import unbbayes.draw.NodeStyle;
import unbbayes.draw.UCanvas;
import unbbayes.draw.UShapeState;
import unbbayes.io.NetIO;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.id.DecisionNode;
import unbbayes.prs.id.UtilityNode;

/**
 * Tests for {@link EvidenceTreeCellRenderer} and the restyled {@link EvidenceTree} (issue #33):
 * parsing of the row texts, what each row shows, aligned columns, and the colours painted
 * in the light and dark themes. Rows are painted into off-screen images, so the tests run
 * headless as well as on a display.
 */
public class EvidenceTreeCellRendererTest {

	@AfterClass
	public static void restoreLightLaf() {
		FlatLightLaf.setup();
	}

	// ------------------------------------------------------------------ StateLabel

	@Test
	public void parsesNameAndValue() {
		EvidenceTreeCellRenderer.StateLabel l = EvidenceTreeCellRenderer.StateLabel.parse("yes: 50.63");
		assertEquals("yes", l.name);
		assertEquals("50.63", l.value);
		assertEquals(50.63, l.number, 1e-9);
	}

	@Test
	public void splitsAtTheLastColonAndReadsADecimalComma() {
		EvidenceTreeCellRenderer.StateLabel l = EvidenceTreeCellRenderer.StateLabel.parse("a:b: 1,5");
		assertEquals("a:b", l.name);
		assertEquals(1.5, l.number, 1e-9);
	}

	@Test
	public void markersAndMissingValuesAreNotNumbers() {
		EvidenceTreeCellRenderer.StateLabel pending = EvidenceTreeCellRenderer.StateLabel.parse("yes: **");
		assertEquals("yes", pending.name);
		assertEquals("**", pending.value);
		assertTrue(Double.isNaN(pending.number));

		EvidenceTreeCellRenderer.StateLabel bare = EvidenceTreeCellRenderer.StateLabel.parse("no colon");
		assertEquals("no colon", bare.name);
		assertEquals("", bare.value);
		assertTrue(Double.isNaN(bare.number));

		assertEquals("", EvidenceTreeCellRenderer.StateLabel.parse(null).name);
	}

	// ------------------------------------------------------------------ rows of a real tree

	/** A compiled ChestClinic2 with its evidence tree. */
	private static final class Fixture {
		ProbabilisticNetwork net;
		JunctionTreeAlgorithm algorithm;
		EvidenceTree tree;
	}

	private Fixture compiledTree() throws Exception {
		Fixture f = new Fixture();
		File input = new File(getClass().getResource("/ChestClinic2.net").toURI());
		f.net = (ProbabilisticNetwork) new NetIO().load(input);
		f.algorithm = new JunctionTreeAlgorithm(f.net);
		f.algorithm.run();
		NetworkWindow window = new NetworkWindow(f.net);
		f.tree = new EvidenceTree(f.net, window);
		f.tree.updateTree(false);
		return f;
	}

	/** The tree node of a network node. */
	private static DefaultMutableTreeNode treeNodeOf(EvidenceTree tree, Node node) {
		DefaultMutableTreeNode root = (DefaultMutableTreeNode) tree.getModel().getRoot();
		for (int i = 0; i < root.getChildCount(); i++) {
			DefaultMutableTreeNode child = (DefaultMutableTreeNode) root.getChildAt(i);
			if (tree.getNodeMap(child) == node) {
				return child;
			}
		}
		throw new AssertionError("no row for " + node);
	}

	private static EvidenceTreeCellRenderer renderer(EvidenceTree tree) {
		return (EvidenceTreeCellRenderer) tree.getCellRenderer();
	}

	@Test
	public void treeUsesTheNewRendererAndVariableRowHeights() throws Exception {
		Fixture f = compiledTree();
		assertTrue(f.tree.getCellRenderer() instanceof EvidenceTreeCellRenderer);
		assertEquals("rows take the renderer's heights", 0, f.tree.getRowHeight());
		f.tree.updateUI(); // a theme switch must not bring back a fixed height
		assertEquals(0, f.tree.getRowHeight());
	}

	@Test
	public void describesNodeAndStateRows() throws Exception {
		Fixture f = compiledTree();
		ProbabilisticNode node = (ProbabilisticNode) f.net.getNodes().get(0);
		DefaultMutableTreeNode nodeRow = treeNodeOf(f.tree, node);
		FontMetrics fm = f.tree.getFontMetrics(EvidenceTreeCellRenderer.stateFont());

		EvidenceTreeCellRenderer.Row r = EvidenceTreeCellRenderer.describe(f.tree, nodeRow, false, fm);
		assertTrue(r.nodeRow);
		assertEquals(node.getLabel(), r.text);
		assertEquals(NodeStyle.Kind.CHANCE, r.kind);
		assertFalse(r.evidence);

		DefaultMutableTreeNode first = (DefaultMutableTreeNode) nodeRow.getChildAt(0);
		EvidenceTreeCellRenderer.Row s = EvidenceTreeCellRenderer.describe(f.tree, first, true, fm);
		assertFalse(s.nodeRow);
		assertEquals(node.getStateAt(0), s.text);
		assertEquals(node.getMarginalAt(0), s.probability, 0.0001);
		assertTrue("probabilities are shown in percent: " + s.value, s.value.endsWith("%"));
		assertFalse(s.observed);
	}

	@Test
	public void findingMarksTheNodeAndTheObservedState() throws Exception {
		Fixture f = compiledTree();
		ProbabilisticNode node = (ProbabilisticNode) f.net.getNodes().get(0);
		node.addFinding(1);
		f.algorithm.propagate();
		f.tree.updateTree(false);
		DefaultMutableTreeNode nodeRow = treeNodeOf(f.tree, node);
		FontMetrics fm = f.tree.getFontMetrics(EvidenceTreeCellRenderer.stateFont());

		assertTrue(EvidenceTreeCellRenderer.describe(f.tree, nodeRow, false, fm).evidence);
		EvidenceTreeCellRenderer.Row observed = EvidenceTreeCellRenderer.describe(f.tree,
				nodeRow.getChildAt(1), true, fm);
		assertTrue(observed.observed);
		assertEquals(1.0, observed.probability, 1e-9);
		EvidenceTreeCellRenderer.Row other = EvidenceTreeCellRenderer.describe(f.tree, nodeRow.getChildAt(0),
				true, fm);
		assertFalse(other.observed);
		assertEquals(0.0, other.probability, 1e-9);
	}

	/** Likelihood weighting leaves zeros when no sample agrees with the evidence (#4153): they aren't probabilities. */
	@Test
	public void aNodeWithoutAnswerShowsNoNumber() throws Exception {
		Fixture f = compiledTree();
		ProbabilisticNode node = (ProbabilisticNode) f.net.getNodes().get(0);
		assertFalse(node.isWithoutAnswer());
		assertNull(f.tree.getImpossibleOptionsText());
		node.addFinding(0);
		node.initMarginalList();
		assertTrue(node.isWithoutAnswer());
		assertEquals("the status line", unbbayes.util.ResourceController.RS_GUI.getString("noAnswerStatus"), f.tree.getImpossibleOptionsText());
		f.tree.updateTree(true);
		FontMetrics fm = f.tree.getFontMetrics(EvidenceTreeCellRenderer.stateFont());
		DefaultMutableTreeNode nodeRow = treeNodeOf(f.tree, node);
		for (int state = 0; state < node.getStatesSize(); state++) {
			EvidenceTreeCellRenderer.Row row = EvidenceTreeCellRenderer.describe(f.tree, nodeRow.getChildAt(state), true, fm);
			assertEquals("?", row.value);
			assertTrue("no bar", Double.isNaN(row.probability));
			assertTrue(row.noNumber, row.noNumber.contains(node.getLabel()));
		}
		ProbabilisticNode other = (ProbabilisticNode) f.net.getNodes().get(1);
		assertTrue("other nodes keep theirs",
				EvidenceTreeCellRenderer.describe(f.tree, treeNodeOf(f.tree, other).getChildAt(0), true, fm).value.endsWith("%"));
	}

	/** An empty bar is how 0% looks, and here nobody knows the number (#4153). */
	@Test
	public void aCardRowWithoutAnswerHasNoBar() {
		assertTrue("0% has an empty bar", isBarPainted(false));
		assertFalse(isBarPainted(true));
	}

	private static boolean isBarPainted(boolean withoutAnswer) {
		UShapeState row = new UShapeState(new UCanvas(), null, 0, 0, 200, 20);
		row.setName("yes");
		row.setMarginal(0);
		row.setWithoutAnswer(withoutAnswer);
		BufferedImage image = new BufferedImage(200, 20, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = image.createGraphics();
		row.paintComponent(g);
		g.dispose();
		int middleOfTheBar = (int) (200 * (1 + NodeStyle.BAR_COLUMN) / 2);
		return image.getRGB(middleOfTheBar, 10) >>> 24 != 0;
	}

	@Test
	public void negativeFindingHighlightsNoState() throws Exception {
		Fixture f = compiledTree();
		ProbabilisticNode node = (ProbabilisticNode) f.net.getNodes().get(0);
		node.addFinding(0, true); // "not in state 0"
		f.algorithm.propagate();
		f.tree.updateTree(false);
		DefaultMutableTreeNode nodeRow = treeNodeOf(f.tree, node);
		FontMetrics fm = f.tree.getFontMetrics(EvidenceTreeCellRenderer.stateFont());
		assertTrue(EvidenceTreeCellRenderer.describe(f.tree, nodeRow, false, fm).evidence);
		for (int i = 0; i < nodeRow.getChildCount(); i++) {
			assertFalse(EvidenceTreeCellRenderer.describe(f.tree, nodeRow.getChildAt(i), true, fm).observed);
		}
	}

	/** With one of two options ruled out, the other one is the choice, so its row is the highlighted one (#3675). */
	@Test
	public void theOnlyOptionThatIsLeftIsHighlighted() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("one left");
		DecisionNode decision = new DecisionNode();
		decision.setName("D");
		decision.appendState("a");
		decision.appendState("b");
		net.addNode(decision);
		UtilityNode utility = new UtilityNode();
		utility.setName("U");
		PotentialTable table = (PotentialTable) utility.getProbabilityFunction();
		table.addVariable(utility);
		net.addNode(utility);
		net.addEdge(new Edge(decision, utility));
		table.setValue(0, 10);
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
		algorithm.run();
		decision.addFinding(0, true);
		algorithm.propagate();
		EvidenceTree tree = new EvidenceTree(net, new NetworkWindow(net));
		tree.updateTree(false);
		DefaultMutableTreeNode row = treeNodeOf(tree, decision);
		FontMetrics fm = tree.getFontMetrics(EvidenceTreeCellRenderer.stateFont());
		assertFalse(EvidenceTreeCellRenderer.describe(tree, row.getChildAt(0), true, fm).observed);
		assertTrue(EvidenceTreeCellRenderer.describe(tree, row.getChildAt(1), true, fm).observed);
	}

	@Test
	public void everyStateRowHasTheSameWidthSoBarsLineUp() throws Exception {
		Fixture f = compiledTree();
		EvidenceTreeCellRenderer renderer = renderer(f.tree);
		Set<Integer> widths = new HashSet<Integer>();
		DefaultMutableTreeNode root = (DefaultMutableTreeNode) f.tree.getModel().getRoot();
		for (int i = 0; i < root.getChildCount(); i++) {
			DefaultMutableTreeNode nodeRow = (DefaultMutableTreeNode) root.getChildAt(i);
			for (int j = 0; j < nodeRow.getChildCount(); j++) {
				Component c = renderer.getTreeCellRendererComponent(f.tree, nodeRow.getChildAt(j), false, false,
						true, 0, false);
				assertEquals(EvidenceTreeCellRenderer.STATE_ROW_HEIGHT, c.getPreferredSize().height);
				widths.add(c.getPreferredSize().width);
			}
		}
		assertEquals("state rows of different widths: " + widths, 1, widths.size());
	}

	@Test
	public void nameColumnIsTheWidestNameCapped() throws Exception {
		Fixture f = compiledTree();
		FontMetrics fm = f.tree.getFontMetrics(EvidenceTreeCellRenderer.stateFont());
		int widest = 0;
		for (Node n : f.net.getNodes()) {
			for (int i = 0; i < n.getStatesSize(); i++) {
				widest = Math.max(widest, fm.stringWidth(n.getStateAt(i)));
			}
		}
		assertEquals(Math.min(widest, EvidenceTreeCellRenderer.MAX_NAME_COLUMN), f.tree.getStateNameColumnWidth(fm));

		// a very long state name is capped (and drawn with an ellipsis)
		f.net.getNodes().get(0).setStateAt("a state name far too long for the narrow tree on the left", 0);
		f.tree.updateTree(false);
		assertEquals(EvidenceTreeCellRenderer.MAX_NAME_COLUMN, f.tree.getStateNameColumnWidth(fm));
	}

	// ------------------------------------------------------------------ painting

	private static BufferedImage paintRow(EvidenceTree tree, Object value, boolean leaf) {
		EvidenceTreeCellRenderer renderer = renderer(tree);
		Component c = renderer.getTreeCellRendererComponent(tree, value, false, false, leaf, 0, false);
		c.setSize(c.getPreferredSize());
		BufferedImage img = new BufferedImage(c.getWidth(), c.getHeight(), BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = img.createGraphics();
		c.paint(g);
		g.dispose();
		return img;
	}

	private static boolean contains(BufferedImage img, Color colour, int tolerance) {
		for (int y = 0; y < img.getHeight(); y++) {
			for (int x = 0; x < img.getWidth(); x++) {
				Color p = new Color(img.getRGB(x, y), true);
				if (p.getAlpha() >= 128 && Math.abs(p.getRed() - colour.getRed()) <= tolerance
						&& Math.abs(p.getGreen() - colour.getGreen()) <= tolerance
						&& Math.abs(p.getBlue() - colour.getBlue()) <= tolerance) {
					return true;
				}
			}
		}
		return false;
	}

	private void checkPaintsWithPalette(CanvasPalette palette) throws Exception {
		assertEquals(palette, CanvasPalette.current());
		Fixture f = compiledTree();
		ProbabilisticNode node = (ProbabilisticNode) f.net.getNodes().get(0);
		node.addFinding(0);
		f.algorithm.propagate();
		f.tree.updateTree(false);
		DefaultMutableTreeNode nodeRow = treeNodeOf(f.tree, node);

		// the observed state's bar is full, in the high end of the ramp
		BufferedImage state = paintRow(f.tree, nodeRow.getChildAt(0), true);
		int barMiddleY = state.getHeight() / 2;
		int barX = state.getWidth() - EvidenceTreeCellRenderer.PAD_X - EvidenceTreeCellRenderer.BAR_WIDTH / 2;
		assertEquals(palette.barColor(1.0), new Color(state.getRGB(barX, barMiddleY)));

		// the node row has the verde check mark and the badge-coloured glyph
		BufferedImage title = paintRow(f.tree, nodeRow, false);
		assertTrue("evidence check", contains(title, palette.evidence(), 8));
		assertTrue("type glyph", contains(title, palette.badge(NodeStyle.Kind.CHANCE), 40));
	}

	@Test
	public void paintsWithTheLightPalette() throws Exception {
		FlatLightLaf.setup();
		checkPaintsWithPalette(CanvasPalette.LIGHT);
	}

	@Test
	public void paintsWithTheDarkPalette() throws Exception {
		FlatDarkLaf.setup();
		checkPaintsWithPalette(CanvasPalette.DARK);
	}

	@Test
	public void trackShowsOnTheTreeBackgroundInBothThemes() {
		for (CanvasPalette p : new CanvasPalette[] {CanvasPalette.LIGHT, CanvasPalette.DARK}) {
			Color track = EvidenceTreeCellRenderer.trackColor(p);
			assertTrue("track must be translucent so it suits any background", track.getAlpha() < 80);
			assertTrue(track.getAlpha() > 10);
		}
	}

	// ------------------------------------------------------------------ icons

	@Test
	public void oldBitmapIconsAreNowThemedSvgs() {
		FlatLightLaf.setup();
		IconController icons = IconController.getInstance();
		for (ImageIcon icon : new ImageIcon[] {icons.getYellowBallIcon(), icons.getGreenBallIcon(),
				icons.getFolderSmallIcon(), icons.getFolderSmallDisabledIcon(), icons.getTableIcon()}) {
			assertNotNull(icon);
			assertTrue(icon + " should be an SVG", icon instanceof FlatSVGIcon);
		}
	}

	@Test
	public void tintedSvgPaintsInTheGivenColourOrIsNullWhenMissing() {
		FlatLightLaf.setup();
		ImageIcon red = SvgIcons.tinted(SvgIconsTest.SQUARE, 16, () -> new Color(200, 30, 40));
		assertTrue(contains(SvgIconsTest.paint(red), new Color(200, 30, 40), 2));
		assertEquals(null, SvgIcons.tinted("svgicons-test/no-such-icon.svg", 16, () -> Color.red));
	}

	@Test
	public void stateIconsFollowTheTheme() {
		FlatLightLaf.setup();
		ImageIcon state = IconController.getInstance().getYellowBallIcon();
		assertTrue(contains(SvgIconsTest.paint(state), CanvasPalette.LIGHT.badge(NodeStyle.Kind.CHANCE), 40));
		FlatDarkLaf.setup();
		// the same icon object repaints in the dark colours
		assertTrue(contains(SvgIconsTest.paint(state), CanvasPalette.DARK.badge(NodeStyle.Kind.CHANCE), 40));
		ImageIcon explanation = IconController.getInstance().getGreenBallIcon();
		assertTrue(contains(SvgIconsTest.paint(explanation), CanvasPalette.DARK.evidence(), 40));
	}
}
