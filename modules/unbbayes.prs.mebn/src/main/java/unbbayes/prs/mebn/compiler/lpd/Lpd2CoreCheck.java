package unbbayes.prs.mebn.compiler.lpd;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import unbbayes.prs.Edge;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.numeric.BinEdges;
import unbbayes.prs.bn.numeric.Comparison;
import unbbayes.prs.bn.numeric.NodeDistribution;
import unbbayes.prs.bn.numeric.NumericModelException;
import unbbayes.prs.bn.numeric.NumericParser;
import unbbayes.prs.bn.numeric.NumericPart;
import unbbayes.prs.bn.numeric.NumericTables;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.bn.numeric.ParentTypes;
import unbbayes.prs.exception.InvalidParentException;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Model.ValueType;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Aggregate;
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
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Let;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.ListLiteral;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Noisy;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Quantified;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Script;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Value;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.And;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Binary;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Condition;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Expression;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.NameValue;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Negate;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Node;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Not;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.NumberLiteral;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Or;

/**
 * Asks the core whether it could calculate a script that belongs to a number or reads one (#2595), when nothing is observed. The core's rules
 * aren't repeated here: it gets each distribution and each comparison of the script in a small network of its own, and reads and compiles that.
 *
 * <p>Only what is wrong <b>whatever the values of the parents are</b> is refused. So an argument that isn't constant, such as the mean in
 * {@code normal(mean: Temperature(s), sd: 2)}, is replaced by a number that fits, and the core is told only that the value of
 * {@code Temperature(s)} is used. Whether an unlucky value gives a wrong distribution is known when a question is asked.</p>
 */
final class Lpd2CoreCheck {

	/** What the core refuses, and the node of the script where it is. */
	static final class Refusal {
		final Node at;
		/** the number of the model that it is about, as the script has it; null if it is about the distribution */
		final String number;
		/** whether a real number is compared by = or != */
		final boolean equal;
		/** whether the distribution can leave the range of the number */
		final boolean leavesRange;
		/** whether the distribution would be right if the number were a Real */
		final boolean needsReal;
		/** @return what the core says, without the row of the trial network that it names at the end: "This is for #choice = c0." */
		String message() {
			int row = reason.getMessage().indexOf(" This is for " + CHOICE + " = ");
			return row < 0 ? reason.getMessage() : reason.getMessage().substring(0, row);
		}

		/** whether each distribution of the script is right, but not all of them together */
		final boolean together;
		final NumericModelException reason;

		private Refusal(Node at, String number, boolean equal, boolean leavesRange, boolean needsReal, boolean together,
				NumericModelException reason) {
			this.at = at;
			this.number = number;
			this.equal = equal;
			this.leavesRange = leavesRange;
			this.needsReal = needsReal;
			this.together = together;
			this.reason = reason;
		}
	}

	/** a parent whose states choose between the distributions that one script has; no node of a model can have this name */
	private static final String CHOICE = "#choice";

	private static final ParentTypes NO_PARENTS = ParentTypes.of(Collections.<String, NumericType>emptyMap(),
			Collections.<String, List<String>>emptyMap());

	private final Lpd2Model model;
	private final Map<Node, List<Lpd2Model.Parent>> parentsOf;
	private final List<Refusal> refusals = new ArrayList<Refusal>();
	/** the script's distributions, as the core gets them */
	private final List<String> distributions = new ArrayList<String>();
	/** the edges of each {@code bins} in this script, for a node that reads itself at an earlier time: the model may still have an older script */
	private final List<List<Double>> ownBins = new ArrayList<List<Double>>();
	private Map<String, Bound> lets = new HashMap<String, Bound>();

	/** The value of a let, with the lets that it can use. */
	private static final class Bound {
		final Expression value;
		final Map<String, Bound> lets;

		Bound(Expression value, Map<String, Bound> lets) {
			this.value = value;
			this.lets = lets;
		}
	}

	private Lpd2CoreCheck(Lpd2Model model, Map<Node, List<Lpd2Model.Parent>> parentsOf) {
		this.model = model;
		this.parentsOf = parentsOf;
	}

