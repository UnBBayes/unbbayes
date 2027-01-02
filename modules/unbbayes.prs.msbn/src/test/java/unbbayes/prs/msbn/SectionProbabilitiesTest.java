package unbbayes.prs.msbn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.Arrays;
import java.util.Locale;
import java.util.Random;

import org.junit.Test;

import unbbayes.prs.bn.TreeVariable;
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

	/** The same if the user drew an arc between shared nodes in one section only (#4406). */
	@Test(timeout = 60000)
	public void randomNetworksWithAnArcInOneSection() throws Exception {
		for (int seed = 0; seed < 600; seed++) {
			Random random = new Random(seed);
			Cut cut = Cut.random(random, 2 + seed % 3, seed % 3);
			cut.isArcInOneSection = true;
			cut.assertRight(random);
		}
	}

	/** The example of #4406: the first section showed 45 % for N1, and the second one 73 %. */
	@Test
	public void anArcInOneSection() throws Exception {
		Cut cut = cut(new int[][] {{0, 1}, {0, 1, 2}}, new int[][] {NONE, {0}, {0, 1}}, 0, 1, 1);
		cut.isArcInOneSection = true;
		cut.tables[0] = new float[] {0.9f, 0.1f};
		cut.tables[1] = new float[] {0.8f, 0.2f, 0.1f, 0.9f};
		SingleAgentMSBN msbn = cut.build();
		msbn.compile();
		for (int s = 0; s < 2; s++) {
			assertEquals(0.73, ((TreeVariable) msbn.getNetAt(s).getNode("N1")).getMarginalAt(0), 1e-6);
		}
		cut.assertRight(new Random(1));
	}

	/** Three sections in a circle can't be calculated: N2 was lost between the second and the third, without a message (#4407). */
	@Test
	public void sectionsInACircleAreRefused() throws Exception {
		int[][] parents = {NONE, {0}, {1}, {0, 2}};
		int[] owner = {0, 0, 1, 2};
		assertRefused(cut(new int[][] {{0, 1}, {1, 2}, {2, 0, 3}}, parents, owner),
				"Not compiled: the sections share their nodes in a circle.\nThe node N2 is in the sections section 1 and section 2,\nbut it is missing in between, in: section 0.\nAdd N2 there, or put sections together.",
				"N\u00e3o compilada: as se\u00e7\u00f5es compartilham os n\u00f3s em c\u00edrculo.\nO n\u00f3 N2 est\u00e1 nas se\u00e7\u00f5es section 1 e section 2,\nmas falta no caminho entre elas, em: section 0.\nAdicione N2 ali ou junte se\u00e7\u00f5es.");
		// what the message says helps
		cut(new int[][] {{0, 1, 2}, {1, 2}, {2, 0, 3}}, parents, owner).assertRight(new Random(1));
	}

	/** Two sections share a node, and the third one nothing: the message said "Não forma Hiperárvore" in every language (#4459). */
	@Test
	public void sectionsThatAreNotConnectedAreRefused() throws Exception {
		assertRefused(cut(new int[][] {{0, 1}, {1, 2}, {3, 4}}, new int[][] {NONE, {0}, {1}, NONE, {3}}, 0, 0, 1, 2, 2),
				"Not compiled: the sections aren't all connected.\nThe section section 2 shares no node with the section section 0,\nnot even through other sections.\nShare a node between them, or make separate MSBNs.",
				"N\u00e3o compilada: nem todas as se\u00e7\u00f5es est\u00e3o ligadas.\nA se\u00e7\u00e3o section 2 n\u00e3o compartilha nenhum n\u00f3 com a se\u00e7\u00e3o section 0,\nnem por meio de outras se\u00e7\u00f5es.\nCompartilhe um n\u00f3 entre elas ou fa\u00e7a MSBNs separadas.");
	}

	/** The message names every section where the node is missing. */
	@Test
	public void aLongerCircle() throws Exception {
		int[][] parents = {NONE, {0}, {1}, {2}, {0, 3}};
		int[] owner = {0, 0, 1, 2, 3};
		assertRefused(cut(new int[][] {{0, 1}, {1, 2}, {2, 3}, {3, 0, 4}}, parents, owner),
				"Not compiled: the sections share their nodes in a circle.\nThe node N3 is in the sections section 2 and section 3,\nbut it is missing in between, in: section 1, section 0.\nAdd N3 there, or put sections together.",
				null);
		cut(new int[][] {{0, 1, 3}, {1, 2, 3}, {2, 3}, {3, 0, 4}}, parents, owner).assertRight(new Random(1));
	}

	/** Any sections: with nodes shared at random, there is a message or every number is right. */
	@Test(timeout = 60000)
	public void anySectionsAreRightOrRefused() throws Exception {
		int right = 0;
		int refused = 0;
		for (int seed = 0; seed < 600; seed++) {
			Random random = new Random(seed);
			Cut cut = Cut.random(random, 3 + seed % 2, seed % 3);
			cut.isArcInOneSection = random.nextBoolean();
			// two sections get a node that they didn't have
			for (int i = 0; i < 2; i++) {
				int s = random.nextInt(cut.sections.length);
				int node = random.nextInt(cut.states.length);
				if (Arrays.stream(cut.sections[s]).noneMatch(n -> n == node)) {
					cut.sections[s] = Arrays.copyOf(cut.sections[s], cut.sections[s].length + 1);
					cut.sections[s][cut.sections[s].length - 1] = node;
				}
			}
			try {
				cut.build().compile();
			} catch (Exception e) {
				assertTrue(seed + ": " + e, e.getMessage() != null && e.getMessage().startsWith("Not compiled: the sections share"));
				refused++;
				continue;
			}
			cut.assertRight(random);
			right++;
		}
		assertTrue(right + " right, " + refused + " refused", right > 100 && refused > 50);
	}

	private static void assertRefused(Cut cut, String english, String portuguese) throws Exception {
		Locale before = Locale.getDefault();
		try {
			for (String language : new String[] {"en", "pt"}) {
				String expected = "en".equals(language) ? english : portuguese;
				Locale.setDefault(new Locale(language));
				try {
					cut.build().compile();
					fail("it was compiled");
				} catch (Exception e) {
					if (expected != null) {
						assertEquals(expected, e.getMessage());
					}
				}
			}
		} finally {
			Locale.setDefault(before);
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
