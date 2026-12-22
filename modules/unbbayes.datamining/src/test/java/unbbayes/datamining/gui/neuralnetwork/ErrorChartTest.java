package unbbayes.datamining.gui.neuralnetwork;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.awt.print.PageFormat;
import java.awt.print.Printable;

import org.junit.Test;

/**
 * Tests {@link ErrorChart}, the chart that replaced PtPlot in UnBMiner's neural network window (#1478). Runs
 * headless: the chart is drawn into images, never shown.
 */
public class ErrorChartTest {

	private static final double EPS = 1e-9;

	/** A chart like {@link TrainingPanel}'s: x from 0 to 1000, y from 0 to 0.5. */
	private static ErrorChart trainingChart() {
		ErrorChart chart = new ErrorChart();
		chart.setXRange(0, 1000);
		chart.setYRange(0, 0.5);
		return chart;
	}

	/** The ranges set by the caller are the ones drawn, and fillPlot with no points keeps them. */
	@Test
	public void rangesAreKeptUntilThereArePoints() {
		ErrorChart chart = trainingChart();
		chart.fillPlot();
		assertArrayEquals(new double[] { 0, 1000 }, chart.getXRange(), EPS);
		assertArrayEquals(new double[] { 0, 0.5 }, chart.getYRange(), EPS);
	}

	/** fillPlot fits x to the points exactly and y with a 5 % margin each side; resetAxes goes back. */
	@Test
	public void fillPlotFitsThePointsAndResetAxesGoesBack() {
		ErrorChart chart = trainingChart();
		chart.addPoint(1, 0.30, false);
		chart.addPoint(2, 0.20, true);
		chart.addPoint(3, 0.10, true);
		chart.fillPlot();
		assertArrayEquals(new double[] { 1, 3 }, chart.getXRange(), EPS);
		assertArrayEquals(new double[] { 0.09, 0.31 }, chart.getYRange(), EPS);

		chart.resetAxes();
		assertArrayEquals(new double[] { 0, 1000 }, chart.getXRange(), EPS);
		assertArrayEquals(new double[] { 0, 0.5 }, chart.getYRange(), EPS);
	}

	/** One point gives a range of zero width; fillPlot widens it instead of dividing by zero. */
	@Test
	public void fillPlotWidensASinglePoint() {
		ErrorChart chart = trainingChart();
		chart.addPoint(5, 0.2, false);
		chart.fillPlot();
		double[] x = chart.getXRange();
		double[] y = chart.getYRange();
		assertTrue(x[1] > x[0]);
		assertTrue(y[0] < 0.2 && 0.2 < y[1]);
	}

	/** clear removes the points and returns to the starting ranges, as a new training run expects. */
	@Test
	public void clearRemovesThePoints() {
		ErrorChart chart = trainingChart();
		chart.addPoint(1, 0.3, false);
		chart.addPoint(2, 0.2, true);
		chart.fillPlot();
		chart.clear();
		assertEquals(0, chart.getPointCount());
		assertArrayEquals(new double[] { 0, 1000 }, chart.getXRange(), EPS);
	}

	/** The grid starts on and can be turned off, as the panel's grid button does. */
	@Test
	public void gridToggles() {
		ErrorChart chart = new ErrorChart();
		assertTrue(chart.getGrid());
		chart.setGrid(!chart.getGrid());
		assertFalse(chart.getGrid());
	}

	/** A range whose end isn't after its start is refused. */
	@Test(expected = IllegalArgumentException.class)
	public void emptyRangeIsRefused() {
		new ErrorChart().setYRange(1, 1);
	}

	/** Tick texts have at most three decimals and no trailing zeros. */
	@Test
	public void tickTexts() {
		assertEquals("0", ErrorChart.tick(0));
		assertEquals("200", ErrorChart.tick(200));
		assertEquals("0.1", ErrorChart.tick(0.1));
		assertEquals("0.125", ErrorChart.tick(0.125));
		assertEquals("0", ErrorChart.tick(-0.0001));
	}

	/** The axis marks are round: TrainingPanel's ranges and a fitted error range. */
	@Test
	public void ticksAreRound() {
		assertArrayEquals(new double[] { 0, 200, 400, 600, 800, 1000 }, unbox(ErrorChart.ticks(0, 1000)), EPS);
		assertArrayEquals(new double[] { 0, 0.1, 0.2, 0.3, 0.4, 0.5 }, unbox(ErrorChart.ticks(0, 0.5)), EPS);
		assertArrayEquals(new double[] { 0.1, 0.2, 0.3, 0.4 }, unbox(ErrorChart.ticks(0.006, 0.492)), EPS);
		assertArrayEquals(new double[] { 5, 10, 15 }, unbox(ErrorChart.ticks(1, 17)), EPS);
	}

	private static double[] unbox(java.util.List<Double> values) {
		double[] a = new double[values.size()];
		for (int i = 0; i < a.length; i++) {
			a[i] = values.get(i);
		}
		return a;
	}

	/** The line is drawn: a chart with points has pixels of the line colour that an empty chart lacks. */
	@Test
	public void theLineIsDrawn() {
		ErrorChart empty = trainingChart();
		ErrorChart withLine = trainingChart();
		for (int epoch = 0; epoch <= 1000; epoch += 50) {
			withLine.addPoint(epoch, 0.45 * Math.exp(-epoch / 300.0), epoch > 0);
		}
		int before = countReddishOrBluish(render(empty));
		int after = countReddishOrBluish(render(withLine));
		assertTrue("the line adds coloured pixels (" + before + " -> " + after + ")", after > before + 100);
	}

	/** Printing draws the first page and reports no second one. */
	@Test
	public void printsOnePage() {
		ErrorChart chart = trainingChart();
		chart.addPoint(0, 0.4, false);
		chart.addPoint(100, 0.2, true);
		BufferedImage page = new BufferedImage(600, 800, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = page.createGraphics();
		PageFormat format = new PageFormat();
		assertEquals(Printable.PAGE_EXISTS, chart.print(g, format, 0));
		assertEquals(Printable.NO_SUCH_PAGE, chart.print(g, format, 1));
		g.dispose();
	}

	private static BufferedImage render(ErrorChart chart) {
		BufferedImage image = new BufferedImage(400, 300, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = image.createGraphics();
		chart.draw(g, 400, 300);
		g.dispose();
		return image;
	}

	/** Counts pixels whose channels differ clearly: the line is coloured, the rest of the chart is grey. */
	private static int countReddishOrBluish(BufferedImage image) {
		int n = 0;
		for (int y = 0; y < image.getHeight(); y++) {
			for (int x = 0; x < image.getWidth(); x++) {
				Color c = new Color(image.getRGB(x, y));
				int spread = Math.max(c.getRed(), Math.max(c.getGreen(), c.getBlue()))
						- Math.min(c.getRed(), Math.min(c.getGreen(), c.getBlue()));
				if (spread > 60) {
					n++;
				}
			}
		}
		return n;
	}
}
