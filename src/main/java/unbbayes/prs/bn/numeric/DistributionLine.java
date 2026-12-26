package unbbayes.prs.bn.numeric;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.BiFunction;

/**
 * One line of a number's distribution, as a form can show it: conditions joined by <i>and</i>, a shape, and its two formulas
 * (#2804, docs/design/numeric-nodes.md). {@link #of} takes a distribution apart, if lines can show it.
 * <p>
 * <b>Not yet public API:</b> only the network window uses it, and it changes with the next pieces of #2804.
 */
public final class DistributionLine {

	/** What a condition says about a parent. */
	public enum Relation {
		/** the parent has this state, or another one */
		IS, IS_NOT,
		/** the parent's value is below a number; is that number or above it; is in between, where the second number doesn't count */
		BELOW, FROM, BETWEEN
	}

	/** One condition. */
	public static final class Part {
		private final String parent;
		private final Relation relation;
		private final String state;
		private final double low;
		private final double high;

		private Part(String parent, Relation relation, String state, double low, double high) {
			this.parent = parent;
			this.relation = relation;
			this.state = state;
			this.low = low;
			this.high = high;
		}

		/** @param relation {@link Relation#IS} or {@link Relation#IS_NOT} */
		public static Part state(String parent, Relation relation, String state) {
			return new Part(parent, relation, state, Double.NaN, Double.NaN);
		}

		/**
		 * @param relation one of those of a number
		 * @param low not used by {@link Relation#BELOW}
		 * @param high not used by {@link Relation#FROM}
		 */
		public static Part number(String parent, Relation relation, double low, double high) {
			return new Part(parent, relation, null, low, high);
		}

		public String getParent() {
			return parent;
		}

		public Relation getRelation() {
			return relation;
		}

		public String getState() {
			return state;
		}

		public double getLow() {
			return low;
		}

		public double getHigh() {
			return high;
		}

		/** @return the condition in the language of {@link NumericParser} */
		@Override
		public String toString() {
			String name = Tokens.quoted(parent);
			switch (relation) {
			case IS:
				return name + " = " + Tokens.state(state);
			case IS_NOT:
				return name + " != " + Tokens.state(state);
			case BELOW:
				return name + " < " + Numbers.text(high);
			case FROM:
				return name + " >= " + Numbers.text(low);
			default:
				return name + " >= " + Numbers.text(low) + " and " + name + " < " + Numbers.text(high);
			}
		}
	}

	private final List<Part> when;
	private final boolean uniform;
	private final String first;
	private final String second;
	private final List<Double> chances;

	private DistributionLine(List<Part> when, List<Double> chances) {
		this.when = Collections.unmodifiableList(when);
		this.uniform = false;
		this.first = null;
		this.second = null;
		this.chances = Collections.unmodifiableList(chances);
	}

	private DistributionLine(List<Part> when, boolean uniform, String first, String second) {
		this.chances = Collections.emptyList();
		this.when = Collections.unmodifiableList(when);
		this.uniform = uniform;
		this.first = first;
		this.second = second;
	}

	/** @return the probability of each state, for a node with states; empty for a number */
	public List<Double> getChances() {
		return chances;
	}

	/** @return the conditions, which must all hold; empty for the last line, which is for everything else */
	public List<Part> getWhen() {
		return when;
	}

	/** @return whether it is a uniform; else it is a normal, cut off at the ends of the scale */
	public boolean isUniform() {
		return uniform;
	}

	/** @return the formula of the average of a normal, or of where a uniform starts */
	public String getFirst() {
		return first;
	}

	/** @return the formula of the standard deviation of a normal, or of where a uniform ends */
	public String getSecond() {
		return second;
	}

	/**
	 * @param type the scale of the number
	 * @return the lines, of which the first one that matches is used, or null if lines can't show the distribution: it has an
	 *         <i>or</i>, for example, a case inside a case, or a normal that is cut off elsewhere than at the ends
	 */
	public static List<DistributionLine> of(NodeDistribution distribution, NumericType type) {
		return of(distribution, (when, body) -> line(when, body, type));
	}

	/**
	 * As {@link #of(NodeDistribution, NumericType)}, for a node with states: each line has their probabilities. A formula in one,
	 * such as a <code>logistic</code>, can't be shown.
	 * @param states the states of the node
	 */
	public static List<DistributionLine> of(NodeDistribution distribution, List<String> states) {
		return of(distribution, (when, body) -> line(when, body, states));
	}

