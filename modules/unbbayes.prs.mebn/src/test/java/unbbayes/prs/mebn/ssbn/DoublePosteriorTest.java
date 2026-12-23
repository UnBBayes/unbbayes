package unbbayes.prs.mebn.ssbn;

import static org.junit.Assert.assertEquals;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * The double-precision pass on evidence below the range of doubles (#2792): a hub with many observed children, half of them
 * pointing to the hub's first state and half to its last. Every message favours one state, so the clique that receives them
 * underflows double unless its table is rescaled as the messages come in, and the pass then read the evidence as impossible.
 * The pass is {@link LogPosterior} since #2926.
 */
public class DoublePosteriorTest {

	private static ProbabilisticNode node(ProbabilisticNetwork net, String name) {
		ProbabilisticNode n = new ProbabilisticNode();
		n.setName(name);
		for (String s : new String[] { "a", "b", "c" }) {
			n.appendState(s);
		}
		n.getProbabilityFunction().addVariable(n);
		net.addNode(n);
		return n;
	}

	@Test
	public void evidenceBelowTheRangeOfDoublesIsAnswered() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("star");
		ProbabilisticNode hub = node(net, "Hub");
		PotentialTable prior = hub.getProbabilityFunction();
		for (int i = 0; i < 3; i++) {
			prior.setValue(i, 1f / 3);
		}
		int n = 1000;
		List<ProbabilisticNode> children = new ArrayList<ProbabilisticNode>();
		for (int k = 0; k < n; k++) {
			ProbabilisticNode c = node(net, "C" + k);
			net.addEdge(new Edge(hub, c));
			PotentialTable t = c.getProbabilityFunction();
			for (int h = 0; h < 3; h++) {
				for (int s = 0; s < 3; s++) {
					t.setValue(s + 3 * h, s == h ? 0.9f : 0.05f);
				}
			}
			children.add(c);
		}
		JunctionTreeAlgorithm jt = new JunctionTreeAlgorithm();
		jt.setNetwork(net);
		jt.run();
		for (int k = 0; k < n; k++) {
			children.get(k).addFinding(k % 2 == 0 ? 0 : 2);
		}
		// P(evidence) is about (0.9 x 0.05)^500 / 3, near 1e-674; the hub's posterior is a and c, even, with b about 1e-650 of them
		double[] p = LogPosterior.of(net, hub).posterior;
		assertEquals(0.5, p[0], 1e-12);
		assertEquals(0.0, p[1], 1e-12);
		assertEquals(0.5, p[2], 1e-12);
	}
}
