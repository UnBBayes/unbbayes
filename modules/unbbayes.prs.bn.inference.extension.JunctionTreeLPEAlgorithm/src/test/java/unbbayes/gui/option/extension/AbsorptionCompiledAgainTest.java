package unbbayes.gui.option.extension;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Random;

import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;

/**
 * After absorption, the network itself holds the evidence: compiled again, or saved and opened, it gives the same numbers (#4306).
 * The new tables are compared with a sum over all combinations of states, which uses no inference algorithm.
 */
public class AbsorptionCompiledAgainTest {

	private static final int NETWORKS = 100;

	private ProbabilisticNetwork network;
	private IInferenceAlgorithm algorithm;
	/** The nodes of the network before the evidence. */
	private List<ProbabilisticNode> nodes;
	/** For each combination of their states: the probability with the evidence. */
	private double[] exact;

	private ProbabilisticNode add(String name, int size, ProbabilisticNode... parents) throws Exception {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		for (int i = 0; i < size; i++) {
			node.appendState("s" + i);
		}
		node.getProbabilityFunction().addVariable(node);
		network.addNode(node);
		for (ProbabilisticNode parent : parents) {
			network.addEdge(new Edge(parent, node));
		}
		return node;
	}

	private static void fill(ProbabilisticNode node, double... numbers) {
		for (int i = 0; i < numbers.length; i++) {
			node.getProbabilityFunction().setValue(i, (float) numbers[i]);
		}
	}

	/** Seven nodes with two or three states, each with up to two parents among all before it. */
	private void random(Random random) throws Exception {
		network = new ProbabilisticNetwork("random");
		List<ProbabilisticNode> made = new ArrayList<ProbabilisticNode>();
		for (int i = 0; i < 7; i++) {
			List<ProbabilisticNode> parents = new ArrayList<ProbabilisticNode>();
			for (int j = random.nextInt(3); j > 0 && i > 0; j--) {
				ProbabilisticNode parent = made.get(random.nextInt(i));
				if (!parents.contains(parent)) {
					parents.add(parent);
				}
			}
			int size = 2 + random.nextInt(2);
			ProbabilisticNode node = add("X" + i, size, parents.toArray(new ProbabilisticNode[0]));
			PotentialTable table = node.getProbabilityFunction();
			for (int column = 0; column < table.tableSize(); column += size) {
				float[] numbers = numbers(random, size);
				for (int state = 0; state < size; state++) {
					table.setValue(column + state, numbers[state]);
				}
			}
			made.add(node);
		}
	}

	private static float[] numbers(Random random, int size) {
		float[] numbers = new float[size];
		float sum = 0;
		for (int i = 0; i < size; i++) {
			numbers[i] = .05f + random.nextFloat();
			sum += numbers[i];
		}
		for (int i = 0; i < size; i++) {
			numbers[i] /= sum;
		}
		return numbers;
	}

	private void compile() {
		algorithm = new AutomaticAbsortionJunctionTreeOptionPanel().getInferenceAlgorithm();
		algorithm.setNetwork(network);
		algorithm.run();
		nodes = new ArrayList<ProbabilisticNode>();
		for (Node node : network.getNodes()) {
			nodes.add((ProbabilisticNode) node);
		}
		exact = product();
	}

	/** @return the state of the node in this combination */
	private int state(int combination, INode wanted) {
		for (ProbabilisticNode node : nodes) {
			if (node.equals(wanted)) {
				return combination % node.getStatesSize();
			}
			combination /= node.getStatesSize();
		}
		throw new IllegalArgumentException(wanted.getName());
	}

	/** @return for each combination of states of {@link #nodes}: the product of the tables that the network has now */
	private double[] product() {
		int size = 1;
		for (ProbabilisticNode node : nodes) {
			size *= node.getStatesSize();
		}
		double[] product = new double[size];
		Arrays.fill(product, 1);
		for (Node node : network.getNodes()) {
			PotentialTable table = ((ProbabilisticNode) node).getProbabilityFunction();
			for (int i = 0; i < size; i++) {
				int cell = 0;
				int step = 1;
				for (int j = 0; j < table.variableCount(); j++) {
					cell += step * state(i, table.getVariableAt(j));
					step *= table.getVariableAt(j).getStatesSize();
				}
				product[i] *= table.getValue(cell);
			}
		}
		return product;
	}

	private void find(ProbabilisticNode node, int state, boolean isNot) {
		node.addFinding(state, isNot);
		for (int i = 0; i < exact.length; i++) {
			if ((state(i, node) == state) == isNot) {
				exact[i] = 0;
			}
		}
	}

