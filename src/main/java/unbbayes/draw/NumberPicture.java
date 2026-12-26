package unbbayes.draw;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Stroke;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.util.Arrays;
import java.util.stream.IntStream;

import unbbayes.actions.NumberAnswer;
import unbbayes.gui.NumberTexts;
import unbbayes.prs.bn.numeric.NumericFinding;
import unbbayes.prs.bn.numeric.NumericType;

/**
 * Paints what is believed about a number, below the title of its card (#4031, docs/design/numeric-nodes.md): the curve with a mark
 * at the average, bars for whole numbers, or flat steps; and under it both ends of what is shown and the average in words.
 */
public final class NumberPicture {

	private static final int FILL_ALPHA = 46;
	/** How far the mark of the average goes above the base line, and below it. */
	private static final int MARK_UP = 11, MARK_DOWN = 4;
	private static final int GAP = 6;
	private static final int BAND_ALPHA = 72;
	private static final int VALUE_WIDTH = 3;
	private static final int ARROW = 10;

	private NumberPicture() {
	}

	private static Font captionFont() {
		return NodeStyle.stateFont().deriveFont(Font.BOLD);
	}

	/**
	 * @param answer null while it is calculated: then only the base line is there
	 * @param observed what was observed of the number; then the answer is the one from before any evidence. Null if nothing was
	 * @param place what the card has below its title, without its margins
	 */
	static void paint(Graphics2D g, NumberAnswer answer, NumericFinding observed, NumericType type, Rectangle place, CanvasPalette palette,
			Color fill) {
		Graphics2D g2 = (Graphics2D) g.create();
		try {
			g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
			FontMetrics font = g2.getFontMetrics(captionFont());
			int bottom = place.y + place.height - font.getHeight() - GAP;
			if (answer != null && answer.isComplete()) {
				Rectangle picture = new Rectangle(place.x, place.y + GAP, place.width, bottom - place.y - GAP);
				if (observed == null) {
					paintValues(g2, answer, 1, picture, palette);
				} else {
					paintObserved(g2, answer, observed, picture, palette);
				}
			}
			g2.setColor(palette.outline());
			g2.setStroke(new BasicStroke(1));
			g2.draw(new Line2D.Double(place.x, bottom, place.x + place.width, bottom));
			if (observed == null && answer != null && answer.isComplete()) {
				paintAverage(g2, answer, new Rectangle(place.x, place.y, place.width, bottom - place.y), palette.textOn(fill));
			}
			paintWords(g2, answer, observed == null ? NumberTexts.caption(answer) : NumberTexts.observedCaption(observed, type), place, place.y + place.height - font.getDescent(), palette, fill);
		} finally {
			g2.dispose();
		}
	}

	/**
	 * Paints the larger picture of the small window: the belief now, and as a dashed line the one from before any evidence, with the
	 * same scale for both. Under it is where the picture begins and ends.
	 * @param now null while it is calculated, and for a value that was observed
	 * @param before null if it is the same
	 * @param value the observed value, or null
	 */
	public static void paintLarge(Graphics2D g, NumberAnswer now, NumberAnswer before, NumericFinding value, Rectangle place,
			CanvasPalette palette, Color fill) {
		boolean isNow = now != null && now.isComplete();
		boolean isBefore = before != null && before.isComplete();
		Graphics2D g2 = (Graphics2D) g.create();
		try {
			g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
			g2.setFont(NodeStyle.stateFont());
			FontMetrics font = g2.getFontMetrics();
			int bottom = place.y + place.height - font.getHeight() - GAP;
			Rectangle picture = new Rectangle(place.x, place.y, place.width, bottom - place.y);
			NumberAnswer scale = isNow ? now : isBefore ? before : null;
			if (isNow) {
				double top = isBefore ? Math.max(now.getTop(), before.getTop()) : now.getTop();
				paintValues(g2, now, now.getTop() / top, picture, palette);
				if (isBefore) {
					paintBefore(g2, before, now, before.getTop() / top, picture, palette);
				}
			} else if (isBefore && value != null) {
				paintObserved(g2, before, value, picture, palette);
			}
			g2.setColor(palette.outline());
			g2.setStroke(new BasicStroke(1));
			g2.draw(new Line2D.Double(place.x, bottom, place.x + place.width, bottom));
			if (scale == null) {
				return;
			}
			if (isNow) {
				paintAverage(g2, now, picture, palette.textOn(fill));
			}
			g2.setColor(palette.mutedText());
			paintScale(g2, scale, place, place.y + place.height - font.getDescent());
		} finally {
			g2.dispose();
		}
	}

