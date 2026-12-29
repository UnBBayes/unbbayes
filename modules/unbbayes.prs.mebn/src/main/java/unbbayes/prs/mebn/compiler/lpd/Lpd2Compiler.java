package unbbayes.prs.mebn.compiler.lpd;

import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.BooleanSupplier;

import org.apache.commons.math3.special.Erf;

import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.numeric.BinEdges;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.NodeNumber;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.ResidentNodePointer;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Checker.Missing;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Model.Parent;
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
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Compare;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Comparison;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Entry;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Holds;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Let;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.ListLiteral;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.ParentCount;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Quantified;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Row;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Truth;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Value;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Tree.Variable;
import unbbayes.prs.mebn.compiler.lpd.LpdDiagnostic.Code;
import unbbayes.prs.mebn.compiler.lpd.LpdTableWarning.Kind;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.And;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Binary;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Body;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Condition;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Expression;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.NameValue;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Negate;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Node;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Not;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.NumberLiteral;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Or;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.exception.MEBNException;
import unbbayes.prs.mebn.exception.ScriptException;
import unbbayes.prs.mebn.ssbn.Combinations;
import unbbayes.prs.mebn.ssbn.LinkCase;
import unbbayes.prs.mebn.ssbn.NumberNetwork;
import unbbayes.prs.mebn.entity.NumberEntity;
import unbbayes.prs.mebn.ssbn.OVInstance;
import unbbayes.prs.mebn.ssbn.SSBNNode;
import unbbayes.prs.mebn.ssbn.exception.QueryCancelledException;

/**
 * Fills the table of a node in a network from an LPD 2 script (#2594), as {@code docs/design/lpd2.md} describes it.
 *
 * <p>The parents of the node are the same in every column of its table, and only their states change. So the script is first made
 * ground, once: each set becomes the list of its instances and each parent becomes its place among the node's parents. Then each column
 * only looks up states.</p>
 *
 * <p>A part that needs a parent which isn't in the network is an error only when a column gets there, so it becomes a part that raises
 * the error.</p>
 */
public final class Lpd2Compiler {

	/** One column of the table: a state for each parent. */
	private final class Column {
		/** its number, from 0 */
		int number;
		/** for each parent, which of its states; {@link #OPEN} while a distribution is written and the state doesn't matter yet */
		final int[] states = new int[parents.size()];
		/** the comparisons of numbers that were decided on the way to this place of the distribution */
		final Map<String, Boolean> decided = new HashMap<String, Boolean>();
		/** whether a comparison that isn't decided yet has to be, instead of becoming a part of the text */
		boolean deciding;
	}

	/** A number in one column: its value or, if it depends on a number that nobody observed, a formula for the core. */
	private static final class Formula {
		final double value;
		/** null if the value is known */
		final String text;

		private Formula(double value, String text) {
			this.value = value;
			this.text = text;
		}

		static Formula of(double value) {
			return new Formula(value, null);
		}

		static Formula of(String text) {
			return new Formula(Double.NaN, text);
		}

		boolean isKnown() {
			return text == null;
		}

		@Override
		public String toString() {
			return text != null ? text : value < 0 ? "(" + limit(value) + ")" : limit(value);
		}
	}

	private interface Num {
		double at(Column column);

		/** @return the same for a distribution that the core calculates */
		default Formula in(Column column) {
			return Formula.of(at(column));
		}

		/** Adds the parents, by their places, whose value it needs. */
		default void values(Set<Integer> out) {
			// most have none
		}
	}

	/** Gives a state or an entity. */
	private interface Name {
		String at(Column column);
	}

	private interface Test {
		boolean at(Column column);

		/** @return for a distribution that the core calculates: {@link #TRUE}, {@link #FALSE} or a condition on numbers that nobody observed */
		default String in(Column column) {
			return at(column) ? TRUE : FALSE;
		}
	}

	/** Puts the probability of each state of the node in an array. */
	private interface Distribution {
		void fill(Column column, double[] out);
	}

	/** A distribution that the core can calculate even if it depends on numbers that nobody observed. */
	private interface Written extends Distribution {
		String in(Column column);
	}

	private static final String TRUE = "true";
	private static final String FALSE = "false";
	/** no state yet */
	private static final int OPEN = -1;

	/** While a distribution is written, it depends on the state of a parent, or on a comparison of numbers. */
	private static final class Undecided extends RuntimeException {
		private static final long serialVersionUID = 1L;
		final int parent;
		final transient String comparison;

		Undecided(int parent, String comparison) {
			super(null, null, false, false);
			this.parent = parent;
			this.comparison = comparison;
		}
	}

	/** Leaves the evaluation; the message is for the user. */
	static final class Stop extends RuntimeException {
		private static final long serialVersionUID = 1L;
		/** whether a number is wrong here, which can be so because of a finding */
		final boolean calculated;

		Stop(String message) {
			this(message, false);
		}

		Stop(String message, boolean calculated) {
			super(message);
			this.calculated = calculated;
		}
	}

	/** What the names mean in one place: a String is the entity of a variable; a {@link Num} or a {@link Name} is a definition. */
	private static final class Scope {
		final Scope outer;
		final Map<String, Object> items = new HashMap<String, Object>();

		Scope(Scope outer) {
			this.outer = outer;
		}

		Object find(String name) {
			Object item = items.get(name);
			return item != null || outer == null ? item : outer.find(name);
		}
	}

	/** A parent in the network. */
	private static final class GroundParent {
		/** null for a node that isn't one of the model */
		final SSBNNode node;
		final ProbabilisticNode inNetwork;
		/** whether the script can't see it: another entity of an unknown link has it */
		boolean hidden;
		/** the place of the node that says in which range this number is, or -1 */
		int helper = -1;
		/** the ranges, if this is a number that the script only compares */
		BinEdges ranges;
		final String name;
		final ResidentNode resident;
		final String[] states;
		/** the ways in which the MFrag names its arguments; more than one if it is the parent through several input nodes */
		/** changes with the combination of unknown links */
		List<List<OVInstance>> namings;

		GroundParent(SSBNNode node, ProbabilisticNode inNetwork, String name, ResidentNode resident, String[] states,
				List<List<OVInstance>> namings) {
			this.node = node;
			this.inNetwork = inNetwork;
			this.name = name;
			this.resident = resident;
			this.states = states;
			this.namings = namings;
		}

		NodeNumber number() {
			return resident == null ? null : resident.getNumber();
		}

		/** @return the number that was observed, or null */
		Double observed() {
			return number() == null ? null : node.getValue() instanceof NumberEntity ? (Double) ((NumberEntity) node.getValue()).getValue() : null;
		}
	}

	/** how many columns are filled before the stop signal is asked again */
	private static final int COLUMNS_BETWEEN_CHECKS = 1024;

	/** a condition that no column fulfils, because one of its sets has nothing */
	private static final Test NEVER = column -> false;

	private final String source;
	private final Lpd2Checker.Result script;
	private final Lpd2Model model;
	private final SSBNNode node;
	private final String[] states;
	/** the entities of the model by their names, whatever the case: the engine takes st1 and ST1 as one entity (LiteralEntityInstance) */
	private final Map<String, String> spellings = new TreeMap<String, String>(String.CASE_INSENSITIVE_ORDER);
	private final Set<String> knownEntities = new HashSet<String>();
	private final List<GroundParent> parents = new ArrayList<GroundParent>();
	private final Set<LpdTableWarning> warnings = new LinkedHashSet<LpdTableWarning>();
	/** whether the node or a parent stands for a number */
	private boolean numeric;
	/** for each number that is compared with a constant, by its place, the edges that this needs */
	private final Map<Integer, Set<Double>> compared = new LinkedHashMap<Integer, Set<Double>>();
	/** the places of the numbers whose value is needed */
	private final Set<Integer> valued = new java.util.TreeSet<Integer>();
	/** the places of the observed numbers that were put in a formula or a comparison */
	private final Set<Integer> observed = new java.util.TreeSet<Integer>();
	/** how often a part of a distribution was written; no two writings have the same number */
	private int writings;

	private Lpd2Compiler(String source, Lpd2Checker.Result script, SSBNNode node) {
		this.source = source;
		this.script = script;
		this.node = node;
		this.model = Lpd2Model.of(node.getResident());
		for (ValueType type : model.entityTypes.values()) {
			for (String entity : type.values) {
				knownEntities.add(entity);
				spellings.putIfAbsent(entity, entity);
			}
		}
		this.combinations = node.getCombinations();
		this.states = names(node.getActualValues());
		this.numeric = node.getResident().getNumber() != null;
		for (SSBNNode parent : node.getParents()) {
			String name = LpdRename.inTables(parent.getResident().getName());
			boolean number = parent.getResident().getNumber() != null;
			parents.add(new GroundParent(parent, parent.getProbNode(), name, parent.getResident(),
					number ? new String[] { "" } : names(parent.getActualValues()), namings(parent, name)));
			numeric |= number;
		}
	}

	/**
	 * @param script the script, with its {@code lpd2} marker
	 * @param node   the node that has it
	 * @return what {@link Lpd2Checker} finds, with an error for each part of the language that can't be compiled yet
	 */
	public static Lpd2Checker.Result check(String script, ResidentNode node) {
		Lpd2Checker.Result found = Lpd2Checker.check(script, node);
		if (found.notBuilt.isEmpty()) {
			return found;
		}
		List<LpdDiagnostic> errors = new ArrayList<LpdDiagnostic>(found.getErrors());
		for (Map.Entry<Node, String> each : found.notBuilt.entrySet()) {
			int start = each.getKey().start;
			errors.add(LpdDiagnostic.at(script, Code.NOT_BUILT_YET, start, start + each.getValue().length(), "NotBuiltYet", each.getValue()));
		}
		return new Lpd2Checker.Result(found.getTree(), errors, found.getWarnings());
	}