	/** Enters one piece of random evidence that is possible: a state, not this state, or (if asked for) new probabilities. */
	private void enter(ProbabilisticNode node, Random random, boolean withNumbers) {
		int kind = random.nextInt(withNumbers ? 3 : 2);
		if (kind == 2) {
			float[] numbers = numbers(random, node.getStatesSize());
			float sum = 0;
			for (int i = 0; i < numbers.length; i++) {
				numbers[i] = node.getMarginalAt(i) < 1e-4 ? 0 : numbers[i]; // ruled out before
				sum += numbers[i];
			}
			for (int i = 0; i < numbers.length; i++) {
				numbers[i] /= sum;
			}
			node.addLikeliHood(numbers);
			return;
		}
		int state = random.nextInt(node.getStatesSize());
		while (kind == 1 ? node.getMarginalAt(state) > .999 : node.getMarginalAt(state) < .001) {
			state = (state + 1) % node.getStatesSize();
		}
		find(node, state, kind == 1);
	}

	/** The tables together must be the network with the evidence, for every combination of states of the nodes that are left. */
	private void compareTables(String when) {
		double[] now = product();
		double sum = 0;
		for (double value : exact) {
			sum += value;
		}
		int copies = 1; // the deleted nodes aren't in the tables, so each of their states counts there
		for (ProbabilisticNode node : nodes) {
			if (network.getNode(node.getName()) == null) {
				copies *= node.getStatesSize();
			}
		}
		double total = 0;
		for (int i = 0; i < now.length; i++) {
			total += now[i];
			if (exact[i] > 0) {
				assertEquals(when + ", combination " + i, exact[i] / sum, now[i], 1e-5);
			}
		}
		assertEquals(when, copies, total, 1e-3);
		for (Node node : network.getNodes()) { // and what the user sees after the propagation
			for (int state = 0; state < node.getStatesSize(); state++) {
				double expected = 0;
				for (int i = 0; i < exact.length; i++) {
					expected += state(i, node) == state ? exact[i] / sum : 0;
				}
				assertEquals(when + ", shown for " + node, expected, ((ProbabilisticNode) node).getMarginalAt(state), 1e-4);
			}
		}
	}

	private List<float[]> marginals() {
		List<float[]> marginals = new ArrayList<float[]>();
		for (Node node : network.getNodes()) {
			float[] numbers = new float[node.getStatesSize()];
			for (int i = 0; i < numbers.length; i++) {
				numbers[i] = ((ProbabilisticNode) node).getMarginalAt(i);
			}
			marginals.add(numbers);
		}
		return marginals;
	}

	private void assertSame(String when, List<float[]> before) {
		List<float[]> now = marginals();
		assertEquals(when, before.size(), now.size());
		for (int i = 0; i < now.size(); i++) {
			for (int j = 0; j < now.get(i).length; j++) {
				assertEquals(when + ", " + network.getNodes().get(i), before.get(i)[j], now.get(i)[j], 1e-4);
			}
		}
	}

	/** Compiled again by the same algorithm (as the window does it) and by the junction tree, which knows nothing of before. */
	private void compareCompiledAgain(String when) {
		List<float[]> before = marginals();
		algorithm.run();
		assertSame(when + ", same algorithm", before);
		new JunctionTreeAlgorithm(network).run();
		assertSame(when + ", junction tree", before);
	}

	/** The example of the issue: C is not its second state, and D depends on the same two nodes. */
	@Test
	public void notThisState() throws Exception {
		network = new ProbabilisticNetwork("issue");
		ProbabilisticNode a = add("A", 2), b = add("B", 2), c = add("C", 2, a, b), d = add("D", 2, a, b);
		fill(a, .5, .5);
		fill(b, .5, .5);
		fill(c, .9, .1, .1, .9, .1, .9, .9, .1);
		fill(d, .9, .1, .1, .9, .1, .9, .9, .1);
		compile();
		c.addFinding(1, true);
		algorithm.propagate();
		assertEquals(.82, d.getMarginalAt(0), 1e-5);
		compareCompiledAgain("issue");
		assertEquals(.82, d.getMarginalAt(0), 1e-5);
	}

	/** A state failed too when the parents have parents of their own: the finding connects these as well. */
	@Test
	public void aStateConnectsTheAncestorsToo() throws Exception {
		network = new ProbabilisticNetwork("ancestors");
		ProbabilisticNode a1 = add("A1", 2), b1 = add("B1", 2), a = add("A", 2, a1), b = add("B", 2, b1);
		ProbabilisticNode c = add("C", 2, a, b), d = add("D", 2, a1, b1);
		fill(a1, .5, .5);
		fill(b1, .5, .5);
		fill(a, .9, .1, .1, .9);
		fill(b, .9, .1, .1, .9);
		fill(c, .9, .1, .1, .9, .1, .9, .9, .1);
		fill(d, 1, 0, 0, 1, 0, 1, 1, 0);
		compile();
		find(c, 0, false);
		algorithm.propagate();
		assertNull(network.getNode("C"));
		// A1 and B1 are in the same state with .5 + .5 * .8 * .8 * .8
		assertEquals(.756, d.getMarginalAt(0), 1e-5);
		compareTables("ancestors");
		compareCompiledAgain("ancestors");
	}

