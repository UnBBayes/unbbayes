package unbbayes.prs.bn;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import unbbayes.prs.id.DecisionNode;
import unbbayes.prs.id.JunctionTreeID;

/** One builder serves many networks, so a network must not change what the next one gets (issue #4442). */
public class DefaultJunctionTreeBuilderTest {

	/** A tree that a plug-in brings. */
	public static class OwnTree extends JunctionTree {
		private static final long serialVersionUID = 1L;
	}

	@Test
	public void anInfluenceDiagramDoesNotChangeTheBuilder() throws Exception {
		ProbabilisticNetwork diagram = new ProbabilisticNetwork("diagram");
		DecisionNode decision = new DecisionNode();
		decision.setName("D");
		diagram.addNode(decision);
		IJunctionTreeBuilder builder = new DefaultJunctionTreeBuilder(OwnTree.class);

		assertEquals(JunctionTreeID.class, builder.buildJunctionTree(diagram).getClass());
		assertEquals(OwnTree.class, builder.buildJunctionTree(new ProbabilisticNetwork("ordinary")).getClass());
	}
}
