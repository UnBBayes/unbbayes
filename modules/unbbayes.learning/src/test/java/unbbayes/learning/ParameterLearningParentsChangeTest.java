package unbbayes.learning;

import static org.junit.Assert.assertEquals;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

import unbbayes.prs.bn.LearningNode;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * Parameter learning keeps the counts of earlier data sets; when a node's parents change in
 * between, those counts no longer fit the new table (LEARN-06, issue #364).
 */
public class ParameterLearningParentsChangeTest {

	/** (A, B) rows: A uniform, B mostly equal to A. */
	private static final int[][] DATA = { { 0, 0 }, { 0, 0 }, { 0, 0 }, { 0, 1 }, { 1, 1 }, { 1, 1 }, { 1, 1 },
			{ 1, 0 }, { 1, 1 }, { 0, 0 } };
	/** Other (A, B) rows, B mostly s1. */
	private static final int[][] OTHER = { { 0, 1 }, { 1, 1 }, { 0, 1 }, { 1, 1 }, { 0, 0 }, { 1, 1 } };

	private static LearningNode node(String name, int pos) {
		LearningNode node = new LearningNode(name, pos);
		node.appendState("s0");
		node.appendState("s1");
		node.getProbabilityFunction().addVariable(node);
		return node;
	}

	private static class Fixture {
		final LearningNode a = node("A", 0);
		final LearningNode b = node("B", 1);
		final List<LearningNode> variables = new ArrayList<LearningNode>();
		final TextModeLearningToolkit kit;

		Fixture() {
			variables.add(a);
			variables.add(b);
			kit = new TextModeLearningToolkit(null, variables);
			ProbabilisticNetwork net = new ProbabilisticNetwork("learned");
			net.addNode(a);
			net.addNode(b);
			kit.setLearnedNet(net);
		}

		void arc() throws Exception {
			b.addParent(a);
			a.addChild(b);
		}

		void noArc() throws Exception {
			b.removeParent(a);
			a.removeChild(b);
		}

		void learn(int[][] data) {
			kit.runParameterLearning(variables, data, null, data.length);
		}
	}

	private static float[] cpt(LearningNode node) {
		PotentialTable table = node.getProbabilityFunction();
		float[] values = new float[table.tableSize()];
		for (int i = 0; i < values.length; i++) {
			values[i] = table.getValue(i);
		}
		return values;
	}

	private static void assertSameCpt(float[] expected, float[] actual) {
		assertEquals("table size", expected.length, actual.length);
		for (int i = 0; i < expected.length; i++) {
			assertEquals("cell " + i, expected[i], actual[i], 1e-5f);
		}
	}

	@Test
	public void testParentAddedBetweenDataSets() throws Exception {
		Fixture changed = new Fixture();
		changed.learn(OTHER); // B learned without parents
		changed.arc();
		changed.learn(DATA); // used to fail with an ArrayIndexOutOfBoundsException

		Fixture fresh = new Fixture();
		fresh.arc();
		fresh.learn(DATA);

		assertSameCpt(cpt(fresh.b), cpt(changed.b));
	}

	@Test
	public void testParentRemovedBetweenDataSets() throws Exception {
		Fixture changed = new Fixture();
		changed.arc();
		changed.learn(OTHER); // B learned with parent A
		changed.noArc();
		changed.learn(DATA); // used to add only the A = s0 column of the old counts

		Fixture fresh = new Fixture();
		fresh.learn(DATA);

		assertSameCpt(cpt(fresh.b), cpt(changed.b));
	}

	@Test
	public void testSameParentsStillAccumulate() throws Exception {
		Fixture twice = new Fixture();
		twice.arc();
		twice.learn(OTHER);
		twice.learn(DATA);

		int[][] both = new int[OTHER.length + DATA.length][];
		System.arraycopy(OTHER, 0, both, 0, OTHER.length);
		System.arraycopy(DATA, 0, both, OTHER.length, DATA.length);
		Fixture once = new Fixture();
		once.arc();
		once.learn(both);

		assertSameCpt(cpt(once.b), cpt(twice.b));
	}
}
