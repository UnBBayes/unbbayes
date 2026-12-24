package unbbayes.prs.bn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.INode;

/**
 * Likelihood evidence in the approximate tree of {@link IncrementalJunctionTreeAlgorithm}, also when no clique holds a
 * node and its condition (#3738). Entered, replaced and taken back in any order, it gives the same as a new network that
 * gets all of it at once, and is close to the sum over all combinations.
 * <p>
 * The network has a loop: N0 is the parent of N1 and N2, N1 of N3, N2 of N4, and N3 and N4 are the parents of N5. With a
 * limit of 4 cells for a clique, the loop stays in the tree.
 */
public class ApproximateTreeEvidenceTest {

	private static final int[][] PARENTS = { {}, { 0 }, { 0 }, { 1 }, { 2 }, { 3, 4 } };

	/** A value for each state of the node and, if there is a condition, for each state of that node; -1 for none. */
	private static final class Evidence {
		private final int condition;
		private final float[] values;

		private Evidence(int condition, float[] values) {
			this.condition = condition;
			this.values = values;
		}
	}

	/** The network with its tables and evidence beside it, so that the right answer doesn't come from the engine. */
	private static final class Case {
		private final float[][] tables;
		private final ProbabilisticNetwork net = new ProbabilisticNetwork("loop");
		private final List<ProbabilisticNode> nodes = new ArrayList<ProbabilisticNode>();
		private final Map<Integer, Evidence> evidence = new LinkedHashMap<Integer, Evidence>();
		private final IncrementalJunctionTreeAlgorithm algorithm;

		private Case(float[][] tables) throws Exception {
			this.tables = tables;
			for (int i = 0; i < PARENTS.length; i++) {
				ProbabilisticNode node = new ProbabilisticNode();
				node.setName("N" + i);
				node.appendState("yes");
				node.appendState("no");
				node.getProbabilityFunction().addVariable(node);
				net.addNode(node);
				nodes.add(node);
				for (int parent : PARENTS[i]) {
					net.addEdge(new Edge(nodes.get(parent), node));
				}
				for (int cell = 0; cell < tables[i].length; cell++) {
					node.getProbabilityFunction().setValue(cell, tables[i][cell]);
				}
			}
			algorithm = new IncrementalJunctionTreeAlgorithm(net);
			algorithm.setToCreateVirtualNode(true);
			algorithm.setLoopyBPCliqueSizeThreshold(4);
			algorithm.run();
			assertTrue("the tree is the approximate one", tree().isLoopy());
			tree().setMaxLoopyBPIteration(1000); // with core 4.49.0, rounding can keep it from settling for seconds
		}

		private LoopyJunctionTree tree() {
			return (LoopyJunctionTree) net.getJunctionTree();
		}

		/** Replaces the evidence that the node had. */
		private void enter(int node, Evidence of) {
			evidence.remove(node);
			evidence.put(node, of);
			List<INode> condition = new ArrayList<INode>();
			if (of.condition >= 0) {
				condition.add(nodes.get(of.condition));
			}
			nodes.get(node).addLikeliHood(of.values.clone(), condition.isEmpty() ? null : condition);
		}

		private void takeBack(int node) {
			nodes.get(node).resetLikelihood();
			nodes.get(node).resetEvidence();
			algorithm.removeVirtualNodes(nodes.get(node));
			evidence.remove(node);
		}

		/** @return P(yes) of each node, from the engine */
		private double[] propagate() {
			algorithm.propagate();
			double[] ret = new double[nodes.size()];
			for (int i = 0; i < ret.length; i++) {
				ret[i] = nodes.get(i).getMarginalAt(0);
			}
			return ret;
		}

		/** @return the same from a new network that gets all the evidence at once */
		private double[] fromNewNetwork() throws Exception {
			Case other = new Case(tables);
			for (Map.Entry<Integer, Evidence> each : evidence.entrySet()) {
				other.enter(each.getKey(), each.getValue());
			}
			return other.propagate();
		}

		/** @return the same from the sum over all combinations */
		private double[] exact() {
			double[] yes = new double[PARENTS.length];
			double total = 0;
			for (int states = 0; states < 1 << PARENTS.length; states++) {
				double weight = 1;
				for (int i = 0; i < PARENTS.length; i++) {
					int cell = states >> i & 1;
					int step = 2;
					for (int parent : PARENTS[i]) {
						cell += step * (states >> parent & 1);
						step *= 2;
					}
					weight *= tables[i][cell];
					Evidence of = evidence.get(i);
					if (of != null) {
						weight *= of.values[(states >> i & 1) + (of.condition < 0 ? 0 : 2 * (states >> of.condition & 1))];
					}
				}
				total += weight;
				for (int i = 0; i < yes.length; i++) {
					yes[i] += (states >> i & 1) == 0 ? weight : 0;
				}
			}
			for (int i = 0; i < yes.length; i++) {
				yes[i] /= total;
			}
			return yes;
		}

		private void assertNumbersAreUnique(String message) {
			Set<Integer> numbers = new HashSet<Integer>();
			for (Clique clique : tree().getCliques()) {
				assertTrue(message + ": a clique's number is its own", numbers.add(clique.getInternalIdentificator()));
			}
			for (Separator separator : tree().getSeparators()) {
				assertTrue(message + ": a separator's number is its own", numbers.add(separator.getInternalIdentificator()));
			}
		}
	}

