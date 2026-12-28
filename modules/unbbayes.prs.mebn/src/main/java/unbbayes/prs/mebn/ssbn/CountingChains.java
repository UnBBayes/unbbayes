package unbbayes.prs.mebn.ssbn;

import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.ResourceBundle;
import java.util.Set;

import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.exception.InvalidParentException;
import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.compiler.Compiler;
import unbbayes.prs.mebn.compiler.ICompiler;
import unbbayes.prs.mebn.compiler.chain.ChainBuilder;
import unbbayes.prs.mebn.compiler.chain.ChainInput;
import unbbayes.prs.mebn.compiler.chain.CountingChain;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Parser;
import unbbayes.prs.mebn.compiler.lpd.LpdParser;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.ssbn.exception.SSBNNodeGeneralException;

/**
 * The nodes of an SSBN whose one large table is replaced by a chain of small ones (#2593), and what puts such a chain in the network.
 *
 * <p>It is worked out from the simple nodes, after the structure (and pruning) step: the edges of the network already allocate the full
 * tables, so a chain has to be chosen before them. A node with a chain gets the chain's helper nodes as its ancestors in the
 * {@link ProbabilisticNetwork}: its parents no longer point to it directly, and that is right, because summing the helper nodes out
 * gives the full table back. {@link SSBNNode#getParents()} still holds the parents that the model gives it.</p>
 *
 * <p>These nodes keep their full table: one with an undecided context node as a parent, one that uses the default distribution, one that
 * the limit on the number of parents splits already, one with a parent that is its parent under several sets of variables (#2086), one
 * whose table another compiler fills or whose rows are not probabilities, and one whose script {@link ChainBuilder} refuses.</p>
 */
public final class CountingChains {

	/** When an SSBN uses chains. */
	public enum Mode {
		/** never */
		OFF,
		/** for a node whose full table is over the table budget, which would be refused without a chain */
		OVER_BUDGET,
		/** for every node that has a chain, even if it is not smaller: only for comparing the results with those of the full tables */
		ALWAYS
	}

	/** System property with the {@link Mode}, in any case: {@code over_budget} (the default), {@code off} or {@code always}. */
	public static final String MODE_PROPERTY = "unbbayes.mebn.countingChains";

	private static final ResourceBundle RESOURCE = unbbayes.util.ResourceController.newInstance()
			.getBundle(unbbayes.prs.mebn.ssbn.resources.Resources.class.getName());

	/** by identity: two simple nodes can be equal */
	private final Map<SimpleSSBNNode, CountingChain> chains = new IdentityHashMap<SimpleSSBNNode, CountingChain>();
	private final Map<SimpleSSBNNode, String> reasons = new IdentityHashMap<SimpleSSBNNode, String>();
	/** the nodes that {@link #build} added to the network, by identity */
	private final Set<Node> helpers = Collections.newSetFromMap(new IdentityHashMap<Node, Boolean>());

	private CountingChains() {
	}

	/** @return the mode of {@link #MODE_PROPERTY}; {@link Mode#OVER_BUDGET} if it is not set or not one of the modes */
	public static Mode defaultMode() {
		String set = System.getProperty(MODE_PROPERTY);
		if (set != null) {
			for (Mode mode : Mode.values()) {
				if (mode.name().equalsIgnoreCase(set.trim())) {
					return mode;
				}
			}
		}
		return Mode.OVER_BUDGET;
	}

	/**
	 * Works out the chains of an SSBN.
	 *
	 * @param ssbn the SSBN after the structure step
	 * @param budget the table budget; 0 or less for none
	 * @param mode which nodes get a chain
	 * @return the chains, or null if there cannot be any: the mode is {@link Mode#OFF}, or it asks for the nodes over a budget that is off
	 */
	public static CountingChains of(SSBN ssbn, long budget, Mode mode) {
		if (mode == null || mode == Mode.OFF || mode == Mode.OVER_BUDGET && budget <= 0 || ssbn.getSimpleSsbnNodeList() == null) {
			return null;
		}
		CountingChains found = new CountingChains();
		for (SimpleSSBNNode node : ssbn.getSimpleSsbnNodeList()) {
			if (NumberNetwork.usesNumbers(node)) {
				continue; // a number has no states to count (#2595)
			}
			if (node.getSearch() != null || node.getParents().isEmpty() || mode == Mode.OVER_BUDGET && SSBNTableBudget.cells(node) <= budget) {
				continue;
			}
			ssbn.stopIfCancelled();
			found.find(node, budget, mode == Mode.ALWAYS);
		}
		return found;
	}

