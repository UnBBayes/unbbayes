package unbbayes.prs.bn.inference.extension.edge;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * The strength of an arc by Bayes factor is right also when a state has a probability near 1. The probability of the other
 * states used to be 1 minus that one in float, which has few digits left there (issue #4372).
 */
public class BayesFactorNearOneTest {

	private static final double TOLERANCE = 1e-4;
	private static final float[] PROBABILITIES = { 0.01f, 1e-4f, 1e-5f, 1e-7f };

	/** The issue's example: only the alarm's table counts, however rarely the valve is broken. */
	@Test
	public void theStrengthDoesNotDependOnHowRareTheOtherStateIs() throws Exception {
		for (float broken : PROBABILITIES) {
			for (boolean useCliques : new boolean[] { true, false }) {
				float strength = strength(new float[] { 1 - broken, broken }, new float[] { 0.2f, 0.8f, 0.9f, 0.1f }, true, useCliques);
				assertEquals("broken " + broken + ", cliques " + useCliques, log2(0.2 / 0.9), strength, TOLERANCE);
			}
		}
	}

	/** The finding is the effect, and its other state is rare. */
	@Test
	public void anEffectThatIsAlmostCertainIsRightToo() throws Exception {
		for (float rare : PROBABILITIES) {
			float[] alarm = { 1 - rare, rare, 1 - 4 * rare, 4 * rare };
			// P(ok | on) / P(ok | off), with both states of the valve at 0.5
			double expected = log2((1.0 - rare) / (2 - 5.0 * rare) * 5);
			for (boolean useCliques : new boolean[] { true, false }) {
				assertEquals("rare " + rare + ", cliques " + useCliques, expected,
						strength(new float[] { 0.5f, 0.5f }, alarm, false, useCliques), TOLERANCE);
			}
		}
	}

	private static double log2(double value) {
		return Math.log(value) / Math.log(2);
	}

	/**
	 * @param valve P(ok) and P(broken)
	 * @param alarm P(on) and P(off) if the valve is ok, then if it is broken
	 * @param isValveFound true: the finding is <i>ok</i>, and the main state <i>on</i>. False: the other way round
	 * @return the strength of the arc between the two
	 */
	private static float strength(float[] valve, float[] alarm, boolean isValveFound, boolean useCliques) throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("alarm");
		ProbabilisticNode cause = node(net, "Valve", "ok", "broken");
		ProbabilisticNode effect = node(net, "Alarm", "on", "off");
		net.addEdge(new Edge(cause, effect));
		fill(cause, valve);
		fill(effect, alarm);

		BayesFactorEdgeStrengthAlgorithm algorithm = new BayesFactorEdgeStrengthAlgorithm(new JunctionTreeAlgorithm());
		algorithm.setNetwork(net);
		algorithm.setUseCliquePotentials(useCliques);
		ProbabilisticNode main = isValveFound ? effect : cause;
		algorithm.setMainVariable(main);
		algorithm.getMainStates().put(main, 0);
		algorithm.run();
		(isValveFound ? cause : effect).addFinding(0);
		algorithm.propagate();
		return algorithm.getStrength(net.getEdges().get(0));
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

	private static void fill(ProbabilisticNode node, float[] cells) {
		for (int i = 0; i < cells.length; i++) {
			node.getProbabilityFunction().setValue(i, cells[i]);
		}
	}
}
