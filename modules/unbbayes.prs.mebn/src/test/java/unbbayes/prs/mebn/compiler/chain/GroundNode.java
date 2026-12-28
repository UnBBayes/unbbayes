package unbbayes.prs.mebn.compiler.chain;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.compiler.Compiler;
import unbbayes.prs.mebn.ssbn.LiteralEntityInstance;
import unbbayes.prs.mebn.ssbn.OVInstance;
import unbbayes.prs.mebn.ssbn.SSBNNode;

/**
 * For the tests of the chains (#2593): a ground node of a model with a chosen number of instances, made without a knowledge base. It gives
 * the table that the compiler fills and the {@link ChainInput} of the same node.
 */
final class GroundNode {

	/** what the chain builder gets */
	final ChainInput input;
	private final ResidentNode resident;
	private final SSBNNode child;

	/**
	 * @param resident the node whose script is compiled
	 * @param n the number of instances: every parent with a variable that the node does not have gets n ground nodes, and the variables of
	 *        instance i all have the i-th entity
	 */
	GroundNode(ResidentNode resident, int n) throws Exception {
		this(resident, n, null, false);
	}

	/**
	 * @param resident the node whose script is compiled
	 * @param entities for each variable that the node does not have, how many entities it has: a parent gets a ground node for every
	 *        combination of the entities of its variables, so the instances over agt and those over agt and pln have entities in common.
	 * @param sameEntities if a node is a parent through several input nodes: true if all of them read the same entities, false if each one
	 *        after the first gets entities of its own
	 */
	GroundNode(ResidentNode resident, Map<String, Integer> entities, boolean sameEntities) throws Exception {
		this(resident, 0, entities, sameEntities);
	}

	private GroundNode(ResidentNode resident, int n, Map<String, Integer> entities, boolean sameEntities) throws Exception {
		this.resident = resident;
		ProbabilisticNetwork net = new ProbabilisticNetwork("chain test");
		child = node(net, resident);
		Set<OrdinaryVariable> own = new LinkedHashSet<OrdinaryVariable>(resident.getOrdinaryVariableList());
		for (OrdinaryVariable variable : own) {
			child.addArgument(value(variable, "own_" + variable.getName()));
		}
		List<ChainInput.Parent> parents = new ArrayList<ChainInput.Parent>();
		Map<String, List<String>> absent = new LinkedHashMap<String, List<String>>();
		Map<ResidentNode, Integer> namings = new HashMap<ResidentNode, Integer>();
		for (Node parent : resident.getParents()) {
			ResidentNode of = parent instanceof InputNode ? ((InputNode) parent).getResidentNodePointer().getResidentNode() : (ResidentNode) parent;
			List<OrdinaryVariable> variables = new ArrayList<OrdinaryVariable>();
			if (parent instanceof InputNode) {
				for (Object variable : ((InputNode) parent).getOrdinaryVariableList()) {
					variables.add((OrdinaryVariable) variable);
				}
			} else {
				variables.addAll(of.getOrdinaryVariableList());
			}
			int instances = own.containsAll(variables) ? 1 : n;
			int naming = namings.merge(of, 1, Integer::sum);
			if (entities != null) {
				instances = 1;
				for (OrdinaryVariable variable : variables) {
					instances *= own.contains(variable) ? 1 : entities.get(variable.getName());
				}
			}
			if (instances == 0) {
				absent.put(of.getName(), states(node(net, of)));
			}
			for (int i = 1; i <= instances; i++) {
				int rest = i - 1;
				Set<String> shared = new LinkedHashSet<String>();
				SSBNNode ground = node(net, of);
				Map<String, String> instance = new LinkedHashMap<String, String>();
				List<OVInstance> arguments = new ArrayList<OVInstance>();
				for (int a = 0; a < variables.size(); a++) {
					OrdinaryVariable variable = variables.get(a);
					String entity = "e" + i;
					if (own.contains(variable)) {
						entity = "own_" + variable.getName();
						shared.add(variable.getName());
					} else if (entities != null) {
						entity = variable.getName() + (naming == 1 || sameEntities ? "" : "_" + naming + "_") + rest % entities.get(variable.getName());
						rest /= entities.get(variable.getName());
					}
					arguments.add(value(variable, entity));
					if (!own.contains(variable)) {
						instance.put(variable.getName(), entity);
					}
					ground.addArgument(value(of.getOrdinaryVariableList().get(a), entity));
				}
				// as the engine: the parent keeps its own variables, and those of the input node are recorded for the child's MFrag. When
				// the node is its own parent (over tPrev), this marks the parent as recursive
				ground.addArgumentsForMFrag(resident.getMFrag(), arguments);
				String id = "parent" + (parents.size() + 1);
				ground.getProbNode().setName(id);
				child.addParent(ground, false);
				parents.add(new ChainInput.Parent(id, of.getName(), states(ground), instance, shared));
			}
		}
		for (ChainInput.Parent parent : parents) {
			absent.remove(parent.name);
		}
		input = new ChainInput(states(child), parents, absent);
	}

