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

	/** the nodes of the network that the model doesn't have */
	private final Set<Node> helpers = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<Node, Boolean>());

	NodeSearch() {
		super();
	}

	void add(SimpleSSBNNode parent, List<OrdinaryVariable> names, Map<SimpleSSBNNode, String> way) {
		parents.computeIfAbsent(parent, Parent::new).ways.computeIfAbsent(names == null ? new ArrayList<OrdinaryVariable>() : names,
				key -> new LinkedHashSet<Map<SimpleSSBNNode, String>>()).add(way);
	}

	Set<Node> getHelpers() {
		return helpers;
	}

	Collection<Parent> getParents() {
		return parents.values();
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
		return Math.max(own, largest);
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
		String base = counted.getName() + "__for__" + child.getProbNode().getName(), name = base;
		for (int i = 2; !names.add(name.toLowerCase(Locale.ROOT)); i++) {
			name = base + "_" + i;
		}
		helper.setName(name);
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

	/** @return the mode of each parent for each combination of the links */
	private Set<List<Integer>> together() {
		Set<SimpleSSBNNode> links = new LinkedHashSet<SimpleSSBNNode>();
		parents.values().forEach(each -> links.addAll(each.links()));
		Set<List<Integer>> out = new HashSet<List<Integer>>();
		return !combinations(links, MAX_COMBINATIONS, now -> {
			List<Integer> modes = new ArrayList<Integer>();
			parents.values().forEach(each -> modes.add(each.modes().indexOf(each.mode(now)) + 1));
			out.add(modes);
		}) ? null : out;
	}

	/**
	 * Fills the node's table. The script sees only the parents that count, with the names that they have then, so it is compiled once for each choice of these. If none counts, the default
	 * distribution holds. A choice that can't happen gets any distribution, because the script may fail for it.
	 */
	public void fill(Table script, Runnable stopIfCancelled) throws MEBNException, SSBNNodeGeneralException {
		PotentialTable table = child.getProbNode().getProbabilityFunction();
		int states = child.getProbNode().getStatesSize(), count = columns.size();
		int[] place = new int[count];
		for (int i = 0; i < count; i++) {
			place[i] = table.getVariableIndex(columns.get(i));
		}
		Map<List<Integer>, PotentialTable> parts = new HashMap<List<Integer>, PotentialTable>();
		Map<List<Integer>, int[]> steps = new HashMap<List<Integer>, int[]>(); // how far the next state of each parent is in the part
		int[] column = new int[table.getVariablesSize()];
		for (int cell = 0; cell < table.tableSize(); cell += states) {
			if (cell % 1024 == 0) {
				stopIfCancelled.run();
			}
			List<Integer> counting = new ArrayList<Integer>();
			int[] is = new int[count]; // the state of the parent itself
			for (int i = 0; i < count; i++) {
				int size = counted.get(i).getProbNode().getStatesSize(), state = column[place[i]] - (sure.get(i) ? 0 : 1);
				counting.add(state < 0 ? 0 : 1 + state / size);
				is[i] = state < 0 ? 0 : state % size;
			}
			boolean happens = possible == null || possible.contains(counting);
			if (happens && !parts.containsKey(counting)) {
				stopIfCancelled.run();
				Map<SSBNNode, List<List<OVInstance>>> now = new LinkedHashMap<SSBNNode, List<List<OVInstance>>>();
				for (int i = 0; i < count; i++) {
					if (counting.get(i) > 0) {
						now.put(counted.get(i), translated.get(i).get(counting.get(i) - 1));
					}
				}
				PotentialTable part = script.of(new LinkCase(new LinkedHashMap<SSBNNode, String>(), now, now.isEmpty()));
				int[] step = new int[count];
				int size = states;
				for (int k = 1; k < part.getVariablesSize(); k++) {
					for (int i = 0; i < count; i++) {
						if (counted.get(i).getProbNode() == part.getVariableAt(k)) {
							step[i] = size;
						}
					}
					size *= part.getVariableAt(k).getStatesSize();
				}
				parts.put(counting, part);
				steps.put(counting, step);
			}
			int from = 0;
			for (int i = 0; happens && i < count; i++) {
				from += is[i] * steps.get(counting)[i];
			}
			for (int state = 0; state < states; state++) {
				table.setValue(cell + state, happens ? parts.get(counting).getValue(from + state) : 1f / states);
			}
			next(column, table);
		}
	}

	private static String text(String key) {
		return unbbayes.util.ResourceController.newInstance().getBundle(unbbayes.prs.mebn.ssbn.resources.Resources.class.getName()).getString(key);
	}
}