	/** Both ends, with the unit at the second; for steps, also where they meet, if there is room. */
	private static void paintScale(Graphics2D g2, NumberAnswer scale, Rectangle place, int baseline) {
		FontMetrics font = g2.getFontMetrics();
		String unit = scale.getType().getUnit();
		String low = NumberTexts.end(scale, scale.getLow());
		String high = NumberTexts.end(scale, scale.getHigh()) + (unit == null ? "" : " " + unit);
		int right = place.x + place.width - font.stringWidth(high);
		g2.drawString(low, place.x, baseline);
		g2.drawString(high, right, baseline);
		if (scale.getKind() == NumberAnswer.Kind.STEPS) {
			int free = place.x + font.stringWidth(low) + GAP;
			double[] at = scale.getValues();
			for (int i = 1; i < at.length - 1; i++) {
				String edge = NumberTexts.end(scale, at[i]);
				int left = (int) Math.round(x(scale, place, at[i])) - font.stringWidth(edge) / 2;
				if (left >= free && left + font.stringWidth(edge) + GAP <= right) {
					g2.drawString(edge, left, baseline);
					free = left + font.stringWidth(edge) + GAP;
				}
			}
		}
	}

	private static void paintAverage(Graphics2D g2, NumberAnswer answer, Rectangle picture, Color color) {
		if (Double.isNaN(answer.getAverage()) || Double.isInfinite(answer.getAverage())) {
			return;
		}
		double x = x(answer, picture, answer.getAverage() + (answer.getKind() == NumberAnswer.Kind.BARS ? 0.5 : 0));
		g2.setColor(color);
		g2.setStroke(new BasicStroke(2, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER));
		g2.draw(new Line2D.Double(x, picture.getMaxY() - MARK_UP, x, picture.getMaxY() + MARK_DOWN));
	}

	/** Where a value is; a whole number has the place from itself to the next one. */
	private static double x(NumberAnswer answer, Rectangle place, double value) {
		double high = answer.getValues()[answer.getValues().length - 1];
		double part = (value - answer.getLow()) / (high - answer.getLow());
		return place.x + Math.max(0, Math.min(1, part)) * place.width;
	}

	/** @param tall how high the highest value is, as a part of the place */
	private static void paintValues(Graphics2D g2, NumberAnswer answer, double tall, Rectangle place, CanvasPalette palette) {
		double[] at = answer.getValues();
		double[] heights = Arrays.stream(answer.getHeights()).map(each -> each * tall).toArray();
		double bottom = place.getMaxY();
		Color light = NodeStyle.withAlpha(palette.accent(), FILL_ALPHA);
		Stroke line = new BasicStroke(1.75f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND);
		g2.setStroke(line);
		if (answer.getKind() == NumberAnswer.Kind.CURVE) {
			Path2D.Double curve = new Path2D.Double();
			curve.moveTo(x(answer, place, at[0]), bottom);
			for (int i = 0; i < at.length; i++) {
				curve.lineTo(x(answer, place, at[i]), bottom - heights[i] * place.height);
			}
			curve.lineTo(place.getMaxX(), bottom);
			g2.setColor(light);
			g2.fill(curve);
			g2.setColor(palette.accent());
			g2.draw(curve);
			return;
		}
		boolean bars = answer.getKind() == NumberAnswer.Kind.BARS;
		if (bars && IntStream.range(1, at.length).anyMatch(i -> at[i] - at[i - 1] > 1)) { // each bar is a group of numbers: they touch, so that an equal chance is one even area
			Path2D.Double area = new Path2D.Double();
			area.moveTo(x(answer, place, at[0]), bottom);
			for (int i = 0; i < heights.length; i++) {
				double top = bottom - height(heights[i], place);
				area.lineTo(x(answer, place, at[i]), top);
				area.lineTo(x(answer, place, at[i + 1]), top);
			}
			area.lineTo(x(answer, place, at[heights.length]), bottom);
			g2.setColor(palette.accent());
			g2.fill(area);
			return;
		}
		for (int i = 0; i < heights.length; i++) {
			double left = x(answer, place, at[i]);
			double width = x(answer, place, at[i + 1]) - left;
			double height = height(heights[i], place);
			double gap = bars ? Math.min(4, width / 4) : 0;
			Rectangle2D.Double bar = new Rectangle2D.Double(left + gap, bottom - height, width - 2 * gap, height);
			g2.setColor(bars ? palette.accent() : light);
			g2.fill(bar);
			if (!bars) {
				g2.setColor(palette.accent());
				g2.draw(bar);
			}
		}
	}

