package unbbayes.prs.mebn.compiler.lpd;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import unbbayes.prs.mebn.compiler.lpd.LpdTree.Body;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Condition;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Expression;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Node;

/**
 * The nodes that LPD 2 adds to the syntax tree (#3162), as {@code docs/design/lpd2.md} describes them. {@link Lpd2Parser} builds the tree
 * and {@link Lpd2Formatter} writes it.
 *
 * <p>LPD 2 also uses these nodes of {@link LpdTree}, with the same meaning: {@link LpdTree.And}, {@link LpdTree.Or}, {@link LpdTree.Not},
 * {@link LpdTree.NumberLiteral}, {@link LpdTree.NameValue}, {@link LpdTree.Negate} and {@link LpdTree.Binary}. A script is wholly in one
 * language or the other, so code that reads today's scripts never meets the nodes of this class.</p>
 *
 * <p>As in {@link LpdTree}, the tree is immutable, holds what the author wrote, and knows no model. So a {@link Application} can be a
 * parent, a function or a named distribution, and a name can be a state, a variable or a parent of a plain network.</p>
 *
 * <p>{@link Object#toString()} of a node of this class writes it as LPD 2. The shared nodes write themselves as today's scripts;
 * {@link Lpd2Formatter#format(Node)} writes any node as LPD 2.</p>
 */
public final class Lpd2Tree {

	private Lpd2Tree() {
	}

	private static <T> List<T> copy(List<T> list) {
		return Collections.unmodifiableList(new ArrayList<T>(list));
	}

	/** A whole script, with its {@code lpd2} marker. */
	public static final class Script extends Node {
		/** what the script gives */
		public final Block body;

		Script(int start, int end, Block body) {
			super(start, end);
			this.body = body;
		}

		@Override
		void write(StringBuilder out) {
			Lpd2Formatter.write(out, this);
		}
	}

	/** Definitions, which may be none, and the distribution that uses them. */
	public static final class Block extends Body {
		/** the definitions, in the order written */
		public final List<Let> lets;
		/** a {@link Case}, a {@link Row}, a {@link Noisy}, a {@link Bins} or a {@link Value} */
		public final Body distribution;

		Block(int start, int end, List<Let> lets, Body distribution) {
			super(start, end);
			this.lets = copy(lets);
			this.distribution = distribution;
		}

		@Override
		void write(StringBuilder out) {
			Lpd2Formatter.write(out, this);
		}
	}

	/** {@code let name = value;}. */
	public static final class Let extends Node {
		/** the name it defines */
		public final String name;
		/** its value */
		public final Expression value;

		Let(int start, int end, String name, Expression value) {
			super(start, end);
			this.name = name;
			this.value = value;
		}

		@Override
		void write(StringBuilder out) {
			Lpd2Formatter.write(out, this);
		}
	}

	/** {@code case { guard -> …; else -> … }}: the first arm whose guard is true decides. */
	public static final class Case extends Body {
		/** the arms, in order; empty if there is only an {@code else} */
		public final List<Arm> arms;
		/** what {@code else} gives */
		public final Block otherwise;

		Case(int start, int end, List<Arm> arms, Block otherwise) {
			super(start, end);
			this.arms = copy(arms);
			this.otherwise = otherwise;
		}

		@Override
		void write(StringBuilder out) {
			Lpd2Formatter.write(out, this);
		}
	}

	/** {@code guard -> body}. */
	public static final class Arm extends Node {
		/** when the arm applies */
		public final Condition guard;
		/** what it gives */
		public final Block body;

		Arm(int start, int end, Condition guard, Block body) {
			super(start, end);
			this.guard = guard;
			this.body = body;
		}

		@Override
		void write(StringBuilder out) {
			Lpd2Formatter.write(out, this);
		}
	}

	/** {@code { a: .4, rest }}, or the same after {@code normalize}. */
	public static final class Row extends Body {
		/** whether the row is rescaled to sum to 1 */
		public final boolean normalized;
		/** the entries, in the order written; at least one */
		public final List<Entry> entries;

		Row(int start, int end, boolean normalized, List<Entry> entries) {
			super(start, end);
			this.normalized = normalized;
			this.entries = copy(entries);
		}

		@Override
		void write(StringBuilder out) {
			Lpd2Formatter.write(out, this);
		}
	}

	/** {@code state: value}, or {@code rest} for the states left out. */
	public static final class Entry extends Node {
		/** the state; null for {@code rest} */
		public final String state;
		/** its probability; null for {@code rest} */
		public final Expression value;

		Entry(int start, int end, String state, Expression value) {
			super(start, end);
			this.state = state;
			this.value = value;
		}

		/** @return whether this is {@code rest} */
		public boolean isRest() {
			return state == null;
		}

