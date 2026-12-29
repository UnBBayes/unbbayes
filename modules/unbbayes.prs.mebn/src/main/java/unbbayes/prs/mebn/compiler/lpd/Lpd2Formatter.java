package unbbayes.prs.mebn.compiler.lpd;

import java.util.List;

import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Aggregated;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Application;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Argument;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Arm;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Bin;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Bins;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Block;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Case;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Cause;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Compare;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Entry;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Holds;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Let;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.ListLiteral;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Noisy;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.ParentCount;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Quantified;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Row;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Script;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Truth;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Value;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Variable;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.And;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Binary;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Condition;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.NameValue;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Negate;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Node;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Not;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.NumberLiteral;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Or;

/**
 * Writes a tree as LPD 2 (#3162). {@link Lpd2Parser} reads the text back as the same tree: parentheses are written where the tree needs
 * them, and a name that is not a simple one goes in back-quotes. Comments are not in the tree, so they are not written.
 */
public final class Lpd2Formatter {

	private static final String INDENT = "  ";

	private final StringBuilder out;
	private int level;

	private Lpd2Formatter(StringBuilder out) {
		this.out = out;
	}

	/**
	 * @param node a node of an LPD 2 script, such as the {@link Lpd2Tree.Script}
	 * @return its text; a whole script ends with a line break
	 */
	public static String format(Node node) {
		StringBuilder out = new StringBuilder();
		write(out, node);
		return out.toString();
	}

	/**
	 * Formats a script and keeps its comments (#3164). A comment after something on its line stays after it; one on a line of its own
	 * comes before the line of what follows it.
	 *
	 * @param script an LPD 2 script without syntax errors
	 * @return the formatted text
	 * @throws IllegalArgumentException if the script has syntax errors
	 */
	public static String format(String script) {
		Lpd2Parser.Result parsed = Lpd2Parser.parse(script);
		if (parsed.getScript() == null) {
			throw new IllegalArgumentException(parsed.getErrors().get(0).getMessage());
		}
		String text = format(parsed.getScript());
		List<int[]> comments = Lpd2Parser.comments(script);
		if (comments.isEmpty()) {
			return text;
		}
		List<int[]> words = Lpd2Parser.words(script);
		List<int[]> newWords = Lpd2Parser.words(text);
		if (words.size() != newWords.size()) {
			throw new IllegalStateException("The formatted script has other words:\n" + text);
		}
		String[] lines = text.split("\n");
		StringBuilder[] before = new StringBuilder[lines.length + 1];
		StringBuilder[] after = new StringBuilder[lines.length + 1];
		for (int i = 0; i < before.length; i++) {
			before[i] = new StringBuilder();
			after[i] = new StringBuilder();
		}
		int[] lineOfWord = new int[newWords.size() + 1];
		lineOfWord[newWords.size()] = lines.length; // what comes after the last word
		int line = 0;
		int at = 0;
		for (int i = 0; i < newWords.size(); i++) {
			for (; at < newWords.get(i)[0]; at++) {
				line += text.charAt(at) == '\n' ? 1 : 0;
			}
			lineOfWord[i] = line;
		}
		for (int[] comment : comments) {
			int word = 0; // the first one after the comment
			while (word < words.size() && words.get(word)[0] < comment[0]) {
				word++;
			}
			String own = script.substring(comment[0], comment[1]).trim();
			int start = comment[0];
			while (start > 0 && script.charAt(start - 1) != '\n' && script.charAt(start - 1) != '\r') {
				start--;
			}
			if (word > 0 && !script.substring(start, comment[0]).trim().isEmpty()) {
				after[lineOfWord[word - 1]].append(' ').append(own);
			} else {
				String next = lineOfWord[word] < lines.length ? lines[lineOfWord[word]] : "";
				before[lineOfWord[word]].append(next, 0, next.length() - next.trim().length()).append(own).append('\n');
			}
		}
		StringBuilder out = new StringBuilder();
		for (int i = 0; i < lines.length; i++) {
			out.append(before[i]).append(lines[i]).append(after[i]).append('\n');
		}
		return out.append(before[lines.length]).toString();
	}

