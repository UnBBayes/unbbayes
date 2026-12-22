package unbbayes.datamining.gui.neuralnetwork;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Stroke;
import java.awt.geom.AffineTransform;
import java.awt.geom.Path2D;
import java.awt.print.PageFormat;
import java.awt.print.Printable;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JComponent;
import javax.swing.UIManager;

/**
 * A line chart of one series of points, drawn with Swing alone: the neural network's mean squared error, epoch
 * by epoch.
 * <p>
 * It replaces Ptolemy's PtPlot ({@code ptolemy.plot.Plot}), which UnBMiner carried as a jar of its own,
 * {@code guess:plot:1.0}. PtPlot has no release on Maven Central, so the plug-in could not be published there
 * with it (#1478). Only the part of PtPlot that {@link TrainingPanel} used is here:
 * <ul>
 * <li>a title and axis labels;</li>
 * <li>the starting ranges, set with {@link #setXRange} and {@link #setYRange}, and {@link #resetAxes()} to
 * return to them;</li>
 * <li>{@link #addPoint}, joined to the previous point or starting a new line;</li>
 * <li>{@link #fillPlot()}, which fits the ranges to the points;</li>
 * <li>a grid that can be turned off ({@link #setGrid});</li>
 * <li>printing, through {@link Printable}.</li>
 * </ul>
 * Colours come from the look and feel ({@code Panel.background}, {@code Label.foreground}, {@code
 * Component.accentColor}), so the chart follows the light and dark themes. Methods are meant for the event
 * dispatch thread, like any Swing component's; {@link #addPoint} may be called from the training thread, so the
 * points are guarded and the chart is repainted later.
 */
public class ErrorChart extends JComponent implements Printable {

	private static final long serialVersionUID = 1L;

	/** Space around the drawing area, in pixels: left (for the y labels), right, top (title), bottom (x labels). */
	private static final int LEFT = 64, RIGHT = 16, TOP = 32, BOTTOM = 44;

	/** About how many steps each axis is divided into (see {@link #ticks}). */
	static final int DIVISIONS = 5;

	/** One point of the series. {@code connected} says whether a line joins it to the previous point. */
	static final class Point {
		final double x, y;
		final boolean connected;

		Point(double x, double y, boolean connected) {
			this.x = x;
			this.y = y;
			this.connected = connected;
		}
	}

	private final List<Point> points = new ArrayList<Point>();

	private String title = "";
	private String xLabel = "";
	private String yLabel = "";
	private boolean grid = true;

	/** The ranges set by the caller, which {@link #resetAxes()} returns to. */
	private double startXMin = 0, startXMax = 1, startYMin = 0, startYMax = 1;

	/** The ranges drawn now. */
	private double xMin = 0, xMax = 1, yMin = 0, yMax = 1;

	/** Builds an empty chart with the grid on. */
	public ErrorChart() {
		setPreferredSize(new Dimension(400, 300));
		setOpaque(true);
	}

	/** @param title the text above the chart; null is drawn as nothing */
	public void setTitle(String title) {
		this.title = title == null ? "" : title;
		repaint();
	}

	/** @return the text above the chart */
	public String getTitle() {
		return title;
	}

	/** @param label the horizontal axis's label */
	public void setXLabel(String label) {
		xLabel = label == null ? "" : label;
		repaint();
	}

	/** @param label the vertical axis's label */
	public void setYLabel(String label) {
		yLabel = label == null ? "" : label;
		repaint();
	}

	/**
	 * Sets the horizontal range drawn now and the one {@link #resetAxes()} returns to.
	 *
	 * @param min the left end
	 * @param max the right end; it must be greater than {@code min}
	 * @throws IllegalArgumentException if {@code max <= min}
	 */
	public void setXRange(double min, double max) {
		checkRange(min, max);
		startXMin = xMin = min;
		startXMax = xMax = max;
		repaint();
	}

	/**
	 * Sets the vertical range drawn now and the one {@link #resetAxes()} returns to.
	 *
	 * @param min the bottom
	 * @param max the top; it must be greater than {@code min}
	 * @throws IllegalArgumentException if {@code max <= min}
	 */
	public void setYRange(double min, double max) {
		checkRange(min, max);
		startYMin = yMin = min;
		startYMax = yMax = max;
		repaint();
	}

	private static void checkRange(double min, double max) {
		if (!(max > min)) {
			throw new IllegalArgumentException("the range's end (" + max + ") must be greater than its start (" + min + ")");
		}
	}

