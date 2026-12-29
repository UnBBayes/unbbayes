package unbbayes.prs.bn.numeric;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

/**
 * A formula over the parents, as a tree. Immutable; its text reads back as the same tree.
 * @see NumericParser#expression(String, ParentTypes)
 */
public abstract class Expression {

	/** How tightly a formula binds, to know where its text needs parentheses. */
	private static final int SUM = 1;
	private static final int PRODUCT = 2;
	private static final int SIGN = 3;
	private static final int ATOM = 4;

	private final int position;

	private Expression(int position) {
		this.position = position;
	}

	/** @return where the formula starts in its text, from 0, or -1 */
	public final int getPosition() {
		return position;
	}

	/**
	 * @return the value for these parents
	 * @throws NumericModelException if the result isn't a number, as in 1 / 0
	 */
	public final double evaluate(ParentValues parents) {
		double value = compute(parents);
		if (Double.isNaN(value) || Double.isInfinite(value)) {
			throw new NumericModelException(this + " isn't a number for these parents.", position);
		}
		return value;
	}

	abstract double compute(ParentValues parents);

	/**
	 * For a formula that is a probability.
	 * @return the natural logarithm of {@link #evaluate(ParentValues)}. It is also right if the value is too small for a double,
	 *         as far as the formula consists of links, <code>exp</code>, <code>sqrt</code>, <code>min</code>, <code>max</code>, sums, products and quotients
	 */
	final double log(ParentValues parents) {
		double value = evaluate(parents);
		return value >= 0 && value < Double.MIN_NORMAL ? logOfSmall(parents, value) : Math.log(value);
	}

	/** The logarithm of a value that a double can't hold with all its digits. */
	double logOfSmall(ParentValues parents, double value) {
		return Math.log(value);
	}

	abstract int binding();

	/** Tells each parent in the formula, as often as it is named. */
	abstract void eachParent(Consumer<ParentReference> action);

	/** @return the same formula with a parent's new name */
	abstract Expression renamed(Renaming renaming);

	/** @return whether no parent is in the formula */
	final boolean isConstant() {
		boolean[] constant = { true };
		eachParent(parent -> constant[0] = false);
		return constant[0];
	}

	/** @return the text of a part, in parentheses if it binds less tightly than its place needs */
	private static String part(Expression part, int needed) {
		return part.binding() >= needed ? part.toString() : "(" + part + ")";
	}

	@Override
	public final boolean equals(Object other) {
		return other instanceof Expression && toString().equals(other.toString());
	}

	@Override
	public final int hashCode() {
		return toString().hashCode();
	}

	/** A number, 0 or above; a minus sign in front of it is a {@link Negation}. */
	static final class Constant extends Expression {
		final double value;

		Constant(double value, int position) {
			super(position);
			this.value = value;
		}

		@Override
		double compute(ParentValues parents) {
			return value;
		}

		@Override
		int binding() {
			return ATOM;
		}

		@Override
		void eachParent(Consumer<ParentReference> action) {
		}

		@Override
		Expression renamed(Renaming renaming) {
			return this;
		}

		@Override
		public String toString() {
			return Numbers.text(value);
		}
	}

	/** The value of a numeric parent. */
	static final class Parent extends Expression {
		final ParentReference parent;

		Parent(ParentReference parent, int position) {
			super(position);
			this.parent = parent;
		}

		@Override
		double compute(ParentValues parents) {
			return parents.number(parent);
		}

		@Override
		int binding() {
			return ATOM;
		}

		@Override
		void eachParent(Consumer<ParentReference> action) {
			action.accept(parent);
		}

		@Override
		Expression renamed(Renaming renaming) {
			return new Parent(renaming.parent(parent), getPosition());
		}

		@Override
		public String toString() {
			return parent.toString();
		}
	}

	static final class Negation extends Expression {
		final Expression inner;

		Negation(Expression inner, int position) {
			super(position);
			this.inner = inner;
		}

		@Override
		double compute(ParentValues parents) {
			return -inner.evaluate(parents);
		}

		@Override
		int binding() {
			return SIGN;
		}

		@Override
		void eachParent(Consumer<ParentReference> action) {
			inner.eachParent(action);
		}

		@Override
		Expression renamed(Renaming renaming) {
			return new Negation(inner.renamed(renaming), getPosition());
		}

		@Override
		public String toString() {
			return "-" + part(inner, ATOM);
		}
	}

	/** +, -, * or /. */
	static final class Operation extends Expression {
		final Expression left;
		final char operator;
		final Expression right;

		Operation(Expression left, char operator, Expression right, int position) {
			super(position);
			this.left = left;
			this.operator = operator;
			this.right = right;
		}

		@Override
		double compute(ParentValues parents) {
			double a = left.evaluate(parents);
			double b = right.evaluate(parents);
			switch (operator) {
			case '+':
				return a + b;
			case '-':
				return a - b;
			case '*':
				return a * b;
			default:
				return a / b;
			}
		}