	/**
	 * @param script    a script in which the checker found no error
	 * @param parentsOf the parents that each parent in the script can be
	 * @return what the core refuses; empty if nothing, or if no number is involved
	 */
	static List<Refusal> check(Script script, Lpd2Model model, Map<Node, List<Lpd2Model.Parent>> parentsOf) {
		boolean needed = model.type.number != null;
		for (List<Lpd2Model.Parent> each : parentsOf.values()) {
			needed |= each.get(0).type.number != null;
		}
		Lpd2CoreCheck check = new Lpd2CoreCheck(model, parentsOf);
		if (needed) {
			Lpd2Model.addBins(script.body, check.ownBins);
			check.block(script.body);
			if (check.refusals.isEmpty() && check.distributions.size() > 1) {
				// each is right alone, but the bins of one can have an edge inside a bin of another
				check.ask(script.body.distribution, choice(check.distributions), check.distributions.size(), Collections.<String, Lpd2Model.Parent>emptyMap());
			}
		}
		return check.refusals;
	}

	/** A let that is used twice, or the condition of a set, is looked at more than once, but its error is told once. */
	private void refuse(Refusal refusal) {
		for (Refusal other : refusals) {
			if (other.at == refusal.at && other.reason.getMessage().equals(refusal.reason.getMessage())) {
				return;
			}
		}
		refusals.add(refusal);
	}

	// ---- the parts of the script

	private void block(Block block) {
		Map<String, Bound> before = lets;
		for (Let let : block.lets) {
			Map<String, Bound> more = new HashMap<String, Bound>(lets);
			more.put(let.name, new Bound(let.value, lets));
			lets = more;
		}
		body(block.distribution);
		lets = before;
	}

	/** @return what the function gives for the value of a let */
	private <T> T inLet(String name, Function<Expression, T> function) {
		Map<String, Bound> before = lets;
		Bound let = lets.get(name);
		lets = let.lets;
		try {
			return function.apply(let.value);
		} finally {
			lets = before;
		}
	}

	private void body(LpdTree.Body body) {
		if (body instanceof Block) {
			block((Block) body);
		} else if (body instanceof Case) {
			for (Arm arm : ((Case) body).arms) {
				condition(arm.guard);
				block(arm.body);
			}
			block(((Case) body).otherwise);
		} else if (body instanceof Noisy) {
			for (Cause cause : ((Noisy) body).causes) {
				condition(cause.where);
				condition(cause.guard);
			}
			// its probabilities belong to a part of the language that nothing calculates yet
		} else if (body instanceof Bins) {
			bins((Bins) body);
		} else if (body instanceof Value) {
			value(((Value) body).expression);
		} else {
			for (Lpd2Tree.Entry entry : ((Lpd2Tree.Row) body).entries) {
				if (!entry.isRest()) {
					values(entry.value);
				}
			}
		}
	}

	private void bins(Bins bins) {
		boolean constant = true;
		for (Bin bin : bins.bins) {
			constant &= isConstant(bin.probability);
			values(bin.probability);
		}
		StringBuilder text = new StringBuilder();
		for (Bin bin : bins.bins) {
			text.append(text.length() == 0 ? "bins { " : ", ").append(bin.low).append("..").append(bin.high).append(": ")
					.append(constant ? text(bin.probability) : bin == bins.bins.get(0) ? "1" : "0");
		}
		distribution(bins, text.append(" }").toString());
	}

	private void value(Expression e) {
		if (!(e instanceof Application) || parentsOf.containsKey(e) || !Lpd2Checker.FAMILIES.containsKey(((Application) e).name)) {
			if (model.type.number != null) {
				distribution(e, isConstant(e) ? text(e) : "0"); // a formula: refused, whatever its value is
			}
			return;
		}
		Application family = (Application) e;
		values(family);
		if (model.type.number != null) {
			NumericType type = model.type.number.getType();
			distribution(family, family(family, type.getLow(), type.getHigh()));
		} else if (isConstant(family)) {
			ask(family, text(family), 1, Collections.<String, Lpd2Model.Parent>emptyMap());
		}
	}

