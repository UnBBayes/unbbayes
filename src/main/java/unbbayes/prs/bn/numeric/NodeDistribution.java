package unbbayes.prs.bn.numeric;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * The distribution of a node given its parents, as the author wrote it: a family whose parameters are formulas over the
 * parents, chosen by a <code>case</code>. Immutable; its text reads back as the same distribution.
 * <p>
 * A numeric node has one {@link NumericDistribution} for each combination of its parents' values, from
 * {@link #numeric(NumericType, ParentValues)}. A discrete child of a numeric node has a row of its table, from
 * {@link #discrete(List, ParentValues)}.
 * @see NumericParser
 */
public abstract class NodeDistribution {

	private NodeDistribution() {
	}

	/**
	 * @param type the node's type; a distribution that can leave its range is refused, with the text that truncates it
	 * @return the distribution for these parents
	 */
	public NumericDistribution numeric(NumericType type, ParentValues parents) {
		throw new NumericModelException(this + " is for a node with states, not for a number.");
	}

	/** @return the probability of each of the child's states for these parents; it adds up to 1 within 1e-6 */
	public double[] discrete(List<String> states, ParentValues parents) {
		throw new NumericModelException(this + " is for a numeric node, not for one with states.");
	}

	/** @return the natural logarithm of each number of {@link #discrete}, also where the number itself is too small for a double */
	double[] logDiscrete(List<String> states, ParentValues parents) {
		return Arrays.stream(discrete(states, parents)).map(Math::log).toArray();
	}

	/** @return the parents that the distribution names, in the order of the text */
	public Set<ParentReference> getParents() {
		Set<ParentReference> parents = new LinkedHashSet<ParentReference>();
		eachParent(parents::add);
		return parents;
	}

	abstract void eachParent(Consumer<ParentReference> action);

	/**
	 * @param parent a parent's present name, in a plain network
	 * @param newName its new name, or the same one
	 * @param states the new name of each of its states that gets one; empty for none
	 * @return the same distribution, written with the new names
	 */
	public NodeDistribution renamed(String parent, String newName, Map<String, String> states) {
		return renamed(new Renaming(parent, newName, states));
	}

	/**
	 * @param states the new name of each state of the node itself that gets one
	 * @return the same distribution, written with the new names
	 */
	public NodeDistribution withOwnStates(Map<String, String> states) {
		return renamed(new Renaming(states));
	}

	abstract NodeDistribution renamed(Renaming renaming);

	/** Tells how the distribution uses each parent. A parameter always needs the parent's value. */
	void eachUse(ParentUses uses) {
		eachParent(uses::value);
	}

	/** Tells each part that isn't a <code>case</code>, in the order of the text. */
	void eachBody(Consumer<NodeDistribution> action) {
		action.accept(this);
	}

	/** @return whether it is for a node with states; if not, it is for a number */
	abstract boolean isDiscrete();

	@Override
	public final boolean equals(Object other) {
		return other instanceof NodeDistribution && toString().equals(other.toString());
	}

	@Override
	public final int hashCode() {
		return toString().hashCode();
	}

	private static NumericDistribution inRange(NumericDistribution distribution, NumericType type, String text) {
		if (distribution.getLow() < type.getLow() || distribution.getHigh() > type.getHigh()) {
			throw new NumericModelException(text + " can leave the range of " + type + ". Write truncate(" + text + ", "
					+ Numbers.text(type.getLow()) + ", " + Numbers.text(type.getHigh()) + ") if that is what you mean.");
		}
		return distribution;
	}

	/** The first arm whose condition holds, or else the last one. */
	static final class Case extends NodeDistribution {
		final List<Condition> conditions;
		/** one more than the conditions: the last one is for "else" */
		final List<NodeDistribution> bodies;

		Case(List<Condition> conditions, List<NodeDistribution> bodies) {
			this.conditions = Collections.unmodifiableList(new ArrayList<Condition>(conditions));
			this.bodies = Collections.unmodifiableList(new ArrayList<NodeDistribution>(bodies));
		}

		private NodeDistribution choose(ParentValues parents) {
			for (int i = 0; i < conditions.size(); i++) {
				if (conditions.get(i).test(parents)) {
					return bodies.get(i);
				}
			}
			return bodies.get(conditions.size());
		}

		@Override
		public NumericDistribution numeric(NumericType type, ParentValues parents) {
			return choose(parents).numeric(type, parents);
		}

		@Override
		public double[] discrete(List<String> states, ParentValues parents) {
			return choose(parents).discrete(states, parents);
		}

		@Override
		double[] logDiscrete(List<String> states, ParentValues parents) {
			return choose(parents).logDiscrete(states, parents);
		}

		@Override
		void eachParent(Consumer<ParentReference> action) {
			for (int i = 0; i < bodies.size(); i++) {
				if (i < conditions.size()) {
					conditions.get(i).eachParent(action);
				}
				bodies.get(i).eachParent(action);
			}
		}

		@Override
		void eachUse(ParentUses uses) {
			for (Condition condition : conditions) {
				condition.eachUse(uses);
			}
			for (NodeDistribution body : bodies) {
				body.eachUse(uses);
			}
		}

		@Override
		void eachBody(Consumer<NodeDistribution> action) {
			for (NodeDistribution body : bodies) {
				body.eachBody(action);
			}
		}

		@Override
		boolean isDiscrete() {
			return bodies.get(0).isDiscrete(); // the parser reads every arm for the same kind of node
		}

		@Override
		NodeDistribution renamed(Renaming renaming) {
			List<Condition> newConditions = new ArrayList<Condition>();
			List<NodeDistribution> newBodies = new ArrayList<NodeDistribution>();
			for (Condition condition : conditions) {
				newConditions.add(condition.renamed(renaming));
			}
			for (NodeDistribution body : bodies) {
				newBodies.add(body.renamed(renaming));
			}
			return new Case(newConditions, newBodies);
		}

		@Override
		public String toString() {
			StringBuilder text = new StringBuilder("case { ");
			for (int i = 0; i < conditions.size(); i++) {
				text.append(conditions.get(i)).append(" -> ").append(bodies.get(i)).append("; ");
			}
			return text.append("else -> ").append(bodies.get(conditions.size())).append(" }").toString();
		}
	}

	/** {@code normal(mean, sd)} */
	static final class Normal extends NodeDistribution {
		final Expression mean;
		final Expression sd;

		Normal(Expression mean, Expression sd) {
			this.mean = mean;
			this.sd = sd;
		}

		@Override
		public NumericDistribution numeric(NumericType type, ParentValues parents) {
			return inRange(new NormalDistribution(mean.evaluate(parents), sd.evaluate(parents)), type, toString());
		}

		@Override
		void eachParent(Consumer<ParentReference> action) {
			mean.eachParent(action);
			sd.eachParent(action);
		}

		@Override
		boolean isDiscrete() {
			return false;
		}

		@Override
		NodeDistribution renamed(Renaming renaming) {
			return new Normal(mean.renamed(renaming), sd.renamed(renaming));
		}

		@Override
		public String toString() {
			return "normal(mean: " + mean + ", sd: " + sd + ")";
		}
	}

	/** {@code uniform(low, high)}; for whole numbers, both ends count. */
	static final class Uniform extends NodeDistribution {
		final Expression low;
		final Expression high;

		Uniform(Expression low, Expression high) {
			this.low = low;
			this.high = high;
		}

		@Override
		public NumericDistribution numeric(NumericType type, ParentValues parents) {
			return inRange(new UniformDistribution(low.evaluate(parents), high.evaluate(parents), type.isWhole()), type, toString());
		}

		@Override
		void eachParent(Consumer<ParentReference> action) {
			low.eachParent(action);
			high.eachParent(action);
		}

		@Override
		boolean isDiscrete() {
			return false;
		}

		@Override
		NodeDistribution renamed(Renaming renaming) {
			return new Uniform(low.renamed(renaming), high.renamed(renaming));
		}

		@Override
		public String toString() {
			return "uniform(low: " + low + ", high: " + high + ")";
		}
	}

	/** {@code truncate(d, low, high)} */
	static final class Truncate extends NodeDistribution {
		final NodeDistribution inner;
		final Expression low;
		final Expression high;

		Truncate(NodeDistribution inner, Expression low, Expression high) {
			this.inner = inner;
			this.low = low;
			this.high = high;
		}

		@Override
		public NumericDistribution numeric(NumericType type, ParentValues parents) {
			NumericType anywhere = type.isWhole() ? NumericType.INT : NumericType.REAL;
			return inRange(inner.numeric(anywhere, parents).truncate(limit(low, parents), limit(high, parents)), type, toString());
		}

		/** A limit may be infinite, which no other formula may. */
		private static double limit(Expression limit, ParentValues parents) {
			return limit instanceof Expression.Constant ? limit.compute(parents) : limit.evaluate(parents);
		}

		@Override
		void eachParent(Consumer<ParentReference> action) {
			inner.eachParent(action);
			low.eachParent(action);
			high.eachParent(action);
		}

		@Override
		boolean isDiscrete() {
			return false;
		}

		@Override
		NodeDistribution renamed(Renaming renaming) {
			return new Truncate(inner.renamed(renaming), low.renamed(renaming), high.renamed(renaming));
		}

		@Override
		public String toString() {
			return "truncate(" + inner + ", " + low + ", " + high + ")";
		}
	}

	/** {@code bins { 0..10: 0.2, 10..20: 0.8 }} */
	static final class Bins extends NodeDistribution {
		final double[] edges;
		final List<Expression> probabilities;

		Bins(double[] edges, List<Expression> probabilities) {
			this.edges = edges.clone();
			this.probabilities = Collections.unmodifiableList(new ArrayList<Expression>(probabilities));
		}

		@Override
		public NumericDistribution numeric(NumericType type, ParentValues parents) {
			if (edges[0] < type.getLow() || edges[edges.length - 1] > type.getHigh()) {
				throw new NumericModelException(this + " has a bin outside the range of " + type + ".", -1,
						NumericModelException.Reason.BINS_OUTSIDE);
			}
			return new BinsDistribution(edges, Expression.values(probabilities, parents), Expression.logs(probabilities, parents),
					type.isWhole());
		}

		@Override
		void eachParent(Consumer<ParentReference> action) {
			for (Expression probability : probabilities) {
				probability.eachParent(action);
			}
		}

		@Override
		boolean isDiscrete() {
			return false;
		}

		@Override
		NodeDistribution renamed(Renaming renaming) {
			return new Bins(edges, renaming.all(probabilities));
		}

		@Override
		public String toString() {
			StringBuilder text = new StringBuilder("bins { ");
			for (int i = 0; i < probabilities.size(); i++) {
				text.append(i == 0 ? "" : ", ").append(Numbers.text(edges[i])).append("..").append(Numbers.text(edges[i + 1]))
						.append(": ").append(probabilities.get(i));
			}
			return text.append(" }").toString();
		}
	}

	/** A value that the parents fix, {@code X = 2 * W}. The language has it; numeric nodes don't yet. */
	static final class Formula extends NodeDistribution {
		final Expression formula;

		Formula(Expression formula) {
			this.formula = formula;
		}

		NumericModelException refusal(NumericType type) {
			return new NumericModelException("The value " + formula + " is fixed by the parents, so it has no density. Write the"
					+ " formula in the child that uses it, or give the node a small standard deviation: normal(mean: " + formula
					+ ", sd: 0.01).", formula.getPosition(), NumericModelException.Reason.ONE_VALUE, formula.toString(), type);
		}

		@Override
		public NumericDistribution numeric(NumericType type, ParentValues parents) {
			throw refusal(type);
		}

		@Override
		void eachParent(Consumer<ParentReference> action) {
			formula.eachParent(action);
		}

		@Override
		boolean isDiscrete() {
			return false;
		}

		@Override
		NodeDistribution renamed(Renaming renaming) {
			return new Formula(formula.renamed(renaming));
		}

		@Override
		public String toString() {
			return formula.toString();
		}
	}

	/** One state for certain. */
	static final class State extends NodeDistribution {
		final String state;

		State(String state) {
			this.state = state;
		}

		@Override
		public double[] discrete(List<String> states, ParentValues parents) {
			double[] row = new double[states.size()];
			row[index(states, state)] = 1;
			return row;
		}

		@Override
		void eachParent(Consumer<ParentReference> action) {
		}

		@Override
		boolean isDiscrete() {
			return true;
		}

		@Override
		NodeDistribution renamed(Renaming renaming) {
			return new State(renaming.ownState(state));
		}

		@Override
		public String toString() {
			return Tokens.state(state);
		}
	}

	private static int index(List<String> states, String state) {
		int index = states.indexOf(state);
		if (index < 0) {
			throw new NumericModelException("The node has no state " + state + ". Its states are " + String.join(", ", states) + ".");
		}
		return index;
	}

	/** {@code bernoulli(p)}: p for the state true, and the rest for false. */
	static final class Bernoulli extends NodeDistribution {
		final Expression p;

		Bernoulli(Expression p) {
			this.p = p;
		}

		@Override
		public double[] discrete(List<String> states, ParentValues parents) {
			double[] row = new double[states.size()];
			double yes = p.evaluate(parents);
			Families.checkProbability(yes);
			row[index(states, "true")] = yes;
			row[index(states, "false")] = rest(yes, parents);
			return row;
		}

		@Override
		double[] logDiscrete(List<String> states, ParentValues parents) {
			double[] row = super.logDiscrete(states, parents);
			row[index(states, "true")] = p.log(parents);
			Expression rest = rest();
			if (rest != null) {
				row[index(states, "false")] = rest.log(parents);
			}
			return row;
		}

		private double rest(double yes, ParentValues parents) {
			Expression rest = rest();
			return rest == null ? 1 - yes : rest.evaluate(parents);
		}

		/** 1 - p, for a link; else null. It is computed by itself: 1 - logistic(40) would be 0, and it is 4e-18. */
		private Expression rest() {
			if (p instanceof Expression.Call) {
				Expression.Call call = (Expression.Call) p;
				if (call.function == Expression.Function.logistic || call.function == Expression.Function.probit) {
					return new Expression.Call(call.function, Collections.<Expression>singletonList(
							new Expression.Negation(call.arguments.get(0), call.getPosition())), call.getPosition());
				}
			}
			return null;
		}

		@Override
		void eachParent(Consumer<ParentReference> action) {
			p.eachParent(action);
		}

		@Override
		boolean isDiscrete() {
			return true;
		}

		@Override
		NodeDistribution renamed(Renaming renaming) {
			return new Bernoulli(p.renamed(renaming));
		}

		@Override
		public String toString() {
			return "bernoulli(" + p + ")";
		}
	}

	/** {@code categorical([p1, p2, ...])} or {@code categorical(softmax([x1, x2, ...]))}, in the order of the node's states. */
	static final class Categorical extends NodeDistribution {
		final List<Expression> entries;
		final boolean softmax;

		Categorical(List<Expression> entries, boolean softmax) {
			this.entries = Collections.unmodifiableList(new ArrayList<Expression>(entries));
			this.softmax = softmax;
		}

		@Override
		public double[] discrete(List<String> states, ParentValues parents) {
			if (entries.size() != states.size()) {
				throw new NumericModelException(this + " has " + entries.size() + " numbers, but the node has " + states.size()
						+ " states: " + String.join(", ", states) + ".");
			}
			double[] row = Expression.values(entries, parents);
			if (softmax) {
				return softmax(row);
			}
			Families.checkRow(row, "The probabilities of " + this);
			return row;
		}

		@Override
		double[] logDiscrete(List<String> states, ParentValues parents) {
			double[] row = discrete(states, parents);
			if (!softmax) {
				return Expression.logs(entries, parents);
			}
			double[] x = Expression.values(entries, parents);
			int largest = 0;
			for (int i = 0; i < x.length; i++) {
				largest = x[i] > x[largest] ? i : largest;
			}
			double[] logs = new double[x.length];
			for (int i = 0; i < x.length; i++) {
				logs[i] = Math.log(row[largest]) + x[i] - x[largest];
			}
			return logs;
		}

		private static double[] softmax(double[] x) {
			double largest = Double.NEGATIVE_INFINITY;
			for (double each : x) {
				largest = Math.max(largest, each);
			}
			double sum = 0;
			double[] row = new double[x.length];
			for (int i = 0; i < x.length; i++) {
				row[i] = Math.exp(x[i] - largest); // at most 1, so that a large number doesn't overflow
				sum += row[i];
			}
			for (int i = 0; i < x.length; i++) {
				row[i] /= sum;
			}
			return row;
		}

		@Override
		void eachParent(Consumer<ParentReference> action) {
			for (Expression entry : entries) {
				entry.eachParent(action);
			}
		}

		@Override
		boolean isDiscrete() {
			return true;
		}

		@Override
		NodeDistribution renamed(Renaming renaming) {
			return new Categorical(renaming.all(entries), softmax);
		}

		@Override
		public String toString() {
			String list = "[" + Expression.list(entries) + "]";
			return "categorical(" + (softmax ? "softmax(" + list + ")" : list) + ")";
		}
	}
}