		@Override
		double logOfSmall(ParentValues parents, double value) {
			if (operator == '-' || left.evaluate(parents) < 0 || right.evaluate(parents) < 0) {
				return Math.log(value);
			}
			double a = left.log(parents);
			double b = right.log(parents);
			if (operator != '+') {
				return operator == '*' ? a + b : a - b;
			}
			return logOfSum(a, b);
		}

		@Override
		int binding() {
			return operator == '+' || operator == '-' ? SUM : PRODUCT;
		}

		@Override
		void eachParent(Consumer<ParentReference> action) {
			left.eachParent(action);
			right.eachParent(action);
		}

		@Override
		Expression renamed(Renaming renaming) {
			return new Operation(left.renamed(renaming), operator, right.renamed(renaming), getPosition());
		}

		@Override
		public String toString() {
			// a - (b - c) keeps its parentheses: without them it is read from the left
			return part(left, binding()) + " " + operator + " " + part(right, binding() + 1);
		}
	}

	/** The functions of the language that give one number. */
	enum Function {
		min, max, abs, exp, log, sqrt, logistic, probit;

		/** @return the function with this name, or null */
		static Function of(String name) {
			for (Function function : values()) {
				if (function.name().equals(name)) {
					return function;
				}
			}
			return null;
		}

		boolean takes(int arguments) {
			return this == min || this == max ? arguments >= 1 : arguments == 1;
		}

		double apply(double[] x) {
			switch (this) {
			case min:
			case max:
				double best = x[0];
				for (double each : x) {
					best = this == min ? Math.min(best, each) : Math.max(best, each);
				}
				return best;
			case abs:
				return Math.abs(x[0]);
			case exp:
				return Math.exp(x[0]);
			case log:
				return Math.log(x[0]);
			case sqrt:
				return Math.sqrt(x[0]);
			case logistic:
				return x[0] >= 0 ? 1 / (1 + Math.exp(-x[0])) : Math.exp(x[0]) / (1 + Math.exp(x[0]));
			default:
				return StandardNormal.upperTail(-x[0]);
			}
		}
	}

	static final class Call extends Expression {
		final Function function;
		final List<Expression> arguments;

		Call(Function function, List<Expression> arguments, int position) {
			super(position);
			this.function = function;
			this.arguments = Collections.unmodifiableList(new ArrayList<Expression>(arguments));
		}

		@Override
		double compute(ParentValues parents) {
			return function.apply(values(arguments, parents));
		}

		@Override
		double logOfSmall(ParentValues parents, double value) {
			Expression argument = arguments.get(0);
			switch (function) {
			case exp:
			case logistic: // exp(x) / (1 + exp(x)), and exp(x) is nothing beside 1 here
				return argument.evaluate(parents);
			case probit:
				return StandardNormal.logUpperTail(-argument.evaluate(parents));
			case sqrt:
				return argument.log(parents) / 2;
			case min:
			case max:
				for (Expression each : arguments) {
					if (each.evaluate(parents) < 0) {
						return Math.log(value);
					}
				}
				return function.apply(logs(arguments, parents));
			default:
				return Math.log(value);
			}
		}

		@Override
		int binding() {
			return ATOM;
		}

		@Override
		void eachParent(Consumer<ParentReference> action) {
			for (Expression argument : arguments) {
				argument.eachParent(action);
			}
		}

		@Override
		Expression renamed(Renaming renaming) {
			return new Call(function, renaming.all(arguments), getPosition());
		}

		@Override
		public String toString() {
			return function + "(" + list(arguments) + ")";
		}
	}

	static double[] values(List<Expression> expressions, ParentValues parents) {
		double[] values = new double[expressions.size()];
		for (int i = 0; i < values.length; i++) {
			values[i] = expressions.get(i).evaluate(parents);
		}
		return values;
	}

	/** @return the logarithm of the sum of two numbers whose logarithms are given */
	static double logOfSum(double a, double b) {
		double larger = Math.max(a, b);
		return larger == Double.NEGATIVE_INFINITY ? larger : larger + Math.log1p(Math.exp(Math.min(a, b) - larger));
	}

	/** @return the logarithm of each value, see {@link #log(ParentValues)} */
	static double[] logs(List<Expression> expressions, ParentValues parents) {
		double[] logs = new double[expressions.size()];
		for (int i = 0; i < logs.length; i++) {
			logs[i] = expressions.get(i).log(parents);
		}
		return logs;
	}

	/** @return the texts of these formulas with commas between them */
	static String list(List<Expression> expressions) {
		StringBuilder text = new StringBuilder();
		for (Expression expression : expressions) {
			text.append(text.length() == 0 ? "" : ", ").append(expression);
		}
		return text.toString();
	}
}
