package unbbayes.prs.mebn.compiler.chain;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Pattern;

import unbbayes.prs.mebn.compiler.chain.ChainInput.Parent;
import unbbayes.prs.mebn.compiler.chain.CountingChain.Node;
import unbbayes.prs.mebn.compiler.chain.CountingChain.Role;
import unbbayes.prs.mebn.compiler.lpd.LpdTree;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Kind;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Quantified;

/**
 * Builds a {@link CountingChain} for a script whose arms are {@code any} and {@code all} conditions over one set of variables (#2593,
 * part 1). The table of such a node grows exponentially with the number of instances, although the script only needs to know which arm
 * the instances lead to; the chain finds that out one instance at a time, so its tables grow linearly.
 *
 * <p>Nothing calls this class yet: part 2 connects it to the compiler. It is stateless and safe to use from several threads.</p>
 *
 * <p><b>Same meaning as the compiler, or no chain.</b> The first arm that is true decides, and {@code any} and {@code all} are both false
 * when there are no instances. For a script or a set of parents that this class does not fully understand, {@link Result#getChain()} is
 * null and {@link Result#getReason()} says why. So it is for a chain that would not be smaller than the table.</p>
 *
 * <p><b>How it works.</b> An instance matters only through the conditions it makes true: its <i>letter</i>. The instances are read as a
 * word of such letters by an automaton whose state is the value, so far, of every {@code any} and {@code all} that can still matter. States from which every
 * continuation gives the same distribution are then merged. For arms that are all {@code any} exactly the arm that decides so far is
 * left.</p>
 */
public final class ChainBuilder {

	/** The most conditions, parent states of one instance, automaton states and chain cells handled; beyond them there is no chain. */
	private static final int MAX_CONDITIONS = 60;
	private static final int MAX_INSTANCE_COLUMNS = 1 << 16;
	private static final int MAX_STATES = 1 << 10;
	private static final BigInteger MAX_CHAIN_CELLS = BigInteger.valueOf(1 << 24);

	/** What {@link ChainBuilder#build} found: a chain, or the reason why there is none. */
	public static final class Result {
		private final CountingChain chain;
		private final String reason;
		private final BigInteger tableCells;
		private final BigInteger chainCells;

		private Result(CountingChain chain, String reason, BigInteger tableCells, BigInteger chainCells) {
			this.chain = chain;
			this.reason = reason;
			this.tableCells = tableCells;
			this.chainCells = chainCells;
		}

		/** @return the chain, or null if there is none */
		public CountingChain getChain() {
			return chain;
		}

		/** @return why there is no chain, or null if there is one */
		public String getReason() {
			return reason;
		}

		/** @return the cells of the one table that the compiler fills today */
		public BigInteger getTableCells() {
			return tableCells;
		}

		/** @return the cells of all the chain's tables together, or null if the script was refused before they were known */
		public BigInteger getChainCells() {
			return chainCells;
		}
	}

	/** Leaves the building of a chain, with the reason. */
	private static final class NoChain extends Exception {
		private static final long serialVersionUID = 1L;

		NoChain(String reason) {
			super(reason, null, false, false);
		}
	}

	/** One instance: its parents that the script names, by the name in lower case, in the order of the table. */
	private static final class Instance {
		final Map<String, Parent> parents = new LinkedHashMap<String, Parent>();
		/** the conditions that are true, one bit per condition, for each combination of the parents' states; the first parent changes fastest */
		long[] letters;
	}

	private final ChainInput input;
	/** the least that a row may add up to: the compiler's own limit, below which it throws an InvalidProbabilityRangeException */
	private static final double MIN_ROW_SUM = 0.99995;
	/** the names that the chain gives its own nodes */
	private static final Pattern CHAIN_NODE = Pattern.compile("child|(chain|instance)\\d+");

	/** the different conditions in the parentheses, by their text */
	private final Map<String, LpdTree.Condition> conditions = new LinkedHashMap<String, LpdTree.Condition>();
	/** the different guards: any or all, and which condition */
	private final List<Quantified> guards = new ArrayList<Quantified>();
	private final Map<String, Integer> guardIndex = new HashMap<String, Integer>();
	/** the different distributions, with the number of the first arm that gives it, in the order of the script */
	private final List<double[]> rows = new ArrayList<double[]>();
	private final List<Integer> rowLabel = new ArrayList<Integer>();
	private final Map<LpdTree.Row, Integer> rowIndex = new HashMap<LpdTree.Row, Integer>();
	private int arms;
	private Set<String> varset;

