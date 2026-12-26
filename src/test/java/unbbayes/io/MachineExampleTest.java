package unbbayes.io;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.HashMap;
import java.util.Map;

import org.junit.Before;
import org.junit.Test;

import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.numeric.NumericEvidence;
import unbbayes.prs.bn.numeric.NumericFinding;

/**
 * The example with numbers in File &gt; Open Example (#3600) is the network of the tutorial "Build a network with a number in it": the
 * same names, units and distributions, and the answers of its section 8.
 */
public class MachineExampleTest {

	private ProbabilisticNetwork network;
	private final Map<ProbabilisticNode, NumericFinding> observed = new HashMap<ProbabilisticNode, NumericFinding>();

	@Before
	public void open() throws Exception {
		NetIO io = new NetIO();
		network = (ProbabilisticNetwork) io.load(new File("release-examples/bn/net/machine.net"));
		assertTrue("nothing had to be repaired: " + io.getLoadWarnings(), io.getLoadWarnings().isEmpty());
	}

	private ProbabilisticNode node(String name) {
		return (ProbabilisticNode) network.getNode(name);
	}

	/** @return the chance of the node's first state, in percent */
	private double chance(String asked, String found) throws Exception {
		NumericEvidence question = NumericEvidence.of(network, observed);
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(question.getNetwork());
		algorithm.run();
		question.enter();
		if (found != null) {
			((ProbabilisticNode) question.copyOf(node(found))).addFinding(0);
		}
		algorithm.propagate();
		question.check(algorithm);
		return 100 * question.beliefs(node(asked))[0];
	}

	@Test
	public void itHasTheNodesOfTheTutorial() {
		assertEquals(4, network.getNodeCount());
		assertEquals("yes", node("Faulty").getStateAt(0));
		assertEquals("on", node("Alarm").getStateAt(0));
		assertEquals("kW", node("Load").getNumericPart().getType().getUnit());
		assertEquals("\u00b0C", node("Temperature").getNumericPart().getType().getUnit());
		assertEquals("truncate(normal(mean: 60, sd: 15), 0, 100)", node("Load").getNumericPart().getDistribution().toString());
		assertEquals("case { Faulty = yes -> truncate(normal(mean: 95, sd: 10), 0, 200); "
				+ "else -> truncate(normal(mean: 40 + 0.5 * Load, sd: 5), 0, 200) }",
				node("Temperature").getNumericPart().getDistribution().toString());
	}

	@Test
	public void itGivesTheAnswersOfTheTutorial() throws Exception {
		assertEquals(10, chance("Faulty", null), 0.005);
		assertEquals(7.84, chance("Alarm", null), 0.005);
		assertEquals(88.18, chance("Faulty", "Alarm"), 0.005);
		observed.put(node("Temperature"), NumericFinding.value(88));
		assertEquals(36.9, chance("Faulty", null), 0.05);
		observed.put(node("Load"), NumericFinding.value(60));
		assertEquals(96.59, chance("Faulty", null), 0.005);
	}
}