	/** @return the distribution, with numbers from low to high in place of the arguments that aren't constant */
	private String family(Application family, double low, double high) {
		if (isConstant(family)) {
			return text(family);
		}
		Map<String, Expression> args = new HashMap<String, Expression>();
		List<String> names = Lpd2Checker.FAMILIES.get(family.name);
		for (int i = 0; i < family.args.size(); i++) {
			Argument arg = family.args.get(i);
			args.put(arg.name == null ? names.get(i) : arg.name, arg.value);
		}
		if (family.name.equals("normal")) {
			return "normal(" + limit(between(low, high)) + ", 1)";
		}
		Expression from = args.get("low"), to = args.get("high");
		if (family.name.equals("truncate")) {
			String left = isConstant(from) ? text(from) : limit(low);
			String right = isConstant(to) ? text(to) : limit(high);
			Application inner = (Application) args.get("d");
			Double a = constant(from), b = constant(to);
			return "truncate(" + family(inner, a == null ? low : a, b == null ? high : b) + ", " + left + ", " + right + ")";
		}
		Double a = constant(from), b = constant(to);
		String left = isConstant(from) ? text(from) : limit(!Double.isInfinite(low) ? low : b != null ? b - 1 : Double.isInfinite(high) ? 0 : high - 1);
		String right = isConstant(to) ? text(to)
				: limit(!Double.isInfinite(high) ? high : a != null ? a + 1 : Double.isInfinite(low) ? 1 : low + 1);
		return "uniform(" + left + ", " + right + ")";
	}

	private static double between(double low, double high) {
		return Double.isInfinite(low) ? Double.isInfinite(high) ? 0 : high : Double.isInfinite(high) ? low : low + (high - low) / 2;
	}

	private void distribution(Node at, String text) {
		distributions.add(text);
		ask(at, text, 1, Collections.<String, Lpd2Model.Parent>emptyMap());
	}

	/** Checks the numbers that a formula or a distribution uses: their values must be known. */
	private void values(Expression e) {
		Map<String, Expression> used = new LinkedHashMap<String, Expression>();
		collect(e, used);
		for (Map.Entry<String, Expression> each : used.entrySet()) {
			askCondition(each.getValue(), "`" + each.getKey() + "` + 1 > 0",
					Collections.singletonMap(each.getKey(), parentsOf.get(each.getValue()).get(0)));
		}
	}

	private void condition(Condition c) {
		if (c instanceof Or || c instanceof And) {
			for (Condition operand : c instanceof Or ? ((Or) c).operands : ((And) c).operands) {
				condition(operand);
			}
		} else if (c instanceof Not) {
			condition(((Not) c).operand);
		} else if (c instanceof Quantified) {
			condition(((Quantified) c).set.where);
			if (((Quantified) c).set.head != null) {
				condition((Condition) ((Quantified) c).set.head);
			}
		} else if (c instanceof Compare) {
			compare((Compare) c);
		}
	}

	private void compare(Compare c) {
		Expression left = number(c.left), right = number(c.right);
		if (left != null && isConstant(c.right)) {
			compare(c, left, c.op.symbol, c.right);
		} else if (right != null && isConstant(c.left)) {
			String symbol = c.op.symbol;
			compare(c, right, symbol.startsWith("<") ? symbol.replace('<', '>') : symbol.replace('>', '<'), c.left);
		} else {
			values(c.left);
			values(c.right);
		}
	}

	private void compare(Compare at, Expression parent, String symbol, Expression with) {
		Lpd2Model.Parent number = parentsOf.get(parent).get(0);
		Double constant = constant(with);
		if (constant != null && (symbol.equals("=") || symbol.equals("!="))) {
			try {
				BinEdges.thresholds(number.type.number.getType(), symbol.equals("=") ? Comparison.EQUAL : Comparison.NOT_EQUAL, constant);
			} catch (NumericModelException e) {
				refuse(new Refusal(at, name(parent), !number.type.number.getType().isWhole(), false, false, false, e));
				return;
			}
		}
		askCondition(at, "`" + name(parent) + "` " + symbol + " " + text(with), Collections.singletonMap(name(parent), number));
	}

