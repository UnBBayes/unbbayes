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
 * What the picture beside the lines shows: a curve for each line that is used, up to four with the last one, over the part of the scale where the
 * values are (#2804, docs/design/numeric-nodes.md). A formula is calculated at the average of the nodes it uses, or at the nearest value at which the line is used. It knows no
 * window.
 * <p>
 * <b>Not yet public API:</b> only the network window uses it, and it changes with the next pieces of #2804.
 */
public final class LineCurves {

	/** More curves than this, the last line's included, can't be told apart. */
	public static final int MOST = 4;
	/** what is left out at each side */
	private static final double TAIL = 0.001;

	/** The curve of one line. */
	public static final class Curve {
		private final int line;
		private final NumericDistribution values;
		private final Map<String, Double> averages;
		private final Map<String, Double> others;

		private Curve(int line, NumericDistribution values, Map<String, Double> averages, Map<String, Double> others) {
			this.line = line;
			this.values = values;
			this.averages = averages;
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

	/** of every line that is used, also the ones that the picture has no room for */
	private final List<Curve> all;
	private final double[] ends;
	private final int last;
	private final List<Curve> curves;
	private final Map<String, Double> values;
	private final double low;
	private final double high;
	private final boolean whole;
	/** how high the highest curve is, at so many points; found when it is needed */
	private double top = -1;
	private int topOf;

	/** @param current the line that must have its curve, or -1 */
	private LineCurves(List<Curve> all, double[] ends, int last, boolean whole, int current, int most) {
		this.all = all;
		this.ends = ends;
		this.last = last;
		this.whole = whole;
		List<Curve> chosen = new ArrayList<Curve>(all);
		for (int i = all.size() - 1; i >= 0; i--) { // the first others stay
			long others = chosen.stream().filter(each -> each.line != last).count();
			int line = all.get(i).line;
			if (others > most - 1 && line != last && line != current) {
				chosen.remove(all.get(i));
			}
		}
		this.curves = Collections.unmodifiableList(chosen);
		Map<String, Double> used = new LinkedHashMap<String, Double>();
		curves.forEach(each -> used.putAll(each.averages));
		this.values = Collections.unmodifiableMap(used);
		double[] range = range(curves, ends);
		this.low = range[0];
		this.high = range[1];
	}

	/**
	 * With more lines than curves, the last line has its curve, then the one that the user is in, then the first others.
	 * @param current the line that the user is in, or -1
	 * @return the curves to show for that line
	 */
	public LineCurves at(int current) {
		return new LineCurves(all, ends, last, whole, current, MOST);
	}

	/** @return the curves of all lines that are used, for pictures of one each */
	public LineCurves everyLine() {
		return new LineCurves(all, ends, last, whole, -1, Integer.MAX_VALUE);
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
		Map<String, Double> found = new LinkedHashMap<String, Double>();
		for (int line = 0; line < lines.getLineCount(); line++) {
			if (uses != null && uses.get(line).getCases() == 0) {
				continue;
			}
			Map<String, Double> here = new LinkedHashMap<String, Double>();
			Map<String, Double> same = new LinkedHashMap<String, Double>();
			Map<String, Double> others = new LinkedHashMap<String, Double>();
			for (String name : lines.getNumbersIn(line)) {
				double average = found.computeIfAbsent(name, averages::applyAsDouble);
				double allowed = lines.allowed(line, name, average);
				here.put(name, allowed);
				(allowed == average ? same : others).put(name, allowed);
			}
			NumericDistribution values = here.containsValue(Double.NaN) ? null : lines.at(line, here);
			if (values != null && Double.isFinite(values.quantile(1 - TAIL) - values.quantile(TAIL)) && Double.isFinite(values.mean())) {
				curves.add(new Curve(line, values, same, others));
			}
		}
		return curves.isEmpty() ? null : new LineCurves(curves, lines.getEnds(), lines.getLineCount() - 1, lines.isWhole(), -1, MOST);
	}

	/** From the value with 0.1 % below it to the one with 0.1 % above it, rounded outwards, inside the scale. */
	private static double[] range(List<Curve> curves, double[] ends) {
		double low = curves.stream().mapToDouble(each -> each.values.quantile(TAIL)).min().getAsDouble();
		double high = curves.stream().mapToDouble(each -> each.values.quantile(1 - TAIL)).max().getAsDouble();
		double size = high - low > 0 ? high - low : Math.max(1, Math.abs(low) / 10);
		double step = Math.pow(10, Math.floor(Math.log10(size)));
		step = size / step < 2 ? step / 5 : size / step < 5 ? step / 2 : step;
		low = tidy(Math.floor(low / step) * step);
		high = tidy(Math.ceil(high / step) * step);
		if (low == high) { // only one value is possible
			low -= size;
			high += size;
		}
		return new double[] { Math.max(ends[0], low), Math.min(ends[1], high) };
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
		return low == ends[0] && high == ends[1];
	}

	/**
	 * @param count at how many values, at least; a narrow top and the ends of a uniform get their own
	 * @return for this curve, the values and the height at each: 1 is the top of the highest curve
	 */
	public double[][] getPoints(Curve curve, int count) {
		if (top < 0 || topOf != count) {
			top = curves.stream().mapToDouble(each -> Arrays.stream(points(each, count)[1]).max().getAsDouble()).max().getAsDouble();
			topOf = count;
		}
		double[][] points = points(curve, count);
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
