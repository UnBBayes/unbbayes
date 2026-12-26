package unbbayes.gui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.util.EnumMap;
import java.util.Map;

import javax.swing.ImageIcon;
import javax.swing.JTree;
import javax.swing.UIManager;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeCellRenderer;

import unbbayes.actions.NumericNodes;
import unbbayes.draw.CanvasPalette;
import unbbayes.draw.NodeStyle;
import unbbayes.prs.Node;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.id.DecisionNode;

/**
 * Draws the rows of the {@link EvidenceTree} (the list of nodes and their marginals left of
 * the compiled view) in the style of the canvas cards (issue #33).
 * <ul>
 * <li>A <b>node row</b> shows the node's type as a small SVG glyph in the canvas badge colour
 * (a pill-like ellipse for chance, a rectangle for decision, a diamond for utility nodes),
 * the name in bold, and the verde check mark of the cards when the node has evidence.</li>
 * <li>A <b>state row</b> shows the state name, the value right-aligned in the muted text
 * colour, and for probabilities a rounded bar on a track coloured along the azul&rarr;verde
 * ramp, the same as a state row of a compiled-view card. The observed state of a node with
 * evidence gets a tinted background and a bold name. Every state row of the tree has the
 * same columns, so the bars line up.</li>
 * </ul>
 * The row texts are still the strings {@link EvidenceTree} has always stored
 * ({@code "name: value"}); this renderer only parses them (see {@link StateLabel}), so the
 * tree's behaviour and its public API are unchanged. Colours come from
 * {@link CanvasPalette#current()} at paint time, so a theme switch needs no rebuild.
 * <p>
 * It extends {@link DefaultTreeCellRenderer} so that the selection colours of the look and
 * feel, and code that expects that type, keep working.
 */
public class EvidenceTreeCellRenderer extends DefaultTreeCellRenderer {

	private static final long serialVersionUID = 1L;

	/** Height of a node row. */
	public static final int NODE_ROW_HEIGHT = 24;
	/** Height of a state row. */
	public static final int STATE_ROW_HEIGHT = 20;
	/** Size of the node-type glyph. */
	public static final int GLYPH_SIZE = 14;
	/** Diameter of the evidence check mark on a node row. */
	public static final int CHECK_SIZE = 13;
	/** Horizontal padding at both ends of a row. */
	public static final int PAD_X = 4;
	/** Gap between the columns of a row. */
	public static final int GAP = 8;
	/** Width of the probability bar of a state row. */
	public static final int BAR_WIDTH = 64;
	/** Widest state-name column; longer names get an ellipsis. */
	public static final int MAX_NAME_COLUMN = 160;
	/** Text the value column is measured with: the widest probability the tree shows. */
	static final String WIDEST_VALUE = "100.00%";

	private static final java.util.ResourceBundle GUI = unbbayes.util.ResourceController.RS_GUI;

	/** Node-type glyphs, tinted with the canvas badge colours; built on first use. */
	private static Map<NodeStyle.Kind, ImageIcon> glyphs;
	/** Glyph of explanation nodes, in the muted text colour (they were "disabled" folders). */
	private static ImageIcon explanationGlyph;

	/** The tree being rendered, set by {@link #getTreeCellRendererComponent}. */
	private transient JTree tree;
	/** What the current row shows. */
	private transient Row row;

	/** What a row of the tree shows, worked out in {@link #getTreeCellRendererComponent}. */
	static final class Row {
		/** True for a node row, false for a state row. */
		boolean nodeRow;
		/** Node row: the node's label. State row: the state name. */
		String text;
		/** Node row: the node type; state rows: the type of their node. */
		NodeStyle.Kind kind = NodeStyle.Kind.CHANCE;
		/** Node row: whether the node is an explanation node. */
		boolean explanation;
		/** Node row: whether the node has evidence (a finding or likelihood). */
		boolean evidence;
		/** State row: the value as shown, e.g. "57.6%", "28" or "**". */
		String value = "";
		/** State row: the probability in [0, 1] for the bar, or NaN for no bar. */
		double probability = Double.NaN;
		/** State row: whether this is the observed state of a node with evidence. */
		boolean observed;
		/** State row: width of the state-name column, the same for every state row. */
		int nameColumn;
		/** State row: the widest word of the tree in the value column, or null if there are only numbers (#3490). */
		String widestWord;
		/** State row: why there is no number, or null if there is one or if a finding waits to be propagated (#3490). */
		String noNumber;
		/** State row: whether it says something about a number, in words, and so can use the place of the bar (#4031). */
		boolean words;
		/** Node row: whether the node is a number, which has a small curve in front of its name (#4031). */
		boolean number;
		/** State row: the widest value that a row of the tree can have. */
		String widestValue = WIDEST_VALUE;
	}