	private ChainBuilder(ChainInput input) {
		this.input = input;
	}

	/**
	 * Builds the chain of a ground node.
	 *
	 * @param script the script, as {@code LpdParser} reads it
	 * @param input the node's states and parents
	 * @return the chain, or why there is none; never null
	 */
	public static Result build(LpdTree.Script script, ChainInput input) {
		return build(script, input, false);
	}

	/** As {@link #build(LpdTree.Script, ChainInput)}; the tests also want the chains that are not smaller than the table. */
	static Result build(LpdTree.Script script, ChainInput input, boolean evenIfNotSmaller) {
		BigInteger tableCells = BigInteger.valueOf(input.states.size());
		for (Parent parent : input.parents) {
			tableCells = tableCells.multiply(BigInteger.valueOf(parent.states.size()));
		}
		try {
			return new ChainBuilder(input).run(script, tableCells, evenIfNotSmaller);
		} catch (NoChain e) {
			return new Result(null, e.getMessage(), tableCells, null);
		}
	}

	private Result run(LpdTree.Script script, BigInteger tableCells, boolean evenIfNotSmaller) throws NoChain {
		if (script.body == null) {
			throw new NoChain("the script is empty");
		}
		Set<String> ids = new HashSet<String>();
		for (Parent parent : input.parents) {
			if (CHAIN_NODE.matcher(parent.id).matches()) {
				throw new NoChain("the parent id " + parent.id + " is the name of a node of the chain");
			}
			if (!ids.add(parent.id)) {
				throw new NoChain("two parents have the id " + parent.id);
			}
		}
		read(script.body, Collections.<String, Double>emptyMap());
		if (guards.isEmpty()) {
			throw new NoChain("the script has no if");
		}
		List<Instance> instances = instances();
		Automaton automaton = new Automaton(script.body, instances);

		BigInteger chainCells = automaton.cells();
		if (!evenIfNotSmaller && chainCells.compareTo(tableCells) >= 0) {
			return new Result(null, "the chain is not smaller than the table: " + chainCells + " cells against " + tableCells, tableCells,
					chainCells);
		}
		if (chainCells.compareTo(MAX_CHAIN_CELLS) > 0) {
			return new Result(null, "the chain itself is too large: " + chainCells + " cells", tableCells, chainCells);
		}
		return new Result(automaton.chain(), null, tableCells, chainCells);
	}

	// ---------------------------------------------------------------- the script

	/** Collects the guards and the distributions of a body, or refuses it. */
	private void read(LpdTree.Body body, Map<String, Double> variables) throws NoChain {
		if (body instanceof LpdTree.Row) {
			row((LpdTree.Row) body, variables);
		} else if (body instanceof LpdTree.Let) {
			LpdTree.Let let = (LpdTree.Let) body;
			Map<String, Double> scope = new HashMap<String, Double>(variables);
			for (LpdTree.Entry entry : let.entries) {
				if (state(entry.name) >= 0) {
					throw new NoChain("the state " + entry.name + " gets a value before an if");
				}
				define(scope, entry.name, value(entry.value, scope));
			}
			read(let.body, scope);
		} else if (body instanceof LpdTree.Case) {
			LpdTree.Case cases = (LpdTree.Case) body;
			for (LpdTree.Arm arm : cases.arms) {
				guard(arm.guard);
				read(arm.body, variables);
			}
			read(cases.otherwise, variables);
		} else {
			throw new NoChain("unknown form: " + body);
		}
	}

	private static String lower(String name) {
		return name.toLowerCase(Locale.ROOT);
	}

	private static String key(Quantified guard) {
		return guard.kind + " " + guard.head;
	}

	private void guard(Quantified guard) throws NoChain {
		if (guard.kind != Kind.ANY && guard.kind != Kind.ALL) {
			throw new NoChain("neither any nor all: " + guard.kind);
		}
		Set<String> variables = new TreeSet<String>();
		for (String variable : guard.varset) {
			if (!variables.add(lower(variable))) {
				throw new NoChain("the variable " + variable + " is written twice in one arm");
			}
		}
		if (varset == null) {
			varset = variables;
		} else if (!varset.equals(variables)) {
			throw new NoChain("the arms are over different variables: " + String.join(".", varset) + " and " + String.join(".", variables));
		}
		if (!guardIndex.containsKey(key(guard))) {
			guardIndex.put(key(guard), guards.size());
			guards.add(guard);
			conditions.put(guard.head.toString(), guard.head);
			if (guards.size() > MAX_CONDITIONS) {
				throw new NoChain("more than " + MAX_CONDITIONS + " different conditions");
			}
		}
	}

