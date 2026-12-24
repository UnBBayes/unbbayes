package unbbayes.learning.bootstrap;

import java.io.IOException;
import java.io.Writer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import unbbayes.learning.StructureConstraints;
import unbbayes.learning.bench.Dag;

/**
 * The result of {@link BootstrapArcStrength}: for every ordered pair of variables, how often the
 * networks learned from bootstrap resamples connect them and in which direction (issue #833), and
 * the averaged network at a threshold.
 * <p>
 * The numbers follow bnlearn's {@code boot.strength} and {@code averaged.network} (Friedman,
 * Goldszmidt and Wyner 1999; Scutari and Nagarajan 2013): see {@link ArcStrength}.
 */
public final class ArcStrengths {

	/** Directions within this distance of one half count as undecided. */
	private static final double TIE = 1e-9;

	private final String[] names;
	/** {@code weight[a][b]}: the number of networks with {@code a -> b}, an undirected edge counting 1/2. */
	private final double[][] weight;
	private final int replicates;
	private final int failed;
	private final boolean stoppedEarly;
	private final String firstFailure;

	/**
	 * @param names        the variable names.
	 * @param weight       {@code weight[a][b]}: in how many of the networks {@code a -> b}; an
	 *                     undirected edge adds 1/2 to both directions.
	 * @param replicates   the number of networks counted (the resamples whose learning worked).
	 * @param failed       the number of resamples whose learning failed or gave a cyclic graph.
	 * @param firstFailure the reason of the first failure, or null.
	 */
	ArcStrengths(String[] names, double[][] weight, int replicates, int failed, String firstFailure) {
		this(names, weight, replicates, failed, firstFailure, false);
	}

	/**
	 * @param stoppedEarly whether the time budget ended the run before every resample (#1090).
	 * @see #ArcStrengths(String[], double[][], int, int, String)
	 */
	ArcStrengths(String[] names, double[][] weight, int replicates, int failed, String firstFailure,
			boolean stoppedEarly) {
		this.stoppedEarly = stoppedEarly;
		this.names = names.clone();
		this.weight = weight;
		this.replicates = replicates;
		this.failed = failed;
		this.firstFailure = firstFailure;
	}

	/** @return the variable names, in the data's column order. */
	public String[] getNames() {
		return names.clone();
	}

	/**
	 * @return whether the time budget ended the run early (#1090): the frequencies are over the
	 *         resamples finished by then, {@link #getReplicates()} of them.
	 */
	public boolean isStoppedEarly() {
		return stoppedEarly;
	}

	/** @return the number of networks the frequencies are computed from. */
	public int getReplicates() {
		return replicates;
	}

	/** @return the number of resamples left out because learning failed or returned a cycle. */
	public int getFailed() {
		return failed;
	}

	/** @return why the first left-out resample failed, or null if none failed. */
	public String getFirstFailure() {
		return firstFailure;
	}

	/** @return the column of the variable with this name. */
	public int indexOf(String name) {
		for (int i = 0; i < names.length; i++) {
			if (names[i].equals(name)) {
				return i;
			}
		}
		throw new IllegalArgumentException("no variable " + name);
	}

	/** @return the fraction of networks that connect variables {@code a} and {@code b}, in either direction. */
	public double getStrength(int a, int b) {
		return replicates == 0 ? 0 : (weight[a][b] + weight[b][a]) / replicates;
	}

	/** @return the strength of the connection between the variables with these names. */
	public double getStrength(String a, String b) {
		return getStrength(indexOf(a), indexOf(b));
	}

	/**
	 * @return among the networks that connect {@code from} and {@code to}, the fraction with the arc
	 *         {@code from -> to}; 0 if none connects them.
	 */
	public double getDirection(int from, int to) {
		double both = weight[from][to] + weight[to][from];
		return both == 0 ? 0 : weight[from][to] / both;
	}

	/** @return the direction of the arc between the variables with these names. */
	public double getDirection(String from, String to) {
		return getDirection(indexOf(from), indexOf(to));
	}

	/** @return the strength and direction of the arc {@code from -> to}. */
	public ArcStrength get(String from, String to) {
		int a = indexOf(from);
		int b = indexOf(to);
		return new ArcStrength(from, to, getStrength(a, b), getDirection(a, b));
	}

