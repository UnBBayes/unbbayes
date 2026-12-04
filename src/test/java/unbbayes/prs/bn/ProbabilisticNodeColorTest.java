package unbbayes.prs.bn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;

import java.awt.Color;

import org.junit.Rule;
import org.junit.Test;

import unbbayes.prs.Node;
import unbbayes.testutil.RestoreGlobalState;

/**
 * Colours of probabilistic nodes (issue #130): cloning a node must not replace the class-wide
 * colours, and marking a node as an explanation node gives it the explanation colour.
 */
public class ProbabilisticNodeColorTest {

	/** Puts the class-wide colours back if a test (or the code it runs) changes them. */
	@Rule
	public final RestoreGlobalState globalState = new RestoreGlobalState();

	private static ProbabilisticNode node(String name) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		node.appendState("a");
		node.appendState("b");
		node.getProbabilityFunction().addVariable(node);
		return node;
	}

	/** clone() replaced the class-wide colours by new, equal Color objects. */
	@Test
	public void testCloneKeepsClassWideColours() {
		Color description = ProbabilisticNode.getDescriptionColor();
		Color explanation = ProbabilisticNode.getExplanationColor();

		node("A").clone();

		assertSame(description, ProbabilisticNode.getDescriptionColor());
		assertSame(explanation, ProbabilisticNode.getExplanationColor());
	}

	/** clone(double) replaced the class-wide colours by new, equal Color objects. */
	@Test
	public void testCloneWithRadiusKeepsClassWideColours() {
		Color description = ProbabilisticNode.getDescriptionColor();
		Color explanation = ProbabilisticNode.getExplanationColor();

		node("A").clone(10);

		assertSame(description, ProbabilisticNode.getDescriptionColor());
		assertSame(explanation, ProbabilisticNode.getExplanationColor());
	}

	/** The steps of issue #130: after a clone, a node marked as explanation stayed yellow. */
	@Test
	public void testExplanationColourAfterClone() {
		ProbabilisticNode b = node("B");
		assertEquals(Color.YELLOW, b.getColor());

		node("A").clone();
		b.setInformationType(Node.EXPLANATION_TYPE);

		assertEquals(Color.GREEN, b.getColor());
	}

	/** A clone of an explanation node is an explanation node with the explanation colour. */
	@Test
	public void testCloneOfExplanationNode() {
		ProbabilisticNode a = node("A");
		a.setInformationType(Node.EXPLANATION_TYPE);
		assertEquals(Color.GREEN, a.getColor());

		ProbabilisticNode cloned = (ProbabilisticNode) a.clone();

		assertEquals(Node.EXPLANATION_TYPE, cloned.getInformationType());
		assertEquals(Color.GREEN, cloned.getColor());
	}

	/** The explanation colour is not applied to a node the user gave another colour. */
	@Test
	public void testExplanationKeepsColourChosenByUser() {
		ProbabilisticNode a = node("A");
		a.setColor(Color.PINK);

		a.setInformationType(Node.EXPLANATION_TYPE);

		assertEquals(Color.PINK, a.getColor());
	}

	/** Colours of a node of its own (e.g. read from a file) stay with that node and its clones. */
	@Test
	public void testNodeColoursOfItsOwn() {
		Color description = new Color(0x112233);
		Color explanation = new Color(0x445566);
		ProbabilisticNode a = node("A");
		a.setNodeDescriptionColor(description);
		a.setNodeExplanationColor(explanation);
		assertEquals(description, a.getColor());
		assertEquals(Color.YELLOW, ProbabilisticNode.getDescriptionColor());
		assertEquals(Color.YELLOW, node("other").getColor());

		ProbabilisticNode cloned = (ProbabilisticNode) a.clone();
		assertEquals(description, cloned.getColor());
		ProbabilisticNode copied = a.clone(10);
		assertEquals(description, copied.getColor());

		a.setInformationType(Node.EXPLANATION_TYPE);
		assertEquals(explanation, a.getColor());
		cloned = (ProbabilisticNode) a.clone();
		assertEquals(explanation, cloned.getColor());

		// back to the class-wide colour
		a.setNodeExplanationColor(null);
		assertEquals(Color.GREEN, a.getColor());
	}
}