		@Override
		void write(StringBuilder out) {
			Lpd2Formatter.write(out, this);
		}
	}

	/** {@code noisy_or { leak: …, cause, … }} or {@code noisy_max { … }}: independent causes. */
	public static final class Noisy extends Body {
		/** true for {@code noisy_max}, false for {@code noisy_or} */
		public final boolean max;
		/** what happens without a cause: an {@link Expression} for {@code noisy_or}, a {@link Row} for {@code noisy_max} */
		public final Node leak;
		/** the causes, in the order written */
		public final List<Cause> causes;

		Noisy(int start, int end, boolean max, Node leak, List<Cause> causes) {
			super(start, end);
			this.max = max;
			this.leak = leak;
			this.causes = copy(causes);
		}

		@Override
		void write(StringBuilder out) {
			Lpd2Formatter.write(out, this);
		}
	}

	/** {@code for sen where Monitors(sen, b) : Triggered(sen) -> 0.30}. */
	public static final class Cause extends Node {
		/** the variables after {@code for}; empty without a {@code for} */
		public final List<Variable> variables;
		/** which instances are considered; null without a {@code where} */
		public final Condition where;
		/** when the cause is present */
		public final Condition guard;
		/** what it does: an {@link Expression} or a {@link Row} */
		public final Node effect;

		Cause(int start, int end, List<Variable> variables, Condition where, Condition guard, Node effect) {
			super(start, end);
			this.variables = copy(variables);
			this.where = where;
			this.guard = guard;
			this.effect = effect;
		}

		@Override
		void write(StringBuilder out) {
			Lpd2Formatter.write(out, this);
		}
	}

	/** {@code bins { 0..10: .3, 10..20: .7 }}. */
	public static final class Bins extends Body {
		/** the bins, in the order written; at least one */
		public final List<Bin> bins;

		Bins(int start, int end, List<Bin> bins) {
			super(start, end);
			this.bins = copy(bins);
		}

		@Override
		void write(StringBuilder out) {
			Lpd2Formatter.write(out, this);
		}
	}

	/** {@code low..high: probability}. */
	public static final class Bin extends Node {
		/** the lower end as written: a number, {@code inf}, or either after a "-" */
		public final String low;
		/** the upper end, written in the same way */
		public final String high;
		/** the bin's probability */
		public final Expression probability;

		Bin(int start, int end, String low, String high, Expression probability) {
			super(start, end);
			this.low = low;
			this.high = high;
			this.probability = probability;
		}

		@Override
		void write(StringBuilder out) {
			Lpd2Formatter.write(out, this);
		}
	}

	/**
	 * A distribution that is written as an expression: a named distribution, a state or a formula. The text alone doesn't tell which: a name
	 * by itself can be a state or a variable, and {@code f(x)} a distribution, a function or a parent.
	 */
	public static final class Value extends Body {
		/** the expression */
		public final Expression expression;

		Value(int start, int end, Expression expression) {
			super(start, end);
			this.expression = expression;
		}

		@Override
		void write(StringBuilder out) {
			Lpd2Formatter.write(out, this);
		}
	}

	/** What an aggregate computes over a set. */
	public enum Aggregate {
		/** whether the condition holds for some member; false over nothing */
		ANY,
		/** whether it holds for every member; <b>true over nothing</b>, unlike today's {@code if all} */
		ALL,
		/** for how many members it holds */
		COUNT,
		/** the sum of the values; 0 over nothing */
		SUM,
		/** their mean; an error over nothing, as the next three */
		MEAN,
		/** the smallest */
		MIN,
		/** the largest */
		MAX,
		/** the most frequent */
		MODE;

		/** @return how it is written */
		public String word() {
			return name().toLowerCase(java.util.Locale.ROOT);
		}

		/** @return whether it gives true or false, and not a value */
		public boolean isCondition() {
			return this == ANY || this == ALL;
		}
	}

	/** {@code { st in Starship where D : C }}. */
	public static final class Set extends Node {
		/** the variables; at least one */
		public final List<Variable> variables;
		/** which instances are considered; null without a {@code where} */
		public final Condition where;
		/** what is asked of them: a {@link Condition} or an {@link Expression}; null without a ":" */
		public final Node head;

		Set(int start, int end, List<Variable> variables, Condition where, Node head) {
			super(start, end);
			this.variables = copy(variables);
			this.where = where;
			this.head = head;
		}

		@Override
		void write(StringBuilder out) {
			Lpd2Formatter.write(out, this);
		}
	}

	/** {@code st} or {@code st in Starship}. */
	public static final class Variable extends Node {
		/** the variable */
		public final String name;
		/** its type; null when it is not written */
		public final String type;

		Variable(int start, int end, String name, String type) {
			super(start, end);
			this.name = name;
			this.type = type;
		}