	/**
	 * A state row's text as {@link EvidenceTree} stores it, {@code "name: value"}, split into
	 * its parts. The value may be a number (a probability in percent, or an expected utility
	 * for decision nodes) or a marker such as {@code "**"} or {@code "*"} that the tree puts
	 * there until the next propagation.
	 */
	public static final class StateLabel {
		/** The state name. */
		public final String name;
		/** The value text, trimmed; empty if the label has no colon. */
		public final String value;
		/** The value as a number, or NaN if it is not one. */
		public final double number;

		StateLabel(String name, String value, double number) {
			this.name = name;
			this.value = value;
			this.number = number;
		}

		/**
		 * Splits a label at its last colon (state names may contain colons; values never do).
		 * A decimal comma, as written by {@link EvidenceTree#setNumberFormat} with some
		 * locales, is read as a point.
		 *
		 * @param label the text of a state row; null is read as empty
		 * @return the parts, never null
		 */
		public static StateLabel parse(String label) {
			String text = label == null ? "" : label;
			int colon = text.lastIndexOf(':');
			if (colon < 0) {
				return new StateLabel(text.trim(), "", Double.NaN);
			}
			String value = text.substring(colon + 1).trim();
			return new StateLabel(text.substring(0, colon).trim(), value, parseNumber(value));
		}

		private static double parseNumber(String value) {
			if (value.isEmpty()) {
				return Double.NaN;
			}
			String v = value.indexOf('.') < 0 ? value.replace(',', '.') : value;
			try {
				return Double.parseDouble(v);
			} catch (NumberFormatException e) {
				return Double.NaN;
			}
		}
	}

	/**
	 * Works out what a tree row shows.
	 *
	 * @param tree  the evidence tree (gives the node of a row); may be any JTree, rows of
	 *              unknown nodes are then drawn as plain chance nodes
	 * @param value the tree node of the row
	 * @param leaf  whether the row is a leaf (a state)
	 * @param fm    metrics of the (bold) state font, for the name column
	 */
	static Row describe(JTree tree, Object value, boolean leaf, FontMetrics fm) {
		Row r = new Row();
		DefaultMutableTreeNode treeNode = value instanceof DefaultMutableTreeNode ? (DefaultMutableTreeNode) value : null;
		Object userObject = treeNode != null ? treeNode.getUserObject() : value;
		EvidenceTree evidenceTree = tree instanceof EvidenceTree ? (EvidenceTree) tree : null;
		if (!leaf || treeNode == null) {
			r.nodeRow = true;
			r.text = String.valueOf(userObject);
			Node node = evidenceTree != null && treeNode != null ? evidenceTree.getNodeMap(treeNode) : null;
			if (node != null) {
				r.kind = kindOf(node);
				r.explanation = node.getInformationType() == Node.EXPLANATION_TYPE;
				r.evidence = evidenceTree.hasEvidence(node);
				r.number = NumericNodes.isNumber(node);
			}
			return r;
		}
		StateLabel label = StateLabel.parse(String.valueOf(userObject));
		r.text = label.name;
		r.value = label.value;
		DefaultMutableTreeNode parent = (DefaultMutableTreeNode) treeNode.getParent();
		Node node = evidenceTree != null && parent != null ? evidenceTree.getNodeMap(parent) : null;
		boolean probabilistic = node == null || node.getType() == Node.PROBABILISTIC_NODE_TYPE;
		if (node != null) {
			r.kind = kindOf(node);
		}
		if (node != null && NumericNodes.isNumber(node)) {
			r.words = true;
			r.nameColumn = evidenceTree.getStateNameColumnWidth(fm);
			return r;
		}
		if (probabilistic && !Double.isNaN(label.number)) {
			// the tree stores percentages
			r.probability = Math.max(0, Math.min(1, label.number / 100.0));
			r.value = label.value + "%";
		}
		if (node instanceof TreeVariable && parent != null) {
			TreeVariable variable = (TreeVariable) node;
			int index = parent.getIndex(treeNode);
			// as on the cards: the state of a hard finding; a negative finding ("not this
			// state") shows 0 there and is not highlighted
			r.observed = node instanceof DecisionNode ? index == ((DecisionNode) node).getChoice()
					: variable.hasEvidence() && !variable.hasLikelihood() && index == variable.getEvidence() && !(r.probability == 0);
			if (evidenceTree != null && index < node.getStatesSize() && r.value.equals(evidenceTree.withoutNumber(node, index))) {
				r.noNumber = evidenceTree.noNumberTooltip(node, index);
			}
		}
		if (evidenceTree != null && evidenceTree.isAnyApproximate()) {
			r.widestValue = NumberTexts.CLOSE + " " + WIDEST_VALUE; // in every row, so that the bars stay in line
		}
		if (evidenceTree != null && node != null && !Double.isNaN(label.number) && evidenceTree.isApproximate(node)) {
			r.value = NumberTexts.CLOSE + " " + r.value;
		}
		r.widestWord = evidenceTree != null && evidenceTree.hasImpossibleOptions()
				? GUI.getString("optionImpossible") : null;
		r.nameColumn = evidenceTree != null ? evidenceTree.getStateNameColumnWidth(fm)
				: Math.min(MAX_NAME_COLUMN, fm.stringWidth(r.text));
		return r;
	}

