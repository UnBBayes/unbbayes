package unbbayes.prs.bn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.io.NetIO;
import unbbayes.prs.Graph;
import unbbayes.prs.INode;
import unbbayes.prs.Node;

/**
 * Likelihood evidence entered without a virtual node must not be multiplied into a separator
 * (issue #814).
 * <br/><br/>
 * When {@link JunctionTreeAlgorithm#addVirtualNode(Graph, List)} fails (always for influence
 * diagrams), {@link JunctionTreeAlgorithm#DEFAULT_INFERENCE_ALGORITHM_LISTENER} falls back to
 * multiplying the likelihood vector λ into the node's associated table. Nodes are associated
 * with their smallest separator when they have one, and a separator sits in the denominator of
 * the Hugin invariant, so the vector used to act as 1/λ. These tests compare the posteriors with
 * exact enumeration of the joint distribution, with the likelihood multiplied in.
 */
public class LikelihoodEvidenceSeparatorTest {

	/** Single-precision propagation versus double-precision enumeration. */
	private static final double TOLERANCE = 1e-6;

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	/**
	 * A junction tree algorithm whose virtual-node path always fails, so that likelihoods take
	 * the fallback path of the default listener, as they do in influence diagrams.
	 */
	private static class NoVirtualNodeJunctionTreeAlgorithm extends JunctionTreeAlgorithm {
		@Override
		public INode addVirtualNode(Graph graph, List<INode> parentNodes) throws Exception {
			throw new IllegalArgumentException("virtual nodes disabled by the test");
		}
	}

	/**
	 * Asia with λ = (0.8, 0.2) on E, which is associated with a separator. Before the fix the
	 * fallback gave P(E = yes) = 0.017035272 (the answer for 1/λ) instead of 0.2170912.
	 */
	@Test
	public void likelihoodFallbackOnSeparatorNodeMatchesEnumeration() throws Exception {
		ProbabilisticNetwork net = loadAsia();
		JunctionTreeAlgorithm algorithm = new NoVirtualNodeJunctionTreeAlgorithm();
		algorithm.setNetwork(net);
		algorithm.run();
		ProbabilisticNode e = (ProbabilisticNode) net.getNode("E");
		// precondition of the bug: E's table is a separator
		assertTrue("E should be associated with a separator, got " + e.getAssociatedClique(),
				e.getAssociatedClique() instanceof Separator);

		float[] likelihood = { 0.8f, 0.2f };
		e.addLikeliHood(likelihood);
		algorithm.propagate();

		Map<String, Integer> hard = new HashMap<String, Integer>();
		Map<String, double[]> expected = enumerate(loadAsia(), hard, "E", likelihood);
		assertEquals("P(E = yes) from the review's repro", 0.2170912, expected.get("E")[0], TOLERANCE);
		assertMarginals(net, expected);
	}

	/**
	 * Asia with λ on X, which is associated with a clique: the fallback was already right there,
	 * and must stay right.
	 */
	@Test
	public void likelihoodFallbackOnCliqueNodeMatchesEnumeration() throws Exception {
		ProbabilisticNetwork net = loadAsia();
		JunctionTreeAlgorithm algorithm = new NoVirtualNodeJunctionTreeAlgorithm();
		algorithm.setNetwork(net);
		algorithm.run();
		ProbabilisticNode x = (ProbabilisticNode) net.getNode("X");
		assertTrue(x.getAssociatedClique() instanceof Clique);

		float[] likelihood = { 0.8f, 0.2f };
		x.addLikeliHood(likelihood);
		algorithm.propagate();

		assertMarginals(net, enumerate(loadAsia(), new HashMap<String, Integer>(), "X", likelihood));
	}

	/**
	 * Likelihood on a separator node together with a hard finding elsewhere, through the
	 * fallback: both must be applied once and in the right direction.
	 */
	@Test
	public void likelihoodFallbackWithHardFindingMatchesEnumeration() throws Exception {
		ProbabilisticNetwork net = loadAsia();
		JunctionTreeAlgorithm algorithm = new NoVirtualNodeJunctionTreeAlgorithm();
		algorithm.setNetwork(net);
		algorithm.run();

		float[] likelihood = { 0.3f, 0.9f };
		((ProbabilisticNode) net.getNode("L")).addLikeliHood(likelihood);
		((ProbabilisticNode) net.getNode("X")).addFinding(0);
		algorithm.propagate();

		Map<String, Integer> hard = new HashMap<String, Integer>();
		hard.put("X", 0);
		assertMarginals(net, enumerate(loadAsia(), hard, "L", likelihood));
	}

