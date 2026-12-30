package unbbayes.gui.mebn.editor;

import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.GridLayout;
import java.awt.LayoutManager;
import java.awt.Rectangle;

import javax.swing.JLabel;
import javax.swing.JLayeredPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.UCanvas;
import unbbayes.draw.UShape;
import unbbayes.draw.UShapeLine;
import unbbayes.gui.ZoomBox;

/** The MFrag canvas with the legend of the node shapes and the zoom's buttons on its bottom corners (issue #4744). */
class CanvasCorner extends JLayeredPane {

	private static final long serialVersionUID = 1L;

	/** The legend hides under this height. */
	private static final int LEGEND_FROM = 400;

	private final JScrollPane scroll;
	private final ZoomBox zoom;
	private final UCanvas canvas;
	private final JPanel legend = new JPanel() {

		private static final long serialVersionUID = 1L;

		/** A change of the theme: the words take the new theme's colour, also while the legend is hidden (#4819). */
		@Override
		public void updateUI() {
			super.updateUI();
			for (Component entry : getComponents()) {
				Look.theme(entry, Font.PLAIN, -1, true);
			}
		}
	};
	/** Whether there is room for the legend. */
	private boolean fits;
	private final LayoutManager oneLine = new FlowLayout(FlowLayout.LEFT, UIScale.scale(12), 0);
	/** For a narrow canvas, or long words. */
	private final LayoutManager twoLines = new GridLayout(2, 2, UIScale.scale(12), UIScale.scale(4));

	CanvasCorner(JScrollPane scroll, UCanvas canvas, Words words) {
		this.scroll = scroll;
		this.canvas = canvas;
		this.zoom = new ZoomBox(canvas);
		legend.setName("canvasLegend");
		legend.setOpaque(false);
		for (Part part : new Part[] { Part.RESIDENT, Part.INPUT, Part.CONTEXT, Part.VARIABLE }) {
			JLabel entry = new JLabel(words.get("legend" + part.name()), new PartIcon(part), JLabel.LEFT);
			Look.theme(entry, Font.PLAIN, -1, true);
			legend.add(entry);
		}
		add(scroll, DEFAULT_LAYER);
		add(legend, PALETTE_LAYER);
		add(zoom, PALETTE_LAYER);
	}

	@Override
	public Dimension getPreferredSize() {
		return scroll.getPreferredSize();
	}

	@Override
	public void doLayout() {
		scroll.setBounds(0, 0, getWidth(), getHeight());
		int beside = UIScale.scale(26); // clear of the scroll bars
		Dimension box = zoom.getPreferredSize();
		zoom.setBounds(getWidth() - box.width - beside, getHeight() - box.height - beside, box.width, box.height);
		int room = getWidth() - box.width - beside - UIScale.scale(32);
		legend.setLayout(oneLine);
		boolean wraps = legend.getPreferredSize().width > room;
		if (wraps) {
			legend.setLayout(twoLines);
		}
		Dimension words = legend.getPreferredSize();
		fits = getHeight() >= UIScale.scale(LEGEND_FROM) && words.width <= room;
		int middle = getHeight() - beside - box.height / 2; // level with the buttons, or ending where they do
		int top = Math.min(middle - words.height / 2, getHeight() - beside - words.height);
		int left = UIScale.scale(20) - (wraps ? 0 : UIScale.scale(12)); // under the title; the one line starts with its gap
		legend.setBounds(left, top, words.width, words.height);
		legend.setVisible(fits && !isUnderANode());
		legend.validate();
	}

	/** The legend has no background, so it gives way to a node that is under it: the words would cross. */
	private boolean isUnderANode() {
		for (Component shape : canvas.getComponents()) {
			if (shape instanceof UShape && !(shape instanceof UShapeLine) && shape.isVisible() && shape.getWidth() > 0) {
				double zoom = canvas.getZoom();
				Rectangle shown = new Rectangle((int) (shape.getX() * zoom), (int) (shape.getY() * zoom),
						(int) Math.ceil(shape.getWidth() * zoom), (int) Math.ceil(shape.getHeight() * zoom));
				if (SwingUtilities.convertRectangle(canvas, shown, this).intersects(legend.getBounds())) {
					return true;
				}
			}
		}
		return false;
	}

	@Override
	protected void paintChildren(Graphics g) {
		// painted again whenever the canvas under it scrolls, zooms or has a node moved
		boolean show = fits && !isUnderANode();
		if (show != legend.isVisible()) {
			SwingUtilities.invokeLater(() -> legend.setVisible(fits && !isUnderANode()));
		}
		super.paintChildren(g);
	}
}