	static void write(StringBuilder out, Node node) {
		new Lpd2Formatter(out).node(node);
	}

	private void node(Node node) {
		if (node instanceof Script) {
			out.append("lpd2\n");
			node(((Script) node).body);
			out.append('\n');
		} else if (node instanceof Block) {
			for (Let let : ((Block) node).lets) {
				node(let);
				line();
			}
			node(((Block) node).distribution);
		} else if (node instanceof Let) {
			out.append("let ").append(name(((Let) node).name)).append(" = ");
			node(((Let) node).value);
			out.append(';');
		} else if (node instanceof Case) {
			cases((Case) node);
		} else if (node instanceof Arm) {
			node(((Arm) node).guard);
			arrow(((Arm) node).body);
		} else if (node instanceof Row) {
			out.append(((Row) node).normalized ? "normalize { " : "{ ");
			join(((Row) node).entries);
			out.append(" }");
		} else if (node instanceof Entry) {
			Entry entry = (Entry) node;
			if (entry.isRest()) {
				out.append("rest");
			} else {
				out.append(value(entry.state)).append(": ");
				node(entry.value);
			}
		} else if (node instanceof Noisy) {
			Noisy noisy = (Noisy) node;
			out.append(noisy.max ? "noisy_max {" : "noisy_or {");
			level++;
			line();
			out.append("leak: ");
			node(noisy.leak);
			for (Cause cause : noisy.causes) {
				out.append(',');
				line();
				node(cause);
			}
			close();
		} else if (node instanceof Cause) {
			cause((Cause) node);
		} else if (node instanceof Bins) {
			out.append("bins { ");
			join(((Bins) node).bins);
			out.append(" }");
		} else if (node instanceof Bin) {
			Bin bin = (Bin) node;
			out.append(bin.low).append(bin.low.endsWith(".") ? " .." : "..").append(bin.high).append(": ");
			node(bin.probability);
		} else if (node instanceof Value) {
			node(((Value) node).expression);
		} else if (node instanceof Lpd2Tree.Set) {
			Lpd2Tree.Set set = (Lpd2Tree.Set) node;
			out.append("{ ");
			members(set.variables, set.where);
			if (set.head != null) {
				out.append(" : ");
				node(set.head);
			}
			out.append(" }");
		} else if (node instanceof Variable) {
			Variable variable = (Variable) node;
			out.append(name(variable.name));
			if (variable.type != null) {
				out.append(" in ").append(name(variable.type));
			}
		} else if (node instanceof Condition) {
			condition((Condition) node);
		} else {
			expression(node);
		}
	}

	private void cases(Case cases) {
		out.append("case {");
		level++;
		for (Arm arm : cases.arms) {
			line();
			node(arm);
			out.append(';');
		}
		line();
		out.append("else");
		arrow(cases.otherwise);
		close();
	}

	/** Writes what an arm gives, on lines of its own if it has definitions. */
	private void arrow(Block body) {
		out.append(" ->");
		if (body.lets.isEmpty()) {
			out.append(' ');
			node(body);
		} else {
			level++;
			line();
			node(body);
			level--;
		}
	}

	private void cause(Cause cause) {
		if (!cause.variables.isEmpty()) {
			out.append("for ");
			members(cause.variables, cause.where);
			out.append(" : ");
		}
		node(cause.guard);
		out.append(" -> ");
		node(cause.effect);
	}

	private void members(List<Variable> variables, Condition where) {
		join(variables);
		if (where != null) {
			out.append(" where ");
			node(where);
		}
	}