	/**
	 * Hard findings on nodes associated with separators (E, T, B, L in Asia) keep working: they
	 * still go into the separator and rely on the x/0 = 0 rule of the absorption.
	 */
	@Test
	public void hardFindingsOnSeparatorNodesMatchEnumeration() throws Exception {
		for (String name : new String[] { "E", "T", "B", "L" }) {
			for (int state = 0; state < 2; state++) {
				ProbabilisticNetwork net = loadAsia();
				JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
				algorithm.run();
				ProbabilisticNode node = (ProbabilisticNode) net.getNode(name);
				assertTrue(name + " should be associated with a separator",
						node.getAssociatedClique() instanceof Separator);
				node.addFinding(state);
				// the hard finding (a 0/1 vector until propagation) stays in the separator
				assertTrue(node.getCliqueForEvidence() instanceof Separator);
				algorithm.propagate();

				Map<String, Integer> hard = new HashMap<String, Integer>();
				hard.put(name, state);
				assertMarginals(net, enumerate(loadAsia(), hard, null, null));
			}
		}
	}

	/**
	 * A negative finding (E is not "yes") is a 0/1 vector too and keeps working in a separator.
	 */
	@Test
	public void negativeFindingOnSeparatorNodeMatchesEnumeration() throws Exception {
		ProbabilisticNetwork net = loadAsia();
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
		algorithm.run();
		((ProbabilisticNode) net.getNode("E")).addFinding(0, true);
		algorithm.propagate();

		Map<String, Integer> hard = new HashMap<String, Integer>();
		hard.put("E", 1);
		assertMarginals(net, enumerate(loadAsia(), hard, null, null));
	}

	/**
	 * Influence diagram A → B → C, decision D observing C, utility U(A, D). Its strong junction
	 * tree is {A, B, C} – {A, C} – {A, C, D}, so A is associated with the separator {A, C}.
	 * {@link JunctionTreeAlgorithm#addVirtualNode(Graph, List)} always throws for influence
	 * diagrams, so a likelihood on A takes the fallback path with the plain algorithm. The chance
	 * nodes do not depend on the decision, so their posteriors are those of the Bayesian network
	 * A → B → C.
	 */
	@Test
	public void likelihoodOnSeparatorNodeOfInfluenceDiagramMatchesEnumeration() throws Exception {
		File file = writeInfluenceDiagram();
		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(file);
		assertTrue(net.isID());
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
		algorithm.run();
		ProbabilisticNode a = (ProbabilisticNode) net.getNode("A");
		assertTrue("A should be associated with a separator, got " + a.getAssociatedClique(),
				a.getAssociatedClique() instanceof Separator);

		float[] likelihood = { 0.9f, 0.15f };
		a.addLikeliHood(likelihood);
		algorithm.propagate();

		Map<String, double[]> expected = enumerate((ProbabilisticNetwork) new NetIO().load(file),
				new HashMap<String, Integer>(), "A", likelihood);
		assertMarginals(net, expected);
	}

	// ------------------------------------------------------------------ helpers

	private ProbabilisticNetwork loadAsia() throws Exception {
		File asia = new File(getClass().getResource("/testCases/asia.net").toURI());
		return (ProbabilisticNetwork) new NetIO().load(asia);
	}

