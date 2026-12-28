package unbbayes.prs.msbn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.Arrays;
import java.util.Random;

import org.junit.Test;

import unbbayes.prs.bn.ImpossibleEvidenceException;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.TreeVariable;

/**
 * What a section shows depends only on the findings that are entered now, in all sections (#4269, #3093). The calls are those of the
 * window: {@link JunctionTreeAlgorithm#propagate()}, {@link JunctionTreeAlgorithm#reset()} and
 * {@link SingleAgentMSBN#shiftAttention(SubNetwork)}.
 */
public class SectionFindingsTest {

	private static final int[] NONE = {};

	/** 0 -> 1 -> 2 -> 3 -> 4 in three sections in a row, which share node 1 and node 3. */
	private static Cut chain() {
		return new Cut(new int[][] {{0, 1}, {1, 2, 3}, {3, 4}}, new int[][] {NONE, {0}, {1}, {2}, {3}}, new int[] {0, 0, 1, 1, 2},
				new int[] {2, 3, 2, 3, 2}, new Random(4269));
	}

	private static JunctionTreeAlgorithm algorithm(SubNetwork section) {
		SectionAlgorithm algorithm = new SectionAlgorithm();
		algorithm.setNetwork(section);
		return algorithm;
	}

	private static TreeVariable node(SubNetwork section, int number) {
		return (TreeVariable) section.getNode("N" + number);
	}

	private static float[] is(int state, int states) {
		float[] ret = new float[states];
		ret[state] = 1;
		return ret;
	}

	private static void assertAllRight(String when, Cut cut, SingleAgentMSBN msbn) {
		for (int s = 0; s < msbn.getNetCount(); s++) {
			cut.assertRight(when, msbn.getNetAt(s));
		}
	}

	/** Random steps in random networks, and every section is compared with the whole network after each. */
	@Test(timeout = 120000)
	public void anyOrderOfSteps() throws Exception {
		int withoutAnswer = 0;
		for (int seed = 0; seed < 400; seed++) {
			Random random = new Random(seed);
			Cut cut = Cut.random(random, 1 + seed % 4, seed % 3);
			if (seed % 2 == 1) {
				cut.addZeros(random);
			}
			SingleAgentMSBN msbn = cut.build();
			msbn.compile();
			SubNetwork open = msbn.getNetAt(0);
			JunctionTreeAlgorithm algorithm = algorithm(open);
			StringBuilder steps = new StringBuilder("seed " + seed + ":");
			for (int step = 0; step < 8; step++) {
				int[] numbers = cut.sections[Integer.parseInt(open.getId().substring(8))];
				int number = numbers[random.nextInt(numbers.length)];
				int size = cut.states[number];
				TreeVariable node = node(open, number);
				int kind = random.nextInt(10);
				try {
					if (kind < 3) {
						open = msbn.getNetAt(random.nextInt(msbn.getNetCount()));
						steps.append(" open ").append(open.getId());
						algorithm = algorithm(open); // a new window
						msbn.shiftAttention(open);
					} else if (kind < 6) {
						int state = random.nextInt(size);
						boolean isNot = kind == 5;
						steps.append(" N").append(number).append(isNot ? " is not " : " = ").append(state);
						cut.findings[number] = is(state, size);
						for (int i = 0; isNot && i < size; i++) {
							cut.findings[number][i] = 1 - cut.findings[number][i];
						}
						node.addFinding(state, isNot);
						propagate(random, open, algorithm);
					} else if (kind < 8) {
						float[] weights = new float[size];
						for (int i = 0; i < size; i++) {
							weights[i] = 0.1f + random.nextFloat();
						}
						steps.append(" N").append(number).append(" like ").append(Arrays.toString(weights));
						cut.findings[number] = null; // in one network too, it takes the place of a state
						cut.likelihoods[number] = weights;
						node.addLikeliHood(weights.clone());
						propagate(random, open, algorithm);
					} else if (kind == 8) {
						steps.append(" N").append(number).append(" unknown");
						cut.findings[number] = null;
						cut.likelihoods[number] = null;
						node.resetLikelihood(); // these four calls are those of the window's "Remove evidence"
						node.resetEvidence();
						algorithm.removeVirtualNodes(node);
						algorithm.propagate();
					} else {
						steps.append(" clear");
						Arrays.fill(cut.findings, null);
						Arrays.fill(cut.likelihoods, null);
						msbn.clearFindings();
						algorithm.reset();
					}
				} catch (ImpossibleEvidenceException e) {
					assertEquals(steps + " in " + cut, 0, cut.probabilityOfFindings(), 1e-12);
					withoutAnswer++;
					continue; // the findings stay
				}
				assertTrue(steps + " has no answer in " + cut, cut.probabilityOfFindings() > 0);
				assertAllRight(steps.toString(), cut, msbn);
			}
		}
		assertTrue("contradictions: " + withoutAnswer, withoutAnswer > 20);
	}