	/** @return the index of the node's state of this name, in any case as the compiler reads it, or -1 */
	private int state(String name) {
		for (int i = 0; i < input.states.size(); i++) {
			if (input.states.get(i).equalsIgnoreCase(name)) {
				return i;
			}
		}
		return -1;
	}

	private static void define(Map<String, Double> scope, String name, double value) throws NoChain {
		for (String other : scope.keySet()) {
			if (other.equalsIgnoreCase(name)) {
				throw new NoChain(name + " gets a value twice");
			}
		}
		scope.put(name, value);
	}

	/**
	 * The distribution of a row, as the compiler fills it: the states that the row does not declare share what is left of 1, and the
	 * column is normalized. A complete row that adds up to less than {@link #MIN_ROW_SUM} is refused, as there.
	 */
	private void row(LpdTree.Row row, Map<String, Double> variables) throws NoChain {
		int label = ++arms;
		Map<String, Double> scope = new HashMap<String, Double>(variables);
		double[] column = new double[input.states.size()];
		Arrays.fill(column, -1);
		double sum = 0;
		int missing = column.length;
		for (LpdTree.Entry entry : row.entries) {
			double value = value(entry.value, scope);
			define(scope, entry.name, value);
			int state = state(entry.name);
			if (state >= 0) {
				if (value < 0) {
					throw new NoChain("a negative probability: " + entry);
				}
				column[state] = value;
				sum += value;
				missing--;
			}
		}
		for (int i = 0; i < column.length; i++) {
			if (column[i] < 0) {
				column[i] = Math.max(0, 1 - sum) / missing;
			}
		}
		double total = 0;
		for (double value : column) {
			total += value;
		}
		// only a row that declares every state can add up to less than 1. As a float, because the compiler adds floats
		if ((float) total < MIN_ROW_SUM) {
			throw new NoChain("a row whose probabilities add up to less than 1, which the compiler refuses: " + row);
		}
		for (int i = 0; i < column.length; i++) {
			column[i] /= total;
		}
		for (int i = 0; i < rows.size(); i++) {
			if (Arrays.equals(rows.get(i), column)) {
				rowIndex.put(row, i);
				return;
			}
		}
		rowIndex.put(row, rows.size());
		rows.add(column);
		rowLabel.add(label);
	}

	/** The value of an expression that is the same for all columns, or a refusal. */
	private static double value(LpdTree.Expression expression, Map<String, Double> scope) throws NoChain {
		double value = compute(expression, scope);
		if (Double.isNaN(value) || Double.isInfinite(value)) {
			throw new NoChain("not a number: " + expression);
		}
		return value;
	}

	private static double compute(LpdTree.Expression expression, Map<String, Double> scope) throws NoChain {
		if (expression instanceof LpdTree.NumberLiteral) {
			return Double.parseDouble(((LpdTree.NumberLiteral) expression).text);
		}
		if (expression instanceof LpdTree.NameValue) {
			String name = ((LpdTree.NameValue) expression).name;
			if (!scope.containsKey(name)) {
				throw new NoChain("a value that is not known before it is used: " + name);
			}
			return scope.get(name);
		}
		if (expression instanceof LpdTree.Negate) {
			return -value(((LpdTree.Negate) expression).operand, scope);
		}
		if (expression instanceof LpdTree.Binary) {
			LpdTree.Binary binary = (LpdTree.Binary) expression;
			double left = value(binary.left, scope);
			double right = value(binary.right, scope);
			switch (binary.operator) {
			case '+':
				return left + right;
			case '-':
				return left - right;
			case '*':
				return left * right;
			case '/':
				return left / right;
			default:
				throw new NoChain("unknown operator: " + expression);
			}
		}
		if (expression instanceof LpdTree.Call) {
			LpdTree.Call call = (LpdTree.Call) expression;
			boolean min = call.name.equalsIgnoreCase("MIN");
			if ((min || call.name.equalsIgnoreCase("MAX")) && !call.args.isEmpty()) {
				double result = value(call.args.get(0), scope);
				for (LpdTree.Expression argument : call.args) {
					double value = value(argument, scope);
					result = min ? Math.min(result, value) : Math.max(result, value);
				}
				return result;
			}
			throw new NoChain("the function " + call.name);
		}
		if (expression instanceof LpdTree.Cardinality) {
			throw new NoChain("a count: " + expression);
		}
		throw new NoChain("unknown expression: " + expression);
	}