	/**
	 * Fills the table of a node.
	 *
	 * @param source    the script
	 * @param script    what {@link #check} gave for it, without errors
	 * @param node      the node of the network, with its parents
	 * @param table     its table
	 * @param cancelled says whether to stop; null for never
	 * @return what the user should know about the table; empty if there is nothing
	 * @throws MEBNException           if the script gives no table in this network, with a message for the user
	 * @throws QueryCancelledException if it stopped
	 */
	public static List<LpdTableWarning> fill(String source, Lpd2Checker.Result script, SSBNNode node, PotentialTable table, BooleanSupplier cancelled)
			throws MEBNException {
		Lpd2Compiler compiler = new Lpd2Compiler(source, script, node);
		try {
			compiler.missingEntities();
			compiler.fill(table, cancelled);
		} catch (Stop e) {
			throw new ScriptException(e.getMessage());
		}
		return new ArrayList<LpdTableWarning>(compiler.warnings);
	}

	// ---- for Lpd2Numbers: a node that stands for a number, or has a parent that does

	/** for each combination of the unknown links (#4173): the places of the links among the parents, each with its state; one without links if all are known */
	private final List<Map<Integer, Integer>> links = new ArrayList<Map<Integer, Integer>>();
	/** whether the script is read for a combination that doesn't fit the conditions of the MFrag */
	private boolean defaultDistribution;
	/** which entities belong together in the sets now (#4192); null if all do */
	private Combinations combinations;
	/** what the node's distribution is for each combination */
	private final List<Written> forLinks = new ArrayList<Written>();

	static Lpd2Compiler forNumbers(String source, Lpd2Checker.Result script, SSBNNode node) throws MEBNException {
		Lpd2Compiler compiler = new Lpd2Compiler(source, script, node);
		compiler.numeric = true;
		compiler.missingEntities();
		compiler.make();
		return compiler;
	}

	private void make() throws MEBNException {
		if (node.getLinkCases() == null) {
			links.add(Collections.<Integer, Integer>emptyMap());
			forLinks.add(distribution());
		} else {
			MFrag mfrag = node.getResident().getMFrag();
			for (LinkCase each : node.getLinkCases()) {
				Map<Integer, Integer> states = new LinkedHashMap<Integer, Integer>();
				each.enter(mfrag);
				try {
					for (int i = 0; i < parents.size(); i++) {
						GroundParent parent = parents.get(i);
						parent.hidden = !each.getParents().contains(parent.node);
						if (!parent.hidden) {
							parent.namings = namings(parent.node, parent.name);
						}
						if (each.getLinks().containsKey(parent.node)) {
							states.put(i, Arrays.asList(statesOf(parent.inNetwork)).indexOf(each.getLinks().get(parent.node)));
						}
					}
					links.add(states);
					defaultDistribution = each.isUsingDefaultDistribution();
					combinations = each.getCombinations();
					forLinks.add(distribution());
				} catch (Stop e) {
					throw new Stop(NumberNetwork.text("InLinkCase", each, e.getMessage()), e.calculated);
				} finally {
					defaultDistribution = false;
					each.leave(mfrag);
				}
			}
			for (GroundParent parent : parents) {
				parent.hidden = false;
			}
		}
		for (int place : compared.keySet()) {
			if (!valued.contains(place)) {
				parents.get(place).ranges = BinEdges.of(parents.get(place).number().getType(), compared.get(place),
						Collections.<Double>emptyList(), Collections.<Double>emptyList());
			}
		}
	}

	private static String[] statesOf(ProbabilisticNode node) {
		String[] out = new String[node.getStatesSize()];
		for (int i = 0; i < out.length; i++) {
			out[i] = node.getStateAt(i);
		}
		return out;
	}

	private Written wholeDistribution() {
		return new Written() {
			private int chosen(Column column) {
				for (int i = 0; i < links.size(); i++) {
					boolean holds = true;
					for (Map.Entry<Integer, Integer> link : links.get(i).entrySet()) {
						if (holds) {
							stateOf(link.getKey(), column); // it must be decided
							holds = column.states[link.getKey()] == link.getValue();
						}
					}
					if (holds) {
						return i;
					}
				}
				throw new IllegalStateException(node + " has no distribution for " + Arrays.toString(column.states));
			}

			/** The reason holds for one combination of the links only. */
			private Stop inCase(int chosen, Stop e) {
				return node.getLinkCases() == null ? e : new Stop(NumberNetwork.text("InLinkCase", node.getLinkCases().get(chosen), e.getMessage()), e.calculated);
			}

			@Override
			public void fill(Column column, double[] out) {
				int chosen = chosen(column);
				try {
					forLinks.get(chosen).fill(column, out);
				} catch (Stop e) {
					throw inCase(chosen, e);
				}
			}

			@Override
			public String in(Column column) {
				int chosen = chosen(column);
				try {
					return write(forLinks.get(chosen), column);
				} catch (Stop e) {
					throw inCase(chosen, e);
				}
			}
		};
	}

	/** @return the numbers that nobody observed and whose value the script needs */
	List<SSBNNode> getValued() {
		return nodes(valued);
	}

	/** @return the numbers that were observed and that the script uses */
	List<SSBNNode> getObserved() {
		return nodes(observed);
	}

	private List<SSBNNode> nodes(Set<Integer> places) {
		List<SSBNNode> out = new ArrayList<SSBNNode>();
		for (int place : places) {
			out.add(parents.get(place).node);
		}
		return out;
	}

	/** @return for each number that is only compared, and not always with the same result, the ranges that make a difference */
	Map<SSBNNode, BinEdges> getRanges() {
		Map<SSBNNode, BinEdges> out = new LinkedHashMap<SSBNNode, BinEdges>();
		for (GroundParent parent : parents) {
			if (parent.ranges != null && parent.ranges.getBinCount() > 1) {
				out.put(parent.node, parent.ranges);
			}
		}
		return out;
	}

	/** @param helper a node with one state for each range of {@link #getRanges()}, which is a parent of this node in the network */
	void setHelper(SSBNNode number, ProbabilisticNode helper) {
		for (int i = 0; i < parents.size(); i++) {
			if (parents.get(i).node == number) {
				parents.get(i).helper = parents.size();
				parents.add(new GroundParent(null, helper, "", null, statesOf(helper), Collections.<List<OVInstance>>emptyList()));
				parents.get(parents.size() - 1).hidden = true;
				return;
			}
		}
		throw new IllegalArgumentException(number + " isn't a parent");
	}

	/** @return the script as a distribution of the core */
	String write() {
		writings = 0;
		return write(wholeDistribution(), open());
	}

	/** Fills the table; not for a node that needs the value of a number. */
	void fillWithHelpers(PotentialTable table, BooleanSupplier cancelled) {
		int[] order = new int[table.getVariablesSize() - 1];
		for (int i = 0; i < order.length; i++) {
			order[i] = -1;
			for (int j = 0; j < parents.size(); j++) {
				if (parents.get(j).inNetwork == table.getVariableAt(i + 1)) {
					order[i] = j;
				}
			}
		}
		fill(table, wholeDistribution(), order, cancelled);
	}

	List<LpdTableWarning> getWarnings() {
		return new ArrayList<LpdTableWarning>(warnings);
	}

	// ---- the network

	private String[] names(Collection<Entity> values) {
		List<String> out = new ArrayList<String>();
		for (Entity value : values) {
			out.add(value instanceof ObjectEntityInstance ? spelled(value.getName()) : value.getName());
		}
		return out.toArray(new String[0]);
	}

	private List<List<OVInstance>> namings(SSBNNode parent, String name) {
		MFrag mfrag = node.getResident().getMFrag();
		Set<List<OVInstance>> all = new LinkedHashSet<List<OVInstance>>(parent.getAllArgumentsForMFrag(mfrag));
		if (parent.getArgumentsForMFrag(mfrag) != null) {
			all.add(parent.getArgumentsForMFrag(mfrag));
		}
		if (all.isEmpty()) {
			all.add(parent.getArgumentsAsList());
		}
		// a node of the same MFrag also has the names of its own arguments, which are not always those that it has as a parent
		List<List<OVInstance>> declared = new ArrayList<List<OVInstance>>();
		for (List<OVInstance> naming : all) {
			for (Parent each : model.parents) {
				if (each.name.equals(name) && each.arguments.equals(variablesOf(naming)) && !declared.contains(naming)) {
					declared.add(naming);
				}
			}
		}
		return declared.isEmpty() ? new ArrayList<List<OVInstance>>(all) : declared;
	}

	private static List<String> variablesOf(List<OVInstance> arguments) {
		List<String> out = new ArrayList<String>();
		for (OVInstance argument : arguments) {
			out.add(argument.getOv().getName());
		}
		return out;
	}

	private String entity(OVInstance argument) {
		return spelled(argument.getEntity().getInstanceName());
	}

	/** @return the entity's name as the model has it; a knowledge base may have it in another case */
	private String spelled(String entity) {
		return knownEntities.contains(entity) ? entity : spellings.getOrDefault(entity, entity);
	}

