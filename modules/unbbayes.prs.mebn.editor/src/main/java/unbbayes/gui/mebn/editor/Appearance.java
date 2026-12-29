package unbbayes.gui.mebn.editor;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;

import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JToggleButton;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;
import unbbayes.prs.Node;

/** The colour of the selected nodes, in the inspector (#2878): six colours, of which the first is that of their kind, and any other. */
class Appearance extends JPanel {

	private static final long serialVersionUID = 1L;

	/** The five after the colour of the kind. They are the same in light and in dark; {@link CanvasPalette#textOn} finds the text's. */
	private static final Color[] OTHERS = {new Color(0xDCEBFF), new Color(0xDDF5E3), new Color(0xFDE2E1), new Color(0xEDE4FF),
			new Color(0xE5E9EF)};
	private static final String[] NAMES = {"colourOfKind", "colourBlue", "colourGreen", "colourRed", "colourPurple", "colourGrey"};

	/** What the panel asks for. */
	interface Commands {

		/** @param colour null for the colour of each node's kind */
		void setColour(List<Node> nodes, Color colour);

		/** Asks for any other colour. */
		void chooseColour(List<Node> nodes);
	}

	private final transient List<Node> nodes;
	private final JButton open;
	private final JPanel colours = PartPanel.column();
	private final List<JToggleButton> buttons = new ArrayList<JToggleButton>();
	private final Words words;

	Appearance(List<Node> nodes, Words words, Commands commands) {
		this.nodes = nodes;
		this.words = words;
		setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
		setOpaque(false);
		open = Look.link("colour", words.get("colour"));
		open.addActionListener(e -> setOpen(!colours.isVisible()));
		PartPanel.addTo(this, 0, PartPanel.title(words.get("appearance"), open));
		WrapRow row = new WrapRow();
		for (int i = 0; i < NAMES.length; i++) {
			Color colour = i == 0 ? null : OTHERS[i - 1];
			JToggleButton button = new JToggleButton(new Swatch(colour));
			button.setName(NAMES[i]);
			button.setToolTipText(words.get(NAMES[i]));
			button.getAccessibleContext().setAccessibleName(words.get(NAMES[i]));
			button.putClientProperty("JButton.buttonType", "borderless");
			button.putClientProperty("FlatLaf.style", "margin:2,2,2,2;selectedBackground:null;toolbar.selectedBackground:null");
			button.addActionListener(e -> {
				commands.setColour(nodes, colour);
				refresh(); // a click on the chosen one doesn't take it off
			});
			buttons.add(button);
			row.add(button);
		}
		PartPanel.addTo(colours, 4, row);
		PartPanel.addTo(colours, 2, PartPanel.note("colourLine", words.get("colourLine")));
		JButton another = Look.link("anotherColour", words.get("anotherColour"));
		another.addActionListener(e -> commands.chooseColour(nodes));
		PartPanel.addTo(colours, 4, another);
		colours.setVisible(false);
		PartPanel.addTo(this, 0, colours);
		refresh();
	}

	/** Shows or hides the colours. */
	final void setOpen(boolean shown) {
		colours.setVisible(shown);
		open.setText(words.get(shown ? "done" : "colour"));
		revalidate();
		repaint();
	}

	/** @return the first of the colours, for the focus */
	Component getFirst() {
		return buttons.get(0);
	}

	/** Marks the colour that all the nodes have. */
	final void refresh() {
		for (int i = 0; i < buttons.size(); i++) {
			Color colour = i == 0 ? null : OTHERS[i - 1];
			boolean all = true;
			for (Node node : nodes) {
				Color own = NodeLook.ownColour(Part.of(node), node);
				all &= colour == null ? own == null : colour.equals(own);
			}
			buttons.get(i).setSelected(all);
		}
	}

	/** A small square of the colour; the chosen one has the accent's outline, which is wider. */
	private class Swatch implements Icon {

		private final Color colour;

		Swatch(Color colour) {
			this.colour = colour;
		}

		@Override
		public void paintIcon(Component c, Graphics g0, int x, int y) {
			Graphics2D g = (Graphics2D) g0.create();
			g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
			g.translate(x, y);
			g.scale(UIScale.scale(1f), UIScale.scale(1f));
			CanvasPalette palette = CanvasPalette.current();
			Part kind = Part.of(nodes.get(0));
			boolean chosen = ((JToggleButton) c).isSelected();
			RoundRectangle2D square = new RoundRectangle2D.Double(2, 2, 20, 20, 7, 7);
			g.setColor(colour == null ? NodeLook.fill(kind, palette) : colour);
			g.fill(square);
			g.setColor(chosen ? palette.accent() : colour == null ? NodeLook.line(kind, palette) : palette.outline());
			g.setStroke(new BasicStroke(chosen ? 2.5f : 1f));
			g.draw(square);
			g.dispose();
		}

		@Override
		public int getIconWidth() {
			return UIScale.scale(24);
		}

		@Override
		public int getIconHeight() {
			return UIScale.scale(24);
		}
	}
}