	/**
	 * @return every arc seen at least once, as an ordered pair (so an arc seen in both directions
	 *         appears twice, once per direction, like bnlearn's table), sorted by decreasing strength,
	 *         then decreasing direction, then name.
	 */
	public List<ArcStrength> list() {
		List<ArcStrength> ret = new ArrayList<ArcStrength>();
		for (int a = 0; a < names.length; a++) {
			for (int b = 0; b < names.length; b++) {
				if (a != b && weight[a][b] > 0) {
					ret.add(new ArcStrength(names[a], names[b], getStrength(a, b), getDirection(a, b)));
				}
			}
		}
		Collections.sort(ret, new Comparator<ArcStrength>() {
			@Override
			public int compare(ArcStrength x, ArcStrength y) {
				int c = Double.compare(y.getStrength(), x.getStrength());
				if (c == 0) {
					c = Double.compare(y.getDirection(), x.getDirection());
				}
				if (c == 0) {
					c = x.getFrom().compareTo(y.getFrom());
				}
				return c == 0 ? x.getTo().compareTo(y.getTo()) : c;
			}
		});
		return ret;
	}

	/**
	 * Builds the averaged network, as bnlearn's {@code averaged.network}: two variables are connected
	 * if their strength is above {@code threshold}, by an arc in the direction seen in more than half
	 * of those networks, or by an undirected edge if both directions are seen equally often. Same as
	 * {@link #averagedNetwork(double, double) averagedNetwork(threshold, 0.5)}.
	 * 
	 * @param threshold a strength in [0, 1); 0.5 keeps the connections found in more than half of the
	 *                  networks.
	 * @return the averaged graph; an undirected edge is two opposite arcs, as in {@link Dag}.
	 */
	public Dag averagedNetwork(double threshold) {
		return averagedNetwork(threshold, 0.5);
	}

	/**
	 * Builds the averaged network: two variables are connected if their strength is above
	 * {@code threshold}; the connection is an arc if one direction's frequency is above
	 * {@code directionThreshold}, and an undirected edge otherwise.
	 * <p>
	 * With {@code directionThreshold} 0.5 this is bnlearn's rule. A higher value (e.g. 0.75) leaves
	 * undirected the edges whose direction the data do not decide: counted on equivalence classes,
	 * such an edge comes out near 0.5 but rarely at exactly 0.5, and orienting it by the majority can
	 * add v-structures the data do not show (issue #833, Child in the learning benchmark).
	 * <p>
	 * The arcs chosen this way can form a directed cycle. They are added from the strongest down
	 * (strength, then direction), and an arc that would close a cycle is added as an undirected edge
	 * instead, so the result keeps every connection above the threshold and its directed part is
	 * acyclic.
	 * 
	 * @param threshold          a strength in [0, 1).
	 * @param directionThreshold a direction in [0.5, 1).
	 * @return the averaged graph; an undirected edge is two opposite arcs, as in {@link Dag}. Use
	 *         {@link unbbayes.learning.bench.StructureMetrics#extend(Dag)} to orient them.
	 */
	public Dag averagedNetwork(double threshold, double directionThreshold) {
		return averagedNetwork(threshold, directionThreshold, new StructureConstraints());
	}

	/**
	 * Builds the averaged network of {@link #averagedNetwork(double)} with what is already known (#3131).
	 * The connections whose direction the facts fix go in first, in that direction: the required arcs, then
	 * the others from the strongest down. The rest can't turn them. One of them that would close a cycle is
	 * left out, because its other direction is forbidden.
	 *
	 * @param knowledge facts that every counted network obeys, and whose required arcs make no cycle.
	 * @return the averaged graph; an undirected edge is two opposite arcs, and both are allowed.
	 */
	public Dag averagedNetwork(double threshold, StructureConstraints knowledge) {
		return averagedNetwork(threshold, 0.5, knowledge);
	}