	private static List<DistributionLine> of(NodeDistribution distribution, BiFunction<List<Part>, NodeDistribution, DistributionLine> read) {
		List<Condition> conditions = Collections.emptyList();
		List<NodeDistribution> bodies = Collections.singletonList(distribution);
		if (distribution instanceof NodeDistribution.Case) {
			conditions = ((NodeDistribution.Case) distribution).conditions;
			bodies = ((NodeDistribution.Case) distribution).bodies;
		}
		List<DistributionLine> lines = new ArrayList<DistributionLine>();
		for (int i = 0; i < bodies.size(); i++) {
			List<Part> when = new ArrayList<Part>();
			DistributionLine line = i < conditions.size() && !addParts(conditions.get(i), when) ? null : read.apply(when, bodies.get(i));
			if (line == null) {
				return null;
			}
			lines.add(line);
		}
		return lines;
	}

	/** @return the line, or null if lines can't show the body */
	static DistributionLine line(List<Part> when, NodeDistribution body, List<String> states) {
		if (body instanceof NodeDistribution.Case || !body.getParents().isEmpty()) {
			return null;
		}
		List<Double> chances = new ArrayList<Double>();
		for (double each : body.discrete(states, null)) { // it uses no parent
			chances.add(each);
		}
		return new DistributionLine(when, chances);
	}

	/** @return whether it is cut off exactly at the ends of the scale */
	static boolean isAt(NodeDistribution.Truncate kept, NumericType type) {
		Double low = constant(kept.low);
		Double high = constant(kept.high);
		return low != null && high != null && low == type.getLow() && high == type.getHigh();
	}

	/** @return the line, or null if lines can't show the body */
	static DistributionLine line(List<Part> when, NodeDistribution body, NumericType type) {
		if (body instanceof NodeDistribution.Uniform) {
			NodeDistribution.Uniform uniform = (NodeDistribution.Uniform) body;
			return new DistributionLine(when, true, uniform.low.toString(), uniform.high.toString());
		}
		NodeDistribution inner = body;
		boolean open = Double.isInfinite(type.getLow()) && Double.isInfinite(type.getHigh());
		if (body instanceof NodeDistribution.Truncate) {
			if (!isAt((NodeDistribution.Truncate) body, type)) {
				return null;
			}
			inner = ((NodeDistribution.Truncate) body).inner;
		} else if (!open) {
			return null; // it is refused when the table is calculated, because it can leave the scale
		}
		if (!(inner instanceof NodeDistribution.Normal)) {
			return null;
		}
		NodeDistribution.Normal normal = (NodeDistribution.Normal) inner;
		return new DistributionLine(when, false, normal.mean.toString(), normal.sd.toString());
	}

	/** @return whether the condition is made of parts joined by <i>and</i>, which are then added */
	static boolean addParts(Condition condition, List<Part> parts) {
		if (condition instanceof Condition.Both) {
			Condition.Both both = (Condition.Both) condition;
			return both.and && addParts(both.left, parts) && addParts(both.right, parts);
		}
		if (condition instanceof Condition.InState) {
			Condition.InState state = (Condition.InState) condition;
			return state.parent.getArguments() == null
					&& parts.add(Part.state(state.parent.getName(), state.equal ? Relation.IS : Relation.IS_NOT, state.state));
		}
		if (!(condition instanceof Condition.Compare)) {
			return false;
		}
		Condition.Compare compare = (Condition.Compare) condition;
		Double limit = constant(compare.right);
		if (limit == null || !(compare.left instanceof Expression.Parent)
				|| ((Expression.Parent) compare.left).parent.getArguments() != null) {
			return false;
		}
		String parent = ((Expression.Parent) compare.left).parent.getName();
		if (compare.comparison == Comparison.AT_LEAST) {
			return parts.add(Part.number(parent, Relation.FROM, limit, Double.NaN));
		}
		if (compare.comparison != Comparison.LESS) {
			return false;
		}
		Part before = parts.isEmpty() ? null : parts.get(parts.size() - 1);
		if (before != null && before.relation == Relation.FROM && before.parent.equals(parent) && before.low < limit) {
			parts.set(parts.size() - 1, Part.number(parent, Relation.BETWEEN, before.low, limit));
			return true;
		}
		return parts.add(Part.number(parent, Relation.BELOW, Double.NaN, limit));
	}

	/** @return the number, if the author wrote one and not a formula; else null */
	private static Double constant(Expression expression) {
		if (expression instanceof Expression.Constant) {
			return ((Expression.Constant) expression).value;
		}
		if (expression instanceof Expression.Negation) {
			Double inner = constant(((Expression.Negation) expression).inner);
			return inner == null ? null : 0.0 - inner;
		}
		return null;
	}
}
