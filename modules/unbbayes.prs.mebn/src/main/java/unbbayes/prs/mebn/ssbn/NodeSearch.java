package unbbayes.prs.mebn.ssbn;

import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.exception.InvalidParentException;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.exception.MEBNException;
import unbbayes.prs.mebn.ssbn.exception.SSBNNodeGeneralException;

/**
 * The parents of a node that a search finds, when nobody knows some of the links that it goes through (#4183). In {@code a = Goal(f)}, the load of F1
 * counts for A1 only if F1 goes there. A helper node says so: its states are <i>doesn't count</i> and those of the load, and it is certain once the
 * load and {@code Goal(F1)} are known. The node's table reads the helper, so it needn't have a column for each airport.
 * <p>
 * The links can also decide under which names a parent counts: with {@code a = Goal(f)} and {@code b = Alt(f)}, the wind at A2 can be that at {@code b} only,
 * or that at both. The helper then has the states of the wind once for each such set of names.
 */
public final class NodeSearch {

	/** Gives the table of the node for some parents that count. */
	public interface Table {
		PotentialTable of(LinkCase parents) throws MEBNException, SSBNNodeGeneralException;
	}

	/** A parent, and when it counts. */
	static final class Parent {
		final SimpleSSBNNode node;
		/**
		 * What the MFrag calls its arguments, and when: it counts under this name if the links have these states in one of the ways. A node of the same
		 * MFrag has the empty name.
		 */
		final Map<List<OrdinaryVariable>, Set<Map<SimpleSSBNNode, String>>> ways = new LinkedHashMap<List<OrdinaryVariable>, Set<Map<SimpleSSBNNode, String>>>();
		private List<BitSet> modes;

		Parent(SimpleSSBNNode node) {
			this.node = node;
		}

		private static boolean isSure(Set<Map<SimpleSSBNNode, String>> ways) {
			return ways.contains(new HashMap<SimpleSSBNNode, String>());
		}

		/** @return whether it counts whatever the links are, and always under the same names */
		boolean isSure() {
			return ways.values().stream().allMatch(Parent::isSure);
		}

		Set<SimpleSSBNNode> links() {
			Set<SimpleSSBNNode> out = new LinkedHashSet<SimpleSSBNNode>();
			ways.values().stream().filter(each -> !isSure(each)).forEach(each -> each.forEach(way -> out.addAll(way.keySet())));
			return out;
		}

		/** @return the names under which it counts for these states of the links, by their place in {@link #ways}; empty if it doesn't count */
		BitSet mode(Map<SimpleSSBNNode, String> now) {
			BitSet out = new BitSet();
			int index = 0;
			for (Set<Map<SimpleSSBNNode, String>> each : ways.values()) {
				out.set(index++, isSure(each) || each.stream().anyMatch(way -> now.entrySet().containsAll(way.entrySet())));
			}
			return out;
		}

		/** @return the sets of names under which it can count; null if there are so many combinations of its links that a helper is too large */
		List<BitSet> modes() {
			if (modes == null) {
				Set<BitSet> all = new LinkedHashSet<BitSet>();
				if (ways.size() == 1 || isSure()) {
					BitSet every = new BitSet();
					every.set(0, ways.size());
					all.add(every);
				} else if (!combinations(links(), MAX_LINKS, now -> all.add(mode(now)))) {
					return null;
				}
				all.remove(new BitSet());
				modes = new ArrayList<BitSet>(all);
			}
			return modes;
		}
	}

	/** A parent as the MFrag writes it. */
	static final class Named {
		final ResidentNode parent;
		private final List<OrdinaryVariable> variables;
		/** what the table's MFrag calls its arguments; none for a node of the same MFrag */
		final List<OrdinaryVariable> names;

		Named(ResidentNode parent, List<OrdinaryVariable> variables, List<OrdinaryVariable> names) {
			this.parent = parent;
			this.variables = variables;
			this.names = names;
		}

		@Override
		public boolean equals(Object other) {
			return other instanceof Named && ((Named) other).parent == parent && ((Named) other).variables.equals(variables);
		}

		@Override
		public int hashCode() {
			return 31 * System.identityHashCode(parent) + variables.hashCode();
		}
	}

	/** Entities that belong together, and the parents about them. */
	private static final class Row {
		final Map<String, String> entities;
		final Map<Named, SimpleSSBNNode> parents;
		/** the links that lead there, each time with their states; one without links if they make no difference */
		final Set<Map<SimpleSSBNNode, String>> ways;

