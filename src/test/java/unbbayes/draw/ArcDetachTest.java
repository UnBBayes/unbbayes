package unbbayes.draw;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import org.junit.Test;

import unbbayes.prs.bn.ProbabilisticNode;

/** An arc that leaves the canvas lets go of the two shapes that it joined (#3122). */
public class ArcDetachTest {

	private static UShape shape(UCanvas canvas, String name, int x) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		return new UShape(canvas, node, x, 0, 40, 40);
	}

	@Test
	public void detachTakesTheArcOutOfBothShapes() {
		UCanvas canvas = new UCanvas();
		UShape from = shape(canvas, "From", 0);
		UShape to = shape(canvas, "To", 100);
		UShapeLine arc = new UShapeLine(canvas, from, to);
		assertEquals(1, from.getFriends().size());
		assertEquals(1, to.getFriends().size());

		arc.detach();

		assertFalse(from.getFriends().contains(arc));
		assertFalse(to.getFriends().contains(arc));
	}

	@Test
	public void detachOfANodeShapeDoesNothing() {
		UCanvas canvas = new UCanvas();
		UShape from = shape(canvas, "From", 0);
		UShapeLine arc = new UShapeLine(canvas, from, shape(canvas, "To", 100));

		from.detach();

		assertEquals(1, from.getFriends().size());
		assertEquals(arc, from.getFriends().get(0));
	}
}