	/** The belief from before any evidence as a dashed line, and what was observed: a green line for a value, a green band for a range. */
	private static void paintObserved(Graphics2D g2, NumberAnswer before, NumericFinding observed, Rectangle place, CanvasPalette palette) {
		double low = observed.getLow();
		double high = observed.getHigh();
		if (high < before.getLow() || low > before.getHigh()) {
			paintArrow(g2, low > before.getHigh(), place, palette.evidence());
		} else {
			boolean whole = before.getType().isWhole();
			double left = x(before, place, Math.max(low, before.getLow()));
			double right = x(before, place, whole ? high + 1 : high);
			g2.setColor(observed.isValue() ? palette.evidence() : NodeStyle.withAlpha(palette.evidence(), BAND_ALPHA));
			double width = observed.isValue() ? VALUE_WIDTH : Math.max(VALUE_WIDTH, right - left);
			double start = Math.max(place.x, Math.min(place.getMaxX() - width, (left + right - width) / 2));
			g2.fill(new Rectangle2D.Double(start, place.y, width, place.height));
		}
		paintBefore(g2, before, before, 1, place, palette);
	}

	/**
	 * @param scale what the place shows
	 * @param tall how high the highest value is, as a part of the place
	 */
	private static void paintBefore(Graphics2D g2, NumberAnswer before, NumberAnswer scale, double tall, Rectangle place,
			CanvasPalette palette) {
		double[] at = before.getValues();
		double[] heights = Arrays.stream(before.getHeights()).map(each -> each * tall).toArray();
		boolean curve = before.getKind() == NumberAnswer.Kind.CURVE;
		Path2D.Double line = new Path2D.Double();
		line.moveTo(x(scale, place, at[0]), place.getMaxY());
		for (int i = 0; i < heights.length; i++) {
			double top = place.getMaxY() - (curve ? heights[i] * place.height : height(heights[i], place));
			line.lineTo(x(scale, place, at[i]), top);
			if (!curve) {
				line.lineTo(x(scale, place, at[i + 1]), top);
			}
		}
		if (!curve) {
			line.lineTo(x(scale, place, at[at.length - 1]), place.getMaxY());
		}
		g2.setColor(palette.mutedText());
		g2.setStroke(new BasicStroke(1.25f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 1, new float[] { 4, 3 }, 0));
		g2.draw(line);
	}

	/** What was observed is outside the picture: an arrow at that edge. */
	private static void paintArrow(Graphics2D g2, boolean above, Rectangle place, Color color) {
		double tip = above ? place.getMaxX() : place.x;
		double back = above ? tip - ARROW : tip + ARROW;
		double middle = place.getCenterY();
		Path2D.Double arrow = new Path2D.Double();
		arrow.moveTo(tip, middle);
		arrow.lineTo(back, middle - ARROW * 0.7);
		arrow.lineTo(back, middle + ARROW * 0.7);
		arrow.closePath();
		g2.setColor(color);
		g2.fill(arrow);
	}

	/** Anything above zero shows. */
	private static double height(double part, Rectangle place) {
		return part > 0 ? Math.max(1, part * place.height) : 0;
	}

	/** The words in the middle come first. An end that has no room beside them is left out. */
	private static void paintWords(Graphics2D g2, NumberAnswer answer, String words, Rectangle place, int baseline, CanvasPalette palette,
			Color fill) {
		g2.setFont(captionFont());
		FontMetrics bold = g2.getFontMetrics();
		String caption = NodeStyle.fit(bold, words, place.width);
		int left = place.x + (place.width - bold.stringWidth(caption)) / 2;
		int right = left + bold.stringWidth(caption);
		g2.setColor(palette.textOn(fill));
		g2.drawString(caption, left, baseline);
		if (answer == null || !answer.isComplete()) {
			return;
		}
		g2.setFont(NodeStyle.stateFont());
		FontMetrics plain = g2.getFontMetrics();
		g2.setColor(palette.mutedText());
		String low = NumberTexts.end(answer, answer.getLow());
		String high = NumberTexts.end(answer, answer.getHigh());
		if (place.x + plain.stringWidth(low) + GAP <= left) {
			g2.drawString(low, place.x, baseline);
		}
		if (place.x + place.width - plain.stringWidth(high) - GAP >= right) {
			g2.drawString(high, place.x + place.width - plain.stringWidth(high), baseline);
		}
	}
}
