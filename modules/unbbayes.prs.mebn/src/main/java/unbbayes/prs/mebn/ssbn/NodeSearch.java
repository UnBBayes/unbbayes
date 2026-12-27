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
 */
public final class NodeSearch {

	/** Gives the table of the node for some parents that count. */
	public interface Table {
		PotentialTable of(LinkCase parents) throws MEBNException, SSBNNodeGeneralException;
	}

	/** A parent, and when it counts. */
	static final class Parent {
		final SimpleSSBNNode node;
		/** what the MFrag calls its arguments; none for a node of the same MFrag */
		final Set<List<OrdinaryVariable>> names = new LinkedHashSet<List<OrdinaryVariable>>();
		/** it counts if the links have these states in one of the ways */
		final Set<Map<SimpleSSBNNode, String>> ways = new LinkedHashSet<Map<SimpleSSBNNode, String>>();

		Parent(SimpleSSBNNode node) {
			this.node = node;
		}

		/** @return whether it counts whatever the links are */
		boolean isSure() {
			return ways.contains(new HashMap<SimpleSSBNNode, String>());
		}

		Set<SimpleSSBNNode> links() {
			Set<SimpleSSBNNode> out = new LinkedHashSet<SimpleSSBNNode>();
			if (!isSure()) {
				ways.forEach(way -> out.addAll(way.keySet()));
			}
			return out;
		}
	}

	/** The most combinations of links that are looked at to see which parents can count together. */
	private static final int MAX_COMBINATIONS = 1 << 16;

	private final Map<SimpleSSBNNode, Parent> parents = new LinkedHashMap<SimpleSSBNNode, Parent>();
	/** the unknown links, for the message to the user */
	final Set<LinkCases.Link> unknown = new LinkedHashSet<LinkCases.Link>();
	// in the network
	private SSBNNode child;
	private final List<LinkedHashMap<SSBNNode, List<List<OVInstance>>>> translated = new ArrayList<LinkedHashMap<SSBNNode, List<List<OVInstance>>>>();
	private final List<ProbabilisticNode> columns = new ArrayList<ProbabilisticNode>();
	private final BitSet sure = new BitSet();
	/** which parents can count together, or null if there are too many combinations to say */
	private Set<BitSet> possible;