	/** @return the node with its entities, as in {@code Danger(ST1, T0)} */
	private String label() {
		List<String> entities = new ArrayList<String>();
		for (OVInstance argument : node.getArguments()) {
			entities.add(entity(argument));
		}
		return model.name + "(" + String.join(", ", entities) + ")";
	}

	/** Warns of the entities that a condition names and the model doesn't have; one that a row names stops the question. */
	private void missingEntities() {
		for (Missing each : script.missing) {
			if (each.comparedWith == null) {
				throw new Stop(message("StoppedByEntity", model.name, line(each.at), each.entity, each.type));
			}
		}
		Set<String> inQuestion = script.missing.isEmpty() ? Collections.<String>emptySet() : entitiesOfTheNetwork();
		for (Missing each : script.missing) {
			if (!inQuestion.contains(each.entity)) {
				warn(Kind.BuiltWithoutEntity, Collections.<String>emptySet(), each.at, each.entity, each.type, text(each.comparedWith));
			}
		}
	}

	/** @return the entities of the arguments of all nodes that are connected with this one; those of the question are among them */
	private Set<String> entitiesOfTheNetwork() {
		Set<String> out = new HashSet<String>();
		Set<SSBNNode> seen = Collections.newSetFromMap(new IdentityHashMap<SSBNNode, Boolean>());
		List<SSBNNode> open = new ArrayList<SSBNNode>(Collections.singleton(node));
		while (!open.isEmpty()) {
			SSBNNode next = open.remove(open.size() - 1);
			if (seen.add(next)) {
				for (OVInstance argument : next.getArguments()) {
					out.add(entity(argument));
				}
				open.addAll(next.getParents());
				open.addAll(next.getChildren());
			}
		}
		return out;
	}

	// ---- messages

	private static String message(String key, String... arguments) {
		return MessageFormat.format(LpdDiagnostic.text(key), (Object[]) arguments);
	}

	private void warn(Kind kind, Collection<String> entities, Node at, String... texts) {
		List<String> place = new ArrayList<String>(Arrays.asList(texts));
		place.add(0, line(at));
		warnings.add(new LpdTableWarning(kind, model.name, label(), entities, place.toArray(new String[0])));
	}

	private String line(Node at) {
		int line = 1;
		for (int i = 0; i < at.start; i++) {
			line += source.charAt(i) == '\n' ? 1 : 0;
		}
		return String.valueOf(line);
	}

	private String text(Node at) {
		return source.substring(at.start, at.end);
	}

	/** @return the error that a number of the script gives in this network */
	private Stop wrong(Node at, String key, String... arguments) {
		return new Stop(LpdDiagnostic.inTable(label(), LpdDiagnostic.at(source, Code.OUT_OF_RANGE, at.start, at.end, key, arguments).getMessage()), true);
	}

	// ---- the table

	private void fill(PotentialTable table, BooleanSupplier cancelled) {
		int[] order = new int[parents.size()];
		for (int i = 0; i < order.length; i++) {
			order[i] = i;
		}
		fill(table, distribution(), order, cancelled);
	}

	/** @param order the places of the parents in the order of the table; the others have no influence */
	private void fill(PotentialTable table, Distribution distribution, int[] order, BooleanSupplier cancelled) {
		int size = node.getProbNode().getStatesSize();
		double[] values = new double[states.length];
		Column column = new Column();
		for (int start = 0; start < table.tableSize(); start += size) {
			if (cancelled != null && column.number % COLUMNS_BETWEEN_CHECKS == 0 && cancelled.getAsBoolean()) {
				throw new QueryCancelledException();
			}
			Arrays.fill(values, 0);
			distribution.fill(column, values);
			for (int i = 0; i < size && i < values.length; i++) {
				table.setValue(start + i, (float) values[i]);
			}
			column.number++;
			for (int i = 0; i < order.length && ++column.states[order[i]] == parents.get(order[i]).states.length; i++) {
				column.states[order[i]] = 0; // the first parent changes fastest
			}
		}
	}

	/** @return the script made ground, with the parents that it can see now */
	private Written distribution() {
		Scope scope = new Scope(null);
		List<OrdinaryVariable> own = node.getResident().getOrdinaryVariableList();
		List<OVInstance> arguments = node.getArgumentsAsList();
		for (int i = 0; i < own.size() && i < arguments.size(); i++) {
			scope.items.put(own.get(i).getName(), entity(arguments.get(i))); // by place: as a parent, the node has other names for them
		}
		Block body = script.getScript().body;
		Distribution otherwise = block(body, scope, true);
		List<Integer> contexts = contextParents();
		Distribution main = defaultDistribution || node.isUsingDefaultCPT() || contexts == null ? otherwise : block(body, scope, false);
		return new Written() {
			private Distribution chosen(Column column) {
				boolean holds = true;
				for (int i = 0; contexts != null && main != otherwise && i < contexts.size(); i++) {
					holds &= "true".equals(stateOf(contexts.get(i), column));
				}
				return holds ? main : otherwise;
			}

			@Override
			public void fill(Column column, double[] out) {
				chosen(column).fill(column, out);
			}

			@Override
			public String in(Column column) {
				return write(chosen(column), column);
			}
		};
	}

	private String stateOf(int parent, Column column) {
		if (column.states[parent] == OPEN) {
			throw new Undecided(parent, null);
		}
		return parents.get(parent).states[column.states[parent]];
	}

	/**
	 * A context node that is uncertain is a parent of the node: where it isn't true, the node has its default distribution.
	 *
	 * @return the places of these parents; null if one isn't in the network, and then the default distribution is always used
	 */
	private List<Integer> contextParents() {
		List<Integer> out = new ArrayList<Integer>();
		if (node.getPredicateContextNodeParents() == null) {
			return out;
		}
		for (ResidentNodePointer context : node.getPredicateContextNodeParents()) {
			List<String> variables = new ArrayList<String>();
			for (OrdinaryVariable variable : context.getOrdinaryVariableList()) {
				variables.add(variable.getName());
			}
			List<Integer> named = new ArrayList<Integer>();
			List<Integer> others = new ArrayList<Integer>();
			for (int i = 0; i < parents.size(); i++) {
				if (parents.get(i).resident == context.getResidentNode() && !parents.get(i).hidden) {
					boolean same = false;
					for (List<OVInstance> naming : parents.get(i).namings) {
						same |= variablesOf(naming).equals(variables);
					}
					(same ? named : others).add(i);
				}
			}
			if (named.isEmpty() && others.isEmpty()) {
				return null;
			}
			out.addAll(named.isEmpty() ? others : named);
		}
		return out;
	}

	// ---- distributions

	/** @param last whether only the last {@code else} is wanted, which is the node's default distribution */
	private Distribution block(Block block, Scope outer, boolean last) {
		Scope scope = new Scope(outer);
		for (Let let : block.lets) {
			scope.items.put(let.name, once(expression(let.value, scope)));
		}
		Body body = block.distribution;
		if (body instanceof Row) {
			return row((Row) body, scope);
		}
		if (body instanceof Bins) {
			return bins((Bins) body, scope);
		}
		if (body instanceof Value && !(((Value) body).expression instanceof NameValue)) {
			return family((Application) ((Value) body).expression, scope);
		}
		if (body instanceof Value) {
			int state = state(body, ((NameValue) ((Value) body).expression).name);
			return (column, out) -> out[state] = 1;
		}
		Case cases = (Case) body;
		if (last) {
			return block(cases.otherwise, scope, true);
		}
		Test[] guards = new Test[cases.arms.size()];
		Distribution[] bodies = new Distribution[guards.length];
		for (int i = 0; i < guards.length; i++) {
			Arm arm = cases.arms.get(i);
			guards[i] = guard(arm.guard, scope);
			bodies[i] = block(arm.body, scope, false);
		}
		Distribution otherwise = block(cases.otherwise, scope, false);
		return new Written() {
			@Override
			public void fill(Column column, double[] out) {
				for (int i = 0; i < guards.length; i++) {
					if (guards[i].at(column)) {
						bodies[i].fill(column, out);
						return;
					}
				}
				otherwise.fill(column, out);
			}

			@Override
			public String in(Column column) {
				String[] when = new String[guards.length];
				int certain = guards.length; // the first arm that holds for sure
				for (int i = 0; i < certain; i++) { // all of them first: writing a body changes the number of the column
					try {
						when[i] = guards[i].in(column);
					} catch (Stop stop) {
						throw decideOr(stop, column, i);
					}
					if (when[i].equals(TRUE)) {
						certain = i;
					}
				}
				StringBuilder arms = new StringBuilder();
				Set<String> different = new HashSet<String>();
				for (int i = 0; i < certain; i++) {
					if (!when[i].equals(FALSE)) {
						String text = body(bodies[i], column, i + 1);
						different.add(text);
						arms.append(when[i]).append(" -> ").append(text).append("; ");
					}
				}
				String text = body(certain < guards.length ? bodies[certain] : otherwise, column, certain);
				different.add(text);
				return arms(arms, different, text);
			}

			private String body(Distribution body, Column column, int asked) {
				try {
					return write(body, column);
				} catch (Stop stop) {
					throw decideOr(stop, column, asked);
				}
			}

			/**
			 * A body can stop for a case that its condition rules out, such as an average over a set that "any" has found something in (#4180). So the
			 * comparisons in the conditions up to there are decided first, one by one, and the body is written again for each case that is left.
			 *
			 * @param asked how many conditions lead to the place
			 * @return the stop, if all of them are decided already
			 */
			private Stop decideOr(Stop stop, Column column, int asked) {
				column.number = ++writings;
				column.deciding = true;
				try {
					for (int i = 0; i < asked; i++) {
						guards[i].in(column);
					}
				} finally {
					column.deciding = false;
				}
				return stop;
			}
		};
	}

