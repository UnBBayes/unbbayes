package unbbayes.prs.bn.numeric;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import unbbayes.prs.bn.numeric.Tokens.Kind;
import unbbayes.prs.bn.numeric.Tokens.Token;

/**
 * Reads the part of LPD 2 that a numeric node and its children need: formulas, {@code case}, the first families and the
 * links (docs/design/lpd2.md, Part A, in the syntax of its Part B). MEBN's parser calls it for the same forms, so that each
 * form has one parser. What belongs to MEBN scripts alone, such as aggregates and {@code noisy_or}, is refused by name.
 */
public final class NumericParser {

	/** Deeper than anyone writes, and far from the end of the stack. */
	private static final int MAX_DEPTH = 100;
	private static final int MAX_CHAIN = 1000;

	private static final List<String> LATER = Arrays.asList("lognormal", "exponential", "gamma", "beta", "triangular", "student_t",
			"weibull", "poisson", "binomial");
	private static final List<String> NUMERIC_FAMILIES = Arrays.asList("normal", "uniform", "truncate");
	private static final List<String> DISCRETE_FAMILIES = Arrays.asList("bernoulli", "categorical");
	private static final List<String> COMPARISONS = Arrays.asList("=", "!=", "<", "<=", ">", ">=");

	private final String text;
	private final List<Token> tokens;
	private final ParentTypes parents;
	/** the type of the node, if it is numeric */
	private NumericType type;
	/** the states of the node, if it is discrete */
	private List<String> states;
	private int next = 0;
	private int depth = 0;

	private NumericParser(String text, ParentTypes parents) {
		this.text = text;
		this.tokens = Tokens.split(text);
		this.parents = parents;
	}

	/** Reads the distribution of a numeric node. The marker {@code lpd2} in front is optional. */
	public static NodeDistribution numeric(String text, NumericType type, ParentTypes parents) {
		NumericParser parser = new NumericParser(text, parents);
		parser.type = type;
		return parser.whole();
	}

	/** Reads the distribution of a discrete child of numeric nodes. The marker {@code lpd2} in front is optional. */
	public static NodeDistribution discrete(String text, List<String> states, ParentTypes parents) {
		NumericParser parser = new NumericParser(text, parents);
		parser.states = states;
		return parser.whole();
	}

	/** Reads a formula alone. */
	public static Expression expression(String text, ParentTypes parents) {
		NumericParser parser = new NumericParser(text, parents);
		return parser.end(parser.sum());
	}

	/** Reads a condition alone. */
	public static Condition condition(String text, ParentTypes parents) {
		NumericParser parser = new NumericParser(text, parents);
		return parser.end(parser.either());
	}

	/** @see NumericType#parse(String) */
	static NumericType type(String text) {
		NumericParser parser = new NumericParser(text, null);
		Token name = parser.take();
		if (!name.is("Real") && !name.is("Int")) {
			throw parser.fail("A numeric type is Real or Int", name);
		}
		double low = Double.NEGATIVE_INFINITY;
		double high = Double.POSITIVE_INFINITY;
		if (parser.accept("[")) {
			low = parser.signed();
			parser.expect("..");
			high = parser.signed();
			parser.expect("]");
		}
		return parser.end(name.is("Int") ? NumericType.whole(low, high) : NumericType.real(low, high));
	}

	// ---- tokens

	private Token peek() {
		return tokens.get(next);
	}

	private Token peek(int ahead) {
		return tokens.get(Math.min(next + ahead, tokens.size() - 1));
	}

	private Token take() {
		Token token = peek();
		if (token.kind != Kind.END) {
			next++;
		}
		return token;
	}

	private boolean accept(String wanted) {
		if (peek().is(wanted)) {
			next++;
			return true;
		}
		return false;
	}

	private void expect(String wanted) {
		if (!accept(wanted)) {
			throw fail("Expected " + wanted + " but found " + peek().text, peek());
		}
	}