	/** Two or three findings at once, on random networks; then one more after the network was compiled again. */
	@Test
	public void findings() throws Exception {
		for (int seed = 0; seed < NETWORKS; seed++) {
			Random random = new Random(seed);
			random(random);
			compile();
			for (int i = 0, first = random.nextInt(7); i < 2 + seed % 2; i++) {
				enter(nodes.get((first + 2 * i) % 7), random, false);
			}
			algorithm.propagate();
			compareTables("network " + seed);
			compareCompiledAgain("network " + seed);
			compile();
			enter(nodes.get(random.nextInt(nodes.size())), random, false);
			algorithm.propagate();
			compareTables("network " + seed + ", one more");
			compareCompiledAgain("network " + seed + ", one more");
		}
	}

	/** The same with new probabilities among them, and without compiling in between. */
	@Test
	public void newProbabilities() throws Exception {
		for (int seed = 0; seed < NETWORKS; seed++) {
			Random random = new Random(1000 + seed);
			random(random);
			compile();
			for (int round = 0; round < 2; round++) {
				List<Node> left = new ArrayList<Node>(network.getNodes());
				for (int i = 0; i < 2; i++) {
					enter((ProbabilisticNode) left.remove(random.nextInt(left.size())), random, true);
				}
				algorithm.propagate();
			}
			compareCompiledAgain("network " + seed);
		}
	}

	/** New probabilities that depend on another node connect the two, and the parents of both. */
	@Test
	public void newProbabilitiesThatDependOnAnotherNode() throws Exception {
		for (int seed = 0; seed < NETWORKS; seed++) {
			Random random = new Random(2000 + seed);
			random(random);
			compile();
			ProbabilisticNode node = nodes.get(1 + random.nextInt(6));
			if (node.getParents().isEmpty()) {
				continue; // the junction tree takes such numbers only for nodes that are in one clique
			}
			ProbabilisticNode condition = (ProbabilisticNode) node.getParents().get(0);
			if (random.nextBoolean()) { // against the arc
				ProbabilisticNode child = node;
				node = condition;
				condition = child;
			}
			float[] numbers = new float[node.getStatesSize() * condition.getStatesSize()];
			for (int i = 0; i < condition.getStatesSize(); i++) {
				System.arraycopy(numbers(random, node.getStatesSize()), 0, numbers, i * node.getStatesSize(), node.getStatesSize());
			}
			node.addLikeliHood(numbers, new ArrayList<INode>(Arrays.asList(condition)));
			algorithm.propagate();
			compareCompiledAgain("network " + seed + ", " + node + " given " + condition);
		}
	}

	/** With a table that would get too large, a message in the user's language comes, and the network stays as it was. */
	@Test
	public void tooLargeATable() throws Exception {
		Locale original = Locale.getDefault();
		try {
			for (String language : new String[] { "en", "pt" }) {
				Locale.setDefault(new Locale(language));
				// Seen has ten parents that are also ancestors of Middle, through a chain. Middle comes before them, so its table
				// would get all ten, next to its own ten
				network = new ProbabilisticNetwork("large");
				ProbabilisticNode[] first = new ProbabilisticNode[11];
				ProbabilisticNode[] second = new ProbabilisticNode[11];
				ProbabilisticNode chain = null;
				for (int i = 0; i < 10; i++) {
					first[i] = add("First" + i, 2);
					second[i] = add("Second" + i, 2);
					chain = chain == null ? add("Chain0", 2, first[i]) : add("Chain" + i, 2, chain, first[i]);
				}
				second[10] = chain;
				first[10] = add("Middle", 2, second);
				ProbabilisticNode seen = add("Seen", 2, first);
				for (Node node : network.getNodes()) {
					PotentialTable table = ((ProbabilisticNode) node).getProbabilityFunction();
					for (int i = 0; i < table.tableSize(); i++) {
						table.setValue(i, Integer.bitCount(i) % 2 == 0 ? .6f : .4f);
					}
				}
				algorithm = new AutomaticAbsortionJunctionTreeOptionPanel().getInferenceAlgorithm();
				algorithm.setNetwork(network);
				algorithm.run();
				int arcs = network.getEdges().size();
				seen.addFinding(0);
				List<float[]> before = marginals();
				try {
					algorithm.propagate();
					fail("no message");
				} catch (IllegalStateException e) {
					assertTrue(e.getMessage(), e.getMessage().contains("Middle")
							&& e.getMessage().contains(language.equals("pt") ? "Nada foi alterado" : "Nothing was changed"));
				}
				assertEquals(32, network.getNodeCount());
				assertEquals(arcs, network.getEdges().size());
				assertTrue("the finding is still there", seen.hasEvidence());
				assertSame(language, before);
			}
		} finally {
			Locale.setDefault(original);
		}
	}
}