		Row(Map<String, String> entities, Map<Named, SimpleSSBNNode> parents, Set<Map<SimpleSSBNNode, String>> ways) {
			this.entities = entities;
			this.parents = parents;
			this.ways = ways;
		}
	}

	/**
	 * What belongs to one flight if nobody knows its crew (#4192). The helper node has a state for each combination of the values that the flight and its
	 * crew have, and one if the flight doesn't count. It doesn't say which crew it is.
	 */
	static final class Together {
		private final String entity;
		private final boolean isAlways;
		private final List<Row> rows = new ArrayList<Row>();
		private ProbabilisticNode helper;
		/** the states of each parent, by their names */
		private List<List<String>> values;

		/** @param isAlways whether the flight counts whatever the links are */
		Together(String entity, boolean isAlways) {
			this.entity = entity;
			this.isAlways = isAlways;
		}

		void add(Map<String, String> entities, Map<Named, SimpleSSBNNode> parents, Set<Map<SimpleSSBNNode, String>> ways) {
			rows.add(new Row(entities, parents, ways));
		}

		/** @return whether the links make no difference: then the parents themselves have the values, and there is no helper */
		private boolean isSure() {
			return isAlways && rows.size() == 1;
		}

		private Set<SimpleSSBNNode> links() {
			Set<SimpleSSBNNode> out = new LinkedHashSet<SimpleSSBNNode>();
			rows.forEach(row -> row.ways.forEach(way -> out.addAll(way.keySet())));
			return out;
		}

		private long helperStates() {
			long out = 1;
			for (SimpleSSBNNode parent : rows.get(0).parents.values()) {
				out = times(out, states(parent));
			}
			return out == Long.MAX_VALUE ? out : out + (isAlways ? 0 : 1);
		}

		/** @return the place of the row for these links, or -1 if the flight doesn't count */
		private int row(Map<SimpleSSBNNode, String> now) {
			for (int i = 0; i < rows.size(); i++) {
				if (rows.get(i).ways.stream().anyMatch(way -> now.entrySet().containsAll(way.entrySet()))) {
					return i;
				}
			}
			return -1;
		}
	}

	/** Goes through all states of some links. @return false, without going through any, if there are more than the most */
	private static boolean combinations(Collection<SimpleSSBNNode> links, long most, Consumer<Map<SimpleSSBNNode, String>> each) {
		long all = 1;
		for (SimpleSSBNNode link : links) {
			all = times(all, states(link));
		}
		if (all > most) {
			return false;
		}
		for (long number = 0; number < all; number++) {
			Map<SimpleSSBNNode, String> now = new HashMap<SimpleSSBNNode, String>();
			long left = number;
			for (SimpleSSBNNode link : links) {
				now.put(link, link.getResidentNode().getPossibleValueListIncludingEntityInstances().get((int) (left % states(link))).getName());
				left /= states(link);
			}
			each.accept(now);
		}
		return true;
	}

	/** The most combinations of links of one parent that has more than one name. */
	private static final int MAX_LINKS = 1 << 16;
	/** The most combinations of links that are looked at to see which parents can count together. */
	private static final int MAX_COMBINATIONS = 1 << 16;

	private final Map<SimpleSSBNNode, Parent> parents = new LinkedHashMap<SimpleSSBNNode, Parent>();
	/** the unknown links, for the message to the user */
	final Set<LinkCases.Link> unknown = new LinkedHashSet<LinkCases.Link>();
	// in the network
	private SSBNNode child;
	private final List<SSBNNode> counted = new ArrayList<SSBNNode>();
	/** for each parent and each of its {@link Parent#modes()}, its arguments as the MFrag calls them */
	private final List<List<List<List<OVInstance>>>> translated = new ArrayList<List<List<List<OVInstance>>>>();
	private final List<ProbabilisticNode> columns = new ArrayList<ProbabilisticNode>();
	private final BitSet sure = new BitSet();
	/** the modes that the parents can have together, each 0 if it doesn't count, or null if there are too many combinations to say */
	private Set<List<Integer>> possible;

