package unbbayes.io;

import static org.junit.Assert.assertEquals;

import java.io.File;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * Issue #260 (SourceForge bug 197): the ticket asked to disable Save while the window is in compilation mode, because a
 * compiled network might not be saved properly. Saving after the network was compiled, with evidence propagated, writes the
 * same network as saving before: the file holds the structure and the probability tables, not the compiled state, so the
 * network reloads equal.
 */
public class SaveAfterCompileTest {

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	@Test
	public void aCompiledNetworkWithEvidenceSavesAndReloadsEqual() throws Exception {
		File asia = new File("examples/bn/net/asia.net");
		ProbabilisticNetwork before = (ProbabilisticNetwork) new NetIO().load(asia);
		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(asia);
		JunctionTreeAlgorithm jt = new JunctionTreeAlgorithm();
		jt.setNetwork(net);
		jt.run(); // compilation mode
		ProbabilisticNode x = (ProbabilisticNode) net.getNode("X");
		x.addFinding(0);
		net.updateEvidences(); // evidence propagated, as in compilation mode

		File out = new File(folder.getRoot(), "asia-saved.net");
		new NetIO().save(out, net);
		ProbabilisticNetwork after = (ProbabilisticNetwork) new NetIO().load(out);

		assertEquals(before.getNodeCount(), after.getNodeCount());
		for (Node n : before.getNodes()) {
			ProbabilisticNode a = (ProbabilisticNode) after.getNode(n.getName());
			ProbabilisticNode b = (ProbabilisticNode) n;
			assertEquals(n.getName() + " states", b.getStatesSize(), a.getStatesSize());
			assertEquals(n.getName() + " parents", b.getParentNodes().size(), a.getParentNodes().size());
			PotentialTable tb = b.getProbabilityFunction(), ta = a.getProbabilityFunction();
			assertEquals(n.getName() + " table size", tb.tableSize(), ta.tableSize());
			for (int i = 0; i < tb.tableSize(); i++) {
				assertEquals(n.getName() + " cell " + i, tb.getValue(i), ta.getValue(i), 1e-6);
			}
		}
	}
}