	private void find(SimpleSSBNNode node, long budget, boolean evenIfNotSmaller) {
		List<SimpleSSBNNode> parents = parents(node);
		String reason = refusal(node, parents);
		if (reason == null) {
			LpdParser.Result script = LpdParser.parse(String.valueOf(node.getResidentNode().getTableFunction()));
			if (Lpd2Parser.isLpd2(node.getResidentNode().getTableFunction())) {
				reason = reason("Lpd2");
			} else if (script.getScript() == null || !script.getErrors().isEmpty()) {
				reason = reason("Script");
			} else {
				List<ChainInput.Parent> inputs = new ArrayList<ChainInput.Parent>();
				for (int i = 0; i < parents.size(); i++) {
					ResidentNode resident = parents.get(i).getResidentNode();
					Naming naming = naming(node, parents.get(i));
					inputs.add(new ChainInput.Parent(String.valueOf(i), resident.getName(), states(resident), naming.instance, naming.own));
				}
				ChainBuilder.Result result = ChainBuilder.build(script.getScript(),
						new ChainInput(states(node.getResidentNode()), inputs, absent(node.getResidentNode(), inputs)), evenIfNotSmaller);
				reason = result.getReason();
				if (result.getChain() != null) {
					long largest = 0;
					for (CountingChain.Node part : result.getChain().nodes) {
						largest = Math.max(largest, part.getTableSize());
					}
					if (budget <= 0 || largest <= budget) {
						chains.put(node, result.getChain());
						return;
					}
					reason = reason("TableOverBudget", String.valueOf(largest));
				}
			}
		}
		reasons.put(node, reason);
	}

	private static String reason(String key, String... arguments) {
		return MessageFormat.format(RESOURCE.getString("NoChain." + key), (Object[]) arguments);
	}

	/** @return why a node cannot have a chain, whatever its script; null if it can */
	private static String refusal(SimpleSSBNNode node, List<SimpleSSBNNode> parents) {
		ResidentNode resident = node.getResidentNode();
		ICompiler compiler = resident.getCompiler();
		if (compiler == null || compiler.getClass() != Compiler.class) {
			return reason("Compiler"); // also MEDG's, whose rows are utilities: a chain would make them add up to 1
		}
		if (!((Compiler) compiler).isToNormalize()) {
			return reason("NotNormalized");
		}
		if (((Compiler) compiler).isExactMatchStrongOV()) {
			return reason("ExactMatch");
		}
		if (node.getLinkCases() != null || node.getContextParents() != null && !node.getContextParents().isEmpty()
				|| node.getPredicateContextNodeParents() != null && !node.getPredicateContextNodeParents().isEmpty()) {
			return reason("ContextParent");
		}
		if (node.isDefaultDistribution() || node.getMFragInstance() != null && node.getMFragInstance().isUsingDefaultDistribution()
				|| resident.getMFrag().isUsingDefaultCPT()) {
			return reason("DefaultDistribution");
		}
		if (node.isNodeInAVirualChain()) {
			return reason("VirtualNode");
		}
		for (SimpleSSBNNode parent : parents) {
			if (parent.isNodeInAVirualChain()) {
				return reason("VirtualNode");
			}
			if (instance(node, parent) == null) {
				return reason("TwoNamings", parent.getShortName());
			}
		}
		return null;
	}

	/** @return the parents of a node, each once, as the network has them */
	private static List<SimpleSSBNNode> parents(SimpleSSBNNode node) {
		Set<SimpleSSBNNode> seen = Collections.newSetFromMap(new IdentityHashMap<SimpleSSBNNode, Boolean>());
		List<SimpleSSBNNode> parents = new ArrayList<SimpleSSBNNode>();
		for (SimpleSSBNNode parent : node.getParents()) {
			if (seen.add(parent)) {
				parents.add(parent);
			}
		}
		return parents;
	}

