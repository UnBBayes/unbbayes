package unbbayes.prs.bn;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.CancellationException;
import java.util.function.Consumer;

import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.INode;
import unbbayes.prs.bn.resources.BnResources;
import unbbayes.prs.bn.resources.BnResources_pt;

/**
 * New probabilities (soft evidence by Jeffrey's rule) on several nodes (#3494): every node ends on the numbers that were given,
 * and the answer is the one that changes the network the least. {@link SoftEvidenceFit} alone, and as the window uses it.
 */
public class SoftEvidenceFitTest {

	/** What the issue calls exact, plus the rounding of a float. */
	private static final double EXACT = SoftEvidenceFit.EXACT + 1e-6;

	private final ProbabilisticNetwork net = new ProbabilisticNetwork("N");
	private JunctionTreeAlgorithm algorithm;

	private ProbabilisticNode node(String name, int states, float[] table, ProbabilisticNode... parents) throws Exception {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		String[] yesNo = { "yes", "no" };
		for (int i = 0; i < states; i++) {
			node.appendState(states == 2 ? yesNo[i] : "s" + i);
		}
		PotentialTable own = node.getProbabilityFunction();
		own.addVariable(node);
		net.addNode(node);
		for (ProbabilisticNode parent : parents) {
			net.addEdge(new Edge(parent, node));
		}
		own.setValues(table);
		return node;
	}

	private void compile() {
		algorithm = new JunctionTreeAlgorithm(net);
		algorithm.setLikelihoodExtractor(JeffreyRuleLikelihoodExtractor.newInstance());
		algorithm.run();
	}

	/** As the window does it. */
	private void propagate() {
		algorithm.propagate();
		JunctionTreeAlgorithm.checkEvidence(algorithm);
	}

	private static void give(TreeVariable node, double... numbers) {
		float[] values = new float[numbers.length];
		for (int i = 0; i < values.length; i++) {
			values[i] = (float) numbers[i];
		}
		node.addLikeliHood(values);
	}

	private static void assertBelief(double yes, TreeVariable node) {
		assertEquals(node.getName(), yes, node.getMarginalAt(0), EXACT);
	}

	/** A → B → C with the tables of the Research lead's example on #3487. */
	private ProbabilisticNode a, b, c;

	private void example() throws Exception {
		a = node("A", 2, new float[] { .5f, .5f });
		b = node("B", 2, new float[] { .8f, .2f, .2f, .8f }, a);
		c = node("C", 2, new float[] { .9f, .1f, .3f, .7f }, b);
		compile();
	}

	@Test
	public void bothNodesEndOnTheirNumbers() throws Exception {
		example();
		give(a, .68, .32);
		give(b, .8, .2);
		propagate();
		assertBelief(.68, a);
		assertBelief(.8, b);
		assertBelief(.78, c);
		assertTrue(algorithm.getSoftEvidenceFit().isExact());
		assertEquals("new probabilities have no probability of their own", 1, algorithm.getSoftEvidenceFit().getProbabilityOfEvidence(), 1e-6);
		// the vectors of the example: (1, 1) and (1, 0.25)
		assertArrayEquals(new float[] { .5f, .5f }, algorithm.getSoftEvidenceFit().getVector(a), 1e-4f);
		assertArrayEquals(new float[] { .8f, .2f }, algorithm.getSoftEvidenceFit().getVector(b), 1e-4f);
	}