	private static String arms(StringBuilder arms, Set<String> different, String last) {
		return different.size() == 1 ? last : "case { " + arms + "else -> " + last + " }";
	}

	/** @return which state of the node it is; the checker knows all but an entity that the network has no state for */
	private int state(Node at, String name) {
		int state = Arrays.asList(states).indexOf(name);
		if (state < 0) {
			throw new Stop(message("StoppedByEntity", model.name, line(at), name, String.valueOf(model.type.entity)));
		}
		return state;
	}

	private Distribution row(Row row, Scope scope) {
		List<Entry> entries = new ArrayList<Entry>();
		for (Entry entry : row.entries) {
			if (!entry.isRest()) {
				entries.add(entry);
			}
		}
		int count = entries.size();
		boolean hasRest = count < row.entries.size();
		int[] places = new int[count];
		Num[] values = new Num[count];
		List<Integer> left = new ArrayList<Integer>();
		for (int i = 0; i < states.length; i++) {
			left.add(i);
		}
		for (int i = 0; i < count; i++) {
			places[i] = state(entries.get(i), entries.get(i).state);
			values[i] = (Num) expression(entries.get(i).value, scope);
			left.remove(Integer.valueOf(places[i]));
		}
		for (Num value : values) {
			value.values(valued);
		}
		Filler known = (numbers, out) -> {
			double sum = 0;
			for (int i = 0; i < count; i++) {
				double value = numbers[i];
				Expression at = entries.get(i).value;
				if (!(value >= 0) || !row.normalized && value > 1 + Lpd2Checker.TOLERANCE) {
					throw wrong(at, row.normalized ? "Negative" : "NotAProbability", Lpd2Checker.number(value));
				}
				out[places[i]] = value;
				sum += value;
			}
			boolean rest = hasRest && !left.isEmpty();
			if (row.normalized && sum == 0 && !rest) {
				throw wrong(row, "NothingToNormalize");
			}
			if (!row.normalized && sum > 1 + Lpd2Checker.TOLERANCE) {
				throw wrong(row, "WrongSum", Lpd2Checker.number(sum));
			}
			if (!row.normalized && !rest && sum < 1 - Lpd2Checker.TOLERANCE) {
				throw wrong(row, "SumTooSmall", Lpd2Checker.number(sum));
			}
			if (rest && sum < 1) {
				for (int place : left) {
					out[place] = (1 - sum) / left.size();
				}
				sum = 1;
			}
			for (int i = 0; row.normalized && i < out.length; i++) {
				out[i] /= sum;
			}
		};
		return new Categorical(known, values) {
			@Override
			String unknown(Column column, Formula[] formulas) {
				String[] cells = new String[states.length];
				Arrays.fill(cells, "0");
				String sum = sum(Arrays.asList(formulas));
				for (int i = 0; i < count; i++) {
					cells[places[i]] = row.normalized ? formulas[i] + " / " + sum : formulas[i].toString();
				}
				for (int place : left) {
					cells[place] = hasRest ? "(1 - " + sum + ") / " + left.size() : "0";
				}
				return "categorical([" + String.join(", ", cells) + "])";
			}
		};
	}

	/** Makes the probabilities of the states from the values of the formulas. */
	private interface Filler {
		void fill(double[] numbers, double[] out);
	}

	/** Probabilities for the states of the node, each with a formula of its own. */
	private abstract class Categorical implements Written {
		private final Filler known;
		private final Num[] values;

		Categorical(Filler known, Num[] values) {
			this.known = known;
			this.values = values;
		}

		/** @return the distribution, if the value of some formula isn't known */
		abstract String unknown(Column column, Formula[] formulas);

		@Override
		public final void fill(Column column, double[] out) {
			known.fill(numbers(values, column), out);
		}

		@Override
		public final String in(Column column) {
			Formula[] formulas = new Formula[values.length];
			boolean all = true;
			for (int i = 0; i < values.length; i++) {
				formulas[i] = values[i].in(column);
				all &= formulas[i].isKnown();
			}
			if (!all) {
				return unknown(column, formulas);
			}
			double[] out = new double[states.length];
			known.fill(numbers(formulas), out);
			return categorical(out);
		}
	}

	private static double[] numbers(Num[] values, Column column) {
		double[] out = new double[values.length];
		for (int i = 0; i < out.length; i++) {
			out[i] = values[i].at(column);
		}
		return out;
	}

	private static double[] numbers(Formula[] values) {
		double[] out = new double[values.length];
		for (int i = 0; i < out.length; i++) {
			out[i] = values[i].value;
		}
		return out;
	}

	private static String categorical(double[] out) {
		List<String> cells = new ArrayList<String>();
		for (double each : out) {
			cells.add(limit(each));
		}
		return "categorical([" + String.join(", ", cells) + "])";
	}

	/** @return the sum as one term; what is known is added up first */
	private static String sum(List<Formula> formulas) {
		double known = 0;
		List<String> terms = new ArrayList<String>();
		for (Formula each : formulas) {
			if (each.isKnown()) {
				known += each.value;
			} else {
				terms.add(each.text);
			}
		}
		if (known != 0 || terms.isEmpty()) {
			terms.add(Formula.of(known).toString());
		}
		return terms.size() == 1 ? terms.get(0) : "(" + String.join(" + ", terms) + ")";
	}

	// ---- distributions with a name, and bins

	/** @return the arguments by their names, whether they are written with them or not */
	private static Map<String, Expression> arguments(Application family) {
		Map<String, Expression> out = new HashMap<String, Expression>();
		List<String> names = Lpd2Checker.FAMILIES.get(family.name);
		for (int i = 0; i < family.args.size(); i++) {
			Argument argument = family.args.get(i);
			out.put(argument.name != null ? argument.name : names.get(i), argument.value);
		}
		return out;
	}

	private Num needed(Expression e, Scope scope) {
		Num value = (Num) expression(e, scope);
		value.values(valued);
		return value;
	}

	private Distribution family(Application family, Scope scope) {
		Map<String, Expression> arguments = arguments(family);
		if (family.name.equals("bernoulli")) {
			Expression at = arguments.get("p");
			int yes = Arrays.asList(states).indexOf("true");
			Num p = needed(at, scope);
			return new Categorical((numbers, out) -> {
				out[yes] = probability(at, numbers[0]);
				out[1 - yes] = 1 - out[yes];
			}, new Num[] { p }) {
				@Override
				String unknown(Column column, Formula[] formulas) {
					String no = "1 - " + formulas[0];
					return "categorical([" + (yes == 0 ? formulas[0] + ", " + no : no + ", " + formulas[0]) + "])";
				}
			};
		}
		if (family.name.equals("categorical")) {
			Expression p = arguments.get("p");
			boolean softmax = p instanceof Application;
			List<Expression> items = ((ListLiteral) (softmax ? ((Application) p).args.get(0).value : p)).items;
			Num[] values = new Num[items.size()];
			for (int i = 0; i < values.length; i++) {
				values[i] = needed(items.get(i), scope);
			}
			return new Categorical((numbers, out) -> {
				double sum = 0;
				double most = Double.NEGATIVE_INFINITY;
				for (int i = 0; i < values.length; i++) {
					out[i] = softmax ? numbers[i] : probability(items.get(i), numbers[i]);
					most = Math.max(most, out[i]);
					sum += out[i];
				}
				if (!softmax && Math.abs(sum - 1) > Lpd2Checker.TOLERANCE) {
					throw wrong(p, "WrongSum", Lpd2Checker.number(sum));
				}
				sum = 0;
				for (int i = 0; softmax && i < out.length; i++) {
					out[i] = Math.exp(out[i] - most);
					sum += out[i];
				}
				for (int i = 0; softmax && i < out.length; i++) {
					out[i] /= sum;
				}
			}, values) {
				@Override
				String unknown(Column column, Formula[] formulas) {
					String list = Arrays.toString(formulas);
					return "categorical(" + (softmax ? "softmax(" + list + ")" : list) + ")";
				}
			};
		}
		return numeric(family, scope);
	}

	private double probability(Expression at, double value) {
		if (!(value >= 0 && value <= 1 + Lpd2Checker.TOLERANCE)) {
			throw wrong(at, "NotAProbability", Lpd2Checker.number(value));
		}
		return value;
	}

	/** A distribution over numbers has no table here: only the core calculates it. */
	private abstract static class Numeric implements Written {
		@Override
		public final void fill(Column column, double[] out) {
			throw new IllegalStateException("a number has no table before its steps are known");
		}
	}

	private Written numeric(Application family, Scope scope) {
		Map<String, Expression> arguments = arguments(family);
		if (family.name.equals("normal")) {
			Num mean = needed(arguments.get("mean"), scope);
			Num sd = needed(arguments.get("sd"), scope);
			return new Numeric() {
				@Override
				public String in(Column column) {
					Formula deviation = sd.in(column);
					if (deviation.isKnown() && !(deviation.value > 0)) {
						throw wrong(arguments.get("sd"), "NotPositive", text(arguments.get("sd")));
					}
					return "normal(" + mean.in(column) + ", " + deviation + ")";
				}
			};
		}
		Written inner = arguments.containsKey("d") ? numeric((Application) arguments.get("d"), scope) : null;
		Num low = limit(arguments.get("low"), inner != null, scope);
		Num high = limit(arguments.get("high"), inner != null, scope);
		return new Numeric() {
			@Override
			public String in(Column column) {
				Formula from = low.in(column);
				Formula to = high.in(column);
				if (from.isKnown() && to.isKnown() && !(from.value < to.value)) {
					throw wrong(family, "WrongLimits", limit(from.value), limit(to.value));
				}
				String ends = (from.isKnown() ? limit(from.value) : from.text) + ", " + (to.isKnown() ? limit(to.value) : to.text) + ")";
				return inner == null ? "uniform(" + ends : "truncate(" + inner.in(column) + ", " + ends;
			}
		};
	}