	private NumericModelException fail(String message, Token at) {
		return Tokens.fail(text, message, at.position);
	}

	private <T> T end(T result) {
		if (peek().kind != Kind.END) {
			throw fail("The text should end before " + peek().text, peek());
		}
		return result;
	}

	private void deeper() {
		if (++depth > MAX_DEPTH) {
			throw fail("This is nested too deeply", peek());
		}
	}

	private void link(int length) {
		if (length > MAX_CHAIN) {
			throw fail("This formula is too long", peek());
		}
	}

	// ---- distributions

	private NodeDistribution whole() {
		accept("lpd2");
		return end(distribution());
	}

	private NodeDistribution distribution() {
		deeper();
		Token start = peek();
		NodeDistribution result;
		if (start.is("case")) {
			result = cases();
		} else if (start.is("{") || start.is("let") || start.is("normalize") || start.is("noisy_or") || start.is("noisy_max")) {
			throw fail(start.text + " belongs to MEBN scripts; a node with numeric parents can't use it yet", start);
		} else if (type != null) {
			result = numericBody(start);
		} else {
			result = discreteBody(start);
		}
		depth--;
		return result;
	}

	private NodeDistribution cases() {
		expect("case");
		expect("{");
		List<Condition> conditions = new ArrayList<Condition>();
		List<NodeDistribution> bodies = new ArrayList<NodeDistribution>();
		while (!accept("else")) {
			if (peek().is("}") || peek().kind == Kind.END) {
				throw fail("A case needs else -> ... as its last arm, for when no condition holds", peek());
			}
			conditions.add(either());
			expect("->");
			bodies.add(distribution());
			if (!peek().is("}")) {
				expect(";");
			}
		}
		expect("->");
		bodies.add(distribution());
		accept(";");
		if (!peek().is("}") && peek().kind != Kind.END) {
			throw fail("Nothing can follow the else arm", peek());
		}
		expect("}");
		return new NodeDistribution.Case(conditions, bodies);
	}

	/** @return whether a family, a function or a parent with arguments starts here: a name and a parenthesis */
	private boolean isCall(Token name) {
		return name.kind == Kind.NAME && peek(1).is("(") && !parents.takesArguments(name.text);
	}

	private NodeDistribution numericBody(Token start) {
		if (start.is("bins")) {
			return bins();
		}
		if (isCall(start)) {
			if (NUMERIC_FAMILIES.contains(start.text)) {
				return numericFamily();
			}
			if (DISCRETE_FAMILIES.contains(start.text)) {
				throw fail(start.text + " is for a node with states, and this one is " + type, start);
			}
			if (LATER.contains(start.text)) {
				throw fail("The distribution " + start.text + " isn't available yet. There are " + NUMERIC_FAMILIES + " and bins", start);
			}
		}
		return new NodeDistribution.Formula(sum());
	}

	private NodeDistribution numericFamily() {
		deeper();
		Token name = take();
		NodeDistribution result;
		if (name.is("normal")) {
			if (type.isWhole()) {
				throw fail("normal gives real numbers, and this node is " + type + ". Make it Real, or use uniform or bins", name);
			}
			Object[] arguments = arguments(name, "mean", "sd");
			result = new NodeDistribution.Normal((Expression) arguments[0], (Expression) arguments[1]);
		} else if (name.is("uniform")) {
			Object[] arguments = arguments(name, "low", "high");
			result = new NodeDistribution.Uniform((Expression) arguments[0], (Expression) arguments[1]);
		} else {
			Object[] arguments = arguments(name, "d", "low", "high");
			result = new NodeDistribution.Truncate((NodeDistribution) arguments[0], (Expression) arguments[1],
					(Expression) arguments[2]);
		}
		depth--;
		return result;
	}

