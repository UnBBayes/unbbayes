package unbbayes.simulation.sampling;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.util.Random;

import org.junit.Test;

import unbbayes.io.NetIO;
import unbbayes.prs.Edge;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.TreeVariable;

/**
 * Gibbs sampling on networks with deterministic nodes (issue #556, and #550 for the plain BN sampler).
 * <p>
 * Two problems are covered:
 * <ul>
 * <li>The chain used to start from one likelihood-weighting sample even when that sample contradicts the
 * evidence (weight 0). A node's Markov-blanket distribution could then be all zeros, its normalisation gave
 * NaN, {@code getState} returned -1, and the next table lookup threw an ArrayIndexOutOfBoundsException with
 * a negative index (the MEBN Starship query, #556). The start is now drawn again until it has a positive
 * weight.</li>
 * <li>Single-site Gibbs cannot leave a state when a child is a deterministic function of its parents. With
 * {@link GibbsSampling#setSweepsPerChain(int)} the sampler runs many short chains, each started from a
 * likelihood-weighting sample and weighted by it, which gives the right answer whether or not one chain can
 * reach every state.</li>
 * </ul>
 * Every run uses a fixed seed.
 */
public class GibbsSamplingRestartsTest {

	private static final int YES = 0, NO = 1;

	/**
	 * Largest allowed difference from the exact probability. Over seeds 1 to 20 the largest difference seen
	 * was 0.020 on the OR network (60000 trials, 2000 chains of 10 sweeps) and 0.024 on Asia with X = yes
	 * (200000 trials, 5000 chains of 5 sweeps).
	 */
	private static final double TOLERANCE = 0.035;

