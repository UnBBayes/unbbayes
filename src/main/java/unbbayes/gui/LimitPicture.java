package unbbayes.gui;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.DoubleFunction;

import javax.accessibility.AccessibleContext;
import javax.accessibility.AccessibleRole;
import javax.swing.JComponent;
import javax.swing.UIManager;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.actions.LineCurves;
import unbbayes.actions.LineCurves.Curve;
import unbbayes.draw.CanvasPalette;

/**
 * Where the chances of a node with states change (issue #2804, docs/design/numeric-nodes.md): the curves of the number above, with a
 * line at each limit, and the most likely state of each step. The step that the user is in has the accent. A limit outside the
 * values that are shown isn't in the picture; a sentence below it says which values are.
 */
class LimitPicture extends JComponent {

	private static final long serialVersionUID = 1L;

	private static final int WIDTH = 270;
	private static final int HEIGHT = 84;
	private static final int POINTS = 240;

	private transient LineCurves curves;
	private transient List<Double> limits = Collections.emptyList();
	private transient List<String> names = Collections.emptyList();
	private transient DoubleFunction<String> text;
	private int step;

	/**
	 * @param shown the curves of the number, or null for none
	 * @param limits the values where a step ends and the next one starts, rising
	 * @param names the most likely state of each step, one more than the limits; empty where there is none
	 * @param step the step that the user is in
	 * @param text writes a value in the user's language
	 */
	void show(LineCurves shown, List<Double> limits, List<String> names, int step, DoubleFunction<String> text) {
		this.curves = shown;
		this.limits = limits;
		this.names = names;
		this.step = step;
		this.text = text;
		getAccessibleContext().setAccessibleName(DistributionPanel.word("limitsPicture"));
		List<String> heard = new ArrayList<String>();
		limits.forEach(each -> heard.add(text.apply(each)));
		getAccessibleContext().setAccessibleDescription(String.join("; ", heard));
		setVisible(shown != null);
		revalidate();
		repaint();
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
		return new Dimension(UIScale.scale(WIDTH), UIScale.scale(HEIGHT) + 2 * getFontMetrics(getFont()).getHeight());
	}

	@Override
	public Dimension getMinimumSize() {
		return getPreferredSize();
	}

	@Override
	public void updateUI() {
		setFont(UIManager.getFont("Label.font"));
	}

	private double x(double value) {
		int margin = UIScale.scale(14);
		double size = curves.getHigh() - curves.getLow();
		double part = size > 0 ? (value - curves.getLow()) / size : 0.5;
		return margin + Math.max(0, Math.min(1, part)) * (getWidth() - 2 * margin);
	}

	private boolean isShown(double limit) {
		return limit > curves.getLow() && limit < curves.getHigh();
	}

	@Override
	protected void paintComponent(Graphics g) {
		if (curves == null) {
			return;
		}
		Graphics2D g2 = (Graphics2D) g.create();
		g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
		CanvasPalette palette = CanvasPalette.current();
		Color label = UIManager.getColor("Label.foreground");
		FontMetrics font = g2.getFontMetrics();
		int top = font.getHeight();
		int bottom = getHeight() - font.getHeight() - UIScale.scale(3);
		if (!limits.isEmpty()) {
			double from = step == 0 ? curves.getLow() : limits.get(step - 1);
			double to = step == limits.size() ? curves.getHigh() : limits.get(step);
			g2.setColor(palette.accent());
			g2.setComposite(AlphaComposite.SrcOver.derive(0.14f));
			g2.fill(new Rectangle2D.Double(x(from), 0, Math.max(0, x(to) - x(from)), bottom));
			g2.setComposite(AlphaComposite.SrcOver);
		}
		for (Curve each : curves.getCurves()) {
			double[][] at = curves.getPoints(each, POINTS);
			Path2D.Double path = new Path2D.Double();
			path.moveTo(x(curves.getLow()), bottom);
			for (int i = 0; i < at[0].length; i++) {
				path.lineTo(x(at[0][i]), bottom - at[1][i] * (bottom - top - UIScale.scale(4)));
			}
			path.lineTo(x(curves.getHigh()), bottom);
			g2.setColor(palette.outline());
			g2.setComposite(AlphaComposite.SrcOver.derive(0.18f));
			g2.fill(path);
			g2.setComposite(AlphaComposite.SrcOver);
			g2.setStroke(new BasicStroke(UIScale.scale(1.5f), BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND));
			g2.draw(path);
		}
		g2.setColor(palette.outline());
		g2.setStroke(new BasicStroke(UIScale.scale(1f)));
		g2.drawLine((int) x(curves.getLow()), bottom, (int) x(curves.getHigh()), bottom);
		g2.setColor(palette.accent());
		g2.setStroke(new BasicStroke(UIScale.scale(2f), BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER));
		for (double limit : limits) {
			if (isShown(limit)) {
				g2.draw(new java.awt.geom.Line2D.Double(x(limit), 0, x(limit), bottom + UIScale.scale(3)));
			}
		}
		g2.setColor(label);
		paintNames(g2, font);
		paintValues(g2, bottom + font.getAscent() + UIScale.scale(2));
		g2.dispose();
	}

	/** Each state stands beside the limit where its step begins or ends, if its step has room for it. */
	private void paintNames(Graphics2D g2, FontMetrics font) {
		int space = UIScale.scale(5);
		for (int i = 0; i < names.size() && names.size() > 1; i++) {
			double from = x(i == 0 ? curves.getLow() : limits.get(i - 1));
			double to = x(i == limits.size() ? curves.getHigh() : limits.get(i));
			int width = font.stringWidth(names.get(i));
			if (width + 2 * space <= to - from) {
				g2.drawString(names.get(i), (float) (i == 0 ? to - width - space : from + space), font.getAscent());
			}
		}
	}

	/** The limits, and the two ends where there is room beside them. */
	private void paintValues(Graphics2D g2, int baseline) {
		List<Double> values = new ArrayList<Double>(limits);
		values.removeIf(each -> !isShown(each));
		int shown = values.size();
		values.add(curves.getLow());
		values.add(curves.getHigh());
		Font plain = g2.getFont();
		List<double[]> taken = new ArrayList<double[]>();
		for (int i = 0; i < values.size(); i++) {
			g2.setFont(i < shown ? plain.deriveFont(Font.BOLD) : plain);
			String written = text.apply(values.get(i));
			int width = g2.getFontMetrics().stringWidth(written);
			double left = Math.max(0, Math.min(getWidth() - width, x(values.get(i)) - width / 2.0));
			double space = UIScale.scale(6);
			if (taken.stream().noneMatch(each -> left < each[1] + space && each[0] < left + width + space)) {
				taken.add(new double[] { left, left + width });
				g2.drawString(written, (float) left, baseline);
			}
		}
	}
}