	/**
	 * @return the parent, if the expression is just one number of the model, so that a comparison with a constant needs only an edge there. The
	 *         largest or smallest of a set is one, because {@code max { s : X(s) } > 3} is {@code any { s : X(s) > 3 }}. Else null
	 */
	private Expression number(Expression e) {
		if (e instanceof NameValue && lets.containsKey(((NameValue) e).name)) {
			return inLet(((NameValue) e).name, this::number);
		}
		if (e instanceof Aggregated && (((Aggregated) e).kind == Aggregate.MIN || ((Aggregated) e).kind == Aggregate.MAX)) {
			condition(((Aggregated) e).set.where);
			return number((Expression) ((Aggregated) e).set.head);
		}
		return parentsOf.containsKey(e) && parentsOf.get(e).get(0).type.number != null ? e : null;
	}

	/** Finds the numbers whose value an expression needs. The conditions inside it are checked on the way. */
	private void collect(Expression e, Map<String, Expression> used) {
		if (parentsOf.containsKey(e)) {
			if (parentsOf.get(e).get(0).type.number != null) {
				used.putIfAbsent(name(e), e);
			}
		} else if (e instanceof NameValue) {
			if (lets.containsKey(((NameValue) e).name)) {
				inLet(((NameValue) e).name, value -> {
					collect(value, used);
					return null;
				});
			}
		} else if (e instanceof Negate) {
			collect(((Negate) e).operand, used);
		} else if (e instanceof Binary) {
			collect(((Binary) e).left, used);
			collect(((Binary) e).right, used);
		} else if (e instanceof ListLiteral) {
			for (Expression item : ((ListLiteral) e).items) {
				collect(item, used);
			}
		} else if (e instanceof Application) {
			for (Argument argument : ((Application) e).args) {
				collect(argument.value, used);
			}
		} else if (e instanceof Aggregated) {
			Lpd2Tree.Set set = ((Aggregated) e).set;
			condition(set.where);
			if (set.head instanceof Condition) {
				condition((Condition) set.head);
			} else if (set.head != null) {
				collect((Expression) set.head, used);
			}
		}
	}

	private static String name(Expression parent) {
		return parent.toString().replace("`", "");
	}

	// ---- constants

	private boolean isConstant(Expression e) {
		if (Lpd2Checker.isOpen(e) && !lets.containsKey("inf")) {
			return true;
		}
		if (parentsOf.containsKey(e)) {
			return false;
		}
		if (e instanceof NameValue) {
			return lets.containsKey(((NameValue) e).name) && inLet(((NameValue) e).name, this::isConstant);
		}
		if (e instanceof Negate) {
			return isConstant(((Negate) e).operand);
		}
		if (e instanceof Binary) {
			return isConstant(((Binary) e).left) && isConstant(((Binary) e).right);
		}
		boolean constant = e instanceof NumberLiteral || e instanceof ListLiteral || e instanceof Application;
		for (Expression item : e instanceof ListLiteral ? ((ListLiteral) e).items : Collections.<Expression>emptyList()) {
			constant &= isConstant(item);
		}
		for (Argument argument : e instanceof Application ? ((Application) e).args : Collections.<Argument>emptyList()) {
			constant &= isConstant(argument.value);
		}
		return constant;
	}

	/** @return the value; null if it isn't constant, or is no number */
	private Double constant(Expression e) {
		if (Lpd2Checker.isOpen(e) && !lets.containsKey("inf")) {
			return e instanceof Negate ? Double.NEGATIVE_INFINITY : Double.POSITIVE_INFINITY;
		}
		try {
			return isConstant(e) ? NumericParser.expression(text(e), NO_PARENTS).evaluate(null) : null;
		} catch (NumericModelException wrong) {
			return null;
		}
	}

