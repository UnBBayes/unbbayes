package unbbayes.gui.mebn.editor;

import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.LayoutManager;

import javax.swing.JLabel;
import javax.swing.JLayeredPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.UCanvas;
import unbbayes.gui.ZoomBox;

/** The MFrag canvas with the legend of the node shapes and the zoom's buttons on its bottom corners (issue #4744). */
class CanvasCorner extends JLayeredPane {

	private static final long serialVersionUID = 1L;

	/** The legend hides under this height. */
	private static final int LEGEND_FROM = 400;

	private final JScrollPane scroll;
	private final ZoomBox zoom;
	private final JPanel legend = new JPanel();
	private final LayoutManager oneLine = new FlowLayout(FlowLayout.LEFT, UIScale.scale(12), 0);
	/** For a narrow canvas, or long words. */
	private final LayoutManager twoLines = new GridLayout(2, 2, UIScale.scale(12), UIScale.scale(4));

	CanvasCorner(JScrollPane scroll, UCanvas canvas, Words words) {
		this.scroll = scroll;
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
		int room = getWidth() - box.width - beside - UIScale.scale(24);
		legend.setLayout(oneLine);
		if (legend.getPreferredSize().width > room) {
			legend.setLayout(twoLines);
		}
		Dimension words = legend.getPreferredSize();
		legend.setVisible(getHeight() >= UIScale.scale(LEGEND_FROM) && words.width <= room);
		int middle = getHeight() - beside - box.height / 2; // level with the buttons, or ending where they do
		int top = Math.min(middle - words.height / 2, getHeight() - beside - words.height);
		legend.setBounds(UIScale.scale(12), top, words.width, words.height);
		legend.validate();
	}
}