	private Num limit(Expression e, boolean canBeOpen, Scope scope) {
		if (canBeOpen && Lpd2Checker.isOpen(e) && scope.find("inf") == null) {
			return column -> e instanceof Negate ? Double.NEGATIVE_INFINITY : Double.POSITIVE_INFINITY;
		}
		return needed(e, scope);
	}

	/** @return a number as the core reads it */
	static String limit(double value) {
		return Double.isInfinite(value) ? value < 0 ? "-inf" : "inf" : value == Math.rint(value) && Math.abs(value) < 1e15
				? Long.toString((long) value) : Double.toString(value);
	}

	private Written bins(Bins bins, Scope scope) {
		Num[] values = new Num[bins.bins.size()];
		for (int i = 0; i < values.length; i++) {
			values[i] = needed(bins.bins.get(i).probability, scope);
		}
		return new Numeric() {
			@Override
			public String in(Column column) {
				List<String> out = new ArrayList<String>();
				double sum = 0;
				for (int i = 0; i < values.length; i++) {
					Bin bin = bins.bins.get(i);
					Formula p = values[i].in(column);
					sum += p.isKnown() ? probability(bin.probability, p.value) : Double.NaN;
					out.add(bin.low + ".." + bin.high + ": " + p);
				}
				if (Math.abs(sum - 1) > Lpd2Checker.TOLERANCE) { // not if one isn't known
					throw wrong(bins, "WrongSum", Lpd2Checker.number(sum));
				}
				return "bins { " + String.join(", ", out) + " }";
			}
		};
	}

	// ---- a distribution as the core reads it

	/** a question with more parts than this can't have tables that fit, but it would take minutes to find out */
	private static final int MOST_WRITINGS = 1 << 20;

	/**
	 * Writes a distribution. Where it depends on the state of a parent, or a part of it on a comparison that has to be decided first, it becomes a
	 * {@code case}. So only the parents that count get one.
	 */
	private String write(Distribution distribution, Column column) {
		column.number = ++writings; // what a let has worked out belongs to one writing
		if (writings > MOST_WRITINGS) {
			throw new Stop(message("DistributionTooLong", label(), String.valueOf(MOST_WRITINGS)));
		}
		try {
			if (distribution instanceof Written) {
				return ((Written) distribution).in(column);
			}
			double[] out = new double[states.length]; // one state
			distribution.fill(column, out);
			return categorical(out);
		} catch (Undecided open) {
			StringBuilder arms = new StringBuilder();
			Set<String> different = new HashSet<String>();
			String last = null;
			if (open.comparison != null) {
				String yes;
				try {
					column.decided.put(open.comparison, true);
					yes = write(distribution, column);
					column.decided.put(open.comparison, false);
					last = write(distribution, column);
				} finally {
					column.decided.remove(open.comparison);
				}
				different.addAll(Arrays.asList(yes, last));
				arms.append(open.comparison).append(" -> ").append(yes).append("; ");
			} else {
				GroundParent parent = parents.get(open.parent);
				try {
					for (int i = 0; i < parent.states.length; i++) {
						if (last != null) {
							arms.append(quoted(parent.inNetwork.getName())).append(" = ").append(quoted(parent.inNetwork.getStateAt(i - 1))).append(" -> ")
									.append(last).append("; ");
						}
						column.states[open.parent] = i;
						last = write(distribution, column);
						different.add(last);
					}
				} finally {
					column.states[open.parent] = OPEN;
				}
			}
			return arms(arms, different, last);
		}
	}

	private static String quoted(String name) {
		return "`" + name + "`";
	}

	private Column open() {
		Column column = new Column();
		Arrays.fill(column.states, OPEN);
		column.number = ++writings;
		return column;
	}

	/** @return the value of the expression if it is the same in every column, else null */
	private Double fixed(Num value) {
		try {
			Formula formula = value.in(open());
			return formula.isKnown() ? (Double) formula.value : null;
		} catch (Undecided | Stop e) {
			return null;
		}
	}

	/** @return whether a condition holds; only for one place of a distribution, where all that it depends on is decided */
	private static boolean decide(Test test, Column column) {
		String condition = test.in(column);
		if (condition.equals(TRUE) || condition.equals(FALSE)) {
			return condition.equals(TRUE);
		}
		Boolean known = column.decided.get(condition);
		if (known == null) {
			throw new Undecided(OPEN, condition);
		}
		return known;
	}

	// ---- expressions: each gives a Num or a Name

	/** @return the same expression, worked out once for each column */
	private static Object once(Object value) {
		int[] done = { -1 };
		if (value instanceof Num && !(value instanceof NumberParent) && !(value instanceof Extreme)) {
			double[] last = { 0 };
			return new Num() {
				@Override
				public double at(Column column) {
					if (done[0] != column.number) {
						last[0] = ((Num) value).at(column);
						done[0] = column.number;
					}
					return last[0];
				}

				@Override
				public Formula in(Column column) {
					return ((Num) value).in(column);
				}

				@Override
				public void values(Set<Integer> out) {
					((Num) value).values(out);
				}
			};
		}
		return value; // a state is only looked up
	}

	private Object expression(Expression e, Scope scope) {
		if (e instanceof NumberLiteral) {
			double number = Double.parseDouble(((NumberLiteral) e).text);
			return (Num) column -> number;
		}
		if (e instanceof NameValue) {
			String name = ((NameValue) e).name;
			Object item = script.literals.contains(e) ? name : scope.find(name);
			return item instanceof String ? (Name) column -> (String) item : item;
		}
		if (e instanceof ParentCount) {
			int count = 0;
			for (GroundParent parent : parents) {
				count += parent.hidden ? 0 : 1;
			}
			int all = count;
			return (Num) column -> all;
		}
		if (e instanceof Negate) {
			Num operand = (Num) expression(((Negate) e).operand, scope);
			return new Calculated(numbers -> -numbers[0], operand) {
				@Override
				String unknown(Formula[] formulas) {
					return "(-" + formulas[0] + ")";
				}
			};
		}
		if (e instanceof Binary) {
			return binary((Binary) e, (Num) expression(((Binary) e).left, scope), (Num) expression(((Binary) e).right, scope));
		}
		if (e instanceof Aggregated && ((Aggregated) e).kind != Aggregate.COUNT) {
			return aggregated((Aggregated) e, scope);
		}
		if (e instanceof Aggregated) {
			Test[] members = heads(e, ((Aggregated) e).set, scope, Aggregate.COUNT);
			return new Num() {
				@Override
				public double at(Column column) {
					int count = 0;
					for (Test member : members) {
						count += member.at(column) ? 1 : 0;
					}
					return count;
				}

				@Override
				public Formula in(Column column) {
					int count = 0;
					for (Test member : members) {
						count += decide(member, column) ? 1 : 0;
					}
					return Formula.of(count);
				}
			};
		}
		Application a = (Application) e;
		if (script.parents.containsKey(a)) {
			int parent = find(a, scope);
			if (parent >= 0 && parents.get(parent).number() != null) {
				return new NumberParent(parent);
			}
			if (parent >= 0) {
				return (Name) column -> stateOf(parent, column);
			}
			Stop stop = new Stop(message("StoppedByParent", label(), line(a), text(a)));
			if (script.parents.get(a).get(0).type.isNumber()) {
				return (Num) column -> {
					throw stop;
				};
			}
			return (Name) column -> {
				throw stop;
			};
		}
		Num[] arguments = new Num[a.args.size()];
		for (int i = 0; i < arguments.length; i++) {
			arguments[i] = (Num) expression(a.args.get(i).value, scope);
		}
		return new Calculated(numbers -> finite(a, function(a.name, numbers)), arguments) {
			@Override
			String unknown(Formula[] formulas) {
				String list = Arrays.toString(formulas);
				return a.name + "(" + list.substring(1, list.length() - 1) + ")";
			}
		};
	}

	private interface Known {
		double of(double[] numbers);
	}

	/** A formula. Where all its parts are known, so is its value. */
	private abstract static class Calculated implements Num {
		private final Known known;
		private final Num[] operands;

		Calculated(Known known, Num... operands) {
			this.known = known;
			this.operands = operands;
		}

		/** @return the formula, if the value of some operand isn't known */
		abstract String unknown(Formula[] formulas);

		@Override
		public final double at(Column column) {
			return known.of(numbers(operands, column));
		}

		@Override
		public final Formula in(Column column) {
			Formula[] formulas = new Formula[operands.length];
			boolean all = true;
			for (int i = 0; i < operands.length; i++) {
				formulas[i] = operands[i].in(column);
				all &= formulas[i].isKnown();
			}
			return all ? Formula.of(known.of(numbers(formulas))) : Formula.of(unknown(formulas));
		}

		@Override
		public final void values(Set<Integer> out) {
			for (Num operand : operands) {
				operand.values(out);
			}
		}
	}

	/** A parent that stands for a number. */
	private final class NumberParent implements Num {
		private final int place;

		NumberParent(int place) {
			this.place = place;
		}