	private static SSBNNode node(ProbabilisticNetwork net, ResidentNode resident) {
		return SSBNNode.getInstance(net, resident);
	}

	private static OVInstance value(OrdinaryVariable variable, String entity) {
		return OVInstance.getInstance(variable, LiteralEntityInstance.getInstance(entity, variable.getValueType()));
	}

	private static List<String> states(SSBNNode node) {
		List<String> states = new ArrayList<String>();
		for (int i = 0; i < node.getProbNode().getStatesSize(); i++) {
			states.add(node.getProbNode().getStateAt(i));
		}
		return states;
	}

	/** @return the table that today's compiler fills, in the order of {@link #input} */
	double[] compile() throws Exception {
		Compiler compiler = (Compiler) Compiler.getInstance(resident, child);
		PotentialTable table = compiler.generateCPT(child);
		int variables = table.getVariablesSize();
		if (table.getVariableAt(0) != child.getProbNode() || variables != input.parents.size() + 1) {
			throw new IllegalStateException("another table than expected: " + variables + " variables");
		}
		for (int i = 1; i < variables; i++) {
			if (!table.getVariableAt(i).getName().equals(input.parents.get(i - 1).id)) {
				throw new IllegalStateException("the parents of the table are in another order");
			}
		}
		double[] cells = new double[table.tableSize()];
		for (int i = 0; i < cells.length; i++) {
			cells[i] = table.getValue(i);
		}
		return cells;
	}

	/** Sums the helper nodes out of a chain: the table of the child given the parents of the input, in the order of the input. */
	static double[] sumOut(CountingChain chain, ChainInput input) {
		int columns = 1;
		for (ChainInput.Parent parent : input.parents) {
			columns *= parent.states.size();
		}
		List<double[]> tables = new ArrayList<double[]>();
		for (CountingChain.Node node : chain.nodes) {
			tables.add(node.getTable());
		}
		int size = input.states.size();
		double[] out = new double[columns * size];
		for (int column = 0; column < columns; column++) {
			// given the parents, the parents of each helper node are independent, so its distribution follows from theirs
			Map<String, double[]> distributions = new HashMap<String, double[]>();
			int rest = column;
			for (ChainInput.Parent parent : input.parents) {
				double[] one = new double[parent.states.size()];
				one[rest % one.length] = 1;
				rest /= one.length;
				distributions.put(parent.id, one);
			}
			for (int k = 0; k < tables.size(); k++) {
				CountingChain.Node node = chain.nodes.get(k);
				distributions.put(node.id, distribution(node, tables.get(k), distributions));
			}
			System.arraycopy(distributions.get(chain.getChild().id), 0, out, column * size, size);
		}
		return out;
	}

	private static double[] distribution(CountingChain.Node node, double[] table, Map<String, double[]> distributions) {
		double[] out = new double[node.states.size()];
		for (int cell = 0; cell < table.length; cell++) {
			double p = table[cell];
			int rest = cell / out.length;
			for (String parent : node.parents) {
				double[] of = distributions.get(parent);
				p *= of[rest % of.length];
				rest /= of.length;
			}
			out[cell % out.length] += p;
		}
		return out;
	}

	/**
	 * The chain as a compiled network, with a prior for every parent.
	 *
	 * @param priors the distribution of each parent, by its name in a script
	 */
	static ProbabilisticNetwork network(CountingChain chain, ChainInput input, Map<String, double[]> priors) throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("chain");
		for (ChainInput.Parent parent : input.parents) {
			add(net, parent.id, parent.states, Collections.<String>emptyList(), priors.get(parent.name));
		}
		for (CountingChain.Node node : chain.nodes) {
			add(net, node.id, node.states, node.parents, node.getTable());
		}
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm();
		algorithm.setNetwork(net);
		algorithm.run();
		return net;
	}

	private static void add(ProbabilisticNetwork net, String name, List<String> states, List<String> parents, double[] table) throws Exception {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		for (String state : states) {
			node.appendState(state);
		}
		node.getProbabilityFunction().addVariable(node);
		net.addNode(node);
		for (String parent : parents) {
			net.addEdge(new Edge(net.getNode(parent), node));
		}
		PotentialTable cells = node.getProbabilityFunction();
		if (cells.tableSize() != table.length) {
			throw new IllegalStateException(name + ": " + cells.tableSize() + " cells, not " + table.length);
		}
		for (int i = 0; i < table.length; i++) {
			cells.setValue(i, (float) table[i]);
		}
	}

	/** @return the largest difference of two tables; infinite if they have different sizes */
	static double difference(double[] a, double[] b) {
		if (a.length != b.length) {
			return Double.POSITIVE_INFINITY;
		}
		double max = 0;
		for (int i = 0; i < a.length; i++) {
			double d = Math.abs(a[i] - b[i]);
			max = d <= max ? max : d; // NaN is kept
		}
		return max;
	}
}