	/** Reads the arguments of a family, which may be named: {@code (85, 10)}, {@code (mean: 85, sd: 10)}. */
	private Object[] arguments(Token family, String... names) {
		Object[] values = new Object[names.length];
		boolean named = false;
		expect("(");
		for (int i = 0; i == 0 || accept(","); i++) {
			Token start = peek();
			int slot = i;
			if (start.kind == Kind.NAME && peek(1).is(":")) {
				named = true;
				slot = Arrays.asList(names).indexOf(start.text);
				next += 2;
			} else if (named) {
				throw fail("After an argument with a name, the others need one too", start);
			}
			if (slot < 0 || slot >= names.length) {
				throw fail(family.text + " takes " + String.join(", ", names), start);
			}
			if (values[slot] != null) {
				throw fail(names[slot] + " is given twice", start);
			}
			values[slot] = argument(family, names[slot]);
		}
		for (int i = 0; i < names.length; i++) {
			if (values[i] == null) {
				throw fail(family.text + " needs its " + names[i], peek());
			}
		}
		expect(")");
		return values;
	}

	private Object argument(Token family, String name) {
		if (!family.is("truncate")) {
			return sum();
		}
		if (name.equals("d")) {
			Token inner = peek();
			if (inner.is("bins")) {
				throw fail("bins can't be truncated: write the bins that are left", inner);
			}
			if (!isCall(inner) || !NUMERIC_FAMILIES.contains(inner.text)) {
				throw fail("truncate needs a distribution, such as normal(mean: 85, sd: 10)", inner);
			}
			return numericFamily();
		}
		// a limit may be inf or -inf, for a range that is open at one end
		if (peek().is("inf") || peek().is("-") && peek(1).is("inf")) {
			int position = peek().position;
			return new Expression.Constant(signed(), position);
		}
		return sum();
	}

	private NodeDistribution bins() {
		expect("bins");
		expect("{");
		List<Double> edges = new ArrayList<Double>();
		List<Expression> probabilities = new ArrayList<Expression>();
		do {
			Token start = peek();
			double low = signed();
			expect("..");
			double high = signed();
			if (!(low < high)) {
				throw fail("A bin's first number must be below the second", start);
			}
			if (edges.isEmpty()) {
				edges.add(low);
			} else if (edges.get(edges.size() - 1) != low) {
				throw fail("Each bin must start where the one before ends, at " + Numbers.text(edges.get(edges.size() - 1)), start);
			}
			if (type.isWhole() && !(Numbers.isWholeOrInfinite(low) && Numbers.isWholeOrInfinite(high))) {
				throw fail("The edges of an Int must be whole numbers", start);
			}
			edges.add(high);
			expect(":");
			probabilities.add(sum());
		} while (accept(","));
		expect("}");
		return new NodeDistribution.Bins(edges.stream().mapToDouble(Double::doubleValue).toArray(), probabilities);
	}

	private NodeDistribution discreteBody(Token start) {
		if (start.is("bins") || isCall(start) && (NUMERIC_FAMILIES.contains(start.text) || LATER.contains(start.text))) {
			throw fail(start.text + " is for a numeric node, and this one has the states " + String.join(", ", states), start);
		}
		if (isCall(start) && start.is("bernoulli")) {
			if (!states.contains("true") || !states.contains("false")) {
				throw fail("bernoulli needs the states true and false, and this node has " + String.join(", ", states), start);
			}
			return new NodeDistribution.Bernoulli((Expression) arguments(take(), "p")[0]);
		}
		if (isCall(start) && start.is("categorical")) {
			take();
			expect("(");
			Token inner = peek();
			boolean softmax = isCall(inner) && inner.is("softmax");
			if (softmax) {
				take();
				expect("(");
			}
			List<Expression> entries = list();
			if (softmax) {
				expect(")");
			}
			expect(")");
			if (entries.size() != states.size()) {
				throw fail("There are " + entries.size() + " numbers for " + states.size() + " states: " + String.join(", ", states),
						inner);
			}
			return new NodeDistribution.Categorical(entries, softmax);
		}
		return new NodeDistribution.State(state(states, "this node"));
	}