	/** @return a constant expression as the core reads it, with the values of the lets in place of their names */
	private String text(Expression e) {
		if (Lpd2Checker.isOpen(e) && !lets.containsKey("inf")) {
			return e instanceof Negate ? "-inf" : "inf";
		}
		if (e instanceof NameValue) {
			return "(" + inLet(((NameValue) e).name, this::text) + ")";
		}
		if (e instanceof Negate) {
			return "(-" + text(((Negate) e).operand) + ")";
		}
		if (e instanceof Binary) {
			return "(" + text(((Binary) e).left) + " " + ((Binary) e).operator + " " + text(((Binary) e).right) + ")";
		}
		List<String> parts = new ArrayList<String>();
		if (e instanceof ListLiteral) {
			for (Expression item : ((ListLiteral) e).items) {
				parts.add(text(item));
			}
			return "[" + String.join(", ", parts) + "]";
		}
		if (e instanceof Application) {
			for (Argument argument : ((Application) e).args) {
				parts.add((argument.name == null ? "" : argument.name + ": ") + text(argument.value));
			}
			return ((Application) e).name + "(" + String.join(", ", parts) + ")";
		}
		return ((NumberLiteral) e).text;
	}

	private static String limit(double value) {
		return Double.isInfinite(value) ? value < 0 ? "-inf" : "inf" : new java.math.BigDecimal(value).toPlainString();
	}

	// ---- the core

	/** Asks for a node with two states that depends on a condition. */
	private void askCondition(Node at, String condition, Map<String, Lpd2Model.Parent> numbers) {
		Lpd2Model yesNo = new Lpd2Model(model.name, Lpd2Model.ValueType.states("true", "false"), Collections.<String>emptyList(),
				Collections.<String, Lpd2Model.ValueType>emptyMap(), Collections.<Lpd2Model.ValueType>emptyList(),
				Collections.<Lpd2Model.Parent>emptyList());
		NumericModelException refusal = refusal("case { " + condition + " -> true; else -> false }", yesNo.type, null, 1, numbers);
		if (refusal != null) {
			String about = null;
			for (String name : numbers.keySet()) {
				about = refusal.getMessage().startsWith(name + ": ") ? name : about; // the core puts the node in front
			}
			refuse(new Refusal(at, about, false, false, false, false, refusal));
		}
	}

	/** Asks for this node with a distribution. */
	private void ask(Node at, String text, int choices, Map<String, Lpd2Model.Parent> numbers) {
		NumericType type = model.type.number == null ? null : model.type.number.getType();
		NumericModelException refusal = refusal(text, model.type, type, choices, numbers);
		if (refusal != null) {
			NumericType unlimited = type == null ? null : type.isWhole() ? NumericType.INT : NumericType.REAL;
			boolean leaves = type != null && refusal(text, model.type, unlimited, choices, numbers) == null;
			boolean needsReal = type != null && !leaves && type.isWhole() && refusal(text, model.type, NumericType.REAL, choices, numbers) == null;
			refuse(new Refusal(at, null, false, leaves, needsReal, choices > 1, refusal));
		}
	}

	/** @return what the core says against a node with this distribution; null if it accepts it */
	private NumericModelException refusal(String text, Lpd2Model.ValueType values, NumericType type, int choices,
			Map<String, Lpd2Model.Parent> numbers) {
		int most = choices;
		for (Lpd2Model.Parent parent : numbers.values()) {
			most = Math.max(most, bins(parent).size());
		}
		List<String> choice = new ArrayList<String>();
		for (int i = 0; i < Math.max(2, most); i++) {
			choice.add("c" + i);
		}
		Map<String, NumericType> types = new HashMap<String, NumericType>();
		for (Map.Entry<String, Lpd2Model.Parent> each : numbers.entrySet()) {
			types.put(each.getKey(), each.getValue().type.number.getType());
		}
		ProbabilisticNetwork net = new ProbabilisticNetwork("trial");
		ProbabilisticNode chooser = node(net, CHOICE, choice);
		try {
			for (Map.Entry<String, Lpd2Model.Parent> each : numbers.entrySet()) {
				NumericType parentType = each.getValue().type.number.getType();
				ProbabilisticNode parent = node(net, each.getKey(), Arrays.asList("a", "b"));
				connect(net, chooser, parent);
				// bins such as 5..1 are refused here already, before anything is calculated
				parent.setNumericPart(part(distribution(each.getValue(), bins(each.getValue())), null, parentType, choice, Collections.<String, NumericType>emptyMap()));
			}
			NumericTables.compute(net);
		} catch (NumericModelException e) {
			return null; // the script of the parent is wrong, and its own check says so
		}
		try {
			List<String> states = type != null ? Arrays.asList("a", "b") : values.values;
			ProbabilisticNode node = node(net, model.name, states);
			connect(net, chooser, node);
			for (String name : numbers.keySet()) {
				connect(net, (ProbabilisticNode) net.getNode(name), node);
			}
			node.setNumericPart(part(text, states, type, choice, types));
			NumericTables.compute(net);
			return null;
		} catch (NumericModelException e) {
			return e;
		}
	}