	private static Case example() throws Exception {
		return new Case(new float[][] { { 0.7f, 0.3f }, { 0.2f, 0.8f, 0.6f, 0.4f }, { 0.7f, 0.3f, 0.4f, 0.6f },
				{ 0.9f, 0.1f, 0.3f, 0.7f }, { 0.2f, 0.8f, 0.5f, 0.5f }, { 0.1f, 0.9f, 0.6f, 0.4f, 0.7f, 0.3f, 0.2f, 0.8f } });
	}

	private static void assertClose(String message, double[] expected, double[] actual, double tolerance) {
		for (int i = 0; i < expected.length; i++) {
			assertEquals(message + ", N" + i, expected[i], actual[i], tolerance);
		}
	}

	/** No clique holds N1 and N2, nor N3 and N4. */
	@Test
	public void evidenceStaysWhenOtherEvidenceIsReplacedOrTakenBack() throws Exception {
		Case loop = example();
		loop.enter(1, new Evidence(2, new float[] { 0.9f, 0.1f, 0.3f, 0.8f }));
		assertClose("N1 given N2", loop.exact(), loop.propagate(), 0.05);
		loop.enter(3, new Evidence(4, new float[] { 0.2f, 0.6f, 0.7f, 0.1f }));
		assertClose("and N3 given N4", loop.fromNewNetwork(), loop.propagate(), 1e-3);
		loop.enter(1, new Evidence(2, new float[] { 0.1f, 0.5f, 0.9f, 0.2f }));
		assertClose("N1 replaced", loop.fromNewNetwork(), loop.propagate(), 1e-3);
		loop.assertNumbersAreUnique("N1 replaced");
		loop.takeBack(1);
		assertClose("N1 taken back", loop.fromNewNetwork(), loop.propagate(), 1e-3);
		assertClose("only N3 given N4", loop.exact(), loop.propagate(), 0.05);
	}

	/** The second time, the first one's temporary clique held both nodes, and Core refuses to use that one. */
	@Test
	public void theSameEvidenceCanBeEnteredTwice() throws Exception {
		Case loop = example();
		Evidence same = new Evidence(2, new float[] { 0.9f, 0.1f, 0.3f, 0.8f });
		loop.enter(1, same);
		double[] first = loop.propagate();
		loop.enter(1, same);
		assertClose("entered twice", first, loop.propagate(), 1e-3);
		// the same two nodes the other way round, while the temporary clique of the first is there
		loop.enter(2, new Evidence(1, new float[] { 0.5f, 0.4f, 0.2f, 0.6f }));
		assertClose("N2 given N1 too", loop.fromNewNetwork(), loop.propagate(), 1e-3);
		loop.takeBack(1);
		assertClose("only N2 given N1", loop.fromNewNetwork(), loop.propagate(), 1e-3);
	}

	@Test
	public void randomSequencesAgreeWithANewNetwork() throws Exception {
		double error = 0;
		int steps = 0;
		int apart = 0;
		for (int seed = 0; seed < 100; seed++) {
			Random random = new Random(seed * 7919L + 3);
			float[][] tables = new float[PARENTS.length][];
			for (int i = 0; i < tables.length; i++) {
				tables[i] = new float[2 << PARENTS[i].length];
				for (int cell = 0; cell < tables[i].length; cell += 2) {
					tables[i][cell] = (1 + random.nextInt(9)) / 10f;
					tables[i][cell + 1] = 1 - tables[i][cell];
				}
			}
			Case each = new Case(tables);
			int cliques = each.tree().getCliques().size();
			int separators = each.tree().getSeparators().size();
			for (int step = 0; step < 8; step++) {
				String message = "network " + seed + ", step " + step;
				int node = random.nextInt(PARENTS.length);
				if (each.evidence.containsKey(node) && random.nextBoolean()) {
					each.takeBack(node);
				} else {
					int condition = random.nextInt(3) == 0 ? -1 : (node + 1 + random.nextInt(PARENTS.length - 1)) % PARENTS.length;
					float[] values = new float[condition < 0 ? 2 : 4];
					for (int i = 0; i < values.length; i++) {
						values[i] = (1 + random.nextInt(9)) / 10f;
					}
					each.enter(node, new Evidence(condition, values));
					apart += condition < 0 ? 0 : 1;
				}
				double[] shown = each.propagate();
				assertClose(message, each.fromNewNetwork(), shown, 2e-3);
				each.assertNumbersAreUnique(message);
				double[] exact = each.exact();
				double largest = 0;
				for (int i = 0; i < exact.length; i++) {
					largest = Math.max(largest, Math.abs(exact[i] - shown[i]));
				}
				error += largest;
				steps++;
			}
			for (int node = 0; node < PARENTS.length; node++) {
				each.takeBack(node);
			}
			assertEquals("nothing temporary is left", cliques, each.tree().getCliques().size());
			assertEquals("nothing temporary is left", separators, each.tree().getSeparators().size());
			for (Clique clique : each.tree().getCliques()) {
				assertTrue("no clique has a child that is gone", each.tree().getCliques().containsAll(clique.getChildren()));
			}
		}
		assertTrue("many depend on another node", apart > 300);
		assertTrue("the approximation is close: " + error / steps, error / steps < 0.02);
	}
}
