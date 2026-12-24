package unbbayes.prs.bn.inference.extension.edge;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertSame;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.Clique;
import unbbayes.prs.bn.IncrementalJunctionTreeAlgorithm;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.numeric.NumericParser;
import unbbayes.prs.bn.numeric.NumericPart;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.bn.numeric.ParentTypes;
import unbbayes.prs.exception.InvalidParentException;

/**
 * The algorithms that work on copies of nodes keep the nodes' numeric part (#2803). The incremental junction tree is
 * tested here, not in its own module, which compiles against a released core that has no numeric part yet.
 */
public class CopiesKeepNumericPartTest {

	/** Any numeric part will do: a copy keeps it, whatever it says. */
	private static final NumericPart PART = NumericPart.discrete(NumericParser.discrete("bernoulli(0.5)",
			Arrays.asList("true", "false"), ParentTypes.of(Collections.<String, NumericType>emptyMap(),
					Collections.<String, List<String>>emptyMap())));

	/** The edge strength works on a copy of the network. */
	@Test
	public void theEdgeStrengthsNetwork() throws Exception {
		ProbabilisticNetwork net = chain(3);
		MutualInfoEdgeStrengthAlgorithm algorithm = new MutualInfoEdgeStrengthAlgorithm(new JunctionTreeAlgorithm());
		algorithm.backupAndCloneNet(net, true);
		for (Node node : net.getNodes()) {
			ProbabilisticNode copy = (ProbabilisticNode) algorithm.getNetBackup().getNode(node.getName());
			assertNotSame(node, copy);
			assertSame(node.getName(), PART, copy.getNumericPart());
		}
	}

	/**
	 * The incremental junction tree keeps a copy of the network it compiled, and compiles only the part near an edit
	 * again, from copies that it replaces with the network's own nodes.
	 */
	@Test
	public void theIncrementalJunctionTree() throws Exception {
		final int[] incremental = new int[1];
		class Algorithm extends IncrementalJunctionTreeAlgorithm {
			@Override
			protected void runDynamicJunctionTreeCompilation() throws InvalidParentException {
				incremental[0]++;
				super.runDynamicJunctionTreeCompilation();
			}

			ProbabilisticNetwork previous() {
				return getNetPreviousRun();
			}
		}
		Algorithm algorithm = new Algorithm();
		algorithm.setToHaltOnDynamicJunctionTreeFailure(true);
		algorithm.setDynamicJunctionTreeNetSizeThreshold(2);
		algorithm.setToCompileNormallyWhenTablesChange(false); // else a new arc compiles the whole network again (#578)
		ProbabilisticNetwork net = chain(8);
		algorithm.setNetwork(net);
		algorithm.run();
		append(net, 8);
		algorithm.setNetwork(net);
		algorithm.run();

		assertEquals("incremental compilations", 1, incremental[0]);
		for (Node node : net.getNodes()) {
			ProbabilisticNode copy = (ProbabilisticNode) algorithm.previous().getNode(node.getName());
			assertNotSame(node, copy);
			assertSame(node.getName(), PART, copy.getNumericPart());
			assertEquals(node.getName(), 0.5f, ((ProbabilisticNode) node).getMarginalAt(0), 1e-6f);
		}
		for (Clique clique : net.getJunctionTree().getCliques()) {
			for (Node node : clique.getNodesList()) {
				assertSame(node.getName(), PART, ((ProbabilisticNode) node).getNumericPart());
			}
		}
	}

	/** @return N0 -> N1 -> ..., with a numeric part on every node */
	private static ProbabilisticNetwork chain(int size) throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("chain");
		for (int i = 0; i < size; i++) {
			append(net, i);
		}
		return net;
	}

	private static void append(ProbabilisticNetwork net, int i) throws Exception {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName("N" + i);
		node.appendState("true");
		node.appendState("false");
		node.getProbabilityFunction().addVariable(node);
		node.setNumericPart(PART);
		net.addNode(node);
		if (i > 0) {
			net.addEdge(new Edge(net.getNode("N" + (i - 1)), node));
		}
		for (int cell = 0; cell < node.getProbabilityFunction().tableSize(); cell++) {
			node.getProbabilityFunction().setValue(cell, 0.5f);
		}
	}
}