	// ---------------------------------------------------------------- the instances

	/** Sorts the parents that the script names by instance, and works out the letters of each. */
	private List<Instance> instances() throws NoChain {
		Set<String> ids = new LinkedHashSet<String>();
		Set<String> parentNames = new LinkedHashSet<String>();
		for (Parent parent : input.parents) {
			parentNames.add(lower(parent.name));
			if (!ids.add(parent.id)) {
				throw new NoChain("two parents are called " + parent.id);
			}
		}
		Set<String> named = new LinkedHashSet<String>();
		for (LpdTree.Condition condition : conditions.values()) {
			names(condition, parentNames, named);
		}
		Map<Map<String, String>, Instance> byInstance = new LinkedHashMap<Map<String, String>, Instance>();
		for (Parent parent : input.parents) {
			Map<String, String> instance = new TreeMap<String, String>();
			for (Map.Entry<String, String> argument : parent.instance.entrySet()) {
				instance.put(lower(argument.getKey()), argument.getValue());
			}
			if (!named.contains(lower(parent.name))) {
				continue; // the script never reads it, so no column depends on it
			}
			if (instance.isEmpty()) {
				throw new NoChain("the parent " + parent.name + " belongs to no instance");
			}
			if (!instance.keySet().equals(varset)) {
				throw new NoChain("the parent " + parent.name + " is over " + String.join(".", instance.keySet()) + ", not over "
						+ String.join(".", varset));
			}
			if (!byInstance.containsKey(instance)) {
				byInstance.put(instance, new Instance());
			}
			if (byInstance.get(instance).parents.put(lower(parent.name), parent) != null) {
				throw new NoChain("one instance has two parents " + parent.name + ": " + instance);
			}
		}
		for (Map.Entry<Map<String, String>, Instance> entry : byInstance.entrySet()) {
			for (String name : named) {
				if (!entry.getValue().parents.containsKey(name)) {
					throw new NoChain("the instance " + entry.getKey() + " has no parent " + name);
				}
			}
			letters(entry.getValue());
		}
		return new ArrayList<Instance>(byInstance.values());
	}

	/** Adds the parents that a condition names, in lower case, or refuses the condition. */
	private void names(LpdTree.Condition condition, Set<String> parentNames, Set<String> out) throws NoChain {
		if (condition instanceof LpdTree.And) {
			for (LpdTree.Condition operand : ((LpdTree.And) condition).operands) {
				names(operand, parentNames, out);
			}
		} else if (condition instanceof LpdTree.Or) {
			for (LpdTree.Condition operand : ((LpdTree.Or) condition).operands) {
				names(operand, parentNames, out);
			}
		} else if (condition instanceof LpdTree.Not) {
			names(((LpdTree.Not) condition).operand, parentNames, out);
		} else if (condition instanceof LpdTree.Compare) {
			LpdTree.Compare compare = (LpdTree.Compare) condition;
			String left = lower(compare.left.name);
			if (compare.op != LpdTree.Comparison.EQUAL) {
				throw new NoChain("neither = nor a state: " + compare);
			}
			if (!input.parents.isEmpty() && !parentNames.contains(left)) {
				throw new NoChain("not a parent of the node: " + compare.left);
			}
			if (compare.right.args != null || parentNames.contains(lower(compare.right.name)) || varset.contains(lower(compare.right.name))) {
				throw new NoChain("not a comparison with a state: " + compare);
			}
			if (compare.left.args != null) {
				Set<String> arguments = new TreeSet<String>();
				for (String argument : compare.left.args) {
					arguments.add(lower(argument));
				}
				if (!arguments.equals(varset)) {
					throw new NoChain("a parent with other arguments than the arm's variables: " + compare.left);
				}
			}
			out.add(left);
		} else {
			throw new NoChain("unknown condition: " + condition);
		}
	}