		@Override
		void write(StringBuilder out) {
			Lpd2Formatter.write(out, this);
		}
	}

	/** {@code any { … }} or {@code all { … }}. */
	public static final class Quantified extends Condition {
		/** {@link Aggregate#ANY} or {@link Aggregate#ALL} */
		public final Aggregate kind;
		/** over what */
		public final Set set;

		Quantified(int start, int end, Aggregate kind, Set set) {
			super(start, end);
			this.kind = kind;
			this.set = set;
		}

		@Override
		void write(StringBuilder out) {
			Lpd2Formatter.write(out, this);
		}
	}

	/** {@code count { … }}, {@code sum { … }} and the other aggregates that give a value. */
	public static final class Aggregated extends Expression {
		/** any but {@link Aggregate#ANY} and {@link Aggregate#ALL} */
		public final Aggregate kind;
		/** over what */
		public final Set set;

		Aggregated(int start, int end, Aggregate kind, Set set) {
			super(start, end);
			this.kind = kind;
			this.set = set;
		}

		@Override
		void write(StringBuilder out) {
			Lpd2Formatter.write(out, this);
		}
	}

	/** The operator of a {@link Compare}. */
	public enum Comparison {
		/** the same value */
		EQUAL("="),
		/** another value */
		NOT_EQUAL("!="),
		/** smaller */
		LESS("<"),
		/** smaller or the same */
		AT_MOST("<="),
		/** larger */
		GREATER(">"),
		/** larger or the same */
		AT_LEAST(">=");

		/** how it is written */
		public final String symbol;

		Comparison(String symbol) {
			this.symbol = symbol;
		}
	}

	/** {@code left op right}. */
	public static final class Compare extends Condition {
		/** the left side */
		public final Expression left;
		/** the operator */
		public final Comparison op;
		/** the right side */
		public final Expression right;

		Compare(int start, int end, Expression left, Comparison op, Expression right) {
			super(start, end);
			this.left = left;
			this.op = op;
			this.right = right;
		}

		@Override
		void write(StringBuilder out) {
			Lpd2Formatter.write(out, this);
		}
	}

	/** A Boolean parent used as a condition: {@code Smokes(p)}. */
	public static final class Holds extends Condition {
		/** the parent; its arguments are names */
		public final Application parent;

		Holds(int start, int end, Application parent) {
			super(start, end);
			this.parent = parent;
		}

		@Override
		void write(StringBuilder out) {
			Lpd2Formatter.write(out, this);
		}
	}

	/** {@code true} or {@code false} as a condition. As a value, it is an {@link LpdTree.NameValue}. */
	public static final class Truth extends Condition {
		/** which of the two */
		public final boolean value;

		Truth(int start, int end, boolean value) {
			super(start, end);
			this.value = value;
		}

		@Override
		void write(StringBuilder out) {
			Lpd2Formatter.write(out, this);
		}
	}

	/** {@code name(…)}: a parent, a function or a named distribution. */
	public static final class Application extends Expression {
		/** the name as written */
		public final String name;
		/** the arguments, in order */
		public final List<Argument> args;

		Application(int start, int end, String name, List<Argument> args) {
			super(start, end);
			this.name = name;
			this.args = copy(args);
		}

		/** @return whether an argument has a name or is a list, directly or further in, which only a named distribution can have */
		public boolean isDistribution() {
			for (Argument arg : args) {
				if (arg != null && (arg.name != null || arg.value instanceof ListLiteral
						|| arg.value instanceof Application && ((Application) arg.value).isDistribution())) {
					return true;
				}
			}
			return false;
		}

		@Override
		void write(StringBuilder out) {
			Lpd2Formatter.write(out, this);
		}
	}

	/** {@code value} or {@code name: value}. */
	public static final class Argument extends Node {
		/** the argument's name; null when it is not written */
		public final String name;
		/** its value */
		public final Expression value;

		Argument(int start, int end, String name, Expression value) {
			super(start, end);
			this.name = name;
			this.value = value;
		}

		@Override
		void write(StringBuilder out) {
			Lpd2Formatter.write(out, this);
		}
	}

	/** {@code [ a, b ]}; it occurs only as an argument. */
	public static final class ListLiteral extends Expression {
		/** the items, in order; at least one */
		public final List<Expression> items;

		ListLiteral(int start, int end, List<Expression> items) {
			super(start, end);
			this.items = copy(items);
		}

		@Override
		void write(StringBuilder out) {
			Lpd2Formatter.write(out, this);
		}
	}

	/** {@code parent_count}: the number of parents. */
	public static final class ParentCount extends Expression {
		ParentCount(int start, int end) {
			super(start, end);
		}

		@Override
		void write(StringBuilder out) {
			Lpd2Formatter.write(out, this);
		}
	}
}