	private static NumericPart part(String text, List<String> states, NumericType type, List<String> choice, Map<String, NumericType> numbers) {
		ParentTypes parents = ParentTypes.of(numbers, Collections.singletonMap(CHOICE, choice));
		if (type == null) {
			return NumericPart.discrete(NumericParser.discrete(text, states, parents));
		}
		NodeDistribution distribution = NumericParser.numeric(text, type, parents);
		return NumericPart.numeric(type, distribution, Collections.<Double>emptyList(), 1);
	}

	private static ProbabilisticNode node(ProbabilisticNetwork net, String name, List<String> states) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		for (String state : states) {
			node.appendState(state);
		}
		node.getProbabilityFunction().addVariable(node);
		for (int i = 0; i < states.size(); i++) {
			node.getProbabilityFunction().setValue(i, 1f / states.size());
		}
		net.addNode(node);
		return node;
	}

	private static void connect(ProbabilisticNetwork net, ProbabilisticNode parent, ProbabilisticNode child) {
		try {
			net.addEdge(new Edge(parent, child));
		} catch (InvalidParentException e) {
			throw new IllegalStateException(e); // both are chance nodes
		}
	}

	/** @return one text with several distributions */
	private static String choice(List<String> distributions) {
		StringBuilder text = new StringBuilder("case { ");
		for (int i = 0; i < distributions.size() - 1; i++) {
			text.append("`" + CHOICE + "` = c").append(i).append(" -> ").append(distributions.get(i)).append("; ");
		}
		return text.append("else -> ").append(distributions.get(distributions.size() - 1)).append(" }").toString();
	}

	private List<List<Double>> bins(Lpd2Model.Parent parent) {
		return parent.type.number == model.type.number ? ownBins : parent.bins;
	}

	/** @return any distribution of the parent with these bins or, if there are none, over the whole range */
	private static String distribution(Lpd2Model.Parent parent, List<List<Double>> written) {
		List<String> all = new ArrayList<String>();
		for (List<Double> edges : written) {
			List<String> bins = new ArrayList<String>();
			for (int i = 0; i + 1 < edges.size(); i++) {
				bins.add(limit(edges.get(i)) + ".." + limit(edges.get(i + 1)) + ": " + (i == 0 ? 1 : 0));
			}
			all.add("bins { " + String.join(", ", bins) + " }");
		}
		if (!all.isEmpty()) {
			return all.size() == 1 ? all.get(0) : choice(all);
		}
		NumericType type = parent.type.number.getType();
		double low = type.getLow(), high = type.getHigh();
		if (type.isWhole() || !Double.isInfinite(low) && !Double.isInfinite(high)) {
			double from = !Double.isInfinite(low) ? low : !Double.isInfinite(high) ? high - 1 : 0;
			return "uniform(" + limit(from) + ", " + limit(!Double.isInfinite(high) ? high : from + 1) + ")";
		}
		return "truncate(normal(" + limit(between(low, high)) + ", 1), " + limit(low) + ", " + limit(high) + ")";
	}
}
