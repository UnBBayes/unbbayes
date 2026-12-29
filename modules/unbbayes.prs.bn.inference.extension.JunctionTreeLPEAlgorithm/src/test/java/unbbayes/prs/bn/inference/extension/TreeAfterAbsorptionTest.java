package unbbayes.prs.bn.inference.extension;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.bn.JunctionTree;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/** Junction Tree compiles with the core's tree also after automatic absorption compiled the same network (issue #4434). */
public class TreeAfterAbsorptionTest {

	@Test
	public void junctionTreeAfterAbsorption() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("n");
		ProbabilisticNode[] nodes = new ProbabilisticNode[2];
		for (int n = 0; n < nodes.length; n++) {
			nodes[n] = new ProbabilisticNode();
			nodes[n].setName("N" + n);
			nodes[n].appendState("s0");
			nodes[n].appendState("s1");
			nodes[n].getProbabilityFunction().addVariable(nodes[n]);
			net.addNode(nodes[n]);
		}
		net.addEdge(new Edge(nodes[0], nodes[1]));
		float[][] tables = { { .2f, .8f }, { .9f, .1f, .3f, .7f } };
		for (int n = 0; n < nodes.length; n++) {
			for (int c = 0; c < tables[n].length; c++) {
				nodes[n].getProbabilityFunction().setValue(c, tables[n][c]);
			}
		}
		AbsorptionJunctionTreeAlgorithm absorption = new AbsorptionJunctionTreeAlgorithm();
		absorption.setNet(net);
		absorption.run();

		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
		algorithm.run();

		assertEquals(JunctionTree.class, net.getJunctionTree().getClass());
		assertEquals(.2f * .9f + .8f * .3f, nodes[1].getMarginalAt(0), 1e-6f);
	}
}
