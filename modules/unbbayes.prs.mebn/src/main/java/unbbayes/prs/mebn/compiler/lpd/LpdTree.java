package unbbayes.prs.mebn.compiler.lpd;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The syntax tree of an LPD script (#2602), as {@code docs/design/lpd2.md} describes it: immutable, with no evaluation state, and with
 * the position of every node in the text. {@link LpdParser} builds it.
 *
 * <p>The tree holds what the author wrote and nothing else. A name is only a {@link Name} or a {@link NameValue} here: whether it is a
 * parent, an ordinary variable, a state, an entity or a variable of the script depends on the model, which the parser does not know.
 * Undeclared states are not filled in, and a {@code CARDINALITY} is not bound to its clause.</p>
 *
 * <p>{@link Object#toString()} of any node writes it as a script again, with the operands grouped as the tree groups them.</p>
 */
public final class LpdTree {

	private LpdTree() {
	}

	/** Any node of the tree. */
	public abstract static class Node {
		/** offset of the node's first character in the script */
		public final int start;
		/** offset just after the node's last character */
		public final int end;

		Node(int start, int end) {
			this.start = start;
			this.end = end;
		}

		abstract void write(StringBuilder out);

		/** @return this node as a script */
		@Override
		public final String toString() {
			StringBuilder out = new StringBuilder();
			write(out);
			return out.toString();
		}
	}

	private static <T> List<T> copy(List<T> list) {
		return Collections.unmodifiableList(new ArrayList<T>(list));
	}

	private static void join(StringBuilder out, List<? extends Node> nodes, String separator) {
		for (int i = 0; i < nodes.size(); i++) {
			out.append(i == 0 ? "" : separator);
			nodes.get(i).write(out);
		}
	}

	/** A whole script. */
	public static final class Script extends Node {
		/** the distribution, or null for an empty script, which gives every state the same probability */
		public final Body body;

		Script(int start, int end, Body body) {
			super(start, end);
			this.body = body;
		}

		@Override
		void write(StringBuilder out) {
			if (body != null) {
				body.write(out);
			}
		}
	}

	/** What an arm or an {@code else} gives: a {@link Row}, a {@link Case}, or a {@link Let} around a case. */
	public abstract static class Body extends Node {
		Body(int start, int end) {
			super(start, end);
		}

		/** Writes the body between brackets, as an arm needs it. */
		final void writeBlock(StringBuilder out) {
			if (this instanceof Row) {
				write(out);
			} else {
				out.append("[ ");
				write(out);
				out.append(" ]");
			}
		}
	}

	/** {@code name = value}: a state's probability, or a variable of the script. */
	public static final class Entry extends Node {
		/** the name as written */
		public final String name;
		/** what the name gets */
		public final Expression value;

		Entry(int start, int end, String name, Expression value) {
			super(start, end);
			this.name = name;
			this.value = value;
		}

		@Override
		void write(StringBuilder out) {
			out.append(name).append(" = ");
			value.write(out);
		}
	}

	/** {@code [ a = .4, b = .6 ]}. States that the row does not declare are not in it. */
	public static final class Row extends Body {
		/** the entries, in the order written; at least one */
		public final List<Entry> entries;

		Row(int start, int end, List<Entry> entries) {
			super(start, end);
			this.entries = copy(entries);
		}

		@Override
		void write(StringBuilder out) {
			out.append("[ ");
			join(out, entries, ", ");
			out.append(" ]");
		}
	}

	/** Entries before a nested {@code if} in the same brackets: {@code x = .1, if … else …}. */
	public static final class Let extends Body {
		/** the entries, in the order written; at least one */
		public final List<Entry> entries;
		/** the nested {@code if} */
		public final Case body;

		Let(int start, int end, List<Entry> entries, Case body) {
			super(start, end);
			this.entries = copy(entries);
			this.body = body;
		}

		@Override
		void write(StringBuilder out) {
			join(out, entries, ", ");
			out.append(", ");
			body.write(out);
		}
	}

	/** {@code if … else if … else …}: the first arm whose guard is true decides. */
	public static final class Case extends Body {
		/** the arms, in order; at least one */
		public final List<Arm> arms;
		/** the final {@code else} */
		public final Body otherwise;

		Case(int start, int end, List<Arm> arms, Body otherwise) {
			super(start, end);
			this.arms = copy(arms);
			this.otherwise = otherwise;
		}

		@Override
		void write(StringBuilder out) {
			join(out, arms, " else ");
			out.append(" else ");
			otherwise.writeBlock(out);
		}
	}

	/** One {@code if} with what it gives. */
	public static final class Arm extends Node {
		/** when the arm applies */
		public final Quantified guard;
		/** what it gives */
		public final Body body;

		Arm(int start, int end, Quantified guard, Body body) {
			super(start, end);
			this.guard = guard;
			this.body = body;
		}

		@Override
		void write(StringBuilder out) {
			out.append("if ");
			guard.write(out);
			out.append(' ');
			body.writeBlock(out);
		}
	}

	/** Anything that is true or false. */
	public abstract static class Condition extends Node {
		Condition(int start, int end) {
			super(start, end);
		}
	}

	/** How a {@link Quantified} combines the instances. Not a yes/no flag: LPD 2 adds kinds. */
	public enum Kind {
		/** true if the condition holds for at least one combination of the parents' instances */
		ANY,
		/**
		 * true if the condition holds for every combination of the parents' instances, and <b>false when there is none</b>. That differs
		 * from the usual logic, where "all of nothing" is true, but it is what LPD scripts have always meant. So {@code any} and
		 * {@code all} are both false over nothing, and the script goes on to the next arm or the {@code else}.
		 */
		ALL
	}

	/** {@code any st.t have ( … )}. */
	public static final class Quantified extends Condition {
		/** how the instances are combined */
		public final Kind kind;
		/** the variables after {@code any} or {@code all}, as written */
		public final List<String> varset;
		/** the condition in the parentheses */
		public final Condition head;

		Quantified(int start, int end, Kind kind, List<String> varset, Condition head) {
			super(start, end);
			this.kind = kind;
			this.varset = copy(varset);
			this.head = head;
		}

		@Override
		void write(StringBuilder out) {
			out.append(kind == Kind.ANY ? "any " : "all ").append(String.join(".", varset)).append(" have ( ");
			head.write(out);
			out.append(" )");
		}
	}

	/** Two or more conditions joined by {@code &}. */
	public static final class And extends Condition {
		/** the operands, in the order written */
		public final List<Condition> operands;

		And(int start, int end, List<Condition> operands) {
			super(start, end);
			this.operands = copy(operands);
		}

		@Override
		void write(StringBuilder out) {
			writeOperands(out, operands, " & ");
		}
	}

	/** Two or more conditions joined by {@code |}, which binds less tightly than {@code &}. */
	public static final class Or extends Condition {
		/** the operands, in the order written */
		public final List<Condition> operands;

		Or(int start, int end, List<Condition> operands) {
			super(start, end);
			this.operands = copy(operands);
		}

		@Override
		void write(StringBuilder out) {
			writeOperands(out, operands, " | ");
		}
	}

	private static void writeOperands(StringBuilder out, List<Condition> operands, String operator) {
		for (int i = 0; i < operands.size(); i++) {
			out.append(i == 0 ? "" : operator);
			writeGrouped(out, operands.get(i));
		}
	}

	private static void writeGrouped(StringBuilder out, Condition condition) {
		boolean group = condition instanceof And || condition instanceof Or;
		out.append(group ? "( " : "");
		condition.write(out);
		out.append(group ? " )" : "");
	}

	/** {@code ~ condition}. */
	public static final class Not extends Condition {
		/** what is negated */
		public final Condition operand;

		Not(int start, int end, Condition operand) {
			super(start, end);
			this.operand = operand;
		}

		@Override
		void write(StringBuilder out) {
			out.append("~ ");
			boolean group = operand instanceof Not;
			out.append(group ? "( " : "");
			writeGrouped(out, operand);
			out.append(group ? " )" : "");
		}
	}

	/** The operator of a {@link Compare}. */
	public enum Comparison {
		/** the only one of today's language */
		EQUAL("=");

		/** how it is written */
		public final String symbol;

		Comparison(String symbol) {
			this.symbol = symbol;
		}
	}

	/** {@code left = right}. */
	public static final class Compare extends Condition {
		/** a parent or an ordinary variable */
		public final Name left;
		/** the operator */
		public final Comparison op;
		/** a state, an entity, a parent or an ordinary variable */
		public final Name right;

		Compare(int start, int end, Name left, Comparison op, Name right) {
			super(start, end);
			this.left = left;
			this.op = op;
			this.right = right;
		}

		@Override
		void write(StringBuilder out) {
			left.write(out);
			out.append(' ').append(op.symbol).append(' ');
			right.write(out);
		}
	}

	/**
	 * A name in a condition. The design note's {@code ParentRef}, {@code VariableRef} and {@code StateLiteral} are what a name turns out
	 * to be once it is looked up in the model.
	 */
	public static final class Name extends Node {
		/** the name as written */
		public final String name;
		/** the arguments, or null when the name has no parentheses, which today means something else than writing them */
		public final List<String> args;

		Name(int start, int end, String name, List<String> args) {
			super(start, end);
			this.name = name;
			this.args = args == null ? null : copy(args);
		}

		@Override
		void write(StringBuilder out) {
			out.append(name);
			if (args != null) {
				out.append('(').append(String.join(",", args)).append(')');
			}
		}
	}

	/** Anything that has a value. */
	public abstract static class Expression extends Node {
		Expression(int start, int end) {
			super(start, end);
		}
	}

	/** A number. */
	public static final class NumberLiteral extends Expression {
		/** the digits as written, so that no precision is chosen here */
		public final String text;

		NumberLiteral(int start, int end, String text) {
			super(start, end);
			this.text = text;
		}

		@Override
		void write(StringBuilder out) {
			out.append(text);
		}
	}

	/** Text between double quotes, for the plug-in functions that take it. */
	public static final class TextLiteral extends Expression {
		/** the text, without the quotes */
		public final String text;

		TextLiteral(int start, int end, String text) {
			super(start, end);
			this.text = text;
		}

		@Override
		void write(StringBuilder out) {
			out.append('"').append(text).append('"');
		}
	}

	/** A name in an expression: another state's value (the design note's {@code StateValue}) or a variable of the script. */
	public static final class NameValue extends Expression {
		/** the name as written */
		public final String name;

		NameValue(int start, int end, String name) {
			super(start, end);
			this.name = name;
		}

		@Override
		void write(StringBuilder out) {
			out.append(name);
		}
	}

	/** {@code - operand}. */
	public static final class Negate extends Expression {
		/** what is negated */
		public final Expression operand;

		Negate(int start, int end, Expression operand) {
			super(start, end);
			this.operand = operand;
		}

		@Override
		void write(StringBuilder out) {
			out.append('-');
			writeGrouped(out, operand);
		}
	}

	/** {@code left operator right}, for + - * and /. */
	public static final class Binary extends Expression {
		/** one of + - * / */
		public final char operator;
		/** the left operand */
		public final Expression left;
		/** the right operand */
		public final Expression right;

		Binary(int start, int end, char operator, Expression left, Expression right) {
			super(start, end);
			this.operator = operator;
			this.left = left;
			this.right = right;
		}

		@Override
		void write(StringBuilder out) {
			writeGrouped(out, left);
			out.append(' ').append(operator).append(' ');
			writeGrouped(out, right);
		}
	}

	private static void writeGrouped(StringBuilder out, Expression expression) {
		boolean group = expression instanceof Binary || expression instanceof Negate;
		out.append(group ? "(" : "");
		expression.write(out);
		out.append(group ? ")" : "");
	}

	/** {@code MIN}, {@code MAX}, {@code UNIFORM} or a plug-in's function. */
	public static final class Call extends Expression {
		/** the function's name as written; names are not case-sensitive */
		public final String name;
		/** the arguments, in order */
		public final List<Expression> args;

		Call(int start, int end, String name, List<Expression> args) {
			super(start, end);
			this.name = name;
			this.args = copy(args);
		}

		@Override
		void write(StringBuilder out) {
			out.append(name).append('(');
			join(out, args, "; ");
			out.append(')');
		}
	}

	/** {@code CARDINALITY(st)}, or {@code CARDINALITY()} for the number of parents. */
	public static final class Cardinality extends Expression {
		/** the variables as written; empty for {@code CARDINALITY()} */
		public final List<String> varset;

		Cardinality(int start, int end, List<String> varset) {
			super(start, end);
			this.varset = copy(varset);
		}

		@Override
		void write(StringBuilder out) {
			out.append("CARDINALITY(").append(String.join(".", varset)).append(')');
		}
	}
}