	/** the flights whose helpers have the values of their crews too (#4192), by the variables of the sets that ask about both */
	private final Map<Set<OrdinaryVariable>, List<Together>> together = new LinkedHashMap<Set<OrdinaryVariable>, List<Together>>();
	/** the parents about the node's own entities, if there are such flights: they count if a flight does */
	private final Map<SimpleSSBNNode, Set<List<OrdinaryVariable>>> own = new LinkedHashMap<SimpleSSBNNode, Set<List<OrdinaryVariable>>>();
	/** for the sets that need no such helper, what can belong together */
	private final Map<Set<OrdinaryVariable>, Map<Map<String, String>, Map<Named, SimpleSSBNNode>>> known =
			new LinkedHashMap<Set<OrdinaryVariable>, Map<Map<String, String>, Map<Named, SimpleSSBNNode>>>();
	private Map<SimpleSSBNNode, SSBNNode> network;

	/** the nodes of the network that the model doesn't have */
	private final Set<Node> helpers = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<Node, Boolean>());

	NodeSearch() {
		super();
	}

	void add(SimpleSSBNNode parent, List<OrdinaryVariable> names, Map<SimpleSSBNNode, String> way) {
		parents.computeIfAbsent(parent, Parent::new).ways.computeIfAbsent(names == null ? new ArrayList<OrdinaryVariable>() : names,
				key -> new LinkedHashSet<Map<SimpleSSBNNode, String>>()).add(way);
	}

	/** Adds a flight. @param variables those of the sets that ask about it */
	void add(Set<OrdinaryVariable> variables, Together one) {
		together.computeIfAbsent(variables, key -> new ArrayList<Together>()).add(one);
	}

	/** Adds a parent about the node's own entities, or the node itself at an earlier time. */
	void addOwn(SimpleSSBNNode parent, List<OrdinaryVariable> names) {
		own.computeIfAbsent(parent, key -> new LinkedHashSet<List<OrdinaryVariable>>()).add(names);
	}

	/** Adds entities that can belong together. They do if all these parents count. */
	void addKnown(Set<OrdinaryVariable> variables, Map<String, String> entities, Map<Named, SimpleSSBNNode> parents) {
		known.computeIfAbsent(variables, key -> new LinkedHashMap<Map<String, String>, Map<Named, SimpleSSBNNode>>()).put(entities, parents);
	}

	private List<Together> flights() {
		List<Together> out = new ArrayList<Together>();
		together.values().forEach(out::addAll);
		return out;
	}

	Set<Node> getHelpers() {
		return helpers;
	}

	private static long times(long a, long b) {
		return b != 0 && a > Long.MAX_VALUE / b ? Long.MAX_VALUE : a * b;
	}

	private static long states(SimpleSSBNNode node) {
		return Math.max(1, node.getResidentNode().getPossibleValueListIncludingEntityInstances().size());
	}

	/** @return the cells of the largest table that this makes: the node's own one or that of a helper */
	long cells(SimpleSSBNNode node) {
		long own = states(node), largest = 0;
		for (Parent each : parents.values()) {
			if (each.modes() == null) {
				return Long.MAX_VALUE;
			}
			long states = each.isSure() ? states(each.node) : times(states(each.node), each.modes().size()) + 1;
			own = times(own, states);
			if (!each.isSure()) {
				long helper = times(states, states(each.node));
				for (SimpleSSBNNode link : each.links()) {
					helper = times(helper, states(link));
				}
				largest = Math.max(largest, helper);
			}
		}
		for (SimpleSSBNNode each : this.own.keySet()) {
			own = times(own, states(each));
		}
		for (Together each : flights()) {
			if (!each.isSure()) {
				own = times(own, each.helperStates());
				long helper = each.helperStates();
				for (SimpleSSBNNode above : above(each)) {
					helper = times(helper, states(above));
				}
				largest = Math.max(largest, helper);
			}
		}
		return Math.max(own, largest);
	}

	/** @return the parents of a flight's helper: the flight's own ones, those of each crew that it can have, and the links */
	private static Set<SimpleSSBNNode> above(Together flight) {
		Set<SimpleSSBNNode> out = new LinkedHashSet<SimpleSSBNNode>();
		flight.rows.forEach(row -> out.addAll(row.parents.values()));
		out.addAll(flight.links());
		return out;
	}

	/** Adds the helper nodes and the arcs to the network. The node's own table comes later, from {@link #fill}. */
	void build(SSBNNode node, Map<SimpleSSBNNode, SSBNNode> nodes) throws SSBNNodeGeneralException {
		child = node;
		ProbabilisticNetwork network = node.getProbabilisticNetwork();
		Set<String> names = new HashSet<String>();
		for (Node each : network.getNodes()) {
			names.add(each.getName().toLowerCase(Locale.ROOT));
		}
		Set<SSBNNode> all = new LinkedHashSet<SSBNNode>();
		int index = 0;
		for (Parent each : parents.values()) {
			SSBNNode parent = nodes.get(each.node);
			all.add(parent);
			counted.add(parent);
			List<List<List<OVInstance>>> byMode = new ArrayList<List<List<OVInstance>>>();
			for (BitSet mode : each.modes()) {
				List<List<OVInstance>> arguments = new ArrayList<List<OVInstance>>();
				int name = 0;
				for (List<OrdinaryVariable> variables : each.ways.keySet()) {
					if (mode.get(name++) && !variables.isEmpty()) {
						List<OVInstance> one = new ArrayList<OVInstance>();
						for (int i = 0; i < variables.size(); i++) {
							one.add(OVInstance.getInstance(variables.get(i), each.node.getEntityArray()[i]));
						}
						arguments.add(one);
					}
				}
				byMode.add(arguments);
			}
			translated.add(byMode);
			ProbabilisticNode column = parent.getProbNode();
			if (each.isSure()) {
				sure.set(index);
			} else {
				column = helper(each, parent.getProbNode(), names, network, nodes);
				each.links().forEach(link -> all.add(nodes.get(link)));
			}
			columns.add(column);
			connect(network, column, node.getProbNode());
			index++;
		}
		this.network = nodes;
		for (SimpleSSBNNode each : own.keySet()) {
			all.add(nodes.get(each));
			if (!parents.containsKey(each)) {
				connect(network, nodes.get(each).getProbNode(), node.getProbNode());
			}
		}
		for (Together each : flights()) {
			if (!each.isSure()) {
				helper(each, names, network);
				above(each).forEach(parent -> all.add(nodes.get(parent)));
				connect(network, each.helper, node.getProbNode());
			}
		}
		for (SSBNNode parent : all) { // what the model says, for whoever reads the SSBN; the arcs of the network go through the helpers
			node.getParents().add(parent);
			parent.getChildren().add(node);
		}
		possible = together();
	}

	private static void connect(ProbabilisticNetwork network, ProbabilisticNode from, ProbabilisticNode to) throws SSBNNodeGeneralException {
		try {
			network.addEdge(new Edge(from, to));
		} catch (InvalidParentException e) {
			throw new SSBNNodeGeneralException(e.getMessage());
		}
	}

	private ProbabilisticNode helper(Parent parent, ProbabilisticNode counted, Set<String> names, ProbabilisticNetwork network, Map<SimpleSSBNNode, SSBNNode> nodes)
			throws SSBNNodeGeneralException {
		ProbabilisticNode helper = new ProbabilisticNode();
		helper.setName(newName(counted.getName(), names));
		helper.setDescription(MessageFormat.format(text("SearchHelperDescription"), counted.getName(), child.getProbNode().getName()));
		helper.appendState(text("SearchHelperNone"));
		List<BitSet> modes = parent.modes();
		for (BitSet mode : modes) {
			for (int i = 0; i < counted.getStatesSize(); i++) {
				helper.appendState(counted.getStateAt(i) + (modes.size() == 1 ? "" : " " + namesOf(parent, mode)));
			}
		}
		helper.getProbabilityFunction().addVariable(helper);
		network.addNode(helper);
		helpers.add(helper);
		Set<ProbabilisticNode> above = new LinkedHashSet<ProbabilisticNode>();
		above.add(counted); // it can also be one of the links
		parent.links().forEach(link -> above.add(nodes.get(link).getProbNode()));
		for (ProbabilisticNode each : above) {
			connect(network, each, helper);
		}
		PotentialTable table = helper.getProbabilityFunction();
		List<List<Map<Integer, Integer>>> ways = new ArrayList<List<Map<Integer, Integer>>>(); // for each name, the state of each variable of the table
		for (Set<Map<SimpleSSBNNode, String>> each : parent.ways.values()) {
			List<Map<Integer, Integer>> some = new ArrayList<Map<Integer, Integer>>();
			for (Map<SimpleSSBNNode, String> way : Parent.isSure(each) ? java.util.Collections.singleton(new HashMap<SimpleSSBNNode, String>()) : each) {
				Map<Integer, Integer> one = new HashMap<Integer, Integer>();
				way.forEach((link, state) -> one.put(table.getVariableIndex(nodes.get(link).getProbNode()), state(nodes.get(link).getProbNode(), state)));
				some.add(one);
			}
			ways.add(some);
		}
		int place = table.getVariableIndex(counted), states = helper.getStatesSize();
		int[] column = new int[table.getVariablesSize()];
		for (int cell = 0; cell < table.tableSize(); cell += states) {
			BitSet mode = new BitSet();
			for (int i = 0; i < ways.size(); i++) {
				mode.set(i, ways.get(i).stream().anyMatch(way -> way.entrySet().stream().allMatch(each -> column[each.getKey()] == each.getValue())));
			}
			int is = mode.isEmpty() ? 0 : 1 + modes.indexOf(mode) * counted.getStatesSize() + column[place];
			for (int state = 0; state < states; state++) {
				table.setValue(cell + state, state == is ? 1 : 0);
			}
			next(column, table);
		}
		return helper;
	}

	private String newName(String counted, Set<String> names) {
		String base = counted + "__for__" + child.getProbNode().getName(), name = base;
		for (int i = 2; !names.add(name.toLowerCase(Locale.ROOT)); i++) {
			name = base + "_" + i;
		}
		return name;
	}

	/** Makes the helper of a flight whose crew nobody knows. */
	private void helper(Together flight, Set<String> names, ProbabilisticNetwork network) throws SSBNNodeGeneralException {
		ProbabilisticNode helper = new ProbabilisticNode();
		helper.setName(newName(flight.entity, names));
		helper.setDescription(MessageFormat.format(text("SearchHelperTogether"), flight.entity, child.getProbNode().getName()));
		if (!flight.isAlways) {
			helper.appendState(text("SearchHelperNone"));
		}
		flight.values = new ArrayList<List<String>>();
		int all = 1;
		for (SimpleSSBNNode parent : flight.rows.get(0).parents.values()) {
			ProbabilisticNode node = this.network.get(parent).getProbNode();
			List<String> values = new ArrayList<String>();
			for (int i = 0; i < node.getStatesSize(); i++) {
				values.add(node.getStateAt(i));
			}
			flight.values.add(values);
			all *= values.size();
		}
		for (int state = 0; state < all; state++) {
			List<String> label = new ArrayList<String>();
			int left = state, place = 0;
			for (Named parent : flight.rows.get(0).parents.keySet()) {
				List<String> values = flight.values.get(place++), arguments = new ArrayList<String>();
				parent.variables.forEach(each -> arguments.add(each.getName()));
				label.add(parent.parent.getName() + "(" + String.join(", ", arguments) + ") = " + values.get(left % values.size()));
				left /= values.size();
			}
			helper.appendState(String.join(", ", label));
		}
		helper.getProbabilityFunction().addVariable(helper);
		network.addNode(helper);
		helpers.add(helper);
		flight.helper = helper;
		for (SimpleSSBNNode each : above(flight)) {
			connect(network, this.network.get(each).getProbNode(), helper);
		}
		PotentialTable table = helper.getProbabilityFunction();
		List<List<int[][]>> ways = new ArrayList<List<int[][]>>(); // for each row and way, pairs of a variable of the table and its state
		int[][] places = new int[flight.rows.size()][flight.values.size()];
		int[][][] stateOf = new int[flight.rows.size()][flight.values.size()][]; // the state's place among the values
		for (int i = 0; i < places.length; i++) {
			Row row = flight.rows.get(i);
			List<int[][]> some = new ArrayList<int[][]>();
			for (Map<SimpleSSBNNode, String> way : row.ways) {
				List<int[]> one = new ArrayList<int[]>();
				way.forEach((link, state) -> {
					ProbabilisticNode node = this.network.get(link).getProbNode();
					one.add(new int[] { table.getVariableIndex(node), state(node, state) });
				});
				some.add(one.toArray(new int[0][]));
			}
			ways.add(some);
			int place = 0;
			for (SimpleSSBNNode parent : row.parents.values()) {
				ProbabilisticNode node = this.network.get(parent).getProbNode();
				places[i][place] = table.getVariableIndex(node);
				stateOf[i][place] = new int[node.getStatesSize()];
				for (int state = 0; state < node.getStatesSize(); state++) {
					stateOf[i][place][state] = flight.values.get(place).indexOf(node.getStateAt(state));
				}
				place++;
			}
		}
		int states = helper.getStatesSize();
		int[] column = new int[table.getVariablesSize()];
		for (int cell = 0; cell < table.tableSize(); cell += states) {
			int is = 0;
			for (int i = 0; i < places.length; i++) {
				if (ways.get(i).stream().anyMatch(way -> java.util.Arrays.stream(way).allMatch(each -> column[each[0]] == each[1]))) {
					int step = 1;
					is = flight.isAlways ? 0 : 1;
					for (int k = 0; k < places[i].length; k++) {
						is += step * stateOf[i][k][column[places[i][k]]];
						step *= flight.values.get(k).size();
					}
					break; // the rows exclude each other
				}
			}
			for (int state = 0; state < states; state++) {
				table.setValue(cell + state, state == is ? 1 : 0);
			}
			next(column, table);
		}
	}

	/** @return such as "(a), (b)" */
	private static String namesOf(Parent parent, BitSet mode) {
		List<String> out = new ArrayList<String>();
		int index = 0;
		for (List<OrdinaryVariable> variables : parent.ways.keySet()) {
			if (mode.get(index++)) {
				List<String> names = new ArrayList<String>();
				variables.forEach(each -> names.add(each.getName()));
				out.add("(" + String.join(", ", names) + ")");
			}
		}
		return String.join(", ", out);
	}

	private static void next(int[] column, PotentialTable table) {
		for (int k = 1; k < column.length && ++column[k] == table.getVariableAt(k).getStatesSize(); k++) {
			column[k] = 0;
		}
	}

	private static int state(ProbabilisticNode node, String name) {
		int state = 0;
		while (!node.getStateAt(state).equalsIgnoreCase(name)) {
			state++;
		}
		return state;
	}

	/** @return for each combination of the links, the mode of each parent, and for each flight whether it counts */
	private Set<List<Integer>> together() {
		Set<SimpleSSBNNode> links = new LinkedHashSet<SimpleSSBNNode>();
		parents.values().forEach(each -> links.addAll(each.links()));
		List<Together> flights = flights();
		flights.forEach(each -> links.addAll(each.links()));
		Set<List<Integer>> out = new HashSet<List<Integer>>();
		return !combinations(links, MAX_COMBINATIONS, now -> {
			List<Integer> modes = new ArrayList<Integer>();
			parents.values().forEach(each -> modes.add(each.modes().indexOf(each.mode(now)) + 1));
			flights.forEach(each -> modes.add(each.row(now) < 0 ? 0 : 1));
			out.add(modes);
		}) ? null : out;
	}

	/** What one column of the node's table says about the parents. */
	private final class World {
		/** the parents that the script sees, with what the MFrag calls their arguments */
		final Map<SSBNNode, Set<List<OVInstance>>> parents = new LinkedHashMap<SSBNNode, Set<List<OVInstance>>>();
		/** the state of each parent that the column has or that a flight's helper gives */
		final Map<SSBNNode, Integer> states = new HashMap<SSBNNode, Integer>();
		/** the row of each flight; null for one that doesn't count */
		final List<Row> rows = new ArrayList<Row>();

		/** @return false if the column gives the parent two states */
		boolean set(SSBNNode parent, int state) {
			Integer before = states.putIfAbsent(parent, state);
			return before == null || before == state;
		}

		void count(SimpleSSBNNode parent, List<OrdinaryVariable> names) {
			Set<List<OVInstance>> all = parents.computeIfAbsent(network.get(parent), key -> new LinkedHashSet<List<OVInstance>>());
			if (!names.isEmpty()) {
				all.add(arguments(parent, names));
			}
		}
	}

	private static List<OVInstance> arguments(SimpleSSBNNode parent, List<OrdinaryVariable> names) {
		List<OVInstance> out = new ArrayList<OVInstance>();
		for (int i = 0; i < names.size(); i++) {
			out.add(OVInstance.getInstance(names.get(i), parent.getEntityArray()[i]));
		}
		return out;
	}

	/**
	 * Gives each flight a crew with the values that its helper has. Which one doesn't matter, because the script doesn't ask for it: see {@link SearchedSets}.
	 * @param flights the flights
	 * @param values  the states of the parents of each flight; null if it doesn't count
	 * @param modes   the {@link Parent#mode} of each parent with a helper of its own; null if it doesn't count
	 * @param from    the flight that is next
	 * @return false if there are no such crews, so that the column can't happen
	 */
	private boolean assign(World world, List<Together> flights, List<int[]> values, Map<SimpleSSBNNode, BitSet> modes, int from) {
		if (from == flights.size()) {
			return true;
		}
		int[] wanted = values.get(from);
		if (wanted == null) {
			world.rows.add(null);
			if (assign(world, flights, values, modes, from + 1)) {
				return true;
			}
			world.rows.remove(world.rows.size() - 1); // or the rows after it would stand one place too far
			return false;
		}
		for (Row row : flights.get(from).rows) {
			List<SSBNNode> added = new ArrayList<SSBNNode>();
			boolean fits = true;
			int place = 0;
			for (Map.Entry<Named, SimpleSSBNNode> each : row.parents.entrySet()) {
				SSBNNode parent = network.get(each.getValue());
				if (!isCounted(each.getValue(), each.getKey().names, modes)) {
					fits = false;
					break;
				}
				if (wanted.length > 0) { // else the parents themselves are in the column
					boolean isNew = !world.states.containsKey(parent);
					int state = state(parent.getProbNode(), flights.get(from).values.get(place).get(wanted[place]));
					if (!world.set(parent, state)) {
						fits = false;
						break;
					}
					if (isNew) {
						added.add(parent);
					}
				}
				place++;
			}
			if (fits) {
				world.rows.add(row);
				if (assign(world, flights, values, modes, from + 1)) {
					return true;
				}
				world.rows.remove(world.rows.size() - 1);
			}
			added.forEach(world.states::remove);
		}
		return false;
	}

	/** @return false if a helper of the parent itself says that it doesn't count under these names */
	private boolean isCounted(SimpleSSBNNode parent, List<OrdinaryVariable> names, Map<SimpleSSBNNode, BitSet> modes) {
		Parent known = parents.get(parent);
		if (known == null || !known.ways.containsKey(names)) {
			return true;
		}
		int place = new ArrayList<List<OrdinaryVariable>>(known.ways.keySet()).indexOf(names);
		return modes.get(parent) != null && modes.get(parent).get(place);
	}

	/** @return which entities belong together in the sets of the script; null if no set depends on it */
	private Combinations combinations(World world) {
		if (together.isEmpty() && known.isEmpty()) {
			return null;
		}
		Map<Set<String>, Set<Map<String, String>>> out = new HashMap<Set<String>, Set<Map<String, String>>>();
		int flight = 0;
		for (Map.Entry<Set<OrdinaryVariable>, List<Together>> family : together.entrySet()) {
			Set<Map<String, String>> rows = new HashSet<Map<String, String>>();
			for (int i = 0; i < family.getValue().size(); i++) {
				Row row = world.rows.get(flight++);
				if (row != null) {
					rows.add(row.entities);
				}
			}
			out.put(namesOf(family.getKey()), rows);
		}
		for (Map.Entry<Set<OrdinaryVariable>, Map<Map<String, String>, Map<Named, SimpleSSBNNode>>> set : known.entrySet()) {
			Set<Map<String, String>> rows = new HashSet<Map<String, String>>();
			set.getValue().forEach((entities, about) -> {
				if (about.entrySet().stream().allMatch(each -> {
					Set<List<OVInstance>> counts = world.parents.get(network.get(each.getValue()));
					return counts != null && (each.getKey().names.isEmpty() || counts.contains(arguments(each.getValue(), each.getKey().names)));
				})) {
					rows.add(entities);
				}
			});
			out.merge(namesOf(set.getKey()), rows, (a, b) -> a); // the helpers of the flights say the same about a set that has them
		}
		return new Combinations(out);
	}

	private static Set<String> namesOf(Set<OrdinaryVariable> variables) {
		Set<String> out = new HashSet<String>();
		variables.forEach(each -> out.add(Combinations.lower(each.getName())));
		return out;
	}

	/** The table of the script for some parents, and how far the next state of each parent is in it. */
	private static final class Part {
		final PotentialTable table;
		final Map<SSBNNode, Integer> steps = new LinkedHashMap<SSBNNode, Integer>();

		Part(PotentialTable table, Collection<SSBNNode> parents) {
			this.table = table;
			int size = table.getVariableAt(0).getStatesSize();
			for (int k = 1; k < table.getVariablesSize(); k++) {
				for (SSBNNode parent : parents) {
					if (parent.getProbNode() == table.getVariableAt(k)) {
						steps.put(parent, size);
					}
				}
				size *= table.getVariableAt(k).getStatesSize();
			}
		}
	}

	/**
	 * Fills the node's table. The script sees only the parents that count, with the names that they have then, so it is compiled once for each choice of these. If none counts, the default
	 * distribution holds. A choice that can't happen gets any distribution, because the script may fail for it.
	 */
	public void fill(Table script, Runnable stopIfCancelled) throws MEBNException, SSBNNodeGeneralException {
		PotentialTable table = child.getProbNode().getProbabilityFunction();
		int states = child.getProbNode().getStatesSize(), count = columns.size();
		List<Parent> all = new ArrayList<Parent>(parents.values());
		List<Together> flights = flights();
		int[] place = new int[count], helperPlace = new int[flights.size()];
		for (int i = 0; i < count; i++) {
			place[i] = table.getVariableIndex(columns.get(i));
		}
		for (int i = 0; i < helperPlace.length; i++) {
			helperPlace[i] = flights.get(i).isSure() ? -1 : table.getVariableIndex(flights.get(i).helper);
		}
		Map<List<Object>, Part> parts = new HashMap<List<Object>, Part>();
		int[] column = new int[table.getVariablesSize()];
		for (int cell = 0; cell < table.tableSize(); cell += states) {
			if (cell % 1024 == 0) {
				stopIfCancelled.run();
			}
			World world = new World();
			Map<SimpleSSBNNode, BitSet> modes = new HashMap<SimpleSSBNNode, BitSet>();
			List<Integer> counting = new ArrayList<Integer>();
			boolean happens = true;
			for (int i = 0; i < count; i++) {
				int size = counted.get(i).getProbNode().getStatesSize(), state = column[place[i]] - (sure.get(i) ? 0 : 1);
				counting.add(state < 0 ? 0 : 1 + state / size);
				if (state >= 0) {
					happens &= world.set(counted.get(i), state % size); // the state of the parent itself
					modes.put(all.get(i).node, all.get(i).modes().get(state / size));
				}
			}
			for (SimpleSSBNNode each : own.keySet()) {
				if (!parents.containsKey(each)) {
					happens &= world.set(network.get(each), column[table.getVariableIndex(network.get(each).getProbNode())]);
				}
			}
			List<int[]> values = new ArrayList<int[]>();
			for (int i = 0; i < helperPlace.length; i++) {
				Together flight = flights.get(i);
				int[] now = new int[0];
				if (helperPlace[i] >= 0) {
					int state = column[helperPlace[i]] - (flight.isAlways ? 0 : 1);
					now = state < 0 ? null : new int[flight.values.size()];
					for (int k = 0; state >= 0 && k < now.length; k++) {
						now[k] = state % flight.values.get(k).size();
						state /= flight.values.get(k).size();
					}
				}
				values.add(now);
				counting.add(now == null ? 0 : 1);
			}
			happens = happens && (possible == null || possible.contains(counting)) && assign(world, flights, values, modes, 0);
			Part part = null;
			if (happens) {
				List<Object> key = new ArrayList<Object>(counting);
				world.rows.forEach(row -> key.add(row == null ? null : row.entities));
				part = parts.get(key);
				if (part == null) {
					stopIfCancelled.run();
					part = part(script, world, counting);
					parts.put(key, part);
				}
			}
			int from = 0;
			if (happens) {
				for (Map.Entry<SSBNNode, Integer> step : part.steps.entrySet()) {
					from += world.states.get(step.getKey()) * step.getValue();
				}
			}
			for (int state = 0; state < states; state++) {
				table.setValue(cell + state, happens ? part.table.getValue(from + state) : 1f / states);
			}
			next(column, table);
		}
	}

	private Part part(Table script, World world, List<Integer> counting) throws MEBNException, SSBNNodeGeneralException {
		for (int i = 0; i < counted.size(); i++) {
			if (counting.get(i) > 0) {
				world.parents.computeIfAbsent(counted.get(i), key -> new LinkedHashSet<List<OVInstance>>()).addAll(translated.get(i).get(counting.get(i) - 1));
			}
		}
		for (Row row : world.rows) {
			if (row != null) {
				row.parents.forEach((names, parent) -> world.count(parent, names.names));
				own.forEach((parent, names) -> names.forEach(each -> world.count(parent, each)));
			}
		}
		Map<SSBNNode, List<List<OVInstance>>> now = new LinkedHashMap<SSBNNode, List<List<OVInstance>>>();
		world.parents.forEach((parent, names) -> now.put(parent, new ArrayList<List<OVInstance>>(names)));
		PotentialTable table = script.of(new LinkCase(new LinkedHashMap<SSBNNode, String>(), now, now.isEmpty(), combinations(world)));
		return new Part(table, now.keySet());
	}

	private static String text(String key) {
		return unbbayes.util.ResourceController.newInstance().getBundle(unbbayes.prs.mebn.ssbn.resources.Resources.class.getName()).getString(key);
	}
}