	/** @return the horizontal range drawn now, as {min, max} */
	public double[] getXRange() {
		return new double[] { xMin, xMax };
	}

	/** @return the vertical range drawn now, as {min, max} */
	public double[] getYRange() {
		return new double[] { yMin, yMax };
	}

	/** @param on whether to draw the grid lines */
	public void setGrid(boolean on) {
		grid = on;
		repaint();
	}

	/** @return whether the grid lines are drawn */
	public boolean getGrid() {
		return grid;
	}

	/**
	 * Adds a point to the series. Safe to call from any thread.
	 *
	 * @param x the horizontal value (the epoch)
	 * @param y the vertical value (the error)
	 * @param connected whether to draw a line from the previous point; false starts a new line
	 */
	public void addPoint(double x, double y, boolean connected) {
		synchronized (points) {
			points.add(new Point(x, y, connected));
		}
		repaint();
	}

	/** @return how many points the series has */
	public int getPointCount() {
		synchronized (points) {
			return points.size();
		}
	}

	/** Removes every point and returns to the starting ranges. Safe to call from any thread. */
	public void clear() {
		synchronized (points) {
			points.clear();
		}
		resetAxes();
	}

	/** Returns to the ranges last set with {@link #setXRange} and {@link #setYRange}. */
	public void resetAxes() {
		xMin = startXMin;
		xMax = startXMax;
		yMin = startYMin;
		yMax = startYMax;
		repaint();
	}

	/**
	 * Fits the ranges to the points, with a small margin above and below. With no points, it returns to the
	 * starting ranges; with one value on an axis, it widens that axis around the value.
	 */
	public void fillPlot() {
		List<Point> copy = snapshot();
		if (copy.isEmpty()) {
			resetAxes();
			return;
		}
		double minX = Double.POSITIVE_INFINITY, maxX = Double.NEGATIVE_INFINITY;
		double minY = Double.POSITIVE_INFINITY, maxY = Double.NEGATIVE_INFINITY;
		for (Point p : copy) {
			minX = Math.min(minX, p.x);
			maxX = Math.max(maxX, p.x);
			minY = Math.min(minY, p.y);
			maxY = Math.max(maxY, p.y);
		}
		if (maxX == minX) {
			minX -= 0.5;
			maxX += 0.5;
		}
		if (maxY == minY) {
			double half = minY == 0 ? 0.5 : Math.abs(minY) * 0.5;
			minY -= half;
			maxY += half;
		}
		double margin = (maxY - minY) * 0.05;
		xMin = minX;
		xMax = maxX;
		yMin = minY - margin;
		yMax = maxY + margin;
		repaint();
	}

	private List<Point> snapshot() {
		synchronized (points) {
			return new ArrayList<Point>(points);
		}
	}

	@Override
	protected void paintComponent(Graphics g) {
		Graphics2D g2 = (Graphics2D) g.create();
		try {
			draw(g2, getWidth(), getHeight());
		} finally {
			g2.dispose();
		}
	}

