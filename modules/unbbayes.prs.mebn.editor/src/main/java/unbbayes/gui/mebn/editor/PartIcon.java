package unbbayes.gui.mebn.editor;

import java.awt.BasicStroke;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Line2D;

import javax.swing.Icon;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;
import unbbayes.prs.mebn.ResidentNode;

/** The small shape of an MFrag, an entity type, an entity or a kind of node. It reads the palette when it paints, so it follows the theme. */
class PartIcon implements Icon {

	private static final int WIDTH = 18, HEIGHT = 14;

	private final Part part;
	private final boolean number;

	PartIcon(Part part) {
		this(part, false);
	}

	private PartIcon(Part part, boolean number) {
		this.part = part;
		this.number = number;
	}

	/** @return the shape of an element; a resident node that is a number has a curve (#4151) */
	static PartIcon of(Object element) {
		return new PartIcon(Part.of(element), element instanceof ResidentNode && NodeEdits.isNumber((ResidentNode) element));
	}

	@Override
	public void paintIcon(Component c, Graphics g0, int x, int y) {
		Graphics2D g = (Graphics2D) g0.create();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
		g.translate(x, y);
		g.scale(UIScale.scale(1f), UIScale.scale(1f));
		CanvasPalette palette = CanvasPalette.current();
		if (number) {
			g.setColor(NodeLook.line(part, palette));
			g.setStroke(NodeLook.CURVE_LINE);
			g.draw(NodeLook.curve(1, 1.5, 16, 11));
			g.dispose();
			return;
		}
		Shape shape = shape();
		g.setColor(NodeLook.fill(part, palette));
		g.fill(shape);
		g.setColor(NodeLook.line(part, palette));
		g.setStroke(new BasicStroke(1.5f));
		g.draw(shape);
		if (part == Part.MFRAG || part == Part.ENTITY_TYPE) {
			g.draw(new Line2D.Double(1, 5.5, 17, 5.5)); // its title bar
		}
		g.dispose();
	}

	private Shape shape() {
		return part == Part.VARIABLE || part == Part.ENTITY ? NodeLook.outline(part, 1, 3, 16, 8) : NodeLook.outline(part, 1, 1, 16, 12);
	}

	@Override
	public int getIconWidth() {
		return UIScale.scale(WIDTH);
	}

	@Override
	public int getIconHeight() {
		return UIScale.scale(HEIGHT);
	}
}
