package unbbayes.prs.bn.inference.extension.edge;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Supplier;

import org.junit.Test;

import unbbayes.controller.SENController;
import unbbayes.gui.NetworkWindow;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ApproximateMutualInformationAlgorithmWrapper;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.inference.extension.JunctionTreeLPEAlgorithm;
import unbbayes.prs.bn.inference.extension.JunctionTreeMAPAlgorithm;
import unbbayes.util.extension.bn.inference.CPTMutualInformationAlgorithm;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;

/** <i>Remove evidence</i> in the window, on a node with an uncertain finding, with each algorithm of the plug-in (issue #4294). */
public class RemovedUncertainFindingTest {

	/** N1 and N2 are the parents of N3, so mutual information also adds an arc between them. The first two are the issue's. */
	private static ProbabilisticNetwork network() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("n");
		float[][] tables = { { .38f, .42f, .20f }, { .5f, .5f, .6f, .4f, .7f, .3f }, { .1f, .9f },
				{ .3f, .7f, .6f, .4f, .2f, .8f, .9f, .1f } };
		int[][] parents = { {}, { 0 }, {}, { 1, 2 } };
		for (int n = 0; n < tables.length; n++) {
			ProbabilisticNode node = new ProbabilisticNode();
			node.setName("N" + n);
			for (int s = 0; s < (n == 0 ? 3 : 2); s++) {
				node.appendState("s" + s);
			}
			PotentialTable table = node.getProbabilityFunction();
			table.addVariable(node);
			net.addNode(node);
			for (int p : parents[n]) {
				net.addEdge(new Edge(net.getNode("N" + p), node));
			}
			for (int i = 0; i < tables[n].length; i++) {
				table.setValue(i, tables[n][i]);
			}
		}
		return net;
	}

	/** The network as the user sees it: nodes, arcs, tables, probabilities and strengths. */
	private static Map<String, float[]> everything(ProbabilisticNetwork net, IInferenceAlgorithm algorithm) {
		Map<String, float[]> all = new TreeMap<>();
		for (Node each : net.getNodes()) {
			ProbabilisticNode node = (ProbabilisticNode) each;
			float[] shown = new float[node.getStatesSize()];
			for (int s = 0; s < shown.length; s++) {
				shown[s] = node.getMarginalAt(s);
			}
			all.put(node.getName(), shown);
			float[] table = new float[node.getProbabilityFunction().tableSize()];
			for (int i = 0; i < table.length; i++) {
				table[i] = node.getProbabilityFunction().getValue(i);
			}
			all.put(node.getName() + " table", table);
		}
		for (Edge edge : net.getEdges()) {
			Float strength = algorithm instanceof IEdgeStrengthAlgorithm ? ((IEdgeStrengthAlgorithm) algorithm).getStrength(edge) : null;
			all.put(edge.getOriginNode().getName() + " to " + edge.getDestinationNode().getName(),
					strength == null ? new float[0] : new float[] { strength });
		}
		return all;
	}

	private static NetworkWindow open(ProbabilisticNetwork net, IInferenceAlgorithm algorithm) throws Exception {
		NetworkWindow window = new NetworkWindow(net);
		window.getController().getSENController().setInferenceAlgorithm(algorithm);
		assertTrue(window.getController().compileNetwork());
		window.changeToPNCompilationPane();
		return window;
	}

	private static void same(String where, Map<String, float[]> expected, Map<String, float[]> shown) {
		assertEquals(where, expected.keySet(), shown.keySet());
		for (String each : expected.keySet()) {
			assertArrayEquals(where + ", " + each, expected.get(each), shown.get(each), 1e-5f);
		}
	}

	/** After <i>Remove evidence</i>, everything is as in a network that never had the finding; a finding on another node stays. */
	private static void check(Supplier<IInferenceAlgorithm> algorithms) throws Exception {
		OnEdt.run(() -> {
			List<Map<String, float[]>> right = new ArrayList<>();
			for (int other = 0; other < 2; other++) {
				ProbabilisticNetwork net = network();
				IInferenceAlgorithm algorithm = algorithms.get();
				SENController controller = open(net, algorithm).getController().getSENController();
				if (other == 1) {
					((ProbabilisticNode) net.getNode("N3")).addLikeliHood(new float[] { .7f, .3f });
				}
				controller.propagate();
				right.add(everything(net, algorithm));
			}
			ProbabilisticNetwork net = network();
			IInferenceAlgorithm algorithm = algorithms.get();
			SENController controller = open(net, algorithm).getController().getSENController();
			ProbabilisticNode n0 = (ProbabilisticNode) net.getNode("N0");
			n0.addLikeliHood(new float[] { 0, .9f, .1f });
			controller.propagate();
			assertEquals("the finding counts", 0, n0.getMarginalAt(0), 1e-6);
			controller.removeEvidence(n0);
			same("after Remove evidence", right.get(0), everything(net, algorithm));

			n0.addLikeliHood(new float[] { 0, .9f, .1f });
			((ProbabilisticNode) net.getNode("N3")).addLikeliHood(new float[] { .7f, .3f });
			controller.propagate();
			controller.removeEvidence(n0);
			same("with another finding", right.get(1), everything(net, algorithm));
		});
	}

	@Test
	public void mutualInformation() throws Exception {
		check(() -> new MutualInfoEdgeStrengthAlgorithm(new JunctionTreeAlgorithm()));
	}

	@Test
	public void mutualInformationFromTables() throws Exception {
		check(() -> new MutualInfoEdgeStrengthAlgorithm(new CPTMutualInformationAlgorithm(new JunctionTreeAlgorithm())));
	}

	@Test
	public void approximateMutualInformation() throws Exception {
		check(() -> new MutualInfoEdgeStrengthAlgorithm(new ApproximateMutualInformationAlgorithmWrapper(new JunctionTreeAlgorithm())));
	}

	@Test
	public void mostProbableExplanation() throws Exception {
		check(JunctionTreeMAPAlgorithm::new);
	}

	@Test
	public void leastProbableExplanation() throws Exception {
		check(JunctionTreeLPEAlgorithm::new);
	}

	/** It refuses uncertain findings, so nothing of one may be left once it is removed. */
	@Test
	public void bayesFactor() throws Exception {
		OnEdt.run(() -> {
			List<Map<String, float[]>> shown = new ArrayList<>();
			for (int round = 0; round < 2; round++) {
				ProbabilisticNetwork net = network();
				BayesFactorEdgeStrengthAlgorithm algorithm = new BayesFactorEdgeStrengthAlgorithm(new JunctionTreeAlgorithm());
				SENController controller = open(net, algorithm).getController().getSENController();
				algorithm.setMainVariable(net.getNode("N1"));
				ProbabilisticNode n0 = (ProbabilisticNode) net.getNode("N0");
				if (round == 1) {
					n0.addLikeliHood(new float[] { 0, .9f, .1f });
					try {
						algorithm.propagate();
						fail("not refused");
					} catch (IllegalArgumentException e) {
						controller.removeEvidence(n0);
					}
				}
				((ProbabilisticNode) net.getNode("N3")).addFinding(1);
				controller.propagate();
				shown.add(everything(net, algorithm));
			}
			same("after Remove evidence", shown.get(0), shown.get(1));
		});
	}
}
