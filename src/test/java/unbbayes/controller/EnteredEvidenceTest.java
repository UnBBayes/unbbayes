package unbbayes.controller;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Collections;

import org.junit.Test;

import unbbayes.prs.INode;
import unbbayes.prs.bn.JeffreyRuleLikelihoodExtractor;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.numeric.NumericFinding;

/** What the numbers of uncertain evidence mean stays with them, also in a copy of the network (#4361, #2991). */
public class EnteredEvidenceTest {

	private static ProbabilisticNetwork coin() {
		ProbabilisticNetwork network = new ProbabilisticNetwork("coin");
		ProbabilisticNode coin = new ProbabilisticNode();
		coin.setName("Coin");
		coin.appendState("heads");
		coin.appendState("tails");
		coin.getProbabilityFunction().addVariable(coin);
		coin.getProbabilityFunction().setValues(new float[] { .5f, .5f });
		network.addNode(coin);
		return network;
	}

	/** Uncertain evidence in a network, seen by an algorithm that takes weights or new probabilities. */
	private static EnteredEvidence entered(boolean newProbabilities) throws Exception {
		ProbabilisticNetwork network = coin();
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(network);
		if (newProbabilities) {
			algorithm.setLikelihoodExtractor(JeffreyRuleLikelihoodExtractor.newInstance());
		}
		algorithm.run();
		((ProbabilisticNode) network.getNode("Coin")).addLikeliHood(new float[] { .7f, .3f }, Collections.<INode>emptyList());
		return EnteredEvidence.ofAll(network, algorithm, Collections.<ProbabilisticNode, NumericFinding>emptyMap());
	}

	@Test
	public void aCopySaysWhatTheNumbersMean() throws Exception {
		for (boolean newProbabilities : new boolean[] { true, false }) {
			EnteredEvidence here = entered(newProbabilities);
			assertEquals(newProbabilities, here.isNewProbabilities());
			ProbabilisticNetwork network = coin();
			EnteredEvidence there = here.forCopy(network);
			assertEquals(newProbabilities, there.isNewProbabilities());
			assertArrayEquals(new float[] { .7f, .3f }, there.getUncertain(network.getNode("Coin")), 0);
			assertEquals("also after something else was changed", newProbabilities, there.without(network.getNode("Coin")).isNewProbabilities());
		}
	}

	@Test
	public void noneIsEmpty() {
		assertTrue(EnteredEvidence.none().isEmpty());
		assertFalse(EnteredEvidence.none().isNewProbabilities());
	}
}
