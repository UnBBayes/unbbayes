package unbbayes.prs.bn;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import org.junit.Before;
import org.junit.Test;

import unbbayes.io.NetIO;
import unbbayes.prs.INode;
import unbbayes.prs.Node;

/**
 * With <i>Use soft evidence instead of likelihood evidence</i>, the evidence is what the user typed, and not the likelihood that
 * it became once. So it still holds when another finding is taken back or changed (#3804), in whatever order all of it was
 * entered (#3494). The network is asia.
 */
public class TypedProbabilitiesTest {

	private static final double TOLERANCE = 2e-5;

	private ProbabilisticNetwork net;
	private JunctionTreeAlgorithm algorithm;

	@Before
	public void compileAsia() throws Exception {
		net = (ProbabilisticNetwork) new NetIO().load(new File("examples/bn/net/asia.net"));
		algorithm = new JunctionTreeAlgorithm(net);
		algorithm.setLikelihoodExtractor(JeffreyRuleLikelihoodExtractor.newInstance());
		algorithm.run();
	}

	private TreeVariable node(String name) {
		return (TreeVariable) net.getNode(name);
	}

	private void propagate() {
		algorithm.propagate();
		JunctionTreeAlgorithm.checkEvidence(algorithm);
	}

	/** As the window removes the evidence of a node, without the propagation. */
	private void takeBack(String name) {
		node(name).resetLikelihood();
		node(name).resetEvidence();
		algorithm.removeVirtualNodes(net.getNode(name));
	}

	private void type(String name, float... numbers) {
		node(name).addLikeliHood(numbers.clone());
	}

	private void typeGiven(String name, String condition, float... numbers) {
		node(name).addLikeliHood(numbers.clone(), Collections.<INode>singletonList(net.getNode(condition)));
	}

	private void assertFirst(String name, double expected) {
		assertEquals(name, expected, node(name).getMarginalAt(0), TOLERANCE);
	}

	/** All probabilities of the network's own nodes. */
	private float[] all() {
		List<Float> all = new ArrayList<Float>();
		for (String name : new String[] { "A", "B", "D", "E", "L", "S", "T", "X" }) {
			for (int i = 0; i < node(name).getStatesSize(); i++) {
				all.add(node(name).getMarginalAt(i));
			}
		}
		float[] ret = new float[all.size()];
		for (int i = 0; i < ret.length; i++) {
			ret[i] = all.get(i);
		}
		return ret;
	}

	/** The table of #3804: X was at 0.17 % after L was taken back. */
	@Test
	public void anotherFindingIsTakenBackOrChanged() {
		node("L").addFinding(0);
		propagate();
		type("X", .4f, .6f);
		propagate();
		assertFirst("X", .4);
		assertFirst("L", 1);

		takeBack("L");
		propagate();
		assertFirst("X", .4);
		float[] withoutL = all();

		node("L").addFinding(1);
		propagate();
		assertFirst("X", .4);
		assertFirst("L", 0);

		takeBack("L");
		propagate();
		assertArrayEquals(withoutL, all(), 0);
		propagate(); // with nothing new
		assertArrayEquals(withoutL, all(), 0);

		algorithm.reset();
		type("X", .4f, .6f);
		propagate();
		assertArrayEquals("as if L had never been there", withoutL, all(), 0);
	}

	/** The second example of #3804: 30/70 for L = no had no effect after L = yes was taken back. */
	@Test
	public void probabilitiesWithACondition() {
		float l = node("L").getMarginalAt(0);
		node("L").addFinding(0);
		propagate();
		typeGiven("E", "L", 1, 0, .3f, .7f);
		propagate();
		assertFirst("E", 1);

		takeBack("L");
		propagate();
		assertFirst("L", l);
		assertFirst("E", l + (1 - l) * .3);

		node("L").addFinding(1);
		propagate();
		assertFirst("E", .3);

		takeBack("L");
		propagate();
		assertFirst("E", l + (1 - l) * .3);
		float[] before = all();
		propagate();
		assertArrayEquals(before, all(), 0);

		takeBack("E");
		propagate();
		assertFirst("L", l);
	}

	/** The finding is entered together with the typed probabilities, so nothing had propagated it yet. */
	@Test
	public void aConditionAndANewFindingAtOnce() {
		node("X").addFinding(0);
		propagate();
		typeGiven("E", "L", 1, 0, .3f, .7f);
		propagate();
		float[] oneByOne = all();
		algorithm.reset();
		node("X").addFinding(0);
		typeGiven("E", "L", 1, 0, .3f, .7f);
		propagate();
		assertArrayEquals(oneByOne, all(), 1e-6f);
	}

	/** Refused because of L = yes, and then L is taken back: it counts, also when it has a condition. */
	@Test
	public void refusedAndThenPossible() {
		for (boolean hasCondition : new boolean[] { false, true }) {
			algorithm.reset();
			node("L").addFinding(0);
			propagate();
			if (hasCondition) {
				typeGiven("E", "B", .7f, .3f, .7f, .3f);
			} else {
				type("E", .7f, .3f);
			}
			try {
				propagate();
				throw new AssertionError("E can't be no");
			} catch (ImpossibleEvidenceException e) {
				// as it should
			}
			takeBack("L");
			propagate();
			assertFirst("E", .7);
		}
	}

