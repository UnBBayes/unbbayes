package unbbayes.gui.mebn.editor;

import java.awt.Color;
import java.awt.Graphics;
import java.awt.Rectangle;
import java.awt.Shape;

import javax.swing.text.DefaultHighlighter;
import javax.swing.text.JTextComponent;
import javax.swing.text.View;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;

/** Marks the wrong part of a text with a line below it, because a background alone is too faint for one letter. */
final class ProblemPainter extends DefaultHighlighter.DefaultHighlightPainter {

	private final Color line;

	ProblemPainter(CanvasPalette palette) {
		super(palette.warningFill());
		line = palette.warning();
	}

	@Override
	public Shape paintLayer(Graphics g, int from, int to, Shape bounds, JTextComponent text, View view) {
		Shape painted = super.paintLayer(g, from, to, bounds, text, view);
		if (painted != null) {
			Rectangle part = painted.getBounds();
			int thick = UIScale.scale(2);
			g.setColor(line);
			g.fillRect(part.x, part.y + part.height - thick, part.width, thick);
		}
		return painted;
	}
}