	private void letters(Instance instance) throws NoChain {
		BigInteger columns = BigInteger.ONE;
		for (Parent parent : instance.parents.values()) {
			columns = columns.multiply(BigInteger.valueOf(parent.states.size()));
		}
		if (columns.compareTo(BigInteger.valueOf(MAX_INSTANCE_COLUMNS)) > 0) {
			throw new NoChain("the parents of one instance have " + columns + " combinations of states");
		}
		instance.letters = new long[columns.intValue()];
		Map<String, String> states = new HashMap<String, String>();
		for (int column = 0; column < instance.letters.length; column++) {
			int rest = column;
			for (Map.Entry<String, Parent> parent : instance.parents.entrySet()) {
				List<String> values = parent.getValue().states;
				states.put(parent.getKey(), values.get(rest % values.size()));
				rest /= values.size();
			}
			long bit = 1;
			for (LpdTree.Condition condition : conditions.values()) {
				if (holds(condition, instance, states)) {
					instance.letters[column] |= bit;
				}
				bit <<= 1;
			}
		}
	}

	private static boolean holds(LpdTree.Condition condition, Instance instance, Map<String, String> states) throws NoChain {
		// every operand is looked at, so that a state that the parent does not have is refused wherever it is
		if (condition instanceof LpdTree.And) {
			boolean all = true;
			for (LpdTree.Condition operand : ((LpdTree.And) condition).operands) {
				all &= holds(operand, instance, states);
			}
			return all;
		}
		if (condition instanceof LpdTree.Or) {
			boolean any = false;
			for (LpdTree.Condition operand : ((LpdTree.Or) condition).operands) {
				any |= holds(operand, instance, states);
			}
			return any;
		}
		if (condition instanceof LpdTree.Not) {
			return !holds(((LpdTree.Not) condition).operand, instance, states);
		}
		LpdTree.Compare compare = (LpdTree.Compare) condition; // names() let nothing else through
		String parent = lower(compare.left.name);
		if (!instance.parents.get(parent).states.contains(compare.right.name)) {
			throw new NoChain("not a state of " + compare.left.name + ": " + compare.right.name);
		}
		return states.get(parent).equals(compare.right.name);
	}

	// ---------------------------------------------------------------- the chain

	/** Reads the instances one by one; see the class comment. */
	private final class Automaton {
		private final LpdTree.Body script;
		private final List<Instance> instances;
		/** for each guard, the bit of its condition in a letter */
		private final int[] conditionOf = new int[guards.size()];
		/** the bits of the guards that are {@code all} */
		private long allGuards;
		/** the values of the guards, one bit each, for each state of the automaton before merging; the first is the start */
		private final List<Long> values = new ArrayList<Long>();
		private final Map<Long, Integer> stateOf = new HashMap<Long, Integer>();
		/** the merged state of each state */
		private int[] block;
		/** for each merged state, one of its states */
		private final List<Integer> member = new ArrayList<Integer>();
		/** the merged states that are possible after each number of instances, in order */
		private final List<List<Integer>> possible = new ArrayList<List<Integer>>();
		/** for each instance, the different things its letters do, each as one of the letters that do it */
		private final List<List<Long>> kinds = new ArrayList<List<Long>>();

		Automaton(LpdTree.Body script, List<Instance> instances) throws NoChain {
			this.script = script;
			this.instances = instances;
			List<String> heads = new ArrayList<String>(conditions.keySet());
			for (int i = 0; i < guards.size(); i++) {
				conditionOf[i] = heads.indexOf(guards.get(i).head.toString());
				if (guards.get(i).kind == Kind.ALL) {
					allGuards |= 1L << i;
				}
			}
			Set<Long> letters = new TreeSet<Long>();
			for (Instance instance : instances) {
				for (long letter : instance.letters) {
					letters.add(letter);
				}
			}
			explore(letters);
			merge(letters);
			walk();
		}

		/** The guards' values after one more instance: any is true once it was, all is false once it was. */
		private long next(long value, long letter) {
			long result = 0;
			for (int i = 0; i < conditionOf.length; i++) {
				boolean before = (value >> i & 1) == 1;
				boolean now = (letter >> conditionOf[i] & 1) == 1;
				if ((allGuards >> i & 1) == 1 ? before && now : before || now) {
					result |= 1L << i;
				}
			}
			return result & relevant(script, result);
		}

