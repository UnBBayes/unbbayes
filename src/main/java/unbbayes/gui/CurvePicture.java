package unbbayes.gui;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.util.ArrayList;
import java.util.List;

import javax.accessibility.AccessibleContext;
import javax.accessibility.AccessibleRole;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.actions.LineCurves;
import unbbayes.actions.LineCurves.Curve;
import unbbayes.draw.CanvasPalette;
import unbbayes.draw.CanvasPalette.MFragNode;

/**
 * The curves of the lines of a distribution (issue #2804, docs/design/numeric-nodes.md). Up to two have their names above their
 * tops, if there is room; else the names are a list above the picture, in the order of the lines. A name has the colour of its curve in front of it.
 */
class CurvePicture extends JComponent {

	private static final long serialVersionUID = 1L;

	private static final int WIDTH = 270;
	private static final int HEIGHT = 84;
	private static final int POINTS = 240;

	private transient LineCurves curves;
	private transient List<String> names = new ArrayList<String>();
	private transient List<double[][]> points = new ArrayList<double[][]>();
	private transient CaseText text;

	/** Writes a number in the user's language. */
	interface CaseText {
		String write(double value);
	}

	/**
	 * @param shown the curves, or null for none
	 * @param names one for each curve; empty if there is only one, which needs none
	 */
	void show(LineCurves shown, List<String> names, CaseText text) {
		this.curves = shown;
		this.names = names;
		this.text = text;
		this.points = new ArrayList<double[][]>();
		if (shown != null) {
			shown.getCurves().forEach(each -> points.add(shown.getPoints(each, POINTS)));
			List<String> heard = new ArrayList<String>();
			for (int i = 0; i < points.size(); i++) {
				heard.add((names.isEmpty() ? "" : names.get(i) + ": ")
						+ GraphPane.text("curveAverage", write(shown.getCurves().get(i).getAverage())));
			}
			getAccessibleContext().setAccessibleDescription(String.join("; ", heard));
		}
		getAccessibleContext().setAccessibleName(DistributionPanel.word("curveName"));
		setVisible(shown != null);
		revalidate();
		repaint();
	}

	/** @return the value, with as many places as the picture can show */
	private String write(double value) {
		double size = curves.getHigh() - curves.getLow();
		int places = size > 0 ? (int) Math.max(0, Math.ceil(2 - Math.log10(size))) : 2;
		return text.write(new java.math.BigDecimal(value).setScale(places, java.math.RoundingMode.HALF_EVEN).doubleValue());
	}

	@Override
	public AccessibleContext getAccessibleContext() {
		if (accessibleContext == null) {
			accessibleContext = new AccessibleJComponent() {
				private static final long serialVersionUID = 1L;

				@Override
				public AccessibleRole getAccessibleRole() {
					return AccessibleRole.CANVAS;
				}
			};
		}
		return accessibleContext;
	}

	@Override
	public Dimension getPreferredSize() {
		int line = getFontMetrics(getFont()).getHeight();
		return new Dimension(UIScale.scale(WIDTH), UIScale.scale(HEIGHT) + line * (names.size() + 1));
	}

	@Override
	public Dimension getMinimumSize() {
		return getPreferredSize();
	}

	@Override
	public void updateUI() {
		setFont(UIManager.getFont("Label.font"));
	}

	/** The last line has the accent, as the only one has; the others come before it in the order of the lines. */
	private Color colour(int curve) {
		CanvasPalette palette = CanvasPalette.current();
		MFragNode[] others = { MFragNode.RESIDENT, MFragNode.CONTEXT, MFragNode.DECISION };
		return curve == points.size() - 1 ? palette.accent() : palette.line(others[curve]);
	}

	@Override
	protected void paintComponent(Graphics g) {
		if (curves == null) {
			return;
		}
		Graphics2D g2 = (Graphics2D) g.create();
		g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
		FontMetrics font = g2.getFontMetrics();
		int bottom = getHeight() - font.getHeight() - UIScale.scale(3);
		int height = UIScale.scale(HEIGHT) - UIScale.scale(8);
		for (int i = 0; i < points.size(); i++) {
			Path2D.Double path = new Path2D.Double();
			double[][] at = points.get(i);
			for (int j = 0; j < at[0].length; j++) {
				if (j == 0) {
					path.moveTo(x(at[0][j]), bottom - at[1][j] * height);
				} else {
					path.lineTo(x(at[0][j]), bottom - at[1][j] * height);
				}
			}
			Path2D.Double area = new Path2D.Double(path);
			area.lineTo(x(curves.getHigh()), bottom);
			area.lineTo(x(curves.getLow()), bottom);
			area.closePath();
			g2.setColor(colour(i));
			g2.setComposite(AlphaComposite.SrcOver.derive(0.18f));
			g2.fill(area);
			g2.setComposite(AlphaComposite.SrcOver);
			g2.setStroke(new BasicStroke(UIScale.scale(1.75f), BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND));
			g2.draw(path);
		}
		g2.setColor(CanvasPalette.current().outline());
		g2.setStroke(new BasicStroke(UIScale.scale(1f)));
		g2.drawLine((int) x(curves.getLow()), bottom, (int) x(curves.getHigh()), bottom);
		paintValues(g2, font, bottom + font.getAscent() + UIScale.scale(2));
		paintNames(g2, font, bottom, height);
		g2.dispose();
	}

