package unbbayes.prs.bn.inference.extension.edge;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * The strength by Bayes factor of an arc into a node with two parents, where the table rules out the main states or gives
 * them a probability of about a millionth (#4865). Such a table is read through an approximate joint probability, which
 * used to put a millionth in the place of each zero.
 */
public class BayesFactorImpossibleStateTest {

	@Test
	public void aStateThatCantBeIsMinusInfinity() throws Exception {
		assertEquals(Float.NEGATIVE_INFINITY, strength(0f, 0.5f), 0f);
	}

	/** 0 / 0: the grass is never wet, so the sprinkler makes no difference. */
	@Test
	public void aStateThatCantBeWhateverTheOriginDoesIsNoInfluence() throws Exception {
		assertEquals(0f, strength(0f, 0f), 1e-3f);
	}

	/** A small probability is not a zero: log2(P(wet | on) / P(wet | off)). */
	@Test
	public void aStateOfAboutAMillionthKeepsItsStrength() throws Exception {
		for (float small : new float[] { 1e-6f, 2e-7f }) {
			assertEquals("P " + small, Math.log(small / 0.5) / Math.log(2), strength(small, 0.5f), 1e-3);
		}
	}

	/**
	 * @param wetIfOn P(wet | sprinkler on), whatever the rain
	 * @param wetIfOff P(wet | sprinkler off), whatever the rain
	 * @return the strength of the arc from the sprinkler to the grass, with the finding <i>on</i> and the main state
	 *         <i>wet</i>
	 */
	private static float strength(float wetIfOn, float wetIfOff) throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("grass");
		ProbabilisticNode sprinkler = node(net, "Sprinkler", "on", "off");
		ProbabilisticNode rain = node(net, "Rain", "yes", "no");
		ProbabilisticNode grass = node(net, "Grass", "wet", "dry");
		Edge edge = new Edge(sprinkler, grass);
		net.addEdge(edge);
		net.addEdge(new Edge(rain, grass));
		fill(sprinkler, 0.5f, 0.5f);
		fill(rain, 0.5f, 0.5f);
		// the grass first, then the sprinkler, then the rain
		fill(grass, wetIfOn, 1 - wetIfOn, wetIfOff, 1 - wetIfOff, wetIfOn, 1 - wetIfOn, wetIfOff, 1 - wetIfOff);

		BayesFactorEdgeStrengthAlgorithm algorithm = new BayesFactorEdgeStrengthAlgorithm(new JunctionTreeAlgorithm());
		algorithm.setNetwork(net);
		algorithm.setMainVariable(grass);
		algorithm.getMainStates().put(grass, 0);
		algorithm.run();
		sprinkler.addFinding(0);
		algorithm.propagate();
		return algorithm.getStrength(edge);
	}

	private static ProbabilisticNode node(ProbabilisticNetwork net, String name, String... states) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		for (String state : states) {
			node.appendState(state);
		}
		node.getProbabilityFunction().addVariable(node);
		net.addNode(node);
		return node;
	}

	private static void fill(ProbabilisticNode node, float... cells) {
		for (int i = 0; i < cells.length; i++) {
			node.getProbabilityFunction().setValue(i, cells[i]);
		}
	}
}