	private List<Expression> list() {
		expect("[");
		List<Expression> entries = new ArrayList<Expression>();
		do {
			entries.add(sum());
		} while (accept(","));
		expect("]");
		return entries;
	}

	/** Reads the name of a state and checks that there is one. */
	private String state(List<String> known, String owner) {
		Token name = take();
		boolean isName = name.kind == Kind.QUOTED || name.is("true") || name.is("false")
				|| name.kind == Kind.NAME && !Tokens.isKeyword(name.text);
		if (!isName) {
			throw fail("Expected a state of " + owner + " but found " + name.text + "; a state that isn't a simple name goes in"
					+ " back-quotes", name);
		}
		if (!known.contains(name.text)) {
			throw fail("There is no state " + name.text + " in " + owner + ". Its states are " + String.join(", ", known), name);
		}
		return name.text;
	}

	// ---- conditions

	private Condition either() {
		deeper();
		Condition result = also();
		for (int i = 1; accept("or"); i++) {
			link(i);
			result = new Condition.Both(result, false, also());
		}
		depth--;
		return result;
	}

	private Condition also() {
		Condition result = not();
		for (int i = 1; accept("and"); i++) {
			link(i);
			result = new Condition.Both(result, true, not());
		}
		return result;
	}

	private Condition not() {
		Token start = peek();
		if (accept("not")) {
			deeper();
			Condition inner = not();
			depth--;
			return new Condition.Not(inner);
		}
		if (accept("true") || accept("false")) {
			return new Condition.Constant(start.is("true"));
		}
		if (start.is("any") || start.is("all")) {
			throw fail(start.text + " belongs to MEBN scripts; a node with numeric parents can't use it yet", start);
		}
		if (start.is("(") && !isFormulaInParentheses()) {
			take();
			Condition inner = either();
			expect(")");
			return inner;
		}
		return compare();
	}

	/** After "(" may come a condition or a formula. What follows the closing parenthesis tells: (a or b), (n + 1) * 2 > 4. */
	private boolean isFormulaInParentheses() {
		int open = 0;
		for (int i = next; i < tokens.size(); i++) {
			if (tokens.get(i).is("(")) {
				open++;
			} else if (tokens.get(i).is(")") && --open == 0) {
				Token after = tokens.get(i + 1); // there is always the end
				return COMPARISONS.contains(after.text) && after.kind == Kind.SYMBOL || after.is("+") || after.is("-") || after.is("*")
						|| after.is("/");
			}
		}
		return false;
	}

	private Condition compare() {
		Token start = peek();
		if (isParentHere()) {
			int before = next;
			ParentReference parent = parent();
			List<String> known = parents.states(parent);
			if (known != null) {
				return compareState(start, parent, known);
			}
			next = before;
		}
		Expression left = sum();
		Token comparison = take();
		if (comparison.kind != Kind.SYMBOL || !COMPARISONS.contains(comparison.text)) {
			throw fail("Expected a comparison such as < but found " + comparison.text, comparison);
		}
		Expression right = sum();
		for (Comparison each : Comparison.values()) {
			if (each.toString().equals(comparison.text)) {
				return new Condition.Compare(left, each, right);
			}
		}
		throw new IllegalStateException(comparison.text);
	}

	private Condition compareState(Token start, ParentReference parent, List<String> known) {
		if (accept("=")) {
			return new Condition.InState(parent, true, state(known, parent.toString()));
		}
		if (accept("!=")) {
			return new Condition.InState(parent, false, state(known, parent.toString()));
		}
		if (!known.contains("true")) {
			throw fail(parent + " must be compared with one of its states, as in " + parent + " = " + Tokens.state(known.get(0)), start);
		}
		return new Condition.InState(parent, true, "true"); // a parent alone, as in "IsFaulty -> ..."
	}

	// ---- formulas

	private Expression sum() {
		deeper();
		Token start = peek();
		Expression result = product();
		for (int i = 1; peek().is("+") || peek().is("-"); i++) {
			link(i);
			char operator = take().text.charAt(0);
			result = new Expression.Operation(result, operator, product(), start.position);
		}
		depth--;
		return result;
	}