		@Override
		public double at(Column column) {
			Formula formula = in(column);
			if (!formula.isKnown()) {
				throw new IllegalStateException(formula + " has no value here");
			}
			return formula.value;
		}

		@Override
		public Formula in(Column column) {
			Double value = parents.get(place).observed();
			if (value == null) {
				return Formula.of(quoted(parents.get(place).inNetwork.getName()));
			}
			observed.add(place);
			return Formula.of(value);
		}

		@Override
		public void values(Set<Integer> out) {
			if (parents.get(place).observed() == null) {
				out.add(place);
			}
		}
	}

	/** A sum or an average over a set. */
	private class Total implements Num {
		final Aggregated at;
		final Num[] members;
		/** for each member, whether it is in the set; null if that is certain */
		final Test[] where;

		Total(Aggregated at, Num[] members, Test[] where) {
			this.at = at;
			this.members = members;
			this.where = where;
		}

		@Override
		public double at(Column column) {
			List<Formula> values = new ArrayList<Formula>();
			for (int i = 0; i < members.length; i++) {
				if (where[i] == null || where[i].at(column)) {
					values.add(Formula.of(members[i].at(column)));
				}
			}
			return of(values).value;
		}

		@Override
		public Formula in(Column column) {
			List<Formula> values = new ArrayList<Formula>();
			for (int i = 0; i < members.length; i++) {
				if (where[i] == null || decide(where[i], column)) {
					values.add(members[i].in(column));
				}
			}
			return of(values);
		}

		private Formula of(List<Formula> values) {
			if (values.isEmpty() && at.kind != Aggregate.SUM) {
				throw new Stop(message("NothingInSet", label(), line(at), text(at)));
			}
			boolean all = true;
			for (Formula each : values) {
				all &= each.isKnown();
			}
			return all ? Formula.of(finite(at, known(values))) : Formula.of(unknown(values));
		}

		double known(List<Formula> values) {
			double sum = 0;
			for (Formula each : values) {
				sum += each.value;
			}
			return at.kind == Aggregate.MEAN ? sum / values.size() : sum;
		}

		String unknown(List<Formula> values) {
			return at.kind == Aggregate.MEAN ? "(" + sum(values) + " / " + values.size() + ")" : sum(values);
		}

		@Override
		public void values(Set<Integer> out) {
			for (Num member : members) {
				member.values(out);
			}
		}
	}

	/** The largest or the smallest of a set. */
	private final class Extreme extends Total {
		final boolean largest;

		Extreme(Aggregated at, Num[] members, Test[] where) {
			super(at, members, where);
			this.largest = at.kind == Aggregate.MAX;
		}

		/** @return whether it is certain which members the set has, and that there are some */
		boolean isCertain() {
			return members.length > 0 && Arrays.asList(where).stream().allMatch(each -> each == null);
		}

		/** @return whether each member is a parent with whole numbers */
		boolean isWhole() {
			return Arrays.asList(members).stream()
					.allMatch(each -> each instanceof NumberParent && parents.get(((NumberParent) each).place).number().getType().isWhole());
		}

		@Override
		double known(List<Formula> values) {
			double best = values.get(0).value;
			for (Formula each : values) {
				best = largest ? Math.max(best, each.value) : Math.min(best, each.value);
			}
			return best;
		}

		@Override
		String unknown(List<Formula> values) {
			Double best = null;
			List<String> terms = new ArrayList<String>();
			for (Formula each : values) {
				if (!each.isKnown()) {
					terms.add(each.text);
				} else {
					best = best == null ? (Double) each.value : (Double) (largest ? Math.max(best, each.value) : Math.min(best, each.value));
				}
			}
			if (best != null) {
				terms.add(Formula.of(best).toString());
			}
			return terms.size() == 1 ? terms.get(0) : (largest ? "max(" : "min(") + String.join(", ", terms) + ")";
		}
	}

	private Num aggregated(Aggregated e, Scope outer) {
		List<Scope> scopes = members(e, e.set, outer);
		Num[] heads = new Num[scopes.size()];
		Test[] where = new Test[heads.length];
		for (int i = 0; i < heads.length; i++) {
			heads[i] = (Num) expression((Expression) e.set.head, scopes.get(i));
			where[i] = e.set.where == null ? null : condition(e.set.where, scopes.get(i));
		}
		return e.kind == Aggregate.MIN || e.kind == Aggregate.MAX ? new Extreme(e, heads, where) : new Total(e, heads, where);
	}

	private Num binary(Binary e, Num left, Num right) {
		return new Calculated(numbers -> binary(e, numbers[0], numbers[1]), left, right) {
			@Override
			String unknown(Formula[] formulas) {
				return "(" + formulas[0] + " " + e.operator + " " + formulas[1] + ")";
			}
		};
	}

	private double binary(Binary e, double left, double right) {
		switch (e.operator) {
		case '+':
			return left + right;
		case '-':
			return left - right;
		case '*':
			return left * right;
		default:
			return finite(e, left / right);
		}
	}

	private static double function(String name, double[] arguments) {
		double x = arguments[0];
		switch (name) {
		case "min":
		case "max":
			for (int i = 1; i < arguments.length; i++) {
				double next = arguments[i];
				x = name.equals("min") ? Math.min(x, next) : Math.max(x, next);
			}
			return x;
		case "abs":
			return Math.abs(x);
		case "exp":
			return Math.exp(x);
		case "log":
			return Math.log(x);
		case "sqrt":
			return Math.sqrt(x);
		case "logistic":
			return 1 / (1 + Math.exp(-x));
		case "probit":
			return 0.5 * Erf.erfc(-x / Math.sqrt(2)); // the probability of a value below x in a standard normal
		default:
			throw new IllegalStateException(name); // the checker knows no others
		}
	}

	private double finite(Node at, double value) {
		if (Double.isNaN(value) || Double.isInfinite(value)) {
			throw wrong(at, "NoValueHere", text(at));
		}
		return value;
	}

	// ---- conditions

	/** A condition outside a set: it doesn't hold if a parent that it names isn't in the network, whatever the rest of it says. */
	private Test guard(Condition c, Scope scope) {
		List<Application> named = new ArrayList<Application>();
		parentsIn(c, named);
		boolean there = true;
		for (Application a : named) {
			if (find(a, scope) < 0) {
				warn(Kind.BuiltWithoutParent, Collections.<String>emptySet(), a, text(a));
				there = false;
			}
		}
		return there ? condition(c, scope) : column -> false;
	}

	private Test condition(Condition c, Scope scope) {
		if (c instanceof Or || c instanceof And) {
			boolean or = c instanceof Or;
			List<Condition> operands = or ? ((Or) c).operands : ((And) c).operands;
			Test[] tests = new Test[operands.size()];
			Set<LpdTableWarning> before = new HashSet<LpdTableWarning>(warnings);
			for (int i = 0; i < tests.length; i++) {
				tests[i] = condition(operands.get(i), scope);
			}
			if (!or && Arrays.asList(tests).contains(NEVER)) { // as in "any { x } and all { x : C }", which says what to do with nothing
				warnings.removeIf(each -> each.getKind() == Kind.AllOverNothing && !before.contains(each));
				return NEVER;
			}
			return new Joined(or, tests);
		}
		if (c instanceof Not) {
			Test operand = condition(((Not) c).operand, scope);
			return not(operand);
		}
		if (c instanceof Truth) {
			boolean value = ((Truth) c).value;
			return column -> value;
		}
		if (c instanceof Holds) {
			Name parent = (Name) expression(((Holds) c).parent, scope);
			return column -> "true".equals(parent.at(column));
		}
		if (c instanceof Quantified) {
			boolean any = ((Quantified) c).kind == Aggregate.ANY;
			Test[] members = heads(c, ((Quantified) c).set, scope, ((Quantified) c).kind);
			if (members.length == 0) {
				if (any) {
					return NEVER;
				}
				warn(Kind.AllOverNothing, Collections.<String>emptySet(), c, text(c));
			}
			return new Joined(any, members);
		}
		Compare compare = (Compare) c;
		Object left = expression(compare.left, scope);
		Object right = expression(compare.right, scope);
		if (left instanceof Num) {
			return numeric ? compare((Num) left, compare.op, (Num) right) : numbers((Num) left, compare.op, (Num) right);
		}
		boolean equal = compare.op == Comparison.EQUAL;
		return column -> ((Name) left).at(column).equals(((Name) right).at(column)) == equal;
	}

	/** Conditions joined by {@code or} or {@code and}. */
	private static final class Joined implements Test {
		private final boolean or;
		private final Test[] tests;

		Joined(boolean or, Test... tests) {
			this.or = or;
			this.tests = tests;
		}

		@Override
		public boolean at(Column column) {
			for (Test test : tests) {
				if (test.at(column) == or) {
					return or;
				}
			}
			return !or;
		}

		@Override
		public String in(Column column) {
			List<String> open = new ArrayList<String>();
			for (Test test : tests) {
				String text = test.in(column);
				if (text.equals(or ? TRUE : FALSE)) {
					return text;
				}
				if (!text.equals(or ? FALSE : TRUE) && !open.contains(text)) {
					open.add(text);
				}
			}
			return open.isEmpty() ? or ? FALSE : TRUE : open.size() == 1 ? open.get(0) : "(" + String.join(or ? " or " : " and ", open) + ")";
		}
	}

	private static Test not(Test operand) {
		return new Test() {
			@Override
			public boolean at(Column column) {
				return !operand.at(column);
			}

			@Override
			public String in(Column column) {
				String text = operand.in(column);
				return text.equals(TRUE) ? FALSE : text.equals(FALSE) ? TRUE : "(not (" + text + "))";
			}
		};
	}