	/** The canvas kind of a node, by its type. */
	static NodeStyle.Kind kindOf(Node node) {
		switch (node.getType()) {
		case Node.DECISION_NODE_TYPE:
			return NodeStyle.Kind.DECISION;
		case Node.UTILITY_NODE_TYPE:
			return NodeStyle.Kind.UTILITY;
		default:
			return NodeStyle.Kind.CHANCE;
		}
	}

	/** True if the node has a finding or a likelihood (soft) evidence. */
	static boolean hasEvidence(Node node) {
		return node instanceof TreeVariable
				&& (((TreeVariable) node).hasEvidence() || ((TreeVariable) node).hasLikelihood());
	}

	@Override
	public Component getTreeCellRendererComponent(JTree tree, Object value, boolean sel, boolean expanded,
			boolean leaf, int rowIndex, boolean hasFocus) {
		// lets the look and feel pick the text colour for selected / unselected rows
		super.getTreeCellRendererComponent(tree, value, sel, expanded, leaf, rowIndex, hasFocus);
		this.tree = tree;
		// measured in bold: the observed state is drawn bold and must fit the column too
		this.row = describe(tree, value, leaf, getFontMetrics(stateFont().deriveFont(Font.BOLD)));
		setIcon(null);
		getAccessibleContext().setAccessibleName(row.nodeRow || !row.value.contains(NumberTexts.CLOSE) ? null
				: row.text + ": " + row.value.replace(NumberTexts.CLOSE, GUI.getString("closeSpoken")));
		setToolTipText(row.nodeRow ? null : row.noNumber != null ? row.noNumber : row.text + ": " + row.value);
		return this;
	}

	/** Font of state rows: the canvas state font, one point larger for a list. */
	static Font stateFont() {
		return NodeStyle.stateFont().deriveFont(12f);
	}

	/** Font of node rows: the canvas title font. */
	static Font nodeFont() {
		return NodeStyle.titleFont();
	}

	@Override
	public Dimension getPreferredSize() {
		if (row == null) {
			return super.getPreferredSize();
		}
		return row.nodeRow ? new Dimension(nodeRowWidth(row, getFontMetrics(nodeFont())), NODE_ROW_HEIGHT)
				: new Dimension(stateRowWidth(row, getFontMetrics(stateFont())), STATE_ROW_HEIGHT);
	}

	/**
	 * The width of a node row: glyph, name and room for the evidence check mark. The room is
	 * kept even without evidence: adding a finding only reloads the node's states, so the
	 * node row keeps the width it was laid out with.
	 */
	static int nodeRowWidth(Row r, FontMetrics fm) {
		return PAD_X + GLYPH_SIZE + 6 + fm.stringWidth(r.text) + GAP + CHECK_SIZE + PAD_X;
	}