	private int margin() {
		return UIScale.scale(14);
	}

	private double x(double value) {
		double size = curves.getHigh() - curves.getLow();
		return margin() + (size > 0 ? (value - curves.getLow()) / size : 0.5) * (getWidth() - 2 * margin());
	}

	/** The two ends, and the averages where there is room. */
	private void paintValues(Graphics2D g2, FontMetrics font, int baseline) {
		g2.setColor(UIManager.getColor("Label.foreground"));
		List<Double> values = new ArrayList<Double>();
		values.add(curves.getLow());
		values.add(curves.getHigh());
		curves.getCurves().forEach(each -> values.add(each.getAverage()));
		List<Rectangle> taken = new ArrayList<Rectangle>();
		for (double value : values) {
			if (value < curves.getLow() || value > curves.getHigh()) {
				continue;
			}
			String written = write(value);
			int width = font.stringWidth(written);
			int left = Math.max(0, Math.min(getWidth() - width, (int) x(value) - width / 2));
			Rectangle place = new Rectangle(left - UIScale.scale(4), 0, width + UIScale.scale(8), 1);
			if (taken.stream().noneMatch(place::intersects)) {
				taken.add(place);
				g2.drawString(written, left, baseline);
			}
		}
	}

	/** Each name above its top, if all of them have room there; else as a list. */
	private void paintNames(Graphics2D g2, FontMetrics font, int bottom, int height) {
		int mark = UIScale.scale(10);
		int gap = UIScale.scale(4);
		List<String> texts = new ArrayList<String>();
		List<Rectangle> places = new ArrayList<Rectangle>();
		boolean room = names.size() <= 2;
		for (int i = 0; i < names.size(); i++) {
			String name = SwingUtilities.layoutCompoundLabel(this, font, names.get(i), null, 0, 0, 0, 0,
					new Rectangle(0, 0, getWidth() - margin() - mark - gap, font.getHeight()), new Rectangle(), new Rectangle(), 0);
			texts.add(name);
			double[][] at = points.get(i);
			int top = 0;
			for (int j = 0; j < at[1].length; j++) {
				top = at[1][j] > at[1][top] ? j : top;
			}
			// a uniform is as high everywhere
			double middle = (at[0][top] + curves.getCurves().get(i).getAverage()) / 2;
			int width = mark + gap + font.stringWidth(name);
			Rectangle place = new Rectangle(Math.max(0, Math.min(getWidth() - width, (int) x(middle) - width / 2)),
					(int) (bottom - at[1][top] * height) - font.getHeight() - UIScale.scale(2), width, font.getHeight());
			room &= places.stream().noneMatch(place::intersects) && !isOnACurve(place, i, bottom, height);
			places.add(place);
		}
		for (int i = 0; i < texts.size(); i++) {
			Rectangle place = places.get(i);
			if (!room) {
				place.setLocation(margin(), i * font.getHeight());
			}
			g2.setColor(colour(i));
			g2.fillRect(place.x, place.y + place.height / 2 - 1, mark, UIScale.scale(3));
			g2.setColor(UIManager.getColor("Label.foreground"));
			g2.drawString(texts.get(i), place.x + mark + gap, place.y + font.getAscent());
		}
	}

	/** Whether a name would lie over another curve that is higher there. */
	private boolean isOnACurve(Rectangle place, int own, int bottom, int height) {
		for (int i = 0; i < points.size(); i++) {
			double[][] at = points.get(i);
			for (int j = 0; j < at[0].length && i != own; j++) {
				double x = x(at[0][j]);
				if (x >= place.x && x <= place.x + place.width && bottom - at[1][j] * height < place.y + place.height) {
					return true;
				}
			}
		}
		return false;
	}
}