	/**
	 * B is a copy of A, so the vectors move apart until the tables are all 0. With these numbers that happens in the middle of a
	 * round, and the message named no node (#4309).
	 */
	@Test
	public void theMessageNamesTheNodesAlsoIfTheTablesRunDownToZero() throws Exception {
		a = node("A", 2, new float[] { .5f, .5f });
		b = node("B", 2, new float[] { 1, 0, 0, 1 }, a);
		c = node("C", 2, new float[] { .7f, .3f, .4f, .6f }, a);
		compile();
		give(a, .9, .1);
		give(b, .2, .8);
		give(c, .5, .5);
		try {
			propagate();
			fail("A and B can't be different");
		} catch (NewProbabilitiesException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("A = yes 90%, B = yes 20%"));
		}
	}

	/**
	 * A tree of a plug-in, such as the one of Incremental Junction Tree: only {@link JunctionTree} itself repeats a propagation
	 * with logarithms, so in any other class the tables can run down to NaN.
	 */
	public static class TreeOfAPlugin extends JunctionTree {
		private static final long serialVersionUID = 1L;
	}

	/**
	 * Without A there is no B, so 10% and 97% can't be. C has nothing to do with them and comes last: its good numbers hid the
	 * NaN of A and B, and there was no message (#4423).
	 */
	@Test
	public void theLastNodeDoesNotHideTheOthers() throws Exception {
		net.setJunctionTreeBuilder(new DefaultJunctionTreeBuilder(TreeOfAPlugin.class));
		a = node("A", 2, new float[] { .0004f, .9996f });
		b = node("B", 2, new float[] { .8f, .2f, 0, 1 }, a);
		c = node("C", 2, new float[] { .8f, .2f });
		compile();
		assertEquals(TreeOfAPlugin.class, net.getJunctionTree().getClass());
		give(a, .1, .9);
		give(b, .97, .03);
		give(c, 0, 1);
		try {
			propagate();
			fail("no message; A shows " + a.getMarginalAt(0) + ", B " + b.getMarginalAt(0));
		} catch (NewProbabilitiesException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("A = no 90%, B = no 3%"));
		}
	}

	/** The order in which the nodes are entered, together or one propagation after the other, doesn't matter. */
	@Test
	public void anyOrderGivesTheSame() throws Exception {
		example();
		for (boolean isAFirst : new boolean[] { true, false }) {
			algorithm.reset();
			give(isAFirst ? a : b, isAFirst ? new double[] { .68, .32 } : new double[] { .8, .2 });
			propagate();
			assertBelief(isAFirst ? .68 : .8, isAFirst ? a : b);
			give(isAFirst ? b : a, isAFirst ? new double[] { .8, .2 } : new double[] { .68, .32 });
			propagate();
			assertBelief(.68, a);
			assertBelief(.8, b);
			assertBelief(.78, c);
			propagate(); // again, with nothing new
			assertBelief(.68, a);
			assertBelief(.8, b);
		}
	}

	/** A finding on C, before, with or after the new probabilities: they hold together with it. */
	@Test
	public void otherEvidenceIsUsedFirst() throws Exception {
		example();
		for (int when = 0; when < 3; when++) {
			algorithm.reset();
			if (when == 0) {
				c.addFinding(0);
				propagate();
			}
			give(a, .68, .32);
			give(b, .8, .2);
			if (when == 1) {
				c.addFinding(0);
			}
			propagate();
			if (when == 2) {
				c.addFinding(0);
				propagate();
			}
			assertBelief(.68, a);
			assertBelief(.8, b);
			assertBelief(1, c);
			assertEquals(.6, algorithm.getSoftEvidenceFit().getProbabilityOfEvidence(), 1e-6);
			assertEquals(Math.log(.6), algorithm.getSoftEvidenceFit().getLogProbabilityOfEvidence(), 1e-6);
			assertArrayEquals(new float[] { .5f, .5f }, algorithm.getSoftEvidenceFit().getVector(a), 1e-4f);
			assertArrayEquals(new float[] { 1 / 1.75f, .75f / 1.75f }, algorithm.getSoftEvidenceFit().getVector(b), 1e-4f);
		}
	}

	/** One node: one step of Jeffrey's rule, given / current. */
	@Test
	public void oneNodeIsJeffreysRule() throws Exception {
		example();
		c.addFinding(1);
		propagate();
		double now = b.getMarginalAt(0);
		double whenYes = .8 * .5 / .5; // P(A = yes | B = yes); C says nothing more about A
		give(b, .3, .7);
		propagate();
		assertEquals(1, algorithm.getSoftEvidenceFit().getRounds());
		assertBelief(.3, b);
		assertBelief(.3 * whenYes + .7 * .2, a);
		double[] ratio = { .3 / now, .7 / (1 - now) };
		assertArrayEquals(new float[] { (float) (ratio[0] / (ratio[0] + ratio[1])), (float) (ratio[1] / (ratio[0] + ratio[1])) },
				algorithm.getSoftEvidenceFit().getVector(b), 1e-5f);
	}

	/** A number can be changed or taken back, and a finding on the node takes its place. */
	@Test
	public void newProbabilitiesCanBeReplacedAndRemoved() throws Exception {
		example();
		give(a, .68, .32);
		give(b, .8, .2);
		propagate();
		give(b, .1, .9);
		propagate();
		assertBelief(.68, a);
		assertBelief(.1, b);
		// as the window removes the evidence of a node
		b.resetEvidence();
		algorithm.removeVirtualNodes(b);
		propagate();
		assertBelief(.68, a);
		assertBelief(.68 * .8 + .32 * .2, b);
		a.addFinding(1);
		propagate();
		assertBelief(0, a);
		assertBelief(.2, b);
		assertNull(algorithm.getSoftEvidenceFit());
		algorithm.reset();
		propagate();
		assertBelief(.5, a);
	}

	/** 0 now and 0 given is 0 divided by 0: the state stays at 0. */
	@Test
	public void aStateGivenAsZeroStaysAtZero() throws Exception {
		example();
		ProbabilisticNode d = node("D", 3, new float[] { .2f, .3f, .5f, .6f, .3f, .1f }, a);
		compile();
		give(d, 0, .4, .6);
		give(b, .7, .3);
		propagate();
		assertEquals(0, d.getMarginalAt(0), 0);
		assertEquals(.4, d.getMarginalAt(1), EXACT);
		assertEquals(.6, d.getMarginalAt(2), EXACT);
		assertBelief(.7, b);
	}

	private void copyOfA() throws Exception {
		a = node("A", 2, new float[] { .5f, .5f });
		b = node("B", 2, new float[] { 1, 0, 0, 1 }, a);
		c = node("C", 2, new float[] { .9f, .1f, .3f, .7f }, b);
		compile();
	}

	/** B is a copy of A, so 60% and 30% can't both be true. Refused after 54 rounds, and nothing has changed. */
	@Test
	public void numbersThatDontFitAreRefused() throws Exception {
		copyOfA();
		give(a, .6, .4);
		give(b, .3, .7);
		try {
			propagate();
			fail();
		} catch (NewProbabilitiesException e) {
			assertEquals(NewProbabilitiesException.Reason.NO_FIT, e.getReason());
			assertEquals("UnBBayes found no probabilities that fit all of these numbers: A = yes 60%, B = yes 30%.", e.what(new BnResources()));
			assertEquals("Change or remove one of them.", e.whatToDo(new BnResources()));
			assertEquals("O UnBBayes não encontrou probabilidades que atendam a todos estes números: A = yes 60%, B = yes 30%.",
					e.what(new BnResources_pt()));
			assertFalse(e.isTooImprobable());
		}
		assertNull(algorithm.getSoftEvidenceFit());
		assertBelief(.5, a); // the numbers without any findings
		assertBelief(.6, c);
		assertArrayEquals(new float[] { .3f, .7f }, b.getLikelihood(), 1e-6f); // still entered
		give(b, .6, .4);
		propagate();
		assertBelief(.6, a);
		assertBelief(.6, b);
	}

	@Test
	public void refusedAfter54Rounds() throws Exception {
		copyOfA();
		int[] propagations = new int[1];
		Map<TreeVariable, double[]> given = new LinkedHashMap<TreeVariable, double[]>();
		given.put(a, new double[] { .6, .4 });
		given.put(b, new double[] { .3, .7 });
		try {
			SoftEvidenceFit.of(net, given, () -> propagations[0]++ < 0);
			fail();
		} catch (NewProbabilitiesException e) {
			assertEquals(1 + 2 * 54, propagations[0]);
		}
	}

	/** With other evidence, the message says that it is part of it. What was propagated before stays entered. */
	@Test
	public void theMessageNamesOtherEvidence() throws Exception {
		copyOfA();
		c.addFinding(0);
		give(a, .6, .4);
		propagate();
		give(b, .3, .7);
		try {
			propagate();
			fail();
		} catch (NewProbabilitiesException e) {
			assertEquals("UnBBayes found no probabilities that fit all of these numbers together with your other evidence:"
					+ " A = yes 60%, B = yes 30%. Change or remove one of them, or remove other evidence.",
					e.what(new BnResources()) + " " + e.whatToDo(new BnResources()));
		}
		b.resetEvidence();
		propagate();
		assertBelief(.6, a);
		assertBelief(1, c);
	}

	/** B is yes whenever A is. 30% and 30.2% fit, but only slowly: that must not be given up early. */
	@Test
	public void numbersThatFitSlowly() throws Exception {
		a = node("A", 2, new float[] { .5f, .5f });
		b = node("B", 2, new float[] { 1, 0, .5f, .5f }, a);
		compile();
		give(a, .3, .7);
		give(b, .302, .698);
		propagate();
		assertTrue("rounds: " + algorithm.getSoftEvidenceFit().getRounds(), algorithm.getSoftEvidenceFit().getRounds() > SoftEvidenceFit.WINDOW);
		assertTrue(algorithm.getSoftEvidenceFit().isExact());
		assertBelief(.3, a);
		assertBelief(.302, b);
	}

	/** B is yes whenever A is, so B can't be below A. Exactly at that limit, the rounds only come close. */
	@Test
	public void numbersThatOnlyJustFit() throws Exception {
		a = node("A", 2, new float[] { .5f, .5f });
		b = node("B", 2, new float[] { 1, 0, .5f, .5f }, a);
		compile();
		give(a, .3, .7);
		give(b, .3, .7);
		propagate();
		assertFalse(algorithm.getSoftEvidenceFit().isExact());
		assertEquals(.3, a.getMarginalAt(0), SoftEvidenceFit.CLOSE);
		assertEquals(.3, b.getMarginalAt(0), SoftEvidenceFit.CLOSE);
	}

	@Test
	public void aStateThatCantHappenIsRefusedAtOnce() throws Exception {
		copyOfA();
		b.addFinding(1);
		give(a, .2, .8);
		try {
			propagate();
			fail();
		} catch (NewProbabilitiesException e) {
			assertEquals("A can't be yes, because of the other evidence, but you gave it 20%. Set that number to 0, or remove an observation.",
					e.what(new BnResources()) + " " + e.whatToDo(new BnResources()));
		}
	}

	/** Findings that can't all be true get their own message, also when there are new probabilities. */
	@Test
	public void impossibleFindingsKeepTheirMessage() throws Exception {
		copyOfA();
		a.addFinding(0);
		b.addFinding(1);
		give(c, .2, .8);
		algorithm.propagate(); // itself doesn't throw
		try {
			JunctionTreeAlgorithm.checkEvidence(algorithm);
			fail();
		} catch (ImpossibleEvidenceException e) {
			assertFalse(e instanceof NewProbabilitiesException);
		}
	}

	/** Canceling leaves the evidence, the probabilities and the tables as they were. */
	@Test
	public void canceling() throws Exception {
		example();
		give(a, .68, .32);
		propagate();
		float before = c.getMarginalAt(0);
		float[] table = ((PotentialTable) net.getJunctionTree().getCliques().get(0).getProbabilityFunction()).getValues().clone();
		give(b, .8, .2);
		int[] asked = new int[1];
		algorithm.setFitCanceled(() -> ++asked[0] == 3);
		try {
			propagate();
			fail();
		} catch (CancellationException e) {
			// as asked
		}
		assertEquals(before, c.getMarginalAt(0), 0);
		assertBelief(.68, a);
		assertArrayEquals(table, ((PotentialTable) net.getJunctionTree().getCliques().get(0).getProbabilityFunction()).getValues(), 0);
		assertArrayEquals(new float[] { .8f, .2f }, b.getLikelihood(), 1e-6f);
		algorithm.setFitCanceled(null);
		propagate();
		assertBelief(.68, a);
		assertBelief(.8, b);
	}

	/** New probabilities that depend on another node work alone, as before, and are refused together with a second node. */
	@Test
	public void numbersThatDependOnAnotherNode() throws Exception {
		example();
		b.addLikeliHood(new float[] { .6f, .4f, .1f, .9f }, Collections.<INode>singletonList(a));
		propagate();
		assertBelief(.5 * .6 + .5 * .1, b);
		assertNull(algorithm.getSoftEvidenceFit());
		give(c, .3, .7);
		try {
			propagate();
			fail();
		} catch (NewProbabilitiesException e) {
			assertEquals("The new probabilities for B depend on A, so UnBBayes can't combine them with new probabilities for another"
					+ " node: C. Remove the ones for B or for C, or give B probabilities that don't depend on A.", e.getMessage());
			assertEquals("As novas probabilidades de B dependem de A, por isso o UnBBayes não consegue combiná-las com novas"
					+ " probabilidades de outro nó: C. Remova as de B ou as de C, ou dê a B probabilidades que não dependam de A.",
					e.what(new BnResources_pt()) + " " + e.whatToDo(new BnResources_pt()));
		}
		c.resetEvidence();
		propagate();
		assertBelief(.5 * .6 + .5 * .1, b);
	}

	/** The words for more names than one, and names with characters that a pattern would read. */
	@Test
	public void namesInTheMessages() {
		NewProbabilitiesException e = NewProbabilitiesException.dependsOnOther("B{0}", Arrays.asList("A", "D's"), Arrays.asList("C", "E"));
		assertEquals("The new probabilities for B{0} depend on A and D's, so UnBBayes can't combine them with new probabilities for"
				+ " other nodes: C and E. Remove the ones for B{0} or for all the others, or give B{0} probabilities that don't depend"
				+ " on A and D's.", e.what(new BnResources()) + " " + e.whatToDo(new BnResources()));
		List<NewProbabilitiesException.Number> six = new ArrayList<NewProbabilitiesException.Number>();
		for (int i = 0; i < 6; i++) {
			six.add(new NewProbabilitiesException.Number("N" + i, "yes", .125 * i));
		}
		assertTrue(NewProbabilitiesException.noFit(six, false).what(new BnResources())
				.endsWith(": N0 = yes 0%, N1 = yes 12.5%, N2 = yes 25%, N3 = yes 37.5% and 2 more."));
		assertTrue(NewProbabilitiesException.noFit(six, false).what(new BnResources_pt()).endsWith(" e mais 2."));
	}

	/**
	 * Random networks of 6 nodes against a calculation of its own: the full joint table in doubles, fitted by the same rounds.
	 * The given numbers come from other random tables, so that they can always be true together.
	 */
	@Test
	public void randomNetworksAgreeWithTheJointTable() throws Exception {
		int compared = 0;
		for (int seed = 0; seed < 150; seed++) {
			Random random = new Random(seed);
			SoftEvidenceFitTest one = new SoftEvidenceFitTest();
			compared += one.compareRandom(random, seed);
		}
		assertTrue("compared " + compared, compared > 100);
	}

	private int compareRandom(Random random, int seed) throws Exception {
		int n = 6;
		int[] states = new int[n];
		List<ProbabilisticNode> nodes = new ArrayList<ProbabilisticNode>();
		List<int[]> parentsOf = new ArrayList<int[]>();
		List<float[]> tables = new ArrayList<float[]>();
		for (int i = 0; i < n; i++) {
			states[i] = 2 + random.nextInt(2);
			List<Integer> parents = new ArrayList<Integer>();
			for (int j = 0; j < i; j++) {
				if (parents.size() < 2 && random.nextInt(3) == 0) {
					parents.add(j);
				}
			}
			int columns = 1;
			ProbabilisticNode[] parentNodes = new ProbabilisticNode[parents.size()];
			int[] indexes = new int[parents.size()];
			for (int j = 0; j < indexes.length; j++) {
				indexes[j] = parents.get(j);
				parentNodes[j] = nodes.get(indexes[j]);
				columns *= states[indexes[j]];
			}
			float[] table = new float[columns * states[i]];
			for (int column = 0; column < columns; column++) {
				float total = 0;
				for (int s = 0; s < states[i]; s++) {
					total += table[column * states[i] + s] = .05f + random.nextFloat();
				}
				for (int s = 0; s < states[i]; s++) {
					table[column * states[i] + s] /= total;
				}
			}
			nodes.add(node("N" + i, states[i], table, parentNodes));
			parentsOf.add(indexes);
			tables.add(table);
		}
		int cells = 1;
		for (int each : states) {
			cells *= each;
		}
		double[] joint = new double[cells], other = new double[cells];
		for (int cell = 0; cell < cells; cell++) {
			int[] at = at(cell, states);
			joint[cell] = 1;
			for (int i = 0; i < n; i++) {
				int column = 0, stride = 1;
				for (int parent : parentsOf.get(i)) {
					column += at[parent] * stride;
					stride *= states[parent];
				}
				joint[cell] *= tables.get(i)[column * states[i] + at[i]];
			}
			other[cell] = joint[cell] * (.2 + random.nextDouble());
		}
		int observed = random.nextInt(n + 1); // n: none
		double evidence = 0, otherTotal = 0;
		for (int cell = 0; cell < cells; cell++) {
			if (observed < n && at(cell, states)[observed] != 0) {
				joint[cell] = other[cell] = 0;
			}
			evidence += joint[cell];
			otherTotal += other[cell];
		}
		for (int cell = 0; cell < cells; cell++) {
			joint[cell] /= evidence;
			other[cell] /= otherTotal;
		}
		compile();
		if (observed < n) {
			nodes.get(observed).addFinding(0);
		}
		Map<Integer, double[]> given = new LinkedHashMap<Integer, double[]>();
		for (int i = 0; i < n; i++) {
			if (i != observed && random.nextInt(2) == 0) {
				given.put(i, marginal(other, states, i));
				give(nodes.get(i), given.get(i));
			}
		}
		if (given.size() < 2) {
			return 0;
		}
		for (int round = 0; round < 500; round++) {
			for (Map.Entry<Integer, double[]> each : given.entrySet()) {
				double[] now = marginal(joint, states, each.getKey());
				for (int cell = 0; cell < cells; cell++) {
					int s = at(cell, states)[each.getKey()];
					joint[cell] *= each.getValue()[s] / now[s];
				}
			}
		}
		propagate();
		assertEquals("seed " + seed, evidence, algorithm.getSoftEvidenceFit().getProbabilityOfEvidence(), 1e-5);
		for (int i = 0; i < n; i++) {
			double[] expected = marginal(joint, states, i);
			for (int s = 0; s < states[i]; s++) {
				assertEquals("seed " + seed + " N" + i, expected[s], nodes.get(i).getMarginalAt(s), 5e-5);
			}
		}
		return 1;
	}

	private static int[] at(int cell, int[] states) {
		int[] at = new int[states.length];
		for (int i = 0; i < at.length; i++) {
			at[i] = cell % states[i];
			cell /= states[i];
		}
		return at;
	}

	private static double[] marginal(double[] joint, int[] states, int node) {
		double[] marginal = new double[states[node]];
		for (int cell = 0; cell < joint.length; cell++) {
			marginal[at(cell, states)[node]] += joint[cell];
		}
		return marginal;
	}

	/** @return false if it was refused or canceled */
	private boolean tryToPropagate() {
		try {
			propagate();
			return true;
		} catch (ImpossibleEvidenceException | CancellationException e) {
			return false;
		}
	}

	private static void giveFor(TreeVariable node, INode condition, float... numbers) {
		node.addLikeliHood(numbers, Collections.singletonList(condition));
	}

	/** Numbers entered straight over numbers with a condition, and the other way round: only the last ones count. */
	@Test
	public void numbersOverNumbersWithACondition() throws Exception {
		example();
		giveFor(b, a, .6f, .4f, .1f, .9f);
		propagate();
		give(b, .7, .3);
		propagate();
		assertBelief(.7, b);
		assertTrue(algorithm.getSoftEvidenceFit().isExact());
		giveFor(b, a, .6f, .4f, .1f, .9f);
		propagate();
		assertBelief(.35, b);
	}

	/**
	 * Refused before anything was calculated: every node shows its probabilities without any findings, also after a finding was
	 * removed (#3883).
	 */
	@Test
	public void aRefusalAtTheFirstPropagation() throws Exception {
		a = node("A", 2, new float[] { .3f, .7f });
		b = node("B", 2, new float[] { .9f, .1f, .2f, .8f }, a);
		ProbabilisticNode c = node("C", 2, new float[] { .6f, .4f });
		ProbabilisticNode d = node("D", 2, new float[] { .5f, .5f, .1f, .9f }, c);
		compile();
		c.addFinding(0);
		giveFor(b, a, .6f, .4f, .1f, .9f);
		give(d, .4, .6); // B's numbers depend on A, so they can't be combined with these
		assertFalse(tryToPropagate());
		assertBelief(1, c); // its finding is still there
		assertBelief(.3, a);

		c.resetEvidence();
		assertFalse(tryToPropagate());
		assertBelief(.3, a);
		assertBelief(.9 * .3 + .2 * .7, b);
		assertBelief(.6, c);
		assertBelief(.5 * .6 + .1 * .4, d);

		d.resetLikelihood(); // the next answer is right too
		propagate();
		assertBelief(.3 * .6 + .7 * .1, b);
		assertBelief(.6, c);
		assertBelief(.5 * .6 + .1 * .4, d);
	}

	/** Numbers changed, and refused: when the other finding is gone, the node ends on the changed numbers at once. */
	@Test
	public void changedNumbersAfterARefusal() throws Exception {
		a = node("A", 2, new float[] { .5f, .5f });
		b = node("B", 2, new float[] { 1, 0, .2f, .8f }, a);
		compile();
		give(b, .7, .3);
		propagate();
		a.addFinding(0); // then B can't be no
		assertFalse(tryToPropagate());
		give(b, .75, .25);
		assertFalse(tryToPropagate());
		a.resetEvidence();
		propagate();
		assertBelief(.75, b);
	}

	/** Numbers changed, and canceled: the next propagation ends on the changed numbers at once. */
	@Test
	public void changedNumbersAfterACancel() throws Exception {
		example();
		give(a, .68, .32);
		give(b, .8, .2);
		propagate();
		give(b, .3, .7);
		int[] asked = new int[1];
		algorithm.setFitCanceled(() -> ++asked[0] == 3);
		assertFalse(tryToPropagate());
		algorithm.setFitCanceled(null);
		propagate();
		assertBelief(.68, a);
		assertBelief(.3, b);
	}

	/** A state chosen over numbers counts, not the numbers: before they are propagated, after that, and after they were refused. */
	@Test
	public void aStateOverNumbers() throws Exception {
		example();
		for (boolean isWithCondition : new boolean[] { false, true }) {
			for (boolean isPropagated : new boolean[] { false, true }) {
				algorithm.reset();
				if (isWithCondition) {
					giveFor(b, a, .6f, .4f, .1f, .9f);
				} else {
					give(b, .7, .3);
				}
				if (isPropagated) {
					propagate();
				}
				b.addFinding(1);
				assertFalse(b.hasLikelihood());
				for (int i = 0; i < 2; i++) {
					propagate();
					assertBelief(0, b);
					assertBelief(.2, a);
					assertBelief(.3, c);
				}
			}
		}
		algorithm.reset();
		b.addFinding(0);
		propagate();
		giveFor(c, b, 1, 0, 1, 0);
		give(a, .7, .3);
		assertFalse("not together", tryToPropagate());
		c.addFinding(1);
		propagate();
		assertBelief(.7, a);
		assertBelief(0, c);
	}

	/**
	 * What was entered before must not matter: a random series of states, "not", numbers, numbers with a condition and nothing,
	 * each straight over what the node had, with refusals and cancels in between, gives the same as a new network that only
	 * got the last one of each node.
	 */
	@Test
	public void whatWasEnteredBeforeDoesNotMatter() throws Exception {
		int answers = 0, refusals = 0, cancels = 0;
		for (int seed = 0; seed < 150; seed++) {
			Random random = new Random(seed);
			SoftEvidenceFitTest one = new SoftEvidenceFitTest();
			float[][] tables = new float[4][];
			for (int i = 0; i < tables.length; i++) {
				tables[i] = i == 0 ? column(random) : join(column(random), column(random));
			}
			List<ProbabilisticNode> nodes = one.chain(tables);
			Map<Integer, Consumer<List<ProbabilisticNode>>> last = new LinkedHashMap<Integer, Consumer<List<ProbabilisticNode>>>();
			for (int step = 0; step < 12; step++) {
				int i = random.nextInt(nodes.size());
				Consumer<List<ProbabilisticNode>> entry = entry(i, random);
				if (entry == null) { // as "Remove evidence" does it
					last.remove(i);
					nodes.get(i).resetEvidence();
					one.algorithm.removeVirtualNodes(nodes.get(i));
				} else {
					last.put(i, entry);
					entry.accept(nodes);
				}
				if (random.nextInt(4) == 0) {
					continue; // several entries, then one propagation
				}
				if (random.nextInt(4) == 0) {
					int[] left = { random.nextInt(4) };
					one.algorithm.setFitCanceled(() -> left[0]-- <= 0);
					cancels += one.tryToPropagate() ? 0 : 1;
					one.algorithm.setFitCanceled(null);
				}
				SoftEvidenceFitTest other = new SoftEvidenceFitTest();
				List<ProbabilisticNode> fresh = other.chain(tables);
				for (Consumer<List<ProbabilisticNode>> each : last.values()) {
					each.accept(fresh);
				}
				boolean isAnswer = other.tryToPropagate();
				String where = "seed " + seed + " step " + step;
				assertEquals(where, isAnswer, one.tryToPropagate());
				if (!isAnswer) {
					refusals++;
					continue;
				}
				answers++;
				SoftEvidenceFit fit = one.algorithm.getSoftEvidenceFit();
				assertEquals(where, other.algorithm.getSoftEvidenceFit() == null, fit == null);
				if (fit != null) {
					assertEquals(where, other.algorithm.getSoftEvidenceFit().getProbabilityOfEvidence(), fit.getProbabilityOfEvidence(), 1e-5);
				}
				for (int j = 0; j < nodes.size(); j++) {
					assertEquals(where + " N" + j, fresh.get(j).getMarginalAt(0), nodes.get(j).getMarginalAt(0), 1e-4);
				}
			}
		}
		assertTrue(answers + " answers, " + refusals + " refusals, " + cancels + " cancels", answers > 500 && refusals > 100 && cancels > 50);
	}

	/** N0 → N1 → N2 → N3. */
	private List<ProbabilisticNode> chain(float[][] tables) throws Exception {
		List<ProbabilisticNode> nodes = new ArrayList<ProbabilisticNode>();
		for (int i = 0; i < tables.length; i++) {
			nodes.add(i == 0 ? node("N0", 2, tables[0].clone()) : node("N" + i, 2, tables[i].clone(), nodes.get(i - 1)));
		}
		compile();
		return nodes;
	}

	/** @return two probabilities, now and then 1 and 0 */
	private static float[] column(Random random) {
		float yes = random.nextInt(5) == 0 ? random.nextInt(2) : .1f + .8f * random.nextFloat();
		return new float[] { yes, 1 - yes };
	}

	private static float[] join(float[] one, float[] two) {
		return new float[] { one[0], one[1], two[0], two[1] };
	}

	/** @return enters something random in node i; null to remove its evidence */
	private static Consumer<List<ProbabilisticNode>> entry(int i, Random random) {
		int kind = random.nextInt(8), state = random.nextInt(2);
		float[] numbers = column(random), more = join(numbers, column(random));
		if (kind == 0) {
			return null;
		} else if (kind < 3) {
			return nodes -> nodes.get(i).addFinding(state, kind == 2);
		} else if (kind == 3 && i > 0) {
			return nodes -> giveFor(nodes.get(i), nodes.get(i - 1), more.clone());
		}
		return nodes -> nodes.get(i).addLikeliHood(numbers.clone());
	}

	/** Without the Jeffrey option, a likelihood stays a likelihood. */
	@Test
	public void likelihoodsAreNotFitted() throws Exception {
		example();
		algorithm.setLikelihoodExtractor(LikelihoodExtractor.newInstance());
		give(a, .68, .32);
		give(b, .8, .2);
		propagate();
		assertNull(algorithm.getSoftEvidenceFit());
		assertNotNull(net.getJunctionTree());
		double yesYes = .5 * .8 * .68 * .8, yesNo = .5 * .2 * .68 * .2, noYes = .5 * .2 * .32 * .8, noNo = .5 * .8 * .32 * .2;
		assertBelief((yesYes + yesNo) / (yesYes + yesNo + noYes + noNo), a);
		// a state chosen over a likelihood that isn't propagated yet takes its place
		algorithm.reset();
		give(b, .8, .2);
		b.addFinding(1);
		propagate();
		assertBelief(0, b);
		assertBelief(.2, a);
	}
}
