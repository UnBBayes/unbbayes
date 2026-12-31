package unbbayes.learning;

import static org.junit.Assert.assertEquals;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNode;

/** The combinations of the parents are never counted on past what an int holds (#5019). */
public class CombinationsTest {

	private static List<Node> parents(int count, int states) {
		List<Node> parents = new ArrayList<Node>();
		for (int i = 0; i < count; i++) {
			ProbabilisticNode node = new ProbabilisticNode();
			for (int state = 0; state < states; state++) {
				node.appendState("s" + state);
			}
			parents.add(node);
		}
		return parents;
	}

	@Test
	public void countedAsFarAsAnIntHolds() {
		assertEquals(1 << 30, new LearningToolkit() {
		}.getTotalParentStateSize(parents(30, 2)));
	}

	@Test(expected = IllegalStateException.class)
	public void notWrappedToAWrongNumber() {
		new LearningToolkit() {
		}.getTotalParentStateSize(parents(13, 6));
	}
}