		/**
		 * The guards that can still matter. An any that is true stays true, so the arms after it can never decide; an all that is false
		 * stays false, so its own arm can never decide. Without this, k arms of any would give 2^k values instead of k + 1.
		 */
		private long relevant(LpdTree.Body body, long value) {
			if (body instanceof LpdTree.Let) {
				return relevant(((LpdTree.Let) body).body, value);
			}
			if (!(body instanceof LpdTree.Case)) {
				return 0;
			}
			LpdTree.Case cases = (LpdTree.Case) body;
			long result = 0;
			for (LpdTree.Arm arm : cases.arms) {
				long bit = 1L << guardIndex.get(key(arm.guard));
				boolean all = (allGuards & bit) != 0;
				boolean holds = (value & bit) != 0;
				result |= bit;
				if (!all || holds) {
					result |= relevant(arm.body, value);
				}
				if (!all && holds) {
					return result;
				}
			}
			return result | relevant(cases.otherwise, value);
		}

		private void explore(Set<Long> letters) throws NoChain {
			long start = allGuards & relevant(script, allGuards); // before the first instance no any is true, and no all is false yet
			values.add(start);
			stateOf.put(start, 0);
			for (int i = 0; i < values.size(); i++) {
				for (long letter : letters) {
					long next = next(values.get(i), letter);
					if (!stateOf.containsKey(next)) {
						stateOf.put(next, values.size());
						values.add(next);
						if (values.size() > MAX_STATES) {
							throw new NoChain("the arms have more than " + MAX_STATES + " combinations of values");
						}
					}
				}
			}
		}

		/** The distribution, as an index of {@link ChainBuilder#rows}, when the guards have these values. */
		private int decide(LpdTree.Body body, long value) {
			while (true) {
				if (body instanceof LpdTree.Row) {
					return rowIndex.get(body);
				}
				if (body instanceof LpdTree.Let) {
					body = ((LpdTree.Let) body).body;
					continue;
				}
				LpdTree.Case cases = (LpdTree.Case) body;
				body = cases.otherwise;
				for (LpdTree.Arm arm : cases.arms) {
					if ((value >> guardIndex.get(key(arm.guard)) & 1) == 1) {
						body = arm.body; // the first arm that is true decides
						break;
					}
				}
			}
		}

		/** Merges the states that no continuation tells apart (Moore's algorithm). */
		private void merge(Set<Long> letters) {
			block = new int[values.size()];
			for (int i = 0; i < block.length; i++) {
				block[i] = decide(script, values.get(i));
			}
			int count = 0;
			while (true) {
				Map<List<Integer>, Integer> signatures = new LinkedHashMap<List<Integer>, Integer>();
				int[] refined = new int[block.length];
				for (int i = 0; i < block.length; i++) {
					List<Integer> signature = new ArrayList<Integer>();
					signature.add(block[i]);
					for (long letter : letters) {
						signature.add(block[stateOf.get(next(values.get(i), letter))]);
					}
					if (!signatures.containsKey(signature)) {
						signatures.put(signature, signatures.size());
					}
					refined[i] = signatures.get(signature);
				}
				block = refined;
				if (signatures.size() == count) {
					break;
				}
				count = signatures.size();
			}
			for (int i = 0; i < block.length; i++) {
				if (block[i] == member.size()) {
					member.add(i); // the blocks are numbered in the order of their first states
				}
			}
		}

		private int step(int state, long letter) {
			return block[stateOf.get(next(values.get(member.get(state)), letter))];
		}

		/** Finds the merged states possible after each instance, and the kinds of letters of each instance. */
		private void walk() {
			possible.add(Collections.singletonList(block[0]));
			for (Instance instance : instances) {
				List<Integer> before = possible.get(possible.size() - 1);
				Map<List<Integer>, Long> different = new LinkedHashMap<List<Integer>, Long>();
				Set<Integer> after = new TreeSet<Integer>();
				for (long letter : new TreeSet<Long>(asList(instance.letters))) {
					List<Integer> effect = effect(before, letter);
					after.addAll(effect);
					if (!different.containsKey(effect)) {
						different.put(effect, letter);
					}
				}
				kinds.add(new ArrayList<Long>(different.values()));
				possible.add(new ArrayList<Integer>(after));
			}
		}

		private List<Integer> effect(List<Integer> before, long letter) {
			List<Integer> effect = new ArrayList<Integer>();
			for (int state : before) {
				effect.add(step(state, letter));
			}
			return effect;
		}

		private List<Long> asList(long[] numbers) {
			List<Long> list = new ArrayList<Long>();
			for (long number : numbers) {
				list.add(number);
			}
			return list;
		}