	private Expression product() {
		Token start = peek();
		Expression result = sign();
		for (int i = 1; peek().is("*") || peek().is("/"); i++) {
			link(i);
			char operator = take().text.charAt(0);
			result = new Expression.Operation(result, operator, sign(), start.position);
		}
		return result;
	}

	private Expression sign() {
		Token start = peek();
		if (accept("-")) {
			return new Expression.Negation(atom(), start.position);
		}
		accept("+");
		return atom();
	}

	private Expression atom() {
		Token start = peek();
		if (start.kind == Kind.NUMBER) {
			return new Expression.Constant(number(), start.position);
		}
		if (accept("(")) {
			Expression inner = sum();
			expect(")");
			return inner;
		}
		if (isCall(start)) {
			return call();
		}
		if (peek(1).is("{") && Arrays.asList("count", "sum", "mean", "min", "max", "mode").contains(start.text)
				|| start.is("parent_count")) {
			throw fail(start.text + " over a set belongs to MEBN scripts; a node with numeric parents can't use it yet", start);
		}
		if (!isParentHere()) {
			throw fail("Expected a number or a parent but found " + start.text, start);
		}
		ParentReference parent = parent();
		if (parents.numericType(parent) == null) {
			List<String> known = parents.states(parent);
			throw fail(known == null ? "There is no parent " + parent
					: parent + " has states, not numbers. Use it in a condition: case { " + parent + " = " + Tokens.state(known.get(0))
							+ " -> ...; else -> ... }", start);
		}
		return new Expression.Parent(parent, start.position);
	}

	private Expression call() {
		Token name = take();
		Expression.Function function = Expression.Function.of(name.text);
		if (function == null) {
			throw fail(name.is("softmax") ? "softmax gives one number per state, so it goes directly into categorical(softmax([...]))"
					: NUMERIC_FAMILIES.contains(name.text) || DISCRETE_FAMILIES.contains(name.text) || LATER.contains(name.text)
							? "The distribution " + name.text + " can't be part of a formula" : "There is no function " + name.text,
					name);
		}
		expect("(");
		List<Expression> arguments = new ArrayList<Expression>();
		do {
			arguments.add(sum());
		} while (accept(","));
		expect(")");
		if (!function.takes(arguments.size())) {
			throw fail(name.text + " takes one number, not " + arguments.size(), name);
		}
		return new Expression.Call(function, arguments, name.position);
	}

	private boolean isParentHere() {
		Token name = peek();
		return name.kind == Kind.QUOTED || name.kind == Kind.NAME && !Tokens.isKeyword(name.text) && !isCall(name);
	}

	private ParentReference parent() {
		String name = take().text;
		if (!peek().is("(") || !parents.takesArguments(name)) {
			return new ParentReference(name, null);
		}
		take();
		List<String> arguments = new ArrayList<String>();
		while (!accept(")")) {
			if (!arguments.isEmpty()) {
				expect(",");
			}
			Token argument = take();
			if (argument.kind != Kind.QUOTED && (argument.kind != Kind.NAME || Tokens.isKeyword(argument.text))) {
				throw fail("Expected the name of an argument but found " + argument.text, argument);
			}
			arguments.add(argument.text);
		}
		return new ParentReference(name, arguments);
	}

	private double number() {
		Token number = take();
		double value = Double.parseDouble(number.text);
		if (Double.isInfinite(value)) {
			throw fail("This number is too large", number);
		}
		return value;
	}

	/** Reads the end of a range: a number or inf, with an optional minus sign. */
	private double signed() {
		boolean negative = accept("-");
		Token token = peek();
		if (!token.is("inf") && token.kind != Kind.NUMBER) {
			throw fail("Expected a number or inf but found " + token.text, token);
		}
		double value = accept("inf") ? Double.POSITIVE_INFINITY : number();
		return negative ? 0.0 - value : value;
	}
}