	/**
	 * The width of a state row: name column, value column and bar column. Every state row
	 * has the same width, so values and bars line up; rows without a bar (utilities, or a
	 * pending "**") leave the bar column empty.
	 */
	static int stateRowWidth(Row r, FontMetrics fm) {
		if (r.words) {
			return PAD_X + Math.max(r.nameColumn + GAP + Math.max(fm.stringWidth(WIDEST_VALUE) + GAP + BAR_WIDTH, fm.stringWidth(r.value)),
					fm.stringWidth(r.text) + GAP + fm.stringWidth(r.value)) + PAD_X;
		}
		return PAD_X + r.nameColumn + GAP + valueColumn(r, fm) + GAP + BAR_WIDTH + PAD_X;
	}

	/** The width of the value column. The word for an impossible option can be wider than any number (#3490). */
	private static int valueColumn(Row r, FontMetrics fm) {
		int numbers = Math.max(fm.stringWidth(r.widestValue), fm.stringWidth(r.value));
		return r.widestWord == null ? numbers : Math.max(numbers, fm.stringWidth(r.widestWord));
	}

	@Override
	public void paint(Graphics g) {
		// DefaultTreeCellRenderer.paint draws the label and its selection box; this renderer
		// draws everything itself, and FlatLaf paints the selection across the whole row.
		paintComponent(g);
	}

	@Override
	protected void paintComponent(Graphics g) {
		if (row == null) {
			super.paintComponent(g);
			return;
		}
		Graphics2D g2 = (Graphics2D) g.create();
		try {
			g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
			if (selected && !Boolean.TRUE.equals(UIManager.get("Tree.wideSelection"))
					&& getBackgroundSelectionColor() != null) {
				// look and feels without FlatLaf's full-width selection: draw it here
				g2.setColor(getBackgroundSelectionColor());
				g2.fillRect(0, 0, getWidth(), getHeight());
			}
			CanvasPalette palette = CanvasPalette.current();
			if (row.nodeRow) {
				paintNodeRow(g2, palette);
			} else {
				paintStateRow(g2, palette);
			}
		} finally {
			g2.dispose();
		}
	}

	/** True if the row is selected and the look and feel paints it with a strong colour. */
	private boolean onSelection() {
		Color bg = getBackgroundSelectionColor();
		return selected && bg != null && CanvasPalette.contrast(getForeground(), bg) >= 3;
	}

	/** The sign of a number: a small bell, as wide as the other glyphs. */
	private static void paintCurve(Graphics2D g2, double x, double middle, Color color) {
		Path2D.Double bell = new Path2D.Double();
		double bottom = middle + 4;
		bell.moveTo(x, bottom);
		bell.curveTo(x + 4.5, bottom, x + 4, middle - 5, x + GLYPH_SIZE / 2.0, middle - 5);
		bell.curveTo(x + GLYPH_SIZE - 4, middle - 5, x + GLYPH_SIZE - 4.5, bottom, x + GLYPH_SIZE, bottom);
		g2.setColor(color);
		g2.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
		g2.draw(bell);
	}

	private void paintNodeRow(Graphics2D g2, CanvasPalette palette) {
		int h = getHeight();
		ImageIcon glyph = glyph(row.kind, row.explanation);
		int x = PAD_X;
		if (row.number) {
			paintCurve(g2, x, h / 2.0, palette.badge(NodeStyle.Kind.CHANCE));
		} else if (glyph != null) {
			glyph.paintIcon(this, g2, x, (h - glyph.getIconHeight()) / 2);
		}
		x += GLYPH_SIZE + 6;
		g2.setFont(nodeFont());
		FontMetrics fm = g2.getFontMetrics();
		g2.setColor(onSelection() ? getForeground() : palette.text());
		int baseline = (h - fm.getHeight()) / 2 + fm.getAscent();
		g2.drawString(row.text, x, baseline);
		if (row.evidence) {
			int cx = x + fm.stringWidth(row.text) + GAP;
			NodeStyle.paintCheck(g2, cx, (h - CHECK_SIZE) / 2.0, CHECK_SIZE, palette.evidence(),
					palette.isDarkPalette() ? palette.canvas() : java.awt.Color.white);
		}
	}