	/** Adds a yes/no node with an empty table to the network. */
	private static ProbabilisticNode node(ProbabilisticNetwork network, String name) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		node.appendState("yes");
		node.appendState("no");
		node.getProbabilityFunction().addVariable(node);
		node.initMarginalList();
		network.addNode(node);
		return node;
	}

	/**
	 * A, B with P(yes) = 0.5 and C a deterministic function of them: C = A and B, or C = A or B.
	 * @param and true for AND, false for OR
	 */
	private static ProbabilisticNetwork deterministic(boolean and) throws Exception {
		ProbabilisticNetwork network = new ProbabilisticNetwork(and ? "and" : "or");
		ProbabilisticNode a = node(network, "A");
		ProbabilisticNode b = node(network, "B");
		ProbabilisticNode c = node(network, "C");
		for (ProbabilisticNode root : new ProbabilisticNode[] { a, b }) {
			root.getProbabilityFunction().setValue(YES, 0.5f);
			root.getProbabilityFunction().setValue(NO, 0.5f);
		}
		network.addEdge(new Edge(a, c));
		network.addEdge(new Edge(b, c));
		PotentialTable cpt = c.getProbabilityFunction();
		for (int sa = 0; sa < 2; sa++) {
			for (int sb = 0; sb < 2; sb++) {
				boolean yes = and ? (sa == YES && sb == YES) : (sa == YES || sb == YES);
				int[] coord = new int[3];
				coord[cpt.indexOfVariable(a)] = sa;
				coord[cpt.indexOfVariable(b)] = sb;
				coord[cpt.indexOfVariable(c)] = YES;
				cpt.setValue(coord, yes ? 1f : 0f);
				coord[cpt.indexOfVariable(c)] = NO;
				cpt.setValue(coord, yes ? 0f : 1f);
			}
		}
		return network;
	}

	/** Runs a seeded sampler; sweepsPerChain 0 is one chain, as before #556. */
	private static void sample(ProbabilisticNetwork network, long seed, int sampleSize, int sweepsPerChain) {
		GibbsSampling gibbs = new GibbsSampling();
		gibbs.setRandom(new Random(seed));
		gibbs.setNetwork(network);
		gibbs.setSampleSize(sampleSize);
		gibbs.setSweepsPerChain(sweepsPerChain);
		gibbs.run();
	}

	private static double yes(ProbabilisticNetwork network, String node) {
		return ((TreeVariable) network.getNode(node)).getMarginalAt(YES);
	}

	/**
	 * C = A and B with the finding C = yes. A likelihood-weighting start other than A = B = yes has weight 0;
	 * before #556 the chain started there anyway and, on 3 starts in 4, failed with a negative table index.
	 * One chain or many, the only state left is A = B = yes.
	 */
	@Test
	public void startContradictingTheEvidenceIsDrawnAgain() throws Exception {
		for (int sweeps : new int[] { 0, 5 }) {
			for (long seed = 1; seed <= 20; seed++) {
				ProbabilisticNetwork network = deterministic(true);
				((TreeVariable) network.getNode("C")).addFinding(YES);
				sample(network, seed, 600, sweeps);
				assertEquals("P(A = yes | C = yes), seed " + seed + ", sweeps " + sweeps, 1, yes(network, "A"), 1e-6);
				assertEquals("P(B = yes | C = yes), seed " + seed + ", sweeps " + sweeps, 1, yes(network, "B"), 1e-6);
			}
		}
	}

	/**
	 * C = A or B, no finding: P(C = yes) = 0.75. One chain stays at C = yes or C = no forever (0 % or 100 %);
	 * short weighted chains give 75 %.
	 */
	@Test
	public void deterministicOrWithRestarts() throws Exception {
		for (long seed = 1; seed <= 10; seed++) {
			ProbabilisticNetwork network = deterministic(false);
			sample(network, seed, 60000, 10);
			assertEquals("P(C = yes), seed " + seed, 0.75, yes(network, "C"), TOLERANCE);
			assertEquals("P(A = yes), seed " + seed, 0.5, yes(network, "A"), TOLERANCE);
		}
	}

	/** The same network with one chain: documents the limit that restarts remove. */
	@Test
	public void deterministicOrWithOneChainIsStuck() throws Exception {
		ProbabilisticNetwork network = deterministic(false);
		sample(network, 1, 60000, 0);
		double c = yes(network, "C");
		assertTrue("one chain never changes C: " + c, c == 0 || c == 1);
	}

	/**
	 * Asia with its deterministic E = T or L, and the finding X = yes (#550): with restarts, every marginal is
	 * within the tolerance of the junction tree's. Here the starts have different weights, P(X = yes | E).
	 */
	@Test
	public void asiaWithEvidenceMatchesJunctionTreeWithRestarts() throws Exception {
		ProbabilisticNetwork exact = asia();
		JunctionTreeAlgorithm jt = new JunctionTreeAlgorithm();
		jt.setNetwork(exact);
		jt.run();
		((TreeVariable) exact.getNode("X")).addFinding(YES);
		exact.updateEvidences();

		ProbabilisticNetwork network = asia();
		((TreeVariable) network.getNode("X")).addFinding(YES);
		sample(network, 550, 200000, 5);
		for (String name : new String[] { "A", "S", "T", "L", "B", "E", "D" }) {
			assertEquals("P(" + name + " = yes | X = yes)", yes(exact, name), yes(network, name), TOLERANCE);
		}
	}

	private static ProbabilisticNetwork asia() throws Exception {
		File netFile = new File("../../examples/bn/net/asia.net");
		assertTrue("missing test network " + netFile.getAbsolutePath(), netFile.isFile());
		return (ProbabilisticNetwork) new NetIO().load(netFile);
	}

	/** The same seed gives the same marginals with restarts too. */
	@Test
	public void restartsAreReproducibleWithASeed() throws Exception {
		ProbabilisticNetwork first = deterministic(false);
		ProbabilisticNetwork second = deterministic(false);
		sample(first, 7, 3000, 4);
		sample(second, 7, 3000, 4);
		for (String name : new String[] { "A", "B", "C" }) {
			assertEquals(name, yes(first, name), yes(second, name), 0);
		}
	}

	@Test
	public void sweepsPerChainDefaultsToZero() {
		assertEquals(0, new GibbsSampling().getSweepsPerChain());
	}

	@Test
	public void negativeSweepsPerChainAreRejected() {
		try {
			new GibbsSampling().setSweepsPerChain(-1);
			fail("negative sweeps per chain should be rejected");
		} catch (IllegalArgumentException expected) {
			assertTrue(expected.getMessage().contains("-1"));
		}
	}

	/** Evidence no start can reach (C = yes with P(A = yes) = 0) fails with a clear message, not an index. */
	@Test
	public void impossibleEvidenceFailsWithAMessage() throws Exception {
		ProbabilisticNetwork network = deterministic(true);
		ProbabilisticNode a = (ProbabilisticNode) network.getNode("A");
		a.getProbabilityFunction().setValue(YES, 0f);
		a.getProbabilityFunction().setValue(NO, 1f);
		((TreeVariable) network.getNode("C")).addFinding(YES);
		try {
			sample(network, 1, 100, 0);
			fail("impossible evidence should be reported");
		} catch (IllegalStateException expected) {
			assertTrue(expected.getMessage(), expected.getMessage().contains("evidence"));
		}
	}
}