	private Dag averagedNetwork(double threshold, double directionThreshold, final StructureConstraints knowledge) {
		if (!(directionThreshold >= 0.5 && directionThreshold < 1)) {
			throw new IllegalArgumentException("the direction threshold must be in [0.5, 1), not " + directionThreshold);
		}
		if (!(threshold >= 0 && threshold < 1)) {
			throw new IllegalArgumentException("the threshold must be in [0, 1), not " + threshold);
		}
		int n = names.length;
		Dag ret = new Dag(names);
		Dag directed = new Dag(names);
		List<int[]> arcs = new ArrayList<int[]>();
		final List<int[]> fixed = new ArrayList<int[]>();
		for (int a = 0; a < n; a++) {
			for (int b = a + 1; b < n; b++) {
				if (knowledge.isRequired(names[a], names[b]) || knowledge.isRequired(names[b], names[a])) {
					fixed.add(knowledge.isRequired(names[a], names[b]) ? new int[] { a, b } : new int[] { b, a });
					continue;
				}
				if (getStrength(a, b) <= threshold) {
					continue;
				}
				boolean forward = knowledge.isAllowed(names[a], names[b]);
				if (!forward || !knowledge.isAllowed(names[b], names[a])) {
					fixed.add(forward ? new int[] { a, b } : new int[] { b, a });
					continue;
				}
				double d = getDirection(a, b);
				if (Math.max(d, 1 - d) <= directionThreshold + TIE) { // a tie at 0.5 included
					ret.addEdge(a, b);
				} else if (d > 0.5) {
					arcs.add(new int[] { a, b });
				} else {
					arcs.add(new int[] { b, a });
				}
			}
		}
		Comparator<int[]> strongestFirst = new Comparator<int[]>() {
			@Override
			public int compare(int[] x, int[] y) {
				int c = Double.compare(getStrength(y[0], y[1]), getStrength(x[0], x[1]));
				if (c == 0) {
					c = Double.compare(getDirection(y[0], y[1]), getDirection(x[0], x[1]));
				}
				if (c == 0) {
					c = names[x[0]].compareTo(names[y[0]]);
				}
				return c == 0 ? names[x[1]].compareTo(names[y[1]]) : c;
			}
		};
		Collections.sort(arcs, strongestFirst);
		Collections.sort(fixed, strongestFirst);
		for (boolean required : new boolean[] { true, false }) {
			for (int[] arc : fixed) {
				if (knowledge.isRequired(names[arc[0]], names[arc[1]]) == required && !reaches(directed, arc[1], arc[0])) {
					directed.addArc(arc[0], arc[1]);
					ret.addArc(arc[0], arc[1]);
				}
			}
		}
		for (int[] arc : arcs) {
			if (reaches(directed, arc[1], arc[0])) {
				ret.addEdge(arc[0], arc[1]);
			} else {
				directed.addArc(arc[0], arc[1]);
				ret.addArc(arc[0], arc[1]);
			}
		}
		return ret;
	}

	/** @return whether a directed path leads from {@code from} to {@code to} in {@code g}. */
	private static boolean reaches(Dag g, int from, int to) {
		boolean[] seen = new boolean[g.size()];
		List<Integer> stack = new ArrayList<Integer>();
		stack.add(from);
		seen[from] = true;
		while (!stack.isEmpty()) {
			int x = stack.remove(stack.size() - 1);
			if (x == to) {
				return true;
			}
			for (int y = 0; y < g.size(); y++) {
				if (!seen[y] && g.hasArc(x, y)) {
					seen[y] = true;
					stack.add(y);
				}
			}
		}
		return false;
	}

	/**
	 * Writes {@link #list()} as comma-separated values with the header
	 * {@code from,to,strength,direction}. Names that contain a comma, a quote or a line break are
	 * quoted.
	 */
	public void writeCsv(Writer out) throws IOException {
		out.write("from,to,strength,direction\n");
		for (ArcStrength arc : list()) {
			out.write(csv(arc.getFrom()) + "," + csv(arc.getTo()) + ","
					+ String.format(Locale.ROOT, "%.4f,%.4f", arc.getStrength(), arc.getDirection()) + "\n");
		}
		out.flush();
	}

	private static String csv(String s) {
		if (s.indexOf(',') < 0 && s.indexOf('"') < 0 && s.indexOf('\n') < 0 && s.indexOf('\r') < 0) {
			return s;
		}
		return '"' + s.replace("\"", "\"\"") + '"';
	}
}