	private void condition(Condition condition) {
		if (condition instanceof Or) {
			operands(((Or) condition).operands, " or ");
		} else if (condition instanceof And) {
			operands(((And) condition).operands, " and ");
		} else if (condition instanceof Not) {
			Condition operand = ((Not) condition).operand;
			out.append("not ");
			// "not a = b" is "not (a = b)"; the parentheses help the reader
			group(operand, operand instanceof And || operand instanceof Or || operand instanceof Compare);
		} else if (condition instanceof Compare) {
			Compare compare = (Compare) condition;
			node(compare.left);
			out.append(' ').append(compare.op.symbol).append(' ');
			node(compare.right);
		} else if (condition instanceof Quantified) {
			out.append(((Quantified) condition).kind.word()).append(' ');
			node(((Quantified) condition).set);
		} else if (condition instanceof Holds) {
			node(((Holds) condition).parent);
		} else if (condition instanceof Truth) {
			out.append(((Truth) condition).value);
		} else {
			throw notLpd2(condition);
		}
	}

	private void operands(List<Condition> operands, String operator) {
		for (int i = 0; i < operands.size(); i++) {
			out.append(i == 0 ? "" : operator);
			group(operands.get(i), operands.get(i) instanceof And || operands.get(i) instanceof Or);
		}
	}

	private void expression(Node node) {
		if (node instanceof NumberLiteral) {
			out.append(((NumberLiteral) node).text);
		} else if (node instanceof NameValue) {
			out.append(value(((NameValue) node).name));
		} else if (node instanceof Negate) {
			Node operand = ((Negate) node).operand;
			out.append('-');
			group(operand, operand instanceof Binary || operand instanceof Negate);
		} else if (node instanceof Binary) {
			Binary binary = (Binary) node;
			int strength = strength(binary);
			group(binary.left, strength(binary.left) < strength);
			out.append(' ').append(binary.operator).append(' ');
			group(binary.right, strength(binary.right) <= strength || binary.right instanceof Negate);
		} else if (node instanceof Application) {
			out.append(name(((Application) node).name)).append('(');
			join(((Application) node).args);
			out.append(')');
		} else if (node instanceof Argument) {
			Argument argument = (Argument) node;
			if (argument.name != null) {
				out.append(name(argument.name)).append(": ");
			}
			node(argument.value);
		} else if (node instanceof ListLiteral) {
			out.append('[');
			join(((ListLiteral) node).items);
			out.append(']');
		} else if (node instanceof Aggregated) {
			out.append(((Aggregated) node).kind.word()).append(' ');
			node(((Aggregated) node).set);
		} else if (node instanceof ParentCount) {
			out.append("parent_count");
		} else {
			throw notLpd2(node);
		}
	}

	/** @return how tightly an expression holds its parts together: 1 for + and -, 2 for * and /, 3 for the others */
	private static int strength(Node expression) {
		if (!(expression instanceof Binary)) {
			return 3;
		}
		char operator = ((Binary) expression).operator;
		return operator == '+' || operator == '-' ? 1 : 2;
	}

	private void group(Node node, boolean parentheses) {
		out.append(parentheses ? "(" : "");
		node(node);
		out.append(parentheses ? ")" : "");
	}

	private void join(List<? extends Node> nodes) {
		for (int i = 0; i < nodes.size(); i++) {
			out.append(i == 0 ? "" : ", ");
			node(nodes.get(i));
		}
	}

	private void line() {
		out.append('\n');
		for (int i = 0; i < level; i++) {
			out.append(INDENT);
		}
	}

	private void close() {
		level--;
		line();
		out.append('}');
	}

	/** @return a state or a name in an expression, where {@code true} and {@code false} need no back-quotes */
	public static String value(String name) {
		return name.equals("true") || name.equals("false") ? name : name(name);
	}

	/** @return the name, in back-quotes if it needs them */
	public static String name(String name) {
		if (Lpd2Parser.isSimpleName(name)) {
			return name;
		}
		if (name.isEmpty() || name.indexOf('`') >= 0 || name.indexOf('\n') >= 0 || name.indexOf('\r') >= 0) {
			throw new IllegalArgumentException("LPD 2 cannot write this name: \"" + name + "\"");
		}
		return "`" + name + "`";
	}

	private static IllegalArgumentException notLpd2(Node node) {
		return new IllegalArgumentException(node.getClass().getSimpleName() + " is not a part of LPD 2");
	}
}
