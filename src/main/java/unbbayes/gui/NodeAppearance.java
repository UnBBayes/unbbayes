package unbbayes.gui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.ArrayList;
import java.util.List;
import java.util.ResourceBundle;
import java.util.function.BiFunction;

import javax.swing.JButton;
import javax.swing.JColorChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JToggleButton;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;
import unbbayes.draw.NodeStyle;
import unbbayes.prs.Node;
import unbbayes.prs.id.DecisionNode;

/**
 * The <i>Appearance</i> part of the node's panel (#2986): the node's own colour, the one of its kind or one of five others, and
 * <i>Another colour…</i>. Each change is one step of <i>Undo</i>. A colour of the user's own fills the box on the canvas.
 */
final class NodeAppearance extends JPanel {

	private static final long serialVersionUID = 1L;

	/** The colours beside the one of the node's kind, pale so that the text on them stays readable. */
	private static final int[] OTHERS = { 0xdcebff, 0xdff5e6, 0xffe3e4, 0xede5fd, 0xe6e9f0 };
	private static final int PURPLE = 4;
	private static final String[] NAMES = { "colourKind", "colourBlue", "colourGreen", "colourRed", "colourPurple", "colourGrey" };
	private static final int SIDE = 24;
	/** Around each square, room for the outline of the focus. */
	private static final int MARGIN = 5;

	private final transient GraphPane canvas;
	private final transient ResourceBundle words;
	private final JLabel title = new JLabel();
	private final JButton edit = NodeValueList.link("");
	private final JPanel colours = new JPanel();
	private final List<Swatch> swatches = new ArrayList<Swatch>();
	private final JButton other = NodeValueList.link("");
	private transient Node node;
	private boolean open;

	/** Asks for any colour, given the one the node has; null when the user cancels. A test puts its own here. */
	transient BiFunction<Node, Color, Color> chooser = (about, now) -> JColorChooser.showDialog(this,
			words().getString("nodePanelAnotherColourTitle"), now, false); // no transparency: a .net file keeps none

	NodeAppearance(GraphPane canvas, ResourceBundle words) {
		super(new BorderLayout(0, UIScale.scale(8)));
		this.canvas = canvas;
		this.words = words;
		setOpaque(false);
		setName("appearance");
		JPanel heading = new JPanel(new BorderLayout());
		heading.setOpaque(false);
		heading.add(title, BorderLayout.LINE_START);
		heading.add(edit, BorderLayout.LINE_END);
		add(heading, BorderLayout.NORTH);
		edit.setName("editAppearance");
		edit.addActionListener(e -> {
			open = !open;
			show(node);
		});
		colours.setOpaque(false);
		colours.setLayout(new BorderLayout(0, UIScale.scale(4)));
		JPanel row = new JPanel(new FlowLayout(FlowLayout.LEADING, 0, 0));
		row.setOpaque(false);
		for (int i = 0; i < NAMES.length; i++) {
			Swatch swatch = new Swatch(i);
			swatches.add(swatch);
			row.add(swatch);
		}
		colours.add(row, BorderLayout.NORTH);
		other.setName("anotherColour");
		other.addActionListener(e -> {
			Color chosen = chooser.apply(node, node.getColor());
			if (chosen != null) {
				colour(0xff000000 | chosen.getRGB());
			}
		});
		JPanel line = new JPanel(new BorderLayout());
		line.setOpaque(false);
		line.add(other, BorderLayout.LINE_START);
		colours.add(line, BorderLayout.SOUTH);
		add(colours, BorderLayout.CENTER);
	}

	private ResourceBundle words() {
		return words;
	}

	@Override
	public java.awt.Dimension getMaximumSize() {
		return new java.awt.Dimension(Integer.MAX_VALUE, getPreferredSize().height);
	}

	/** Shows the part for a node; for another node it starts closed. */
	void show(Node shown) {
		if (node != shown) {
			node = shown;
			open = false;
		}
		if (node == null) {
			return;
		}
		title.setText(words.getString("nodePanelAppearance"));
		title.setFont(PartButton.font(Font.BOLD, 13f));
		edit.setText(words.getString(open ? "nodePanelDone" : "nodePanelEdit"));
		edit.getAccessibleContext().setAccessibleName(edit.getText() + " " + title.getText());
		other.setText(words.getString("nodePanelAnotherColour"));
		colours.setVisible(open);
		int rgb = node.getColor().getRGB();
		boolean found = false; // one at most; none after Another colour
		for (Swatch swatch : swatches) { // no button group, which would let Tab reach only one of them
			swatch.setVisible(swatch.offered());
			boolean its = !found && swatch.offered() && new Color(swatch.rgb()).getRGB() == rgb;
			swatch.setSelected(its);
			found |= its;
		}
		revalidate();
		repaint();
	}

	private void colour(int rgb) {
		canvas.recolourNode(node, rgb);
		show(node);
	}

	/** One colour: a small square, ringed when it is the node's. */
	private final class Swatch extends JToggleButton {
		private static final long serialVersionUID = 1L;
		private final int index;

		Swatch(int index) {
			this.index = index;
			setName("colour" + index);
			setContentAreaFilled(false);
			setBorderPainted(false);
			setFocusPainted(false);
			setPreferredSize(UIScale.scale(new java.awt.Dimension(SIDE + 2 * MARGIN, SIDE + 2 * MARGIN)));
			setToolTipText(words.getString(NAMES[index]));
			getAccessibleContext().setAccessibleName(words.getString(NAMES[index]));
			addActionListener(e -> colour(rgb()));
		}

		/** A decision's own colour is as good as the purple one, which it therefore doesn't offer. */
		boolean offered() {
			return index != PURPLE || !(node instanceof DecisionNode);
		}

		/** The colour the node gets: the first swatch gives it back the one of its kind. */
		int rgb() {
			return index == 0 ? node.getDefaultColorRGB() : 0xff000000 | OTHERS[index - 1];
		}

		@Override
		protected void paintComponent(Graphics g) {
			if (node == null) {
				return;
			}
			Graphics2D g2 = (Graphics2D) g.create();
			g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			CanvasPalette palette = CanvasPalette.current();
			int at = UIScale.scale(MARGIN), side = UIScale.scale(SIDE), arc = UIScale.scale(8);
			NodeShape shape = NodeShape.of(node);
			// the canvas draws an explanation node grey
			g2.setColor(index != 0 ? new Color(rgb())
					: palette.fill(node.getInformationType() == Node.EXPLANATION_TYPE ? CanvasPalette.MFragNode.INPUT : shape.getPair()));
			g2.fillRoundRect(at, at, side, side, arc, arc);
			g2.setColor(isSelected() ? palette.accent() : palette.outline()); // blue means: the node's colour
			g2.setStroke(new java.awt.BasicStroke(UIScale.scale(isSelected() ? 2.5f : 1f)));
			g2.drawRoundRect(at, at, side, side, arc, arc);
			g2.dispose();
			if (isFocusOwner()) {
				PartRow.paintOutline(g, new java.awt.Rectangle(at, at, side, side), UIScale.scale(4f));
			}
		}
	}
}