	/** the nodes of the network that the model doesn't have */
	private final Set<Node> helpers = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<Node, Boolean>());

	NodeSearch() {
		super();
	}

	void add(SimpleSSBNNode parent, List<OrdinaryVariable> names, Map<SimpleSSBNNode, String> way) {
		Parent one = parents.computeIfAbsent(parent, Parent::new);
		one.ways.add(way);
		if (names != null) {
			one.names.add(names);
		}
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
			long states = states(each.node) + (each.isSure() ? 0 : 1);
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
			List<List<OVInstance>> arguments = new ArrayList<List<OVInstance>>();
			for (List<OrdinaryVariable> variables : each.names) {
				List<OVInstance> one = new ArrayList<OVInstance>();
				for (int i = 0; i < variables.size(); i++) {
					one.add(OVInstance.getInstance(variables.get(i), each.node.getEntityArray()[i]));
				}
				arguments.add(one);
			}
			LinkedHashMap<SSBNNode, List<List<OVInstance>>> entry = new LinkedHashMap<SSBNNode, List<List<OVInstance>>>();
			entry.put(parent, arguments);
			translated.add(entry);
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
		for (int i = 0; i < counted.getStatesSize(); i++) {
			helper.appendState(counted.getStateAt(i));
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
		List<Map<Integer, Integer>> ways = new ArrayList<Map<Integer, Integer>>(); // the state of each variable of the table
		PotentialTable table = helper.getProbabilityFunction();
		for (Map<SimpleSSBNNode, String> way : parent.ways) {
			Map<Integer, Integer> one = new HashMap<Integer, Integer>();
			way.forEach((link, state) -> one.put(table.getVariableIndex(nodes.get(link).getProbNode()), state(nodes.get(link).getProbNode(), state)));
			ways.add(one);
		}
		int place = table.getVariableIndex(counted), states = helper.getStatesSize();
		int[] column = new int[table.getVariablesSize()];
		for (int cell = 0; cell < table.tableSize(); cell += states) {
			boolean counts = ways.stream().anyMatch(way -> way.entrySet().stream().allMatch(each -> column[each.getKey()] == each.getValue()));
			for (int state = 0; state < states; state++) {
				table.setValue(cell + state, state == (counts ? column[place] + 1 : 0) ? 1 : 0);
			}
			next(column, table);
		}
		return helper;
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

	/** @return which parents count for each combination of the links */
	private Set<BitSet> together() {
		Set<SimpleSSBNNode> set = new LinkedHashSet<SimpleSSBNNode>();
		parents.values().forEach(each -> set.addAll(each.links()));
		List<SimpleSSBNNode> links = new ArrayList<SimpleSSBNNode>(set);
		long all = 1;
		for (SimpleSSBNNode link : links) {
			all = times(all, states(link));
		}
		if (all > MAX_COMBINATIONS) {
			return null;
		}
		Set<BitSet> out = new HashSet<BitSet>();
		for (long number = 0; number < all; number++) {
			Map<SimpleSSBNNode, String> now = new HashMap<SimpleSSBNNode, String>();
			long left = number;
			for (SimpleSSBNNode link : links) {
				now.put(link, link.getResidentNode().getPossibleValueListIncludingEntityInstances().get((int) (left % states(link))).getName());
				left /= states(link);
			}
			BitSet counting = new BitSet();
			int index = 0;
			for (Parent each : parents.values()) {
				counting.set(index++, each.ways.stream().anyMatch(way -> now.entrySet().containsAll(way.entrySet())));
			}
			out.add(counting);
		}
		return out;
	}

	/**
	 * Fills the node's table. The script sees only the parents that count, so it is compiled once for each choice of them. If none counts, the default
	 * distribution holds. A choice that can't happen gets any distribution, because the script may fail for it.
	 */
	public void fill(Table script, Runnable stopIfCancelled) throws MEBNException, SSBNNodeGeneralException {
		PotentialTable table = child.getProbNode().getProbabilityFunction();
		int states = child.getProbNode().getStatesSize(), count = columns.size();
		int[] place = new int[count];
		for (int i = 0; i < count; i++) {
			place[i] = table.getVariableIndex(columns.get(i));
		}
		Map<BitSet, PotentialTable> parts = new HashMap<BitSet, PotentialTable>();
		Map<BitSet, int[]> steps = new HashMap<BitSet, int[]>(); // how far the next state of each parent is in the part
		int[] column = new int[table.getVariablesSize()];
		for (int cell = 0; cell < table.tableSize(); cell += states) {
			if (cell % 1024 == 0) {
				stopIfCancelled.run();
			}
			BitSet counting = new BitSet();
			for (int i = 0; i < count; i++) {
				counting.set(i, sure.get(i) || column[place[i]] > 0);
			}
			boolean happens = possible == null || possible.contains(counting);
			if (happens && !parts.containsKey(counting)) {
				stopIfCancelled.run();
				Map<SSBNNode, List<List<OVInstance>>> now = new LinkedHashMap<SSBNNode, List<List<OVInstance>>>();
				counting.stream().forEach(i -> now.putAll(translated.get(i)));
				PotentialTable part = script.of(new LinkCase(new LinkedHashMap<SSBNNode, String>(), now, counting.isEmpty()));
				int[] step = new int[count];
				int size = states;
				for (int k = 1; k < part.getVariablesSize(); k++) {
					for (int i = 0; i < count; i++) {
						if (translated.get(i).keySet().iterator().next().getProbNode() == part.getVariableAt(k)) {
							step[i] = size;
						}
					}
					size *= part.getVariableAt(k).getStatesSize();
				}
				parts.put(counting, part);
				steps.put(counting, step);
			}
			int from = 0;
			for (int i = counting.nextSetBit(0); happens && i >= 0; i = counting.nextSetBit(i + 1)) {
				from += (column[place[i]] - (sure.get(i) ? 0 : 1)) * steps.get(counting)[i];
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