	/** Every order of the same evidence, propagated after each piece, gives the same answer. */
	@Test
	public void everyOrder() {
		String[] names = { "S", "X", "B", "T" };
		float[] first = null;
		int orders = 0;
		for (int code = 0; code < 256; code++) {
			int[] order = { code & 3, code >> 2 & 3, code >> 4 & 3, code >> 6 };
			if (Arrays.stream(order).distinct().count() < 4) {
				continue;
			}
			algorithm.reset();
			for (int i : order) {
				enter(names[i]);
				propagate();
			}
			assertFirst("S", 1);
			assertFirst("X", .4);
			assertFirst("B", .55);
			assertFirst("T", .2);
			if (first == null) {
				first = all();
			}
			assertArrayEquals(Arrays.toString(order), first, all(), 3e-5f);
			orders++;
		}
		assertEquals(24, orders);
	}

	private void enter(String name) {
		switch (name) {
		case "S": node("S").addFinding(0); break;
		case "X": type("X", .4f, .6f); break;
		case "B": type("B", .55f, .45f); break;
		default: type("T", .2f, .8f);
		}
	}

	/** Random evidence is entered, changed and taken back. The answer is that of a new start with what is left. */
	@Test
	public void randomChanges() {
		String[] names = { "S", "A", "X", "D", "B", "T" };
		int compared = 0;
		for (int seed = 0; seed < 60; seed++) {
			Random random = new Random(seed);
			algorithm.reset();
			Map<String, float[]> entered = new LinkedHashMap<String, float[]>();
			for (int step = 0; step < 8; step++) {
				String name = names[random.nextInt(names.length)];
				if (random.nextInt(3) == 0) {
					takeBack(name);
					entered.remove(name);
				} else {
					float yes = .1f + .8f * random.nextFloat();
					float[] numbers = random.nextBoolean() ? new float[] { yes, 1 - yes } : null;
					takeBack(name);
					enter(name, numbers);
					entered.put(name, numbers);
				}
				propagate();
			}
			float[] changed = all();
			algorithm.reset();
			for (Map.Entry<String, float[]> each : entered.entrySet()) {
				enter(each.getKey(), each.getValue());
			}
			propagate();
			assertArrayEquals("seed " + seed, all(), changed, 5e-5f);
			for (Map.Entry<String, float[]> each : entered.entrySet()) {
				assertFirst(each.getKey(), each.getValue() == null ? 1 : each.getValue()[0]);
				compared++;
			}
		}
		assertTrue(compared > 100);
	}

	/** @param numbers null for a finding */
	private void enter(String name, float[] numbers) {
		if (numbers == null) {
			node(name).addFinding(0);
		} else {
			type(name, numbers);
		}
	}

	/** The joint probability of several nodes is worked out on a copy of the network, from the answer that is shown. */
	@Test
	public void jointProbabilityInACopy() {
		algorithm.setToCalculateJointProbabilityLocally(false);
		type("X", .4f, .6f);
		type("B", .55f, .45f);
		propagate();
		float[] before = all();
		for (boolean isEstimated : new boolean[] { false, true }) {
			algorithm.setToUseEstimatedTotalProbability(isEstimated);
			double sum = 0, first = 0;
			for (int x = 0; x < 2; x++) {
				for (int d = 0; d < 2; d++) {
					Map<ProbabilisticNode, Integer> states = new HashMap<ProbabilisticNode, Integer>();
					states.put((ProbabilisticNode) net.getNode("X"), x);
					states.put((ProbabilisticNode) net.getNode("D"), d);
					double joint = algorithm.getJointProbability(states);
					sum += joint;
					first += x == 0 ? joint : 0;
				}
			}
			if (!isEstimated) { // else it includes the probability of the evidence
				assertEquals(1, sum, 1e-4);
				assertEquals("P(X)", .4, first, 1e-4);
			}
			assertEquals("P(X) in the joint table", .4, first / sum, 1e-4);
		}
		propagate();
		assertArrayEquals(before, all(), 1e-6f);
		takeBack("B");
		propagate();
		assertFirst("X", .4);
	}

	/** Nothing of the option is left when it is switched off, or when the evidence is cleared. */
	@Test
	public void switchedOff() {
		type("X", .4f, .6f);
		propagate();
		algorithm.reset();
		algorithm.setLikelihoodExtractor(LikelihoodExtractor.newInstance());
		propagate();
		double x = node("X").getMarginalAt(0);
		type("X", .4f, .6f);
		propagate();
		assertFirst("X", .4 * x / (.4 * x + .6 * (1 - x)));
		for (Node each : net.getNodes()) {
			assertTrue(each.getName(), ((TreeVariable) each).getFittedVector() == null);
		}
	}
}