	/**
	 * Draws the whole chart in a {@code width} x {@code height} box at the origin.
	 *
	 * @param g where to draw
	 * @param width the box's width
	 * @param height the box's height
	 */
	void draw(Graphics2D g, int width, int height) {
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
		Color background = colour("Panel.background", Color.WHITE);
		Color text = colour("Label.foreground", Color.BLACK);
		Color line = colour("Component.accentColor", new Color(0x2675BF));
		Color gridColour = new Color(text.getRed(), text.getGreen(), text.getBlue(), 48);

		g.setColor(background);
		g.fillRect(0, 0, width, height);

		int plotW = Math.max(1, width - LEFT - RIGHT);
		int plotH = Math.max(1, height - TOP - BOTTOM);
		Font font = getFont() != null ? getFont() : new Font(Font.SANS_SERIF, Font.PLAIN, 12);
		g.setFont(font);
		FontMetrics fm = g.getFontMetrics();

		// title, centred above the drawing area
		g.setColor(text);
		g.setFont(font.deriveFont(Font.BOLD));
		FontMetrics bold = g.getFontMetrics();
		g.drawString(title, LEFT + (plotW - bold.stringWidth(title)) / 2, TOP - bold.getDescent() - 8);
		g.setFont(font);

		// grid and tick labels, at round values (steps of 1, 2 or 5 times a power of ten)
		for (double v : ticks(xMin, xMax)) {
			int x = LEFT + (int) Math.round((v - xMin) / (xMax - xMin) * plotW);
			if (grid && x > LEFT && x < LEFT + plotW) {
				g.setColor(gridColour);
				g.drawLine(x, TOP, x, TOP + plotH);
			}
			g.setColor(text);
			String xs = tick(v);
			g.drawString(xs, x - fm.stringWidth(xs) / 2, TOP + plotH + fm.getAscent() + 4);
		}
		for (double v : ticks(yMin, yMax)) {
			int y = TOP + plotH - (int) Math.round((v - yMin) / (yMax - yMin) * plotH);
			if (grid && y > TOP && y < TOP + plotH) {
				g.setColor(gridColour);
				g.drawLine(LEFT, y, LEFT + plotW, y);
			}
			g.setColor(text);
			String ys = tick(v);
			g.drawString(ys, LEFT - fm.stringWidth(ys) - 6, y + fm.getAscent() / 2 - 1);
		}

		// axis labels: x below the ticks, y turned a quarter to the left
		g.drawString(xLabel, LEFT + (plotW - fm.stringWidth(xLabel)) / 2, height - fm.getDescent() - 2);
		AffineTransform saved = g.getTransform();
		g.rotate(-Math.PI / 2);
		g.drawString(yLabel, -(TOP + (plotH + fm.stringWidth(yLabel)) / 2), fm.getAscent());
		g.setTransform(saved);

		// frame
		g.setColor(text);
		g.drawRect(LEFT, TOP, plotW, plotH);

		// the series, clipped to the drawing area
		Graphics2D inside = (Graphics2D) g.create(LEFT, TOP, plotW + 1, plotH + 1);
		try {
			inside.setColor(line);
			Stroke stroke = new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
			inside.setStroke(stroke);
			Path2D.Double path = new Path2D.Double();
			boolean started = false;
			for (Point p : snapshot()) {
				double px = (p.x - xMin) / (xMax - xMin) * plotW;
				double py = plotH - (p.y - yMin) / (yMax - yMin) * plotH;
				if (p.connected && started) {
					path.lineTo(px, py);
				} else {
					path.moveTo(px, py);
					started = true;
				}
			}
			inside.draw(path);
		} finally {
			inside.dispose();
		}
	}

	/**
	 * The round values to mark on an axis: multiples of a step of 1, 2 or 5 times a power of ten, chosen so the
	 * range holds about {@link #DIVISIONS} steps.
	 *
	 * @param min the axis's start
	 * @param max the axis's end, greater than {@code min}
	 * @return the marks from {@code min} to {@code max}, both included when they are multiples of the step
	 */
	static List<Double> ticks(double min, double max) {
		double raw = (max - min) / DIVISIONS;
		double power = Math.pow(10, Math.floor(Math.log10(raw)));
		double fraction = raw / power;
		double step = (fraction <= 1 ? 1 : fraction <= 2 ? 2 : fraction <= 5 ? 5 : 10) * power;
		List<Double> marks = new ArrayList<Double>();
		double tolerance = step * 1e-9;
		for (long k = (long) Math.ceil((min - tolerance) / step); k * step <= max + tolerance; k++) {
			// k * step, not repeated additions, so the marks don't drift (0.1 + 0.2 != 0.3)
			marks.add(k * step);
		}
		return marks;
	}

	/** A tick's text: up to three decimals, without trailing zeros. */
	static String tick(double value) {
		String s = String.format(java.util.Locale.ROOT, "%.3f", value);
		s = s.replaceAll("0+$", "").replaceAll("\\.$", "");
		return "-0".equals(s) ? "0" : s;
	}

	private static Color colour(String key, Color fallback) {
		Color c = UIManager.getColor(key);
		return c != null ? c : fallback;
	}

	/**
	 * Prints the chart on one page, scaled to fit the page's printable area and keeping its proportions.
	 *
	 * @return {@link #PAGE_EXISTS} for the first page, {@link #NO_SUCH_PAGE} for any other
	 */
	@Override
	public int print(Graphics g, PageFormat format, int page) {
		if (page > 0) {
			return NO_SUCH_PAGE;
		}
		int width = getWidth() > 0 ? getWidth() : getPreferredSize().width;
		int height = getHeight() > 0 ? getHeight() : getPreferredSize().height;
		Graphics2D g2 = (Graphics2D) g.create();
		try {
			g2.translate(format.getImageableX(), format.getImageableY());
			double scale = Math.min(format.getImageableWidth() / width, format.getImageableHeight() / height);
			g2.scale(scale, scale);
			draw(g2, width, height);
		} finally {
			g2.dispose();
		}
		return PAGE_EXISTS;
	}
}
