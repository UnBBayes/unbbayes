package unbbayes.actions;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.function.ToDoubleFunction;

import unbbayes.actions.CaseLines.Use;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.numeric.NumericDistribution;

/**
 * What the picture beside the lines shows: a curve for each line that is used, up to four, over the part of the scale where the
 * values are (#2804, docs/design/numeric-nodes.md). A formula is calculated at the average of the nodes it uses. It knows no window.
 * <p>
 * <b>Not yet public API:</b> only the network window uses it, and it changes with the next pieces of #2804.
 */
public final class LineCurves {

	/** More curves than this can't be told apart. */
	public static final int MOST = 4;
	/** what is left out at each side */
	private static final double TAIL = 0.001;

	/** The curve of one line. */
	public static final class Curve {
		private final int line;
		private final NumericDistribution values;
		private final Map<String, Double> others;

		private Curve(int line, NumericDistribution values, Map<String, Double> others) {
			this.line = line;
			this.values = values;
			this.others = others;
		}

		/** @return the line, from 0 */
		public int getLine() {
			return line;
		}

		public double getAverage() {
			return values.mean();
		}

		/** @return the nodes that have another value here than in {@link LineCurves#getValues()}, because of the line's conditions */
		public Map<String, Double> getOtherValues() {
			return others;
		}
	}

	private final List<Curve> curves;
	private final Map<String, Double> values;
	private final double low;
	private final double high;
	private final boolean everything;
	private final boolean whole;

	private LineCurves(List<Curve> curves, Map<String, Double> values, double[] range, boolean everything, boolean whole) {
		this.curves = Collections.unmodifiableList(curves);
		this.values = Collections.unmodifiableMap(values);
		this.low = range[0];
		this.high = range[1];
		this.everything = everything;
		this.whole = whole;
	}

	/** @return the curves of these lines, which are the ones of this node, at the averages of its parents; null as below */
	public static LineCurves of(CaseLines lines, Node number) {
		return of(lines, name -> number.getParents().stream().filter(each -> each.getName().equals(name)).findFirst()
				.map(each -> PriorAverages.of((ProbabilisticNode) each)).orElse(0.0));
	}

	/**
	 * @param averages gives the average of a node above by its name
	 * @return the curves of these lines, or null if something is wrong in them or no line has values
	 */
	public static LineCurves of(CaseLines lines, ToDoubleFunction<String> averages) {
		if (!lines.getMistakes().isEmpty()) {
			return null;
		}
		List<Use> uses = lines.getUses();
		List<Curve> curves = new ArrayList<Curve>();
		Map<String, Double> values = new LinkedHashMap<String, Double>();
		for (int line = 0; line < lines.getLineCount() && curves.size() < MOST; line++) {
			if (uses != null && uses.get(line).getCases() == 0) {
				continue;
			}
			Map<String, Double> here = new LinkedHashMap<String, Double>();
			Map<String, Double> others = new LinkedHashMap<String, Double>();
			for (String name : lines.getNumbersIn(line)) {
				double average = values.containsKey(name) ? values.get(name) : averages.applyAsDouble(name);
				double allowed = lines.allowed(line, name, average);
				here.put(name, allowed);
				if (allowed == average) {
					values.put(name, average);
				} else {
					others.put(name, allowed);
				}
			}
			NumericDistribution found = lines.at(line, here);
			if (found != null) {
				curves.add(new Curve(line, found, others));
			}
		}
		if (curves.isEmpty()) {
			return null;
		}
		double[] ends = lines.getEnds();
		double[] range = range(curves, ends);
		return new LineCurves(curves, values, range, range[0] == ends[0] && range[1] == ends[1], lines.isWhole());
	}

	/** From the value with 0.1 % below it to the one with 0.1 % above it, rounded outwards, inside the scale. */
	private static double[] range(List<Curve> curves, double[] ends) {
		double low = curves.stream().mapToDouble(each -> each.values.quantile(TAIL)).min().getAsDouble();
		double high = curves.stream().mapToDouble(each -> each.values.quantile(1 - TAIL)).max().getAsDouble();
		double size = high - low > 0 ? high - low : Math.max(1, Math.abs(low) / 10);
		double step = Math.pow(10, Math.floor(Math.log10(size)));
		step = size / step < 2 ? step / 5 : size / step < 5 ? step / 2 : step;
		return new double[] { Math.max(ends[0], tidy(Math.floor(low / step) * step)), Math.min(ends[1], tidy(Math.ceil(high / step) * step)) };
	}

	private static double tidy(double value) {
		return new java.math.BigDecimal(value).round(new java.math.MathContext(12)).doubleValue();
	}

	public List<Curve> getCurves() {
		return curves;
	}

	/** @return the values of the nodes above that the formulas were calculated at */
	public Map<String, Double> getValues() {
		return values;
	}

	/** @return the lowest value that the picture shows */
	public double getLow() {
		return low;
	}

	/** @return the highest value that the picture shows */
	public double getHigh() {
		return high;
	}

	/** @return whether only whole numbers are possible, which the picture shows as columns */
	public boolean isWhole() {
		return whole;
	}

	/** @return whether the picture shows the whole scale */
	public boolean isEverything() {
		return everything;
	}

	/**
	 * @param count at how many values, at least; a narrow top and the ends of a uniform get their own
	 * @return for this curve, the values and the height at each: 1 is the top of the highest curve
	 */
	public double[][] getPoints(Curve curve, int count) {
		double top = 0;
		double[][] points = null;
		for (Curve each : curves) {
			double[][] found = points(each, count);
			top = Math.max(top, Arrays.stream(found[1]).max().getAsDouble());
			points = each == curve ? found : points;
		}
		for (int i = 0; i < points[1].length && top > 0; i++) {
			points[1][i] /= top;
		}
		return points;
	}

	private double[][] points(Curve curve, int count) {
		TreeSet<Double> at = new TreeSet<Double>();
		for (int i = 0; i <= count; i++) {
			at.add(low + (high - low) * i / count);
		}
		for (int i = 1; i < 40; i++) {
			at.add(curve.values.quantile(i / 40.0));
		}
		for (double end : new double[] { curve.values.getLow(), curve.values.getHigh() }) {
			if (end > low && end < high) { // straight down
				at.add(end);
				at.add(Math.nextDown(end));
				at.add(Math.nextUp(end));
			}
		}
		double[][] points = new double[2][at.size()];
		int i = 0;
		for (double x : at) {
			points[0][i] = x;
			points[1][i++] = whole ? curve.values.density(Math.rint(x)) : curve.values.density(x); // a whole number has a column
		}
		return points;
	}
}