		/** An instance with several parents gets a node of its own, except the first one, whose chain node has no other parent. */
		private boolean hasNode(int instance) {
			return instance > 0 && instances.get(instance).parents.size() > 1;
		}

		/** The cells of all the tables, from the numbers of states only. */
		BigInteger cells() {
			BigInteger sum = product(input.states.size(), possible.get(instances.size()).size());
			for (int i = 0; i < instances.size(); i++) {
				int columns = instances.get(i).letters.length;
				int read = columns;
				if (hasNode(i)) {
					read = kinds.get(i).size();
					sum = sum.add(product(read, columns));
				}
				sum = sum.add(product(possible.get(i + 1).size(), possible.get(i).size()).multiply(BigInteger.valueOf(read)));
			}
			return sum;
		}

		private BigInteger product(long a, long b) {
			return BigInteger.valueOf(a).multiply(BigInteger.valueOf(b));
		}

		CountingChain chain() {
			List<Node> nodes = new ArrayList<Node>();
			for (int i = 0; i < instances.size(); i++) {
				Instance instance = instances.get(i);
				List<Integer> before = possible.get(i);
				List<Integer> after = possible.get(i + 1);
				List<String> parents = new ArrayList<String>();
				for (Parent parent : instance.parents.values()) {
					parents.add(parent.id);
				}
				List<Long> read = asList(instance.letters);
				if (hasNode(i)) {
					Node node = instanceNode(i, parents);
					nodes.add(node);
					parents = new ArrayList<String>(Collections.singletonList(node.id));
					read = kinds.get(i);
				}
				if (i > 0) {
					parents.add(0, "chain" + i);
				}
				double[] table = new double[after.size() * before.size() * read.size()];
				int column = 0;
				for (long letter : read) {
					for (int state : before) {
						table[column * after.size() + after.indexOf(step(state, letter))] = 1;
						column++;
					}
				}
				nodes.add(new Node(Role.CHAIN, "chain" + (i + 1), names(after), parents, table));
			}
			List<Integer> last = possible.get(instances.size());
			int size = input.states.size();
			double[] table = new double[size * last.size()];
			for (int i = 0; i < last.size(); i++) {
				long value = instances.isEmpty() ? 0 : values.get(member.get(last.get(i))); // with no instances any and all are both false
				System.arraycopy(rows.get(decide(script, value)), 0, table, i * size, size);
			}
			List<String> parents = instances.isEmpty() ? Collections.<String>emptyList()
					: Collections.singletonList("chain" + instances.size());
			nodes.add(new Node(Role.CHILD, "child", input.states, parents, table));
			return new CountingChain(nodes);
		}

		private Node instanceNode(int i, List<String> parents) {
			List<Long> letters = kinds.get(i);
			List<Integer> before = possible.get(i);
			List<List<Integer>> effects = new ArrayList<List<Integer>>();
			List<String> names = new ArrayList<String>();
			for (long letter : letters) {
				effects.add(effect(before, letter));
				names.add(conditions.size() == 1 ? letter == 0 ? "no" : "yes" : "true" + trueConditions(letter));
			}
			long[] columns = instances.get(i).letters;
			double[] table = new double[letters.size() * columns.length];
			for (int column = 0; column < columns.length; column++) {
				table[column * letters.size() + effects.indexOf(effect(before, columns[column]))] = 1;
			}
			return new Node(Role.INSTANCE, "instance" + (i + 1), names, parents, table);
		}

		/** The numbers of the conditions that a letter makes true, from 1: {@code _1_3}, or {@code _none}. */
		private String trueConditions(long letter) {
			StringBuilder out = new StringBuilder();
			for (int i = 0; i < conditions.size(); i++) {
				if ((letter >> i & 1) == 1) {
					out.append('_').append(i + 1);
				}
			}
			return out.length() == 0 ? "_none" : out.toString();
		}

		/** Names each state of the chain after the row of the script that it leads to if no instance follows: {@code row1}, …. */
		private List<String> names(List<Integer> states) {
			List<String> names = new ArrayList<String>();
			for (int state : states) {
				String base = "row" + rowLabel.get(decide(script, values.get(member.get(state))));
				String name = base;
				for (int i = 2; names.contains(name); i++) {
					name = base + "_" + i;
				}
				names.add(name);
			}
			return names;
		}
	}
}