	/** The window's way, or the one of a program. */
	private static void propagate(Random random, SubNetwork open, JunctionTreeAlgorithm algorithm) throws Exception {
		if (random.nextBoolean()) {
			algorithm.propagate();
			JunctionTreeAlgorithm.checkEvidence(algorithm);
		} else {
			open.updateEvidences();
		}
	}

	/** Taken back in another section than the one where it was entered. */
	@Test
	public void aSharedNodeHasOneFinding() throws Exception {
		Cut cut = chain();
		SingleAgentMSBN msbn = cut.build();
		msbn.compile();
		node(msbn.getNetAt(0), 1).addFinding(2);
		algorithm(msbn.getNetAt(0)).propagate();
		msbn.shiftAttention(msbn.getNetAt(1));
		assertEquals("the other section shows it", 2, node(msbn.getNetAt(1), 1).getEvidence());
		cut.findings[1] = is(2, 3);
		assertAllRight("found", cut, msbn);

		node(msbn.getNetAt(1), 1).addFinding(0);
		algorithm(msbn.getNetAt(1)).propagate();
		cut.findings[1] = is(0, 3);
		assertAllRight("changed", cut, msbn);
		assertEquals(0, node(msbn.getNetAt(0), 1).getEvidence());

		node(msbn.getNetAt(1), 1).resetEvidence();
		algorithm(msbn.getNetAt(1)).propagate();
		cut.findings[1] = null;
		assertAllRight("taken back", cut, msbn);
		assertFalse(node(msbn.getNetAt(0), 1).hasEvidence());
	}

	/** A likelihood on a shared node goes with the open section, and one on another node stays. */
	@Test
	public void aLikelihoodMovesToTheOpenSection() throws Exception {
		Cut cut = chain();
		SingleAgentMSBN msbn = cut.build();
		msbn.compile();
		SubNetwork first = msbn.getNetAt(0);
		SubNetwork second = msbn.getNetAt(1);
		cut.likelihoods[0] = new float[] {3, 1};
		cut.likelihoods[1] = new float[] {1, 2, 4};
		node(first, 0).addLikeliHood(cut.likelihoods[0].clone());
		node(first, 1).addLikeliHood(cut.likelihoods[1].clone());
		algorithm(first).propagate();
		assertAllRight("entered", cut, msbn);
		assertEquals(4, first.getNodeCount());
		msbn.shiftAttention(second);
		assertAllRight("opened", cut, msbn);
		assertEquals(3, first.getNodeCount());
		assertEquals(4, second.getNodeCount());

		assertEquals(1, algorithm(second).removeVirtualNodes(second.getNode("N1")));
		algorithm(second).propagate();
		cut.likelihoods[1] = null;
		assertAllRight("taken back", cut, msbn);
	}

	/** A likelihood of a node that depends on another one. */
	@Test
	public void aLikelihoodWithACondition() throws Exception {
		Cut cut = chain();
		SingleAgentMSBN msbn = cut.build();
		msbn.compile();
		TreeVariable node = node(msbn.getNetAt(0), 1);
		node.addLikeliHood(new float[] {0.2f, 0.4f, 0.6f, 0.2f, 0.4f, 0.6f}, Arrays.asList(msbn.getNetAt(0).getNode("N0")));
		algorithm(msbn.getNetAt(0)).propagate();
		cut.likelihoods[1] = new float[] {0.2f, 0.4f, 0.6f}; // the same whatever the condition is
		assertAllRight("entered", cut, msbn);
		msbn.shiftAttention(msbn.getNetAt(2));
		assertAllRight("opened", cut, msbn);
	}