	/** @return the states of the parents that the model gives a node and that are not among its ground parents, by name */
	private static Map<String, List<String>> absent(ResidentNode node, List<ChainInput.Parent> parents) {
		Map<String, List<String>> absent = new LinkedHashMap<String, List<String>>();
		for (Node parent : node.getParents()) {
			ResidentNode resident = parent instanceof ResidentNode ? (ResidentNode) parent
					: parent instanceof InputNode && ((InputNode) parent).getResidentNodePointer() != null
							? ((InputNode) parent).getResidentNodePointer().getResidentNode() : null;
			if (resident != null) {
				absent.put(resident.getName(), states(resident));
			}
		}
		for (ChainInput.Parent parent : parents) {
			absent.remove(parent.name);
		}
		return absent;
	}

	private static List<String> states(ResidentNode resident) {
		List<String> states = new ArrayList<String>();
		for (Entity state : resident.getPossibleValueListIncludingEntityInstances()) {
			states.add(state.getName());
		}
		return states;
	}

	/** How the compiler reads a parent in the child's MFrag. */
	private static final class Naming {
		/** the entity of each variable that is not the child's own */
		final Map<String, String> instance = new LinkedHashMap<String, String>();
		/** its other variables, which are the child's own too */
		final Set<String> own = new LinkedHashSet<String>();
	}

	/**
	 * Which instance a parent belongs to: its variables in the child's MFrag that are not the child's own, with their entities.
	 *
	 * @return the instance, empty for a parent that all instances share; null if the compiler would read the parent under several sets of
	 *         variables, or under none
	 */
	static Map<String, String> instance(SimpleSSBNNode child, SimpleSSBNNode parent) {
		Naming naming = naming(child, parent);
		return naming == null ? null : naming.instance;
	}

	/** @return as {@link #instance}, with the parent's other variables */
	private static Naming naming(SimpleSSBNNode child, SimpleSSBNNode parent) {
		Map<String, String> own = new HashMap<String, String>();
		for (int i = 0; i < child.getOvArray().length; i++) {
			own.put(child.getOvArray()[i].getName().toLowerCase(Locale.ROOT), child.getEntityArray()[i].getInstanceName());
		}
		Naming found = null;
		for (OrdinaryVariable[] variables : namings(parent, child.getResidentNode().getMFrag())) {
			Naming naming = new Naming();
			boolean possible = true;
			for (int i = 0; i < variables.length; i++) {
				String name = variables[i].getName();
				String entity = parent.getEntityArray()[i].getInstanceName();
				String ownEntity = own.get(name.toLowerCase(Locale.ROOT));
				if (ownEntity != null) {
					// the compiler never reads a parent whose value of one of the child's variables is not the child's
					possible &= ownEntity.equalsIgnoreCase(entity);
					naming.own.add(name);
				} else if (naming.instance.containsKey(name)) {
					return null; // Z(x, x): which of the two entities is x?
				} else {
					naming.instance.put(name, entity);
				}
			}
			if (possible) {
				if (found != null && !(found.instance.equals(naming.instance) && found.own.equals(naming.own))) {
					return null;
				}
				found = naming;
			}
		}
		return found;
	}

	/**
	 * Every set of variables under which the compiler reads a parent in the child's MFrag, as
	 * {@link SimpleSSBNNodeUtils#translateSimpleSSBNNodeListToSSBNNodeList(List, ProbabilisticNetwork)} records them for the
	 * {@link SSBNNode}s: those of the parent itself, if the MFrag is its own, and those of each input node.
	 */
	private static List<OrdinaryVariable[]> namings(SimpleSSBNNode parent, MFrag mFrag) {
		List<OrdinaryVariable[]> namings = new ArrayList<OrdinaryVariable[]>();
		ResidentNode resident = parent.getResidentNode();
		List<OrdinaryVariable> home = resident.getOrdinaryVariableList();
		if (mFrag.equals(resident.getMFrag())) {
			namings.add(home.toArray(new OrdinaryVariable[home.size()]));
		}
		for (InputNode input : resident.getInputInstanceFromList()) {
			if (!mFrag.equals(input.getMFrag())) {
				continue;
			}
			OrdinaryVariable[] selected = parent.getOvArrayForMFrag(mFrag);
			namings.add(selected != null ? selected : input.getResidentNodePointer().getOrdinaryVariableArray());
			for (OrdinaryVariable[] other : parent.getAllOvArraysForMFrag(mFrag)) {
				if (other.length == home.size()) {
					namings.add(other);
				}
			}
		}
		return namings;
	}