	/**
	 * Compares numbers, where one can be a parent. A parent that is only compared with constants needs no more than the range that it is in; and
	 * the largest of a set is above a constant if any of its members is (rules 2 and 3 of the design note).
	 */
	private Test compare(Num left, Comparison op, Num right) {
		Double constant = fixed(right);
		if (constant == null && fixed(left) != null) {
			return compare(right, mirrored(op), left);
		}
		boolean equality = op == Comparison.EQUAL || op == Comparison.NOT_EQUAL;
		if (constant != null && left instanceof Extreme && equality && ((Extreme) left).isCertain() && ((Extreme) left).isWhole()) {
			boolean same = op == Comparison.EQUAL; // then the comparisons are those of the members, as for the other operators
			return new Joined(!same, compare(left, same ? Comparison.AT_LEAST : Comparison.GREATER, right),
					compare(left, same ? Comparison.AT_MOST : Comparison.LESS, right));
		}
		if (constant != null && left instanceof Extreme && !equality && ((Extreme) left).isCertain()) {
			Num[] members = ((Extreme) left).members;
			Test[] tests = new Test[members.length];
			for (int i = 0; i < tests.length; i++) {
				tests[i] = compare(members[i], op, right);
			}
			return new Joined(((Extreme) left).largest == (op == Comparison.GREATER || op == Comparison.AT_LEAST), tests);
		}
		if (constant != null && fixed(left) == null && left instanceof NumberParent) {
			int place = ((NumberParent) left).place;
			NumericType type = parents.get(place).number().getType();
			if (equality && !type.isWhole()) {
				boolean different = op == Comparison.NOT_EQUAL;
				return column -> different; // a real number is exactly equal to another one, such as an observed one, with probability 0
			}
			compared.computeIfAbsent(place, key -> new java.util.TreeSet<Double>())
					.addAll(BinEdges.thresholds(type, core(op), constant));
			return new Range(place, op, constant);
		}
		left.values(valued);
		right.values(valued);
		Test known = numbers(left, op, right);
		return new Test() {
			@Override
			public boolean at(Column column) {
				return known.at(column);
			}

			@Override
			public String in(Column column) {
				Formula a = left.in(column);
				Formula b = right.in(column);
				if (a.isKnown() && b.isKnown()) {
					return numbers(x -> a.value, op, x -> b.value).at(column) ? TRUE : FALSE;
				}
				Boolean opposite = column.decided.get(a + " " + opposite(op).symbol + " " + b);
				return opposite != null ? opposite ? FALSE : TRUE : decided(a + " " + op.symbol + " " + b, column);
			}
		};
	}

	private static String decided(String comparison, Column column) {
		Boolean known = column.decided.get(comparison);
		if (known == null && column.deciding) {
			throw new Undecided(OPEN, comparison);
		}
		return known == null ? comparison : known ? TRUE : FALSE;
	}

	private static Comparison opposite(Comparison op) {
		switch (op) {
		case LESS:
			return Comparison.AT_LEAST;
		case AT_MOST:
			return Comparison.GREATER;
		case GREATER:
			return Comparison.AT_MOST;
		case AT_LEAST:
			return Comparison.LESS;
		case EQUAL:
			return Comparison.NOT_EQUAL;
		default:
			return Comparison.EQUAL;
		}
	}

	private static unbbayes.prs.bn.numeric.Comparison core(Comparison op) {
		for (unbbayes.prs.bn.numeric.Comparison each : unbbayes.prs.bn.numeric.Comparison.values()) {
			if (each.toString().equals(op.symbol)) {
				return each;
			}
		}
		throw new IllegalStateException(op.symbol);
	}

	private static Comparison mirrored(Comparison op) {
		switch (op) {
		case LESS:
			return Comparison.GREATER;
		case AT_MOST:
			return Comparison.AT_LEAST;
		case GREATER:
			return Comparison.LESS;
		case AT_LEAST:
			return Comparison.AT_MOST;
		default:
			return op;
		}
	}

	/** the comparisons with constants, by their text */
	private final Map<String, Range> ranges = new HashMap<String, Range>();

	/** Whether a number that nobody observed is on one side of a constant. */
	private final class Range implements Test {
		private final int place;
		private final Comparison op;
		private final double constant;

		Range(int place, Comparison op, double constant) {
			this.place = place;
			this.op = op;
			this.constant = constant;
		}

		@Override
		public boolean at(Column column) {
			GroundParent parent = parents.get(place);
			int range = 0;
			if (parent.helper >= 0) {
				range = column.states[parent.helper];
				if (range == OPEN) {
					throw new Undecided(parent.helper, null);
				}
			}
			double low = parent.ranges.getEdge(range);
			double high = parent.ranges.getEdge(range + 1);
			if (parent.ranges.getType().isWhole()) {
				// all numbers from low to high - 1 give the same
				double inside = !Double.isInfinite(low) ? low : !Double.isInfinite(high) ? high - 1 : 0;
				return numbers(x -> inside, op, x -> constant).at(column);
			}
			return op == Comparison.GREATER || op == Comparison.AT_LEAST ? low >= constant : high <= constant;
		}

		@Override
		public String in(Column column) {
			GroundParent parent = parents.get(place);
			if (parent.ranges != null) {
				return at(column) ? TRUE : FALSE;
			}
			String comparison = quoted(parent.inNetwork.getName()) + " " + op.symbol + " " + Formula.of(constant);
			ranges.put(comparison, this);
			Boolean implied = implied(column);
			return implied == null ? decided(comparison, column) : implied ? TRUE : FALSE;
		}

		/** @return what the type and the comparisons that are decided already say about this one, such as "above 3" about "at most 2"; null for nothing */
		private Boolean implied(Column column) {
			NumericType type = parents.get(place).number().getType();
			double from = type.getLow(); // the number is at least this
			double to = type.isWhole() ? type.getHigh() + 1 : type.getHigh(); // and below this; for a real number, the limit itself has no probability
			Set<Double> not = new HashSet<Double>(); // only whole numbers are compared with "=" here
			for (Map.Entry<String, Boolean> each : column.decided.entrySet()) {
				Range other = ranges.get(each.getKey());
				if (other == null || other.place != place) {
					continue;
				}
				if (other.isEquality()) {
					if (each.getValue() == (other.op == Comparison.EQUAL)) {
						from = Math.max(from, other.constant);
						to = Math.min(to, other.constant + 1);
					} else {
						not.add(other.constant);
					}
				} else if (each.getValue() == other.isAbove()) {
					from = Math.max(from, other.limit());
				} else {
					to = Math.min(to, other.limit());
				}
			}
			while (from < to && not.contains(from)) {
				from++;
			}
			while (from < to && not.contains(to - 1)) {
				to--;
			}
			if (isEquality()) {
				if (not.contains(constant)) {
					return op != Comparison.EQUAL;
				}
				boolean same = from >= constant && to <= constant + 1;
				return same || from > constant || to <= constant ? (Boolean) (same == (op == Comparison.EQUAL)) : null;
			}
			return from >= limit() ? (Boolean) isAbove() : to <= limit() ? (Boolean) !isAbove() : null;
		}

		private boolean isEquality() {
			return op == Comparison.EQUAL || op == Comparison.NOT_EQUAL;
		}

		private boolean isAbove() {
			return op == Comparison.GREATER || op == Comparison.AT_LEAST;
		}

		/** @return the first number on the upper side */
		private double limit() {
			return !parents.get(place).number().getType().isWhole() ? constant
					: op == Comparison.GREATER || op == Comparison.AT_MOST ? Math.floor(constant) + 1 : Math.ceil(constant);
		}
	}

	private static Test numbers(Num left, Comparison op, Num right) {
		switch (op) {
		case EQUAL:
			return column -> left.at(column) == right.at(column);
		case NOT_EQUAL:
			return column -> left.at(column) != right.at(column);
		case LESS:
			return column -> left.at(column) < right.at(column);
		case AT_MOST:
			return column -> left.at(column) <= right.at(column);
		case GREATER:
			return column -> left.at(column) > right.at(column);
		default:
			return column -> left.at(column) >= right.at(column);
		}
	}

	// ---- parents and sets

	/** Finds the parents that a part of the script names, without those that are only named in a set inside it. */
	private void parentsIn(Node at, List<Application> out) {
		if (at instanceof Or || at instanceof And) {
			for (Condition operand : at instanceof Or ? ((Or) at).operands : ((And) at).operands) {
				parentsIn(operand, out);
			}
		} else if (at instanceof Not) {
			parentsIn(((Not) at).operand, out);
		} else if (at instanceof Compare) {
			parentsIn(((Compare) at).left, out);
			parentsIn(((Compare) at).right, out);
		} else if (at instanceof Holds) {
			parentsIn(((Holds) at).parent, out);
		} else if (at instanceof Negate) {
			parentsIn(((Negate) at).operand, out);
		} else if (at instanceof Binary) {
			parentsIn(((Binary) at).left, out);
			parentsIn(((Binary) at).right, out);
		} else if (at instanceof Application && script.parents.containsKey(at)) {
			out.add((Application) at);
		} else if (at instanceof Application) {
			for (Argument argument : ((Application) at).args) {
				parentsIn(argument.value, out);
			}
		}
	}

	/** @return the parent's place, or -1 if it isn't in the network */
	private int find(Application a, Scope scope) {
		List<Map<String, String>> found = new ArrayList<Map<String, String>>();
		return match(a, scope, Collections.<String>emptySet(), Collections.<String, String>emptyMap(), found);
	}

