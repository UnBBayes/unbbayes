package unbbayes.gui.option.extension;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.inference.extension.edge.MutualInfoEdgeStrengthAlgorithm;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;

/** Absorption says which nodes the next update deletes, and asking changes nothing (#4599). */
public class AbsorptionNodesToBeRemovedTest {

	/** A chain X0 to X4 with three states each. */
	private static ProbabilisticNetwork network() throws Exception {
		ProbabilisticNetwork network = new ProbabilisticNetwork("chain");
		for (int i = 0; i < 5; i++) {
			ProbabilisticNode node = new ProbabilisticNode();
			node.setName("X" + i);
			for (int j = 0; j < 3; j++) {
				node.appendState("s" + j);
			}
			node.getProbabilityFunction().addVariable(node);
			network.addNode(node);
			if (i > 0) {
				network.addEdge(new Edge(network.getNode("X" + (i - 1)), node));
			}
			for (int cell = 0; cell < node.getProbabilityFunction().tableSize(); cell++) {
				node.getProbabilityFunction().setValue(cell, new float[] { .2f, .3f, .5f }[cell % 3]);
			}
		}
		return network;
	}

	private static ProbabilisticNode node(ProbabilisticNetwork network, String name) {
		return (ProbabilisticNode) network.getNode(name);
	}

	private static List<String> names(Iterable<? extends INode> nodes) {
		List<String> names = new ArrayList<String>();
		for (INode node : nodes) {
			names.add(node.getName());
		}
		return names;
	}

	/** Every node's name, parents, table, finding and probabilities. */
	private static String state(ProbabilisticNetwork network) {
		StringBuilder state = new StringBuilder();
		for (Node each : network.getNodes()) {
			ProbabilisticNode node = (ProbabilisticNode) each;
			state.append(node.getName()).append(names(node.getParentNodes())).append(node.hasEvidence());
			for (int cell = 0; cell < node.getProbabilityFunction().tableSize(); cell++) {
				state.append(' ').append(node.getProbabilityFunction().getValue(cell));
			}
			for (int j = 0; j < node.getStatesSize(); j++) {
				state.append(' ').append(node.getMarginalAt(j));
			}
		}
		return state.toString();
	}

	/** Asks, checks that nothing changed, updates, and compares the answer with the nodes that are gone. */
	private static List<String> askAndUpdate(IInferenceAlgorithm algorithm, ProbabilisticNetwork network) {
		String before = state(network);
		List<String> said = names(algorithm.getNodesToBeRemoved());
		assertEquals(before, state(network));
		List<String> gone = names(network.getNodes());
		algorithm.propagate();
		gone.removeAll(names(network.getNodes()));
		assertEquals(gone, said);
		return said;
	}

	private static void check(IInferenceAlgorithm algorithm) throws Exception {
		assertTrue(algorithm.getNodesToBeRemoved().isEmpty()); // no network yet
		ProbabilisticNetwork network = network();
		algorithm.setNetwork(network);
		algorithm.run();
		assertEquals("[]", askAndUpdate(algorithm, network).toString()); // no finding

		node(network, "X0").addFinding(1);
		node(network, "X1").addFinding(0, true); // "not this state": stays
		node(network, "X2").addLikeliHood(new float[] { .5f, .3f, .2f }); // stays
		node(network, "X4").addFinding(2);
		assertEquals("[X0, X4]", askAndUpdate(algorithm, network).toString());
	}

	@Test
	public void absorption() throws Exception {
		check(new AutomaticAbsortionJunctionTreeOptionPanel().getInferenceAlgorithm());
	}

	/** The edge strength passes on the answer of the algorithm that gets the evidence. */
	@Test
	public void passedOnByTheEdgeStrength() throws Exception {
		final List<INode> nodes = new ArrayList<INode>(network().getNodes());
		assertEquals(nodes, new MutualInfoEdgeStrengthAlgorithm(new JunctionTreeAlgorithm() {
			@Override
			public List<INode> getNodesToBeRemoved() {
				return nodes;
			}
		}).getNodesToBeRemoved());
	}
}