	/** The first state of node 0 makes one state of node 1 impossible, and node 2 says that it was this one. */
	@Test
	public void findingsThatContradictEachOther() throws Exception {
		Cut cut = new Cut(new int[][] {{0, 1}, {1, 2}}, new int[][] {NONE, {0}, {1}}, new int[] {0, 0, 1}, new int[] {2, 2, 2}, new Random(1));
		System.arraycopy(new float[] {1, 0, 0.5f, 0.5f}, 0, cut.tables[1], 0, 4);
		System.arraycopy(new float[] {1, 0, 0.5f, 0.5f}, 0, cut.tables[2], 0, 4);
		SingleAgentMSBN msbn = cut.build();
		msbn.compile();
		float before = node(msbn.getNetAt(1), 1).getMarginalAt(0);
		node(msbn.getNetAt(0), 0).addFinding(0);
		algorithm(msbn.getNetAt(0)).propagate();
		msbn.shiftAttention(msbn.getNetAt(1));
		TreeVariable last = node(msbn.getNetAt(1), 2);
		last.addFinding(1);
		try {
			algorithm(msbn.getNetAt(1)).propagate();
			fail("it has an answer");
		} catch (ImpossibleEvidenceException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("can't all be true"));
		}
		assertEquals("without findings", before, node(msbn.getNetAt(1), 1).getMarginalAt(0), 1e-6);
		assertEquals("the finding stays", 1, last.getEvidence());
		last.addFinding(0);
		algorithm(msbn.getNetAt(1)).propagate();
		cut.findings[0] = is(0, 2);
		cut.findings[2] = is(0, 2);
		assertAllRight("corrected", cut, msbn);
	}

	/** While the other findings contradict each other, a new likelihood still takes the place of the old one. */
	@Test
	public void aNewLikelihoodWithoutAnAnswer() throws Exception {
		Cut cut = new Cut(new int[][] {{0, 1}, {1, 2}}, new int[][] {NONE, {0}, {1}}, new int[] {0, 0, 1}, new int[] {2, 2, 2}, new Random(1));
		System.arraycopy(new float[] {1, 0, 0.5f, 0.5f}, 0, cut.tables[1], 0, 4);
		SingleAgentMSBN msbn = cut.build();
		msbn.compile();
		SubNetwork first = msbn.getNetAt(0);
		JunctionTreeAlgorithm algorithm = algorithm(first);
		node(first, 1).addLikeliHood(new float[] {1, 9});
		algorithm.propagate();
		node(first, 0).addFinding(0);
		node(first, 1).addFinding(1);
		for (int i = 0; i < 2; i++) {
			try {
				algorithm.propagate();
				fail("it has an answer");
			} catch (ImpossibleEvidenceException e) {
				node(msbn.getNetAt(1), 2).addLikeliHood(i == 0 ? new float[] {1, 5} : new float[] {5, 1});
				try {
					algorithm(msbn.getNetAt(1)).propagate();
					fail("it has an answer");
				} catch (ImpossibleEvidenceException stillNone) {
					// the states are still there
				}
			}
		}
		node(first, 0).addFinding(1);
		algorithm.propagate();
		cut.findings[0] = is(1, 2);
		cut.findings[1] = is(1, 2);
		cut.likelihoods[1] = new float[] {1, 9};
		cut.likelihoods[2] = new float[] {5, 1};
		assertAllRight("the last likelihood counts", cut, msbn);
	}

	/** The nodes of a likelihood aren't the user's, so the next compilation doesn't have them. */
	@Test
	public void compiledAgain() throws Exception {
		Cut cut = chain();
		SingleAgentMSBN msbn = cut.build();
		msbn.compile();
		for (int s = 0; s < 3; s++) {
			node(msbn.getNetAt(s), cut.sections[s][1]).addLikeliHood(is(0, cut.states[cut.sections[s][1]]));
			algorithm(msbn.getNetAt(s)).propagate();
		}
		msbn.compile(msbn.getNetAt(2));
		assertAllRight("compiled again", cut, msbn);
		assertEquals(Arrays.asList(2, 3, 2),
				Arrays.asList(msbn.getNetAt(0).getNodeCount(), msbn.getNetAt(1).getNodeCount(), msbn.getNetAt(2).getNodeCount()));
	}

	/** As in the window: propagate and check. After all findings were taken back, that gives no message, also with one section (#4287). */
	@Test
	public void noMessageWithoutFindings() throws Exception {
		for (int[][] sections : new int[][][] {{{0, 1, 2}}, {{0, 1}, {1, 2}}}) {
			Cut cut = new Cut(sections, new int[][] {NONE, {0}, {1}}, new int[] {0, 0, sections.length - 1}, new int[] {2, 2, 2}, new Random(1));
			System.arraycopy(new float[] {1, 0, 0.5f, 0.5f}, 0, cut.tables[1], 0, 4);
			SingleAgentMSBN msbn = cut.build();
			msbn.compile();
			JunctionTreeAlgorithm algorithm = algorithm(msbn.getNetAt(0));
			node(msbn.getNetAt(0), 0).addFinding(0);
			node(msbn.getNetAt(0), 1).addFinding(1);
			try {
				algorithm.propagate();
				JunctionTreeAlgorithm.checkEvidence(algorithm);
				fail("it has an answer");
			} catch (ImpossibleEvidenceException e) {
				msbn.clearFindings();
			}
			algorithm.propagate();
			JunctionTreeAlgorithm.checkEvidence(algorithm); // no exception
			assertAllRight(sections.length + " sections", cut, msbn);
		}
	}
}