	/**
	 * Looks for the parents that a parent as written can be.
	 *
	 * @param free  the variables of the set around it, which may have no entity yet
	 * @param known the entities that they have so far
	 * @param found gets {@code known} with the entities of each parent found
	 * @return the place of the last one, or -1 if there is none
	 */
	private int match(Application a, Scope scope, Set<String> free, Map<String, String> known, Collection<Map<String, String>> found) {
		int place = -1;
		List<String> written = Lpd2Checker.namesOf(a);
		for (int i = 0; i < parents.size(); i++) {
			if (parents.get(i).hidden || !parents.get(i).name.equals(a.name)) {
				continue;
			}
			for (List<OVInstance> naming : parents.get(i).namings) {
				if (naming.size() != written.size() || !isOneOf(script.parents.get(a), a.name, variablesOf(naming))) {
					continue;
				}
				Map<String, String> entities = new LinkedHashMap<String, String>(known);
				boolean fits = true;
				for (int j = 0; j < written.size(); j++) {
					String name = written.get(j);
					String entity = entity(naming.get(j));
					Object has = free.contains(name) ? entities.get(name) : scope.find(name);
					fits &= has == null || has.equals(entity);
					if (has == null) {
						entities.put(name, entity);
					}
				}
				if (fits) {
					place = i;
					found.add(entities);
				}
			}
		}
		return place;
	}

	/** @return whether the network names the arguments as one of the wanted parents does; also true for names that no parent of the model has */
	private boolean isOneOf(List<Parent> wanted, String name, List<String> variables) {
		for (Parent each : wanted) {
			if (each.arguments.equals(variables)) {
				return true;
			}
		}
		for (Parent each : model.parents) {
			if (each.name.equals(name) && each.arguments.equals(variables)) {
				return false;
			}
		}
		return true;
	}

	/**
	 * @param at   the whole aggregate, for the warnings
	 * @param kind {@link Aggregate#ALL} makes a member that the {@code where} leaves out count as one for which the condition holds
	 * @return for each member of the set, whether its condition holds
	 */
	private Test[] heads(Node at, Lpd2Tree.Set set, Scope outer, Aggregate kind) {
		List<Scope> members = members(at, set, outer);
		Test[] out = new Test[members.size()];
		for (int i = 0; i < out.length; i++) {
			Test head = set.head == null ? column -> true : condition((Condition) set.head, members.get(i));
			Test where = set.where == null ? null : condition(set.where, members.get(i));
			out[i] = where == null ? head : kind == Aggregate.ALL ? new Joined(true, not(where), head) : new Joined(false, where, head);
		}
		return out;
	}

	/** @return a scope for each instance of the set: those for which every parent that the set names is in the network */
	private List<Scope> members(Node at, Lpd2Tree.Set set, Scope outer) {
		Map<String, Variable> variables = new LinkedHashMap<String, Variable>();
		for (Variable variable : set.variables) {
			variables.put(variable.name, variable);
		}
		List<Application> named = new ArrayList<Application>();
		if (set.where != null) {
			parentsIn(set.where, named);
		}
		if (set.head != null) {
			parentsIn(set.head, named);
		}
		Set<String> free = variables.keySet();
		Set<Map<String, String>> members = new LinkedHashSet<Map<String, String>>();
		members.add(Collections.<String, String>emptyMap());
		Set<String> withoutParent = new LinkedHashSet<String>(free);
		for (Application a : named) {
			Set<Map<String, String>> next = new LinkedHashSet<Map<String, String>>();
			for (Map<String, String> member : members) {
				match(a, outer, free, member, next);
			}
			members = next;
			withoutParent.removeAll(Lpd2Checker.namesOf(a));
		}
		members = withEntitiesOf(withoutParent, variables, members);
		members.removeIf(member -> !isInTypes(member, variables));
		leftOut(at, named, outer, variables, members);
		if (combinations != null) {
			members.removeIf(member -> !belongTogether(member, outer)); // no warning: the model's conditions exclude them
		}

		List<Scope> out = new ArrayList<Scope>();
		for (Map<String, String> member : members) {
			Scope scope = new Scope(outer);
			scope.items.putAll(member);
			out.add(scope);
		}
		return out;
	}

	/**
	 * Whether the entities of a set, and of the sets around it, meet the conditions of the MFrag together (#4192): a flight only counts with its own crew.
	 * A single variable has nothing to belong to.
	 */
	private boolean belongTogether(Map<String, String> member, Scope outer) {
		Map<String, String> entities = new HashMap<String, String>();
		for (Scope scope = outer; scope.outer != null; scope = scope.outer) { // the outermost one has the node's own arguments
			for (Map.Entry<String, Object> each : scope.items.entrySet()) {
				if (each.getValue() instanceof String) {
					entities.putIfAbsent(each.getKey(), (String) each.getValue());
				}
			}
		}
		entities.putAll(member);
		entities.keySet().removeIf(name -> !combinations.has(name));
		return entities.size() < 2 || combinations.fit(entities);
	}

	/**
	 * Gives entities to the variables that no parent in the set has: those of the instances that have some parent. If a parent of the
	 * model has all of them, the instances are its own; if not, each variable has the entities of its own parents.
	 */
	private Set<Map<String, String>> withEntitiesOf(Set<String> names, Map<String, Variable> variables, Set<Map<String, String>> members) {
		if (names.isEmpty()) {
			return members;
		}
		Set<Map<String, String>> together = new LinkedHashSet<Map<String, String>>();
		boolean oneHasAll = false;
		for (Parent each : model.parents) {
			oneHasAll |= each.arguments.containsAll(names);
		}
		for (GroundParent parent : parents) {
			if (parent.hidden) {
				continue;
			}
			for (List<OVInstance> naming : parent.namings) {
				if (variablesOf(naming).containsAll(names)) {
					Map<String, String> entities = new LinkedHashMap<String, String>();
					for (OVInstance argument : naming) {
						if (names.contains(argument.getOv().getName())) {
							entities.put(argument.getOv().getName(), entity(argument));
						}
					}
					together.add(entities);
				}
			}
		}
		if (!oneHasAll) {
			together.clear();
			together.add(Collections.<String, String>emptyMap());
			for (String name : names) {
				Set<Map<String, String>> next = new LinkedHashSet<Map<String, String>>();
				for (Map<String, String> before : together) {
					for (String entity : entitiesOf(variables.get(name))) {
						Map<String, String> entities = new LinkedHashMap<String, String>(before);
						entities.put(name, entity);
						next.add(entities);
					}
				}
				together = next;
			}
		}
		Set<Map<String, String>> out = new LinkedHashSet<Map<String, String>>();
		for (Map<String, String> member : members) {
			for (Map<String, String> entities : together) {
				Map<String, String> both = new LinkedHashMap<String, String>(member);
				both.putAll(entities);
				out.add(both);
			}
		}
		return out;
	}

	/** @return the entities that have some parent as this variable or, if the MFrag has no such variable, as one of its type */
	private Set<String> entitiesOf(Variable variable) {
		ValueType type = model.entityTypes.get(variable.type);
		Set<String> out = new LinkedHashSet<String>();
		for (GroundParent parent : parents) {
			if (parent.hidden) {
				continue;
			}
			for (List<OVInstance> naming : parent.namings) {
				for (OVInstance argument : naming) {
					String name = argument.getOv().getName();
					if (model.variables.containsKey(variable.name) ? name.equals(variable.name) : isIn(type, name, entity(argument))) {
						out.add(entity(argument));
					}
				}
			}
		}
		return out;
	}

	/** @param variable the MFrag's variable that has the entity */
	private boolean isIn(ValueType type, String variable, String entity) {
		return type == null || type.values.contains(entity) || type.includes(model.variables.get(variable));
	}

	private boolean isInTypes(Map<String, String> member, Map<String, Variable> variables) {
		for (Map.Entry<String, String> each : member.entrySet()) {
			String type = variables.get(each.getKey()).type;
			if (type != null && !isIn(model.entityTypes.get(type), each.getKey(), each.getValue())) {
				return false;
			}
		}
		return true;
	}

	/** Warns of the instances that have one of the parents that the set names, but not all. */
	private void leftOut(Node at, List<Application> named, Scope outer, Map<String, Variable> variables,
			Set<Map<String, String>> members) {
		Map<String, Set<String>> out = new LinkedHashMap<String, Set<String>>();
		for (Application a : named) {
			Set<Map<String, String>> some = new LinkedHashSet<Map<String, String>>();
			match(a, outer, variables.keySet(), Collections.<String, String>emptyMap(), some);
			for (Map<String, String> each : some) {
				boolean isThere = each.isEmpty() || !isInTypes(each, variables);
				for (Map<String, String> member : members) {
					isThere |= member.entrySet().containsAll(each.entrySet());
				}
				for (int i = 0; !isThere && i < named.size(); i++) {
					if (match(named.get(i), outer, variables.keySet(), each, new ArrayList<Map<String, String>>()) < 0) {
						String entities = String.join(", ", each.values());
						out.computeIfAbsent(text(named.get(i)), key -> new LinkedHashSet<String>()).add(each.size() == 1 ? entities : "(" + entities + ")");
						isThere = true; // one reason is enough
					}
				}
			}
		}
		for (Map.Entry<String, Set<String>> each : out.entrySet()) {
			warn(Kind.LeftOut, each.getValue(), at, text(at), each.getKey());
		}
	}
}
