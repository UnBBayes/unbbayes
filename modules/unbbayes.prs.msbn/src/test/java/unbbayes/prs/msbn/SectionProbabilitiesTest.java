package unbbayes.prs.msbn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

import java.util.Arrays;
import java.util.Locale;
import java.util.Random;

import org.junit.Test;

import unbbayes.prs.id.DecisionNode;

/**
 * Every section shows the probabilities of the whole network as one, which are calculated here as the sum over all of its states
 * (#201). A shared node has its table in one section and a uniform one in the others.
 */
public class SectionProbabilitiesTest {

	/** Each node has two states. */
	private static Cut cut(int[][] sections, int[][] parents, int... owner) {
		int[] states = new int[parents.length];
		Arrays.fill(states, 2);
		return new Cut(sections, parents, owner, states, new Random(201));
	}

	private static final int[] NONE = {};

	/** The report: nobody called the elimination of the only section. */
	@Test
	public void oneSection() throws Exception {
		cut(new int[][] {{0, 1}}, new int[][] {NONE, {0}}, 0, 0).assertRight(new Random(1));
		cut(new int[][] {{0, 1, 2, 3, 4}}, new int[][] {NONE, {0}, {0}, {1, 2}, {3}}, 0, 0, 0, 0, 0).assertRight(new Random(1));
	}

	/** Two separators in the linkage: the wrong variable was summed out of the second. */
	@Test
	public void sharedNodesInARow() throws Exception {
		cut(new int[][] {{0, 1, 2, 3}, {0, 1, 2, 3, 4}}, new int[][] {NONE, {0}, {1}, {2}, {3}}, 0, 0, 0, 0, 1).assertRight(new Random(1));
	}

	/** The separator between the two shared nodes is empty. */
	@Test
	public void independentSharedNodes() throws Exception {
		cut(new int[][] {{0, 1}, {0, 1, 2}}, new int[][] {NONE, NONE, NONE}, 0, 0, 1).assertRight(new Random(1));
	}

	/** What a finding made impossible is 0 in the link and in its separator, and 0 / 0 gave NaN. */
	@Test
	public void aFindingOnASharedNode() throws Exception {
		for (int state = 0; state < 2; state++) {
			for (int node = 0; node < 3; node++) {
				Cut cut = cut(new int[][] {{0, 1, 2}, {1, 0, 2, 3}}, new int[][] {NONE, {0}, {1}, {2}}, 0, 0, 0, 1);
				SingleAgentMSBN msbn = cut.build();
				msbn.compile();
				cut.find(msbn.getNetAt(0), node, state, false);
				msbn.shiftAttention(msbn.getNetAt(1));
				cut.assertRight("N" + node + " = s" + state, msbn.getNetAt(1));
			}
		}
	}

	/** The root of the linkage tree has only nodes of its child. When it was taken out, the tree fell into two pieces. */
	@Test
	public void theLinkageStaysOneTree() throws Exception {
		cut(new int[][] {{0}, {0, 1, 2, 3}, {3, 0, 2, 4}}, new int[][] {NONE, {0}, {0}, {0}, {0}}, 0, 1, 1, 1, 2).assertRight(new Random(1));
	}

	/** An arc that one section adds can ask for another one in its neighbor. */
	@Test
	public void theSectionsAreTriangulatedTogether() throws Exception {
		new Cut(new int[][] {{0, 1, 2, 3}, {0, 3, 1, 4}}, new int[][] {{4}, NONE, NONE, {1}, {3}}, new int[] {1, 0, 0, 0, 1},
				new int[] {3, 2, 2, 3, 2}, new Random(201)).assertRight(new Random(1));
	}

	/** Sections in a row, around the first one, and in any tree. */
	@Test(timeout = 60000)
	public void randomNetworks() throws Exception {
		for (int seed = 0; seed < 600; seed++) {
			Random random = new Random(seed);
			Cut.random(random, 1 + seed % 4, seed % 3).assertRight(random);
		}
	}

	@Test
	public void aDecisionIsRefused() throws Exception {
		Locale before = Locale.getDefault();
		try {
			for (String language : new String[] {"en", "pt"}) {
				Locale.setDefault(new Locale(language));
				SingleAgentMSBN msbn = cut(new int[][] {{0, 1}}, new int[][] {NONE, {0}}, 0, 0).build();
				DecisionNode decision = new DecisionNode();
				decision.setName("Treat");
				decision.appendState("yes");
				msbn.getNetAt(0).addNode(decision);
				try {
					msbn.compile();
					fail("it was compiled");
				} catch (Exception e) {
					assertEquals("en".equals(language)
							? "The node Treat in the section section 0 is a decision or a utility. An MSBN can only have probability nodes."
							: "O n\u00f3 Treat da se\u00e7\u00e3o section 0 \u00e9 uma decis\u00e3o ou uma utilidade. Uma MSBN s\u00f3 pode ter n\u00f3s de probabilidade.",
							e.getMessage());
				}
			}
		} finally {
			Locale.setDefault(before);
		}
	}
}
