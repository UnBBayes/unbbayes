package unbbayes.prs.mebn.compiler.chain;

import java.math.BigInteger;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.ResourceBundle;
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
 * Builds a {@link CountingChain} for a script whose arms are {@code any} and {@code all} conditions, and whose rows may count the
 * instances with {@code CARDINALITY} (#2593). The arms may be over different sets of variables (#3227). The table of such a node grows exponentially with the
 * number of instances, although the script only needs to know which arm the instances lead to; the chain finds that out one instance
 * at a time, so its tables grow linearly.
 *
 * <p>{@code CountingChains} calls it for the nodes of an SSBN. It is stateless and safe to use from several threads.</p>
 *
 * <p><b>Same meaning as the compiler, or no chain.</b> The first arm that is true decides, and {@code any} and {@code all} are both false
 * when there are no instances. For a script or a set of parents that this class does not fully understand, {@link Result#getChain()} is
 * null and {@link Result#getReason()} says why. So it is for a chain that would not be smaller than the table.</p>
 *
 * <p><b>How it works.</b> An instance matters only through the conditions it makes true: its <i>letter</i>. The instances are read as a
 * word of such letters by an automaton whose state is the value, so far, of every {@code any} and {@code all} that can still matter.
 * States from which every continuation gives the same distribution are then merged. For arms that are all {@code any} exactly the arm
 * that decides so far is left.</p>
 *
 * <p><b>Arms over different variables.</b> There is still one chain. It reads the plans one by one and then the agents, for example, and
 * an instance changes only the arms that read its parents. Which arm is the first that is true is asked once, at the end, so the order
 * of the instances does not matter. An arm reads a parent that its condition names if one of the parent's variables is a variable of
 * the arm, those that the node itself has included, or if the parent has no variables; the compiler's rule is part of {@code isLeafStateAccepted} and
 * {@code cleanUpByVarSetName}, which work on its own objects. A comparison with a parent that the arm does not read, or that has no
 * ground node, is never true. If one condition reads parents over different variables, a link would have to read pairs of instances, so
 * there is no chain.</p>
 *
 * <p><b>The same parent twice.</b> A node can have T(s, x) and T(t, x) for the same x, through two input nodes. An arm over s reads the
 * first and one over t the second. An arm over x reads both, and so does one over s and x. If its condition is one comparison, the
 * compiler takes each of the two for an instance of its own, and so does the chain. A longer condition would compare one with the other:
 * no chain.</p>
 *
 * <p><b>Counts.</b> If a row counts the matches of an arm, the state also holds that count, up to the number from which on no row changes
 * any more: 4 for {@code MIN(.10; .025 * CARDINALITY(st))}. The cap is found by working the rows out, not by looking for a
 * {@code MIN}. Without one the full count is kept, and the chain's tables then grow with the cube of the number of instances. Every
 * count from 0, which the compiler checks first, to the number of instances must give a valid distribution; if one does not, the
 * compiler could fail on it, so there is no chain. That also refuses a row that divides by its own count, such as
 * {@code MIN(.45; .2 / CARDINALITY(st))}, although the compiler takes some of those.</p>
 *
 * <p><b>Rounding.</b> The rows are worked out in {@code double} and the compiler uses {@code float}. So a row such as
 * {@code 1 - a - b} can be exactly 0 here and -3e-8 there, where the compiler then refuses it as negative.</p>
 */
public final class ChainBuilder {

	/** The most conditions, parent states of one instance, automaton states and chain cells handled; beyond them there is no chain. */
	private static final int MAX_CONDITIONS = 60;
	private static final int MAX_INSTANCE_COLUMNS = 1 << 16;
	private static final int MAX_STATES = 1 << 10;
	/** the reasons, in the user's language */
	private static final ResourceBundle RESOURCE = unbbayes.util.ResourceController.newInstance()
			.getBundle(unbbayes.prs.mebn.compiler.resources.Resources.class.getName());

	/** the most states times different letters: every state is compared under every letter, so this bounds the time and the memory */
	private static final int MAX_WORK = 1 << 18;
	/** the most combinations of counts for which one row is worked out */
	private static final int MAX_COUNTS = 1 << 12;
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

		/** @return why there is no chain, in the user's language, or null if there is one */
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

		NoChain(String key, Object... arguments) {
			super(reason(key, arguments), null, false, false);
		}
	}

	/** @return a reason in the user's language: the text of {@code NoChain.<key>} with its arguments */
	private static String reason(String key, Object... arguments) {
		String[] texts = new String[arguments.length];
		for (int i = 0; i < texts.length; i++) {
			texts[i] = String.valueOf(arguments[i]); // so that no number gets a thousands separator
		}
		return MessageFormat.format(RESOURCE.getString("NoChain." + key), (Object[]) texts);
	}

	/** A row of the script with what surrounds it, and the distributions it gives for the counts of the arms around it. */
	private static final class CountedRow {
		final int label;
		/** from the outside in: the {@link Quantified} of an arm, or the entries of a {@link LpdTree.Let} as a {@link LpdTree.Entry} each */
		final List<LpdTree.Node> path;
		/** the guards ({@code any}) whose matches the row counts, in order */
		final List<Integer> counted = new ArrayList<Integer>();
		/** for each of them, the count from which on this row does not change any more */
		int[] cap;
		/** the index in {@link ChainBuilder#rows} for the counts from 1 to {@link #size}; the first counted guard changes fastest */
		int[] distribution;
		/** for each counted guard, the most matches it can have */
		int[] size;

		CountedRow(int label, List<LpdTree.Node> path) {
			this.label = label;
			this.path = path;
		}
	}

	/**
	 * One instance: its parents that some arm reads, in the order of the table. If the node has a parent through two input nodes, as
	 * T(s, x) and T(t, x), two can have the same name. Then no arm reads both, and they are in one instance only because each is read
	 * together with a third one.
	 */
	private static final class Instance {
		final Map<String, String> entities;
		final List<Parent> parents = new ArrayList<Parent>();
		/** the guards that read it, one bit each */
		long readBy;
		/**
		 * the guards whose conditions are true, one bit per guard, for each combination of the parents' states; the first parent changes
		 * fastest. A guard that does not read the instance has the bit that leaves its value as it is: 0 for any, 1 for all
		 */
		long[] letters;

		Instance(Map<String, String> entities) {
			this.entities = entities;
		}
	}

	/** What an arm reads. */
	private static final class Reads {
		/** the parents whose comparisons can be true; the others that the condition names never are */
		final Set<String> names = new LinkedHashSet<String>();
		/** the ground parents with these names that the arm reads: of A(s, x) and A(t, x), an arm over s reads only the first */
		final Set<Parent> parents = Collections.newSetFromMap(new IdentityHashMap<Parent, Boolean>());
		/** the variables that tell the instances apart, those of each of these parents; null if there is no such parent */
		Set<String> variables;
		/** the value of a guard that reads no parent: that of its condition when no comparison is true */
		boolean constant;
		/** how many instances it reads, at least 1 */
		int size = 1;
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
	/** what each row of the script gives, by the counts it uses */
	private final Map<LpdTree.Row, CountedRow> countedRows = new LinkedHashMap<LpdTree.Row, CountedRow>();
	/** for each guard whose matches some row counts, the count from which on no row changes any more */
	private final Map<Integer, Integer> caps = new TreeMap<Integer, Integer>();
	/** the variables of all arms and parents: a condition cannot compare with one */
	private final Set<String> variables = new TreeSet<String>();
	/** for each guard, what it reads */
	private final List<Reads> reads = new ArrayList<Reads>();
	/** only for the tests: puts the instances in another order; null for the usual one */
	private final Random shuffle;

	private ChainBuilder(ChainInput input, Random shuffle) {
		this.input = input;
		this.shuffle = shuffle;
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

	/**
	 * As {@link #build(LpdTree.Script, ChainInput)}, for comparing chains with full tables: also gives a chain that is not smaller than
	 * the table.
	 *
	 * @param script the script, as {@code LpdParser} reads it
	 * @param input the node's states and parents
	 * @param evenIfNotSmaller whether a chain that is not smaller than the table is wanted too
	 * @return the chain, or why there is none; never null
	 */
	public static Result build(LpdTree.Script script, ChainInput input, boolean evenIfNotSmaller) {
		return build(script, input, evenIfNotSmaller, null);
	}

	/** As {@link #build(LpdTree.Script, ChainInput, boolean)}, with the instances in a random order: that must not change the node's table. */
	static Result build(LpdTree.Script script, ChainInput input, boolean evenIfNotSmaller, Random shuffle) {
		BigInteger tableCells = BigInteger.valueOf(input.states.size());
		for (Parent parent : input.parents) {
			tableCells = tableCells.multiply(BigInteger.valueOf(parent.states.size()));
		}
		try {
			return new ChainBuilder(input, shuffle).run(script, tableCells, evenIfNotSmaller);
		} catch (NoChain e) {
			return new Result(null, e.getMessage(), tableCells, null);
		}
	}

	private Result run(LpdTree.Script script, BigInteger tableCells, boolean evenIfNotSmaller) throws NoChain {
		if (script.body == null) {
			throw new NoChain("Empty");
		}
		Set<String> ids = new HashSet<String>();
		for (Parent parent : input.parents) {
			if (CHAIN_NODE.matcher(parent.id).matches()) {
				throw new NoChain("ParentIdOfChain", parent.id);
			}
			if (!ids.add(parent.id)) {
				throw new NoChain("SameId", parent.id);
			}
		}
		read(script.body, Collections.<LpdTree.Node>emptyList());
		if (guards.isEmpty()) {
			throw new NoChain("NoIf");
		}
		List<Instance> instances = instances();
		for (Map.Entry<LpdTree.Row, CountedRow> row : countedRows.entrySet()) {
			distributions(row.getKey(), row.getValue());
		}
		Automaton automaton = new Automaton(script.body, instances);

		BigInteger chainCells = automaton.cells();
		if (!evenIfNotSmaller && chainCells.compareTo(tableCells) >= 0) {
			return new Result(null, reason("NotSmaller", chainCells, tableCells), tableCells, chainCells);
		}
		if (chainCells.compareTo(MAX_CHAIN_CELLS) > 0) {
			return new Result(null, reason("ChainCells", chainCells), tableCells, chainCells);
		}
		return new Result(automaton.chain(), null, tableCells, chainCells);
	}

	// ---------------------------------------------------------------- the script

	/** Collects the guards and the rows of a body, or refuses it. */
	private void read(LpdTree.Body body, List<LpdTree.Node> path) throws NoChain {
		if (body instanceof LpdTree.Row) {
			countedRows.put((LpdTree.Row) body, new CountedRow(countedRows.size() + 1, path));
		} else if (body instanceof LpdTree.Let) {
			LpdTree.Let let = (LpdTree.Let) body;
			List<LpdTree.Node> inside = new ArrayList<LpdTree.Node>(path);
			for (LpdTree.Entry entry : let.entries) {
				if (state(entry.name) >= 0) {
					throw new NoChain("StateBeforeIf", entry.name);
				}
				inside.add(entry);
			}
			read(let.body, inside);
		} else if (body instanceof LpdTree.Case) {
			LpdTree.Case cases = (LpdTree.Case) body;
			for (LpdTree.Arm arm : cases.arms) {
				guard(arm.guard);
				List<LpdTree.Node> inside = new ArrayList<LpdTree.Node>(path);
				inside.add(arm.guard);
				read(arm.body, inside);
			}
			read(cases.otherwise, path); // so a count in an else is that of an arm around the whole if
		} else {
			throw new NoChain("UnknownForm", body);
		}
	}

	private static String lower(String name) {
		return name.toLowerCase(Locale.ROOT);
	}

	private static String key(Quantified guard) {
		return guard.kind + " " + new TreeSet<String>(guard.varset) + " " + guard.head;
	}

	private void guard(Quantified guard) throws NoChain {
		if (guard.kind != Kind.ANY && guard.kind != Kind.ALL) {
			throw new NoChain("NeitherAnyNorAll", guard.kind);
		}
		Set<String> own = new HashSet<String>();
		for (String variable : guard.varset) {
			if (!own.add(variable)) { // in the case written: the compiler compares these names exactly
				throw new NoChain("VariableTwice", variable);
			}
		}
		variables.addAll(own);
		if (!guardIndex.containsKey(key(guard))) {
			guardIndex.put(key(guard), guards.size());
			guards.add(guard);
			conditions.put(guard.head.toString(), guard.head);
			if (guards.size() > MAX_CONDITIONS) {
				throw new NoChain("ManyConditions", MAX_CONDITIONS);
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
				throw new NoChain("ValueTwice", name);
			}
		}
		scope.put(name, value);
	}

	/** Works out what a row gives for every count that it uses, from 1 to the instances of its arm, and where the counts stop to matter. */
	private void distributions(LpdTree.Row row, CountedRow counted) throws NoChain {
		int[] counts = new int[guards.size()];
		for (int i = 0; i < counts.length; i++) {
			counts[i] = guards.get(i).kind == Kind.ALL ? reads.get(i).size : 1; // where an all is true, every instance matches
		}
		// once to see which counts it uses, whatever the values
		Set<Integer> used = new TreeSet<Integer>();
		List<Quantified> around = new ArrayList<Quantified>();
		for (LpdTree.Node step : counted.path) {
			if (step instanceof Quantified) {
				around.add(0, (Quantified) step);
			} else {
				counted(((LpdTree.Entry) step).value, around, used);
			}
		}
		for (LpdTree.Entry entry : row.entries) {
			counted(entry.value, around, used);
		}
		counted.counted.addAll(used);
		counted.size = new int[used.size()];
		int combinations = 1;
		for (int i = 0; i < counted.size.length; i++) {
			counted.size[i] = reads.get(counted.counted.get(i)).size;
			if (combinations > MAX_COUNTS / counted.size[i]) {
				throw new NoChain("ManyCounts", MAX_COUNTS, row);
			}
			combinations *= counted.size[i];
		}
		// The compiler checks every row once before it looks at the instances, when all counts are still 0, those of an all too. A row
		// that is not valid then is refused for any number of instances. It is only a check: 0 is not one of the counts below.
		row(row, counted.path, new int[guards.size()]);
		counted.distribution = new int[combinations];
		for (int k = 0; k < combinations; k++) {
			int rest = k;
			for (int i = 0; i < counted.size.length; i++) {
				counts[counted.counted.get(i)] = 1 + rest % counted.size[i];
				rest /= counted.size[i];
			}
			counted.distribution[k] = index(row(row, counted.path, counts), counted.label);
		}
		counted.cap = new int[used.size()];
		for (int i = 0, step = 1; i < counted.cap.length; step *= counted.size[i++]) {
			int cap = counted.size[i];
			while (cap > 1 && sameBelow(counted.distribution, step, counted.size[i], cap)) {
				cap--;
			}
			counted.cap[i] = cap;
			Integer before = caps.get(counted.counted.get(i));
			caps.put(counted.counted.get(i), before == null ? cap : Math.max(before, cap));
		}
	}

	/** @return whether a count of {@code cap - 1} gives the same as {@code cap}, whatever the other counts are */
	private static boolean sameBelow(int[] distribution, int step, int instances, int cap) {
		for (int k = 0; k < distribution.length; k++) {
			if (k / step % instances == cap - 1 && distribution[k] != distribution[k - step]) {
				return false;
			}
		}
		return true;
	}

	/** Adds the guards ({@code any}) whose matches an expression counts. */
	private void counted(LpdTree.Expression expression, List<Quantified> around, Set<Integer> out) {
		if (expression instanceof LpdTree.Cardinality) {
			Quantified guard = clause((LpdTree.Cardinality) expression, around);
			if (guard != null && guard.kind == Kind.ANY) {
				out.add(guardIndex.get(key(guard)));
			}
		} else if (expression instanceof LpdTree.Negate) {
			counted(((LpdTree.Negate) expression).operand, around, out);
		} else if (expression instanceof LpdTree.Binary) {
			counted(((LpdTree.Binary) expression).left, around, out);
			counted(((LpdTree.Binary) expression).right, around, out);
		} else if (expression instanceof LpdTree.Call) {
			for (LpdTree.Expression argument : ((LpdTree.Call) expression).args) {
				counted(argument, around, out);
			}
		}
	}

	/**
	 * The clause that a count refers to: the nearest arm around it whose variables are written as in the count, in any case but in the
	 * same order, as the compiler compares them.
	 *
	 * @param around the arms around the count, the nearest first
	 * @return the clause, or null if there is none, and then the count is 0
	 */
	private static Quantified clause(LpdTree.Cardinality count, List<Quantified> around) {
		for (Quantified guard : around) {
			if (String.join(".", guard.varset).equalsIgnoreCase(String.join(".", count.varset))) {
				return guard;
			}
		}
		return null;
	}

	/** What the expressions of a row can read: the values given before, the arms around, and how many instances each of them matches. */
	private final class Scope {
		final Map<String, Double> values = new HashMap<String, Double>();
		/** the nearest first */
		final List<Quantified> around = new ArrayList<Quantified>();
		final int[] counts;

		Scope(int[] counts) {
			this.counts = counts;
		}

		double count(LpdTree.Cardinality count) {
			if (count.varset == null || count.varset.isEmpty()) {
				return input.parents.size(); // CARDINALITY() is the number of parents, named by the script or not
			}
			Quantified guard = clause(count, around);
			return guard == null ? 0 : counts[guardIndex.get(key(guard))];
		}
	}

	/**
	 * The distribution of a row for these counts, as the compiler fills it: the states that the row does not declare share what is left
	 * of 1, and the column is normalized. A complete row that adds up to less than {@link #MIN_ROW_SUM} is refused, as there.
	 */
	private double[] row(LpdTree.Row row, List<LpdTree.Node> path, int[] counts) throws NoChain {
		Scope scope = new Scope(counts);
		for (LpdTree.Node step : path) {
			if (step instanceof Quantified) {
				scope.around.add(0, (Quantified) step);
			} else {
				LpdTree.Entry entry = (LpdTree.Entry) step;
				define(scope.values, entry.name, value(entry.value, scope));
			}
		}
		double[] column = new double[input.states.size()];
		Arrays.fill(column, -1);
		double sum = 0;
		int missing = column.length;
		for (LpdTree.Entry entry : row.entries) {
			double value = value(entry.value, scope);
			define(scope.values, entry.name, value);
			int state = state(entry.name);
			if (state >= 0) {
				if (value < 0) {
					throw new NoChain("Negative", entry);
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
			throw new NoChain("RowUnderOne", row);
		}
		for (int i = 0; i < column.length; i++) {
			column[i] /= total;
		}
		return column;
	}

	/** @return the index of a distribution in {@link #rows}, where it is added if it is new */
	private int index(double[] column, int label) {
		for (int i = 0; i < rows.size(); i++) {
			if (same(rows.get(i), column)) {
				return i;
			}
		}
		rows.add(column);
		rowLabel.add(label);
		return rows.size() - 1;
	}

	/** Equal but for rounding: {@code .025 * 4} need not be {@code .10} to the last bit, and that must not move the cap. */
	private static boolean same(double[] a, double[] b) {
		for (int i = 0; i < a.length; i++) {
			if (Math.abs(a[i] - b[i]) > 1e-14) {
				return false;
			}
		}
		return true;
	}

	/** The value of an expression, or a refusal. */
	private double value(LpdTree.Expression expression, Scope scope) throws NoChain {
		double value = compute(expression, scope);
		if (Double.isNaN(value) || Double.isInfinite(value)) {
			throw new NoChain("NotANumber", expression);
		}
		return value;
	}

	private double compute(LpdTree.Expression expression, Scope scope) throws NoChain {
		if (expression instanceof LpdTree.NumberLiteral) {
			return Double.parseDouble(((LpdTree.NumberLiteral) expression).text);
		}
		if (expression instanceof LpdTree.NameValue) {
			String name = ((LpdTree.NameValue) expression).name;
			if (!scope.values.containsKey(name)) {
				throw new NoChain("UnknownValue", name);
			}
			return scope.values.get(name);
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
				throw new NoChain("UnknownOperator", expression);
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
			throw new NoChain("Function", call.name);
		}
		if (expression instanceof LpdTree.Cardinality) {
			return scope.count((LpdTree.Cardinality) expression);
		}
		throw new NoChain("UnknownExpression", expression);
	}

	// ---------------------------------------------------------------- the instances

	/** Finds out what each guard reads, sorts the parents by instance, and works out the letters of each instance. */
	private List<Instance> instances() throws NoChain {
		Map<String, List<Parent>> byName = new LinkedHashMap<String, List<Parent>>();
		for (Parent parent : input.parents) {
			if (!byName.containsKey(parent.name)) {
				byName.put(parent.name, new ArrayList<Parent>());
			}
			byName.get(parent.name).add(parent);
			variables.addAll(parent.instance.keySet());
			variables.addAll(parent.own);
		}
		for (Quantified guard : guards) {
			reads.add(reads(guard, byName));
		}
		Set<String> inLowerCase = new HashSet<String>();
		Map<Map<String, String>, List<Parent>> byEntities = new LinkedHashMap<Map<String, String>, List<Parent>>();
		for (Parent parent : input.parents) {
			if (!isRead(parent)) {
				continue; // no column depends on it
			}
			Map<String, String> entities = new TreeMap<String, String>(parent.instance);
			if (!byEntities.containsKey(entities)) {
				if (!inLowerCase.add(lower(entities.toString()))) {
					throw new NoChain("OnlyCase", entities);
				}
				byEntities.put(entities, new ArrayList<Parent>());
			}
			byEntities.get(entities).add(parent);
		}
		List<Instance> found = new ArrayList<Instance>();
		for (Map.Entry<Map<String, String>, List<Parent>> one : byEntities.entrySet()) {
			for (List<Parent> parents : apart(one.getValue())) {
				Instance instance = new Instance(one.getKey());
				instance.parents.addAll(parents);
				found.add(instance);
			}
		}
		// the instances of one set of variables together: the others do not change what is known of them, so more links are alike
		Map<Set<String>, List<Instance>> bySet = new LinkedHashMap<Set<String>, List<Instance>>();
		for (Instance instance : found) {
			Set<String> set = instance.entities.keySet();
			if (!bySet.containsKey(set)) {
				bySet.put(set, new ArrayList<Instance>());
			}
			bySet.get(set).add(instance);
		}
		for (int i = 0; i < reads.size(); i++) {
			Reads one = reads.get(i);
			if (one.variables != null) {
				one.size = 0;
				for (Instance instance : bySet.get(one.variables)) {
					if (reads(one, instance)) {
						instance.readBy |= 1L << i;
						one.size++;
					}
				}
			}
		}
		List<Instance> instances = new ArrayList<Instance>();
		for (List<Instance> set : bySet.values()) {
			Collections.sort(set, new Comparator<Instance>() { // stable: those that the same arms read together, for the same reason
				@Override
				public int compare(Instance a, Instance b) {
					return Long.compare(a.readBy, b.readBy);
				}
			});
			for (Instance instance : set) {
				letters(instance);
				instances.add(instance);
			}
		}
		if (shuffle != null) {
			Collections.shuffle(instances, shuffle);
		}
		return instances;
	}

	/** @return whether a condition is one comparison or its negation */
	private static boolean isOneComparison(LpdTree.Condition condition) {
		return (condition instanceof LpdTree.Not ? ((LpdTree.Not) condition).operand : condition) instanceof LpdTree.Compare;
	}

	private boolean isRead(Parent parent) {
		for (Reads guard : reads) {
			if (guard.parents.contains(parent)) {
				return true;
			}
		}
		return false;
	}

	/**
	 * The parents of the same entities are one instance, unless two of them have the same name. Then only those that one condition compares
	 * together stay together, and the others become instances of their own. A condition with a single comparison keeps none together: also
	 * the compiler takes each parent that it reads for an instance.
	 *
	 * @param parents the parents with the same entities
	 * @return the parents of each instance, in the same order
	 */
	private List<List<Parent>> apart(List<Parent> parents) {
		Set<String> names = new HashSet<String>();
		for (Parent parent : parents) {
			names.add(parent.name);
		}
		if (names.size() == parents.size()) {
			return Collections.singletonList(parents);
		}
		int[] group = new int[parents.size()];
		for (int i = 0; i < group.length; i++) {
			group[i] = i;
		}
		for (int g = 0; g < reads.size(); g++) {
			if (isOneComparison(guards.get(g).head)) {
				continue;
			}
			Reads guard = reads.get(g);
			int first = -1;
			for (int i = 0; i < group.length; i++) {
				if (!guard.parents.contains(parents.get(i))) {
					continue;
				}
				if (first < 0) {
					first = i;
					continue;
				}
				int from = group[i];
				for (int k = 0; k < group.length; k++) {
					if (group[k] == from) {
						group[k] = group[first];
					}
				}
			}
		}
		Map<Integer, List<Parent>> groups = new LinkedHashMap<Integer, List<Parent>>();
		for (int i = 0; i < group.length; i++) {
			if (!groups.containsKey(group[i])) {
				groups.put(group[i], new ArrayList<Parent>());
			}
			groups.get(group[i]).add(parents.get(i));
		}
		return new ArrayList<List<Parent>>(groups.values());
	}

	/** @return whether a guard reads an instance; a refusal if it reads only some of the parents that it needs, or two with the same name */
	private static boolean reads(Reads guard, Instance instance) throws NoChain {
		Set<String> found = new HashSet<String>();
		for (Parent parent : instance.parents) {
			if (guard.parents.contains(parent) && !found.add(parent.name)) {
				throw new NoChain("TwoParents", parent.name, instance.entities);
			}
		}
		if (found.isEmpty()) {
			return false;
		}
		for (String name : guard.names) {
			if (!found.contains(name)) {
				throw new NoChain("MissingParent", instance.entities, name);
			}
		}
		return true;
	}

	/** Finds out which of the parents that a condition names its arm reads; see the class comment. */
	private Reads reads(Quantified guard, Map<String, List<Parent>> byName) throws NoChain {
		Set<String> named = new LinkedHashSet<String>();
		names(guard.head, byName, named);
		Reads result = new Reads();
		String first = null;
		for (String name : named) {
			if (!byName.containsKey(name)) {
				continue; // no ground node
			}
			Set<String> free = null;
			boolean read = false;
			for (Parent parent : byName.get(name)) {
				if (free == null) {
					free = parent.instance.keySet();
				} else if (free.isEmpty() != parent.instance.isEmpty()) {
					throw new NoChain("NoInstance", name);
				} else if (!free.equals(parent.instance.keySet())) {
					throw new NoChain("TwoSets", name, variables(free), variables(parent.instance.keySet()));
				}
				Set<String> all = new TreeSet<String>(free);
				all.addAll(parent.own);
				if (all.isEmpty() || !Collections.disjoint(all, guard.varset)) {
					result.parents.add(parent);
					read = true;
					continue;
				}
				for (String variable : guard.varset) {
					if (containsInAnyCase(all, variable)) { // the compiler's two checks of this do not agree on the case
						throw new NoChain("OtherVariables", name, String.join(".", all), String.join(".", guard.varset));
					}
				}
			}
			if (!read) {
				continue;
			}
			if (first == null) {
				first = name;
				result.variables = free;
			} else if (!result.variables.equals(free)) {
				throw new NoChain("DifferentVariables", first, variables(result.variables), name, variables(free));
			}
			result.names.add(name);
		}
		if (first == null && !input.parents.isEmpty()) { // without any parent the compiler takes no arm at all
			result.constant = holds(guard.head, result.names, Collections.<String, String>emptyMap());
		}
		return result;
	}

	/** @return the variables that tell the instances of a parent apart, for a reason; a dash if there are none */
	private static String variables(Set<String> variables) {
		return variables.isEmpty() ? "-" : String.join(".", new TreeSet<String>(variables));
	}

	private static boolean containsInAnyCase(Set<String> names, String name) {
		for (String other : names) {
			if (other.equalsIgnoreCase(name)) {
				return true;
			}
		}
		return false;
	}

	/** Adds the parents that a condition names, or refuses the condition. */
	private void names(LpdTree.Condition condition, Map<String, List<Parent>> byName, Set<String> out) throws NoChain {
		if (condition instanceof LpdTree.And) {
			for (LpdTree.Condition operand : ((LpdTree.And) condition).operands) {
				names(operand, byName, out);
			}
		} else if (condition instanceof LpdTree.Or) {
			for (LpdTree.Condition operand : ((LpdTree.Or) condition).operands) {
				names(operand, byName, out);
			}
		} else if (condition instanceof LpdTree.Not) {
			names(((LpdTree.Not) condition).operand, byName, out);
		} else if (condition instanceof LpdTree.Compare) {
			LpdTree.Compare compare = (LpdTree.Compare) condition;
			String left = compare.left.name;
			if (compare.op != LpdTree.Comparison.EQUAL) {
				throw new NoChain("NotEqual", compare);
			}
			boolean absent = !byName.containsKey(left);
			if (absent && !input.parents.isEmpty() && !input.absent.containsKey(left)) {
				throw new NoChain("NotAParent", compare.left);
			}
			String right = compare.right.name;
			if (compare.right.args != null || containsInAnyCase(byName.keySet(), right) || containsInAnyCase(input.absent.keySet(), right)
					|| containsInAnyCase(variables, right)) {
				throw new NoChain("NotAState", compare);
			}
			if (absent) {
				if (compare.left.args != null) {
					throw new NoChain("OtherArguments", compare.left); // nothing here says which it has
				}
				if (input.absent.containsKey(left) && !input.absent.get(left).contains(right)) {
					throw new NoChain("UnknownState", left, right);
				}
			} else {
				for (Parent parent : byName.get(left)) {
					if (compare.left.args != null) {
						Set<String> arguments = new HashSet<String>(parent.instance.keySet());
						arguments.addAll(parent.own);
						if (!arguments.equals(new HashSet<String>(compare.left.args))) {
							throw new NoChain("OtherArguments", compare.left);
						}
					}
					if (!parent.states.contains(right)) {
						throw new NoChain("UnknownState", left, right);
					}
				}
			}
			out.add(left);
		} else {
			throw new NoChain("UnknownCondition", condition);
		}
	}

	private void letters(Instance instance) throws NoChain {
		BigInteger columns = BigInteger.ONE;
		for (Parent parent : instance.parents) {
			columns = columns.multiply(BigInteger.valueOf(parent.states.size()));
		}
		if (columns.compareTo(BigInteger.valueOf(MAX_INSTANCE_COLUMNS)) > 0) {
			throw new NoChain("ManyStates", columns);
		}
		instance.letters = new long[columns.intValue()];
		// for each guard the states of the parents that it reads: two guards can read different parents under one name
		List<Map<String, String>> states = new ArrayList<Map<String, String>>();
		for (int i = 0; i < guards.size(); i++) {
			states.add(new HashMap<String, String>());
		}
		for (int column = 0; column < instance.letters.length; column++) {
			int rest = column;
			for (Parent parent : instance.parents) {
				String state = parent.states.get(rest % parent.states.size());
				rest /= parent.states.size();
				for (int i = 0; i < guards.size(); i++) {
					if (reads.get(i).parents.contains(parent)) {
						states.get(i).put(parent.name, state);
					}
				}
			}
			for (int i = 0; i < guards.size(); i++) {
				boolean bit = (instance.readBy >> i & 1) == 1 ? holds(guards.get(i).head, reads.get(i).names, states.get(i)) : guards.get(i).kind == Kind.ALL;
				if (bit) {
					instance.letters[column] |= 1L << i;
				}
			}
		}
	}

	/**
	 * @param read the parents that the arm reads; a comparison with another one is not true
	 * @param states the state of each parent of the instance
	 */
	private static boolean holds(LpdTree.Condition condition, Set<String> read, Map<String, String> states) {
		if (condition instanceof LpdTree.And) {
			for (LpdTree.Condition operand : ((LpdTree.And) condition).operands) {
				if (!holds(operand, read, states)) {
					return false;
				}
			}
			return true;
		}
		if (condition instanceof LpdTree.Or) {
			for (LpdTree.Condition operand : ((LpdTree.Or) condition).operands) {
				if (holds(operand, read, states)) {
					return true;
				}
			}
			return false;
		}
		if (condition instanceof LpdTree.Not) {
			return !holds(((LpdTree.Not) condition).operand, read, states);
		}
		LpdTree.Compare compare = (LpdTree.Compare) condition; // names() let nothing else through, and only states that the parent has
		return read.contains(compare.left.name) && states.get(compare.left.name).equals(compare.right.name);
	}

	// ---------------------------------------------------------------- the chain

	/** Reads the instances one by one; see the class comment. */
	private final class Automaton {
		private final LpdTree.Body script;
		private final List<Instance> instances;
		/** the bits of the guards that are {@code all} */
		private long allGuards;
		/** the guards whose matches are counted: those that some row uses, if more than one match makes a difference */
		private final int[] counters;
		/**
		 * for each state of the automaton before merging, the values of the guards, one bit each, and then for each counter how many
		 * instances matched, up to the cap; the first is the start
		 */
		private final List<List<Long>> values = new ArrayList<List<Long>>();
		private final Map<List<Long>, Integer> stateOf = new HashMap<List<Long>, Integer>();
		/** for each state before merging, the state after each letter, in the order of the letters */
		private final List<int[]> after = new ArrayList<int[]>();
		/** the column of each letter in {@link #after} */
		private final Map<Long, Integer> letterIndex = new HashMap<Long, Integer>();
		/** the merged state of each state */
		private int[] block;
		/** for each merged state, one of its states */
		private final List<Integer> member = new ArrayList<Integer>();
		/** the merged states that are possible after each number of instances, in order */
		private final List<List<Integer>> possible = new ArrayList<List<Integer>>();
		/** for each instance, what its letters do */
		private final List<Step> steps = new ArrayList<Step>();

		Automaton(LpdTree.Body script, List<Instance> instances) throws NoChain {
			this.script = script;
			this.instances = instances;
			for (int i = 0; i < guards.size(); i++) {
				if (guards.get(i).kind == Kind.ALL) {
					allGuards |= 1L << i;
				}
			}
			List<Integer> matter = new ArrayList<Integer>();
			for (Map.Entry<Integer, Integer> cap : caps.entrySet()) {
				if (cap.getValue() > 1) {
					matter.add(cap.getKey());
				}
			}
			counters = new int[matter.size()];
			for (int i = 0; i < counters.length; i++) {
				counters[i] = matter.get(i);
			}
			Set<Long> letters = new TreeSet<Long>();
			for (Instance instance : instances) {
				for (long letter : instance.letters) {
					letters.add(letter);
				}
			}
			for (long letter : letters) {
				letterIndex.put(letter, letterIndex.size());
			}
			explore(letters);
			merge();
			walk();
		}

		/** The guards' values and the counts after one more instance: any is true once it was, all is false once it was. */
		private List<Long> next(List<Long> before, long letter) {
			long bits = nextGuards(before.get(0), letter);
			List<Long> result = new ArrayList<Long>(before.size());
			result.add(bits);
			for (int i = 0; i < counters.length; i++) {
				// the count of a guard that is not true, or that cannot matter any more, is 0, so that no states differ by it alone
				long matches = before.get(i + 1) + (letter >> counters[i] & 1);
				result.add((bits >> counters[i] & 1) == 1 ? Math.min(matches, caps.get(counters[i])) : 0L);
			}
			return result;
		}

		/**
		 * Before the first instance no any is true and no all is false yet, but for the guards that read no instance: they have their value
		 * already, and one match if it is true.
		 */
		private List<Long> start() {
			long bits = 0;
			for (int i = 0; i < guards.size(); i++) {
				if (reads.get(i).variables == null ? reads.get(i).constant : guards.get(i).kind == Kind.ALL) {
					bits |= 1L << i;
				}
			}
			bits &= relevant(script, bits);
			List<Long> result = new ArrayList<Long>();
			result.add(bits);
			for (int counter : counters) {
				result.add(bits >> counter & 1);
			}
			return result;
		}

		private long nextGuards(long value, long letter) {
			long result = 0;
			for (int i = 0; i < guards.size(); i++) {
				boolean before = (value >> i & 1) == 1;
				boolean now = (letter >> i & 1) == 1;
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
			List<Long> start = start();
			values.add(start);
			stateOf.put(start, 0);
			for (int i = 0; i < values.size(); i++) {
				if ((long) values.size() * letters.size() > MAX_WORK) {
					throw new NoChain("TooMuchWork", letters.size(), values.size());
				}
				int[] row = new int[letters.size()];
				int column = 0;
				for (long letter : letters) {
					List<Long> next = next(values.get(i), letter);
					if (!stateOf.containsKey(next)) {
						stateOf.put(next, values.size());
						values.add(next);
						if (values.size() > MAX_STATES) {
							throw new NoChain("ManyCombinations", MAX_STATES);
						}
					}
					row[column++] = stateOf.get(next);
				}
				after.add(row);
			}
		}

		/** The distribution, as an index of {@link ChainBuilder#rows}, when the guards and the counts have these values. */
		private int decide(LpdTree.Body body, List<Long> values) {
			long value = values.get(0);
			while (true) {
				if (body instanceof LpdTree.Row) {
					return distribution(countedRows.get(body), values);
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

		private int distribution(CountedRow row, List<Long> values) {
			int index = 0;
			for (int i = 0, step = 1; i < row.cap.length; step *= row.size[i++]) {
				int guard = row.counted.get(i);
				for (int k = 0; k < counters.length; k++) {
					if (counters[k] == guard) {
						index += step * ((int) Math.min(values.get(k + 1), row.cap[i]) - 1);
					}
				}
			}
			return row.distribution[index];
		}

		/** Merges the states that no continuation tells apart (Moore's algorithm). */
		private void merge() {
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
					for (int next : after.get(i)) {
						signature.add(block[next]);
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
			return block[after.get(member.get(state))[letterIndex.get(letter)]];
		}

		/**
		 * Finds the merged states possible after each instance, and the kinds of letters of each instance. Instances that read the same
		 * letters in the same states share the work, and the walk stops as soon as the chain is too large.
		 */
		private void walk() throws NoChain {
			Map<List<Object>, Step> known = new HashMap<List<Object>, Step>();
			BigInteger cells = BigInteger.ZERO;
			possible.add(Collections.singletonList(block[0]));
			for (int i = 0; i < instances.size(); i++) {
				List<Integer> before = possible.get(i);
				Set<Long> letters = new TreeSet<Long>(asList(instances.get(i).letters));
				List<Object> key = Arrays.<Object>asList(before, letters);
				Step step = known.get(key);
				if (step == null) {
					step = new Step(before, letters);
					known.put(key, step);
				}
				steps.add(step);
				possible.add(step.after);
				cells = cells.add(cellsOf(i));
				if (cells.compareTo(MAX_CHAIN_CELLS) > 0) {
					throw new NoChain("TooLarge", MAX_CHAIN_CELLS, i + 1);
				}
			}
		}

		/** What the letters of an instance do in the states that are possible before it. */
		private final class Step {
			/** the different things the letters do, each as the first of the letters that do it */
			final List<Long> kinds = new ArrayList<Long>();
			/** for each letter, the index of its kind */
			final Map<Long, Integer> kindOf = new HashMap<Long, Integer>();
			/** the states that are possible after the instance, in order */
			final List<Integer> after;

			Step(List<Integer> before, Set<Long> letters) {
				Map<List<Integer>, Integer> different = new HashMap<List<Integer>, Integer>();
				Set<Integer> reached = new TreeSet<Integer>();
				for (long letter : letters) {
					List<Integer> effect = new ArrayList<Integer>(before.size());
					for (int state : before) {
						effect.add(step(state, letter));
					}
					if (!different.containsKey(effect)) {
						different.put(effect, kinds.size());
						kinds.add(letter);
						reached.addAll(effect);
					}
					kindOf.put(letter, different.get(effect));
				}
				after = new ArrayList<Integer>(reached);
			}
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
				sum = sum.add(cellsOf(i));
			}
			return sum;
		}

		/** The cells of an instance's chain node and, if it has one, of its own node. */
		private BigInteger cellsOf(int i) {
			BigInteger own = BigInteger.ZERO;
			int read = instances.get(i).letters.length;
			if (hasNode(i)) {
				own = product(steps.get(i).kinds.size(), read);
				read = steps.get(i).kinds.size();
			}
			return own.add(product(possible.get(i + 1).size(), possible.get(i).size()).multiply(BigInteger.valueOf(read)));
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
				for (Parent parent : instance.parents) {
					parents.add(parent.id);
				}
				List<Long> read = asList(instance.letters);
				if (hasNode(i)) {
					Node node = instanceNode(i, parents);
					nodes.add(node);
					parents = new ArrayList<String>(Collections.singletonList(node.id));
					read = steps.get(i).kinds;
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
				System.arraycopy(rows.get(decide(script, values.get(member.get(last.get(i))))), 0, table, i * size, size);
			}
			List<String> parents = instances.isEmpty() ? Collections.<String>emptyList()
					: Collections.singletonList("chain" + instances.size());
			nodes.add(new Node(Role.CHILD, "child", input.states, parents, table));
			return new CountingChain(nodes);
		}

		private Node instanceNode(int i, List<String> parents) {
			List<Long> letters = steps.get(i).kinds;
			List<String> names = new ArrayList<String>();
			for (long letter : letters) {
				String base = nameOf(instances.get(i), letter);
				String name = base;
				for (int k = 2; names.contains(name); k++) {
					name = base + "_" + k; // the same condition can be true in one arm only, if another arm does not read all its parents
				}
				names.add(name);
			}
			long[] columns = instances.get(i).letters;
			double[] table = new double[letters.size() * columns.length];
			for (int column = 0; column < columns.length; column++) {
				table[column * letters.size() + steps.get(i).kindOf.get(columns[column])] = 1;
			}
			return new Node(Role.INSTANCE, "instance" + (i + 1), names, parents, table);
		}

		/**
		 * What a letter says about an instance: {@code yes} or {@code no} if it is read for one condition only, else the numbers of the
		 * conditions that are true, from 1 in the order of the script: {@code true_1_3}, or {@code true_none}.
		 */
		private String nameOf(Instance instance, long letter) {
			Set<String> read = new LinkedHashSet<String>();
			Set<String> holds = new HashSet<String>();
			for (int i = 0; i < guards.size(); i++) {
				if ((instance.readBy >> i & 1) == 1) {
					String condition = guards.get(i).head.toString();
					read.add(condition);
					if ((letter >> i & 1) == 1) {
						holds.add(condition);
					}
				}
			}
			if (read.size() == 1) {
				return holds.isEmpty() ? "no" : "yes";
			}
			StringBuilder out = new StringBuilder("true");
			int number = 1;
			for (String condition : conditions.keySet()) {
				if (holds.contains(condition)) {
					out.append('_').append(number);
				}
				number++;
			}
			return holds.isEmpty() ? "true_none" : out.toString();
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