	/** @return the chain of a node, or null if it keeps its full table */
	public CountingChain getChain(SimpleSSBNNode node) {
		return chains.get(node);
	}

	/** @return why a node has no chain, in the user's language; null if it has one, or if none was looked for */
	public String getReason(SimpleSSBNNode node) {
		return reasons.get(node);
	}

	/** @return the helper nodes in the network, empty before it is built: nodes of the chains, not of the model */
	public Set<Node> getHelperNodes() {
		return Collections.unmodifiableSet(helpers);
	}

	/** @return the number of nodes with a chain */
	public int size() {
		return chains.size();
	}

	/**
	 * Gives a node its parents and, in the network, the helper nodes and tables of its chain. The compiler then leaves its table alone.
	 *
	 * @param simple the simple node, which has a chain
	 * @param child the same node as an {@link SSBNNode} without parents, already in its network with every other node of the SSBN
	 * @param translated the {@link SSBNNode} of each simple node
	 * @throws SSBNNodeGeneralException if the network refuses an edge
	 */
	void build(SimpleSSBNNode simple, SSBNNode child, Map<SimpleSSBNNode, SSBNNode> translated) throws SSBNNodeGeneralException {
		CountingChain chain = chains.get(simple);
		ProbabilisticNetwork network = child.getProbabilisticNetwork();
		Map<String, ProbabilisticNode> byId = new HashMap<String, ProbabilisticNode>();
		int id = 0;
		for (SimpleSSBNNode simpleParent : parents(simple)) {
			SSBNNode parent = translated.get(simpleParent);
			byId.put(String.valueOf(id++), parent.getProbNode());
			// what the model says, for whoever reads the SSBN; the network's edges are those of the chain
			child.getParents().add(parent);
			parent.getChildren().add(child);
		}
		int instances = 0;
		for (CountingChain.Node part : chain.nodes) {
			instances += part.role == CountingChain.Role.CHAIN ? 1 : 0;
		}
		Set<String> names = new java.util.HashSet<String>();
		for (Node node : network.getNodes()) {
			names.add(node.getName().toLowerCase(Locale.ROOT));
		}
		int instance = 1;
		for (CountingChain.Node part : chain.nodes) {
			ProbabilisticNode node = child.getProbNode();
			if (part.role != CountingChain.Role.CHILD) {
				node = helper(part, child.getProbNode().getName(), names);
				node.setDescription(MessageFormat.format(
						RESOURCE.getString(part.role == CountingChain.Role.CHAIN ? "ChainNodeDescription" : "InstanceNodeDescription"),
						child.getProbNode().getName(), String.valueOf(instance), String.valueOf(instances)));
				instance += part.role == CountingChain.Role.CHAIN ? 1 : 0;
				network.addNode(node);
				helpers.add(node);
			}
			byId.put(part.id, node);
			for (String parent : part.parents) {
				try {
					network.addEdge(new Edge(byId.get(parent), node));
				} catch (InvalidParentException e) {
					throw new SSBNNodeGeneralException(e.getMessage());
				}
			}
			fill(node, part);
		}
		child.setInCountingChain(true);
		child.setCptAlreadyGenerated(true);
	}

	/** A node of the chain with a name that no other node has, in any case. */
	private static ProbabilisticNode helper(CountingChain.Node part, String child, Set<String> names) {
		String base = child + "__" + part.id;
		String name = base;
		for (int i = 2; !names.add(name.toLowerCase(Locale.ROOT)); i++) {
			name = base + "_" + i;
		}
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		for (String state : part.states) {
			node.appendState(state);
		}
		node.getProbabilityFunction().addVariable(node);
		return node;
	}

	private static void fill(ProbabilisticNode node, CountingChain.Node part) {
		PotentialTable table = node.getProbabilityFunction();
		double[] cells = part.getTable();
		boolean same = table.tableSize() == cells.length && node.getStatesSize() == part.states.size();
		for (int i = 0; same && i < part.states.size(); i++) {
			same = node.getStateAt(i).equals(part.states.get(i));
		}
		if (!same) {
			throw new IllegalStateException("The table of " + node.getName() + " is not the one of its chain");
		}
		for (int i = 0; i < cells.length; i++) {
			table.setValue(i, (float) cells[i]);
		}
	}
}