	private void paintStateRow(Graphics2D g2, CanvasPalette palette) {
		int w = getWidth(), h = getHeight();
		boolean onSel = onSelection();
		if (row.observed && !onSel) {
			// the same tint as the observed row of a card
			g2.setColor(NodeStyle.withAlpha(palette.evidence(), palette.isDarkPalette() ? 40 : 30));
			g2.fill(new RoundRectangle2D.Double(0, 1, w, h - 2, 8, 8));
		}
		Font font = stateFont();
		if (row.observed) {
			font = font.deriveFont(Font.BOLD);
		}
		g2.setFont(font);
		FontMetrics fm = g2.getFontMetrics();
		int baseline = (h - fm.getHeight()) / 2 + fm.getAscent();

		int barX = w - PAD_X - BAR_WIDTH;
		int valueRight = row.words ? w - PAD_X : barX - GAP;
		// the columns are laid out with the regular font (see stateRowWidth), also on the
		// bold observed row, so its value and bar stay in line with the others
		FontMetrics plain = g2.getFontMetrics(stateFont());
		int nameRight = valueRight - (row.words ? plain.stringWidth(row.value) : valueColumn(row, plain)) - GAP;

		g2.setColor(onSel ? getForeground() : palette.text());
		g2.drawString(NodeStyle.fit(fm, row.text, Math.max(0, nameRight - PAD_X)), PAD_X, baseline);
		g2.setColor(onSel ? getForeground() : (row.observed || row.noNumber != null ? palette.text() : palette.mutedText()));
		g2.drawString(row.value, valueRight - fm.stringWidth(row.value), baseline);

		if (!Double.isNaN(row.probability)) {
			int barY = (h - NodeStyle.BAR_HEIGHT) / 2;
			g2.setColor(trackColor(palette));
			g2.fill(new RoundRectangle2D.Double(barX, barY, BAR_WIDTH, NodeStyle.BAR_HEIGHT, NodeStyle.BAR_HEIGHT,
					NodeStyle.BAR_HEIGHT));
			int fill = NodeStyle.barFill(row.probability, BAR_WIDTH);
			if (fill > 0) {
				g2.setColor(palette.barColor(row.probability));
				g2.fill(new RoundRectangle2D.Double(barX, barY, fill, NodeStyle.BAR_HEIGHT, NodeStyle.BAR_HEIGHT,
						NodeStyle.BAR_HEIGHT));
			}
		}
	}

	/**
	 * The empty track of a bar. The cards use {@link CanvasPalette#divider()} on their
	 * surface; the tree sits on the panel background instead, so the track is the text
	 * colour made faint, which shows on any background.
	 */
	static Color trackColor(CanvasPalette palette) {
		return NodeStyle.withAlpha(palette.text(), palette.isDarkPalette() ? 38 : 26);
	}

	/**
	 * The glyph of a node row: the node-type SVG in the badge colour of that type, or in the
	 * muted text colour for explanation nodes.
	 */
	static synchronized ImageIcon glyph(NodeStyle.Kind kind, boolean explanation) {
		if (glyphs == null) {
			glyphs = new EnumMap<NodeStyle.Kind, ImageIcon>(NodeStyle.Kind.class);
			glyphs.put(NodeStyle.Kind.CHANCE, tinted("bn-node-probabilistic", NodeStyle.Kind.CHANCE));
			glyphs.put(NodeStyle.Kind.DECISION, tinted("bn-node-decision", NodeStyle.Kind.DECISION));
			glyphs.put(NodeStyle.Kind.UTILITY, tinted("bn-node-utility", NodeStyle.Kind.UTILITY));
			explanationGlyph = SvgIcons.tinted(SvgIcons.UNBBAYES_DIR + "bn-node-probabilistic.svg", GLYPH_SIZE,
					() -> CanvasPalette.current().mutedText());
		}
		return explanation ? explanationGlyph : glyphs.get(kind);
	}

	private static ImageIcon tinted(String name, final NodeStyle.Kind kind) {
		return SvgIcons.tinted(SvgIcons.UNBBAYES_DIR + name + ".svg", GLYPH_SIZE,
				() -> CanvasPalette.current().badge(kind));
	}
}