	private File writeInfluenceDiagram() throws Exception {
		String text = "net\n{\n}\n"
				+ "node A\n{\n states = (\"a0\" \"a1\");\n}\n"
				+ "node B\n{\n states = (\"b0\" \"b1\");\n}\n"
				+ "node C\n{\n states = (\"c0\" \"c1\");\n}\n"
				+ "decision D\n{\n states = (\"d0\" \"d1\");\n}\n"
				+ "utility U\n{\n}\n"
				+ "potential (A)\n{\n data = ( 0.3 0.7 );\n}\n"
				+ "potential (B | A)\n{\n data = (( 0.9 0.1 ) ( 0.2 0.8 ));\n}\n"
				+ "potential (C | B)\n{\n data = (( 0.6 0.4 ) ( 0.25 0.75 ));\n}\n"
				+ "potential (D | C)\n{\n}\n"
				+ "potential (U | A D)\n{\n data = (( 10.0 0.0 ) ( 2.0 8.0 ));\n}\n";
		File file = folder.newFile("small-id.net");
		Writer writer = new OutputStreamWriter(new FileOutputStream(file), "UTF-8");
		try {
			writer.write(text);
		} finally {
			writer.close();
		}
		return file;
	}

	/** Compares the marginal of every chance node with the enumeration. */
	private static void assertMarginals(ProbabilisticNetwork net, Map<String, double[]> expected) {
		assertTrue(!expected.isEmpty());
		for (Map.Entry<String, double[]> entry : expected.entrySet()) {
			TreeVariable node = (TreeVariable) net.getNode(entry.getKey());
			assertNotNull(entry.getKey(), node);
			for (int i = 0; i < entry.getValue().length; i++) {
				assertEquals("P(" + entry.getKey() + " = " + node.getStateAt(i) + ")",
						entry.getValue()[i], node.getMarginalAt(i), TOLERANCE);
			}
		}
	}

	/**
	 * Posterior marginals of the chance nodes by summing the joint distribution over every
	 * configuration, in double precision.
	 *
	 * @param net : a freshly loaded network (its CPTs untouched by compilation)
	 * @param hard : hard findings (node name to state index)
	 * @param likelihoodNode : name of the node carrying a likelihood; may be null
	 * @param likelihood : the likelihood vector of that node; may be null
	 * @return marginals by node name
	 */
	private static Map<String, double[]> enumerate(ProbabilisticNetwork net, Map<String, Integer> hard,
			String likelihoodNode, float[] likelihood) {
		List<ProbabilisticNode> nodes = new ArrayList<ProbabilisticNode>();
		for (Node node : net.getNodes()) {
			if (node instanceof ProbabilisticNode) {
				nodes.add((ProbabilisticNode) node);
			}
		}
		Map<INode, Integer> index = new HashMap<INode, Integer>();
		for (int i = 0; i < nodes.size(); i++) {
			index.put(nodes.get(i), i);
		}
		double[][] sums = new double[nodes.size()][];
		for (int i = 0; i < nodes.size(); i++) {
			sums[i] = new double[nodes.get(i).getStatesSize()];
		}
		double total = 0;
		int[] states = new int[nodes.size()];
		while (true) {
			double weight = 1;
			for (int i = 0; i < nodes.size() && weight != 0; i++) {
				ProbabilisticNode node = nodes.get(i);
				Integer finding = hard.get(node.getName());
				if (finding != null && finding.intValue() != states[i]) {
					weight = 0;
					break;
				}
				if (node.getName().equals(likelihoodNode)) {
					weight *= likelihood[states[i]];
				}
				PotentialTable cpt = node.getProbabilityFunction();
				int[] coordinate = new int[cpt.getVariablesSize()];
				for (int k = 0; k < coordinate.length; k++) {
					coordinate[k] = states[index.get(cpt.getVariableAt(k))];
				}
				weight *= cpt.getValue(coordinate);
			}
			total += weight;
			for (int i = 0; i < nodes.size(); i++) {
				sums[i][states[i]] += weight;
			}
			// next configuration (odometer)
			int i = 0;
			while (i < states.length && ++states[i] == nodes.get(i).getStatesSize()) {
				states[i] = 0;
				i++;
			}
			if (i == states.length) {
				break;
			}
		}
		Map<String, double[]> marginals = new HashMap<String, double[]>();
		for (int i = 0; i < nodes.size(); i++) {
			for (int s = 0; s < sums[i].length; s++) {
				sums[i][s] /= total;
			}
			marginals.put(nodes.get(i).getName(), sums[i]);
		}
		return marginals;
	}
}
